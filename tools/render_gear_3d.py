#!/usr/bin/env python3
"""Models the app's gear in Blender and renders its studio plates and the rack's kettlebell.

    uv run --with pillow tools/render_gear_3d.py [--draft] [name ...]

A cast-iron kettlebell, a pair, a loaded barbell and a pair of hex dumbbells, on the dark-pine studio ground the
app's editorial plates share (`StudioHeroPlate`): the gear on the right, the left falling away to `PhaseColors.ground`
so a headline can stand on it. Plus `bell`, the kettlebell alone with no ground, which the equipment page's rack
(`KettlebellRack`) stands at each size owned, and `welcome_art`, the pair taller and closer, for the app's first page.

Each picture is rendered by a Blender of its own, headless (`BLENDER` names another), three at a time, to
build/gear3d/, then composed with Pillow and written where the app reads it. `--draft` renders fewer samples.
"""

import math
import os
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LAYERS = ROOT / "build/gear3d"
PLATES = ROOT / "lift/lift-session/composeResources/drawable"
RACK = ROOT / "lift/lift-ui/composeResources/drawable"
WELCOME = ROOT / "apps/app/composeResources/drawable"

# `PhaseColors` in core/core/src/ui/Theme.kt.
GROUND = "0D1814"
CHALK = "F7F3E9"
GOLD = "E5A910"
CLAY = "F0583A"
GREEN = "34C785"

IRON = "1B2220"
STEEL = "9AA29F"
RUBBER = "161B1A"

# A plate is 4:1, as every studio plate is, and compressed to stay a header's weight.
PLATE = (960, 240)
PLATE_QUALITY = 84
# The welcome's picture: a phone's width at three pixels a dp, near enough, and two thirds of it tall.
WELCOME_SIZE = (1080, 780)
BELL_HEIGHT = 384

SCENES = {
    "programs_art_beginner": "beginner",
    "programs_art_classic": "classic",
    "programs_art_pair": "pair",
    "programs_art_barbell": "barbell",
    "programs_art_dumbbell": "dumbbell",
    "bell": "bell",
    "welcome_art": "welcome",
}

BASE_Z = -0.86  # Where a bell of radius 1 is cut flat to stand


def srgb_to_linear(hex_color):
    channels = [int(hex_color[i : i + 2], 16) / 255 for i in (0, 2, 4)]
    return (*(c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in channels), 1.0)


# Blender ---------------------------------------------------------------------------------------


def render_scene(kind, out, samples):
    import bmesh
    import bpy
    from mathutils import Vector

    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    collection = scene.collection

    def material(name, color, roughness, metallic=0.0, cast=0.0, grain=0.0, grain_scale=260):
        mat = bpy.data.materials.new(name)
        mat.use_nodes = True
        nodes, links = mat.node_tree.nodes, mat.node_tree.links
        bsdf = next(n for n in nodes if n.type == "BSDF_PRINCIPLED")
        bsdf.inputs["Base Color"].default_value = srgb_to_linear(color)
        bsdf.inputs["Roughness"].default_value = roughness
        bsdf.inputs["Metallic"].default_value = metallic
        normal = None
        for scale, strength, distance in ((grain_scale, grain, 0.004), (42, cast, 0.014)):
            if not strength:
                continue
            noise = nodes.new("ShaderNodeTexNoise")
            noise.inputs["Scale"].default_value = scale
            noise.inputs["Detail"].default_value = 5
            coords = nodes.new("ShaderNodeTexCoord")
            links.new(coords.outputs["Object"], noise.inputs["Vector"])
            bump = nodes.new("ShaderNodeBump")
            bump.inputs["Strength"].default_value = strength
            bump.inputs["Distance"].default_value = distance
            links.new(noise.outputs["Fac"], bump.inputs["Height"])
            if normal:
                links.new(normal, bump.inputs["Normal"])
            normal = bump.outputs["Normal"]
        if normal:
            links.new(normal, bsdf.inputs["Normal"])
        return mat

    iron = material("Iron", IRON, 0.46, metallic=0.25, cast=0.32, grain=0.2)
    steel = material("Steel", STEEL, 0.3, metallic=1.0, grain=0.12, grain_scale=400)
    rubber = material("Rubber", RUBBER, 0.62, cast=0.1, grain=0.25)
    bands = {c: material(f"Band.{c}", c, 0.42, grain=0.1) for c in (GOLD, CLAY, GREEN, CHALK)}

    def link(name, data, mat, parent=None):
        obj = bpy.data.objects.new(name, data)
        collection.objects.link(obj)
        data.materials.append(mat)
        obj.parent = parent
        return obj

    def empty(name, location, scale=1.0, turn=0.0):
        obj = bpy.data.objects.new(name, None)
        collection.objects.link(obj)
        obj.location = location
        obj.scale = (scale,) * 3
        obj.rotation_euler = (0, 0, turn)
        return obj

    def tube(name, points, radius, mat, parent, radii=None, cyclic=False):
        curve = bpy.data.curves.new(name, "CURVE")
        curve.dimensions = "3D"
        curve.bevel_depth = radius
        curve.bevel_resolution = 16
        curve.use_fill_caps = True
        spline = curve.splines.new("POLY")
        spline.points.add(len(points) - 1)
        for i, (p, co) in enumerate(zip(spline.points, points)):
            p.co = (*co, 1.0)
            p.radius = radii[i] if radii else 1.0
        spline.use_smooth = True
        spline.use_cyclic_u = cyclic
        return link(name, curve, mat, parent)

    def lathe(name, profile, mat, parent, segments=128):
        """[profile], (radius, along) pairs, turned about the x axis."""
        mesh = bpy.data.meshes.new(name)
        verts, faces = [], []
        for i in range(segments):
            a = 2 * math.pi * i / segments
            verts += [(x, r * math.cos(a), r * math.sin(a)) for r, x in profile]
        n = len(profile)
        for i in range(segments):
            j = (i + 1) % segments
            faces += [(i * n + k, i * n + k + 1, j * n + k + 1, j * n + k) for k in range(n - 1)]
        mesh.from_pydata(verts, [], faces)
        mesh.update()
        for polygon in mesh.polygons:
            polygon.use_smooth = True
        obj = link(name, mesh, mat, parent)
        bevel = obj.modifiers.new("Bevel", "BEVEL")
        bevel.width, bevel.segments, bevel.limit_method = 0.02, 3, "ANGLE"
        obj.modifiers.new("Normals", "WEIGHTED_NORMAL").keep_sharp = True
        return obj

    def kettlebell(location, scale=1.0, turn=0.0, band=None):
        """A cast bell of radius 1 standing on z = 0 at [location], a painted [band] round each horn."""
        root = empty("Bell", (location[0], location[1], -BASE_Z * scale), scale, turn)
        bm = bmesh.new()
        bmesh.ops.create_uvsphere(bm, u_segments=192, v_segments=96, radius=1.0)
        cut = bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], plane_co=(0, 0, BASE_Z),
                                     plane_no=(0, 0, -1), clear_outer=True)
        edges = [e for e in cut["geom_cut"] if isinstance(e, bmesh.types.BMEdge)]
        bmesh.ops.holes_fill(bm, edges=edges)
        bmesh.ops.bevel(bm, geom=edges, offset=0.04, offset_type="OFFSET", segments=6, profile=0.5,
                        affect="EDGES", clamp_overlap=True)
        for face in bm.faces:
            face.smooth = True
        mesh = bpy.data.meshes.new("Body")
        bm.to_mesh(mesh)
        bm.free()
        link("Body", mesh, iron, root).modifiers.new("Normals", "WEIGHTED_NORMAL").keep_sharp = True
        half, corner, top, foot = 0.62, 0.36, 1.72, 0.5
        left = [(-half + 0.1 * (1 - i / 24), 0, foot + (top - corner - foot) * i / 24) for i in range(25)]
        for i in range(1, 24):
            a = math.pi / 2 * i / 24
            left.append((-half + corner * (1 - math.cos(a)), 0, top - corner + corner * math.sin(a)))
        path = left + [(0, 0, top)] + [(-x, y, z) for x, y, z in reversed(left)]
        radii = [1 + 0.42 * max(0.0, (1.05 - z) / (1.05 - foot)) ** 2 for _, _, z in path]
        tube("Handle", path, 0.175, iron, root, radii)
        if band:
            for side in (-1, 1):
                # Round the horn as it leans.
                at = [(side * (half - 0.1 * max(0.0, 1 - (z / 100 - foot) / (top - corner - foot))), 0, z / 100)
                      for z in range(106, 121, 3)]
                tube("Band", at, 0.187, bands[band], root)
        return root

    def hex_dumbbell(location, turn, scale=1.0):
        root = empty("Dumbbell", (location[0], location[1], 0.66 * scale), scale, turn)
        lathe("Grip", [(0.0, -0.8), (0.15, -0.8), (0.15, -0.5), (0.19, 0.0), (0.15, 0.5), (0.15, 0.8), (0.0, 0.8)],
              steel, root)
        for side in (-1, 1):
            bm = bmesh.new()
            bmesh.ops.create_cone(bm, cap_ends=True, segments=6, radius1=0.76, radius2=0.76, depth=0.95)
            mesh = bpy.data.meshes.new("Head")
            bm.to_mesh(mesh)
            bm.free()
            head = link("Head", mesh, rubber, root)
            head.rotation_euler = (0, math.pi / 2, 0)
            head.location = (side * 1.12, 0, 0)
            head.rotation_euler = (math.pi / 6, math.pi / 2, 0)
            bevel = head.modifiers.new("Bevel", "BEVEL")
            bevel.width, bevel.segments = 0.13, 6
            for polygon in mesh.polygons:
                polygon.use_smooth = True
            head.modifiers.new("Normals", "WEIGHTED_NORMAL").keep_sharp = True
            lathe("Cap", [(0.0, side * 1.6), (0.34, side * 1.6), (0.34, side * 1.55)], steel, root)
        return root

    def barbell(location, turn):
        """The loaded end of a bar: bumpers and a collar on the sleeve, the shaft running off to the left."""
        root = empty("Barbell", (location[0], location[1], 1.62), 1.0, turn)
        lathe("Shaft", [(0.0, -16), (0.105, -16), (0.105, -0.62), (0.0, -0.62)], steel, root)
        lathe("Shoulder", [(0.0, -0.62), (0.27, -0.62), (0.27, -0.42), (0.0, -0.42)], steel, root)
        lathe("Sleeve", [(0.0, -0.42), (0.18, -0.42), (0.18, 2.2), (0.0, 2.2)], steel, root)
        x = -0.4
        for radius, width, band in ((1.62, 0.5, GOLD), (1.62, 0.42, None), (1.12, 0.3, CLAY)):
            profile = [(0.19, x), (0.42, x), (0.46, x + 0.05), (radius * 0.8, x + 0.05), (radius * 0.84, x),
                       (radius, x), (radius, x + width), (radius * 0.84, x + width),
                       (radius * 0.8, x + width - 0.07), (0.46, x + width - 0.07), (0.42, x + width),
                       (0.19, x + width)]
            lathe("Plate", profile, rubber, root)
            if band:
                edge = x + width + 0.004
                lathe("Stripe", [(radius * 0.87, edge), (radius * 0.93, edge)], bands[band], root)
            x += width + 0.02
        lathe("Collar", [(0.18, x + 0.05), (0.36, x + 0.05), (0.36, x + 0.3), (0.18, x + 0.3)], steel, root)
        return root

    # The gear, and the point the light pools on.
    focus = Vector((5.0, 0, 1.3))
    if kind == "bell":
        kettlebell((0, 0), 1.0, math.radians(16))
        focus = Vector((0, 0, 1.24))
    elif kind == "beginner":
        kettlebell((5.3, 0.1), 0.98, math.radians(24), band=GREEN)
    elif kind == "classic":
        kettlebell((5.3, 0.0), 1.06, math.radians(-18), band=GOLD)
    elif kind in ("pair", "welcome"):
        kettlebell((3.7, 0.6), 0.98, math.radians(32), band=GOLD)
        kettlebell((5.9, -0.25), 1.04, math.radians(-14), band=GOLD)
    elif kind == "dumbbell":
        hex_dumbbell((3.3, 1.3), math.radians(14), 1.1)
        hex_dumbbell((5.1, -0.7), math.radians(-34), 1.15)
    elif kind == "barbell":
        barbell((5.0, 0.4), math.radians(-32))

    # The studio: a slate floor dusted with chalk about the gear, and a wall far behind it, both falling to pine.
    if kind != "bell":
        size = 60
        mesh = bpy.data.meshes.new("Floor")
        mesh.from_pydata([(-size, -size, 0), (size, -size, 0), (size, size, 0), (-size, size, 0)], [], [(0, 1, 2, 3)])
        slate = material("Slate", "1A2621", 0.82, cast=0.25)
        nodes, links = slate.node_tree.nodes, slate.node_tree.links
        bsdf = next(n for n in nodes if n.type == "BSDF_PRINCIPLED")
        coords = nodes.new("ShaderNodeTexCoord")
        away = nodes.new("ShaderNodeVectorMath")
        away.operation = "DISTANCE"
        away.inputs[1].default_value = (focus.x, focus.y - 0.4, 0)
        links.new(coords.outputs["Object"], away.inputs[0])
        falloff = nodes.new("ShaderNodeMapRange")
        falloff.interpolation_type = "SMOOTHSTEP"
        falloff.inputs["From Min"].default_value = 1.0
        falloff.inputs["From Max"].default_value = 3.9
        falloff.inputs["To Min"].default_value = 0.34
        falloff.inputs["To Max"].default_value = 0.0
        links.new(away.outputs["Value"], falloff.inputs["Value"])
        dust = nodes.new("ShaderNodeTexNoise")
        dust.inputs["Scale"].default_value = 5.5
        dust.inputs["Detail"].default_value = 14
        dust.inputs["Roughness"].default_value = 0.78
        links.new(coords.outputs["Object"], dust.inputs["Vector"])
        speck = nodes.new("ShaderNodeMapRange")
        speck.inputs["From Min"].default_value = 0.5
        speck.inputs["From Max"].default_value = 0.68
        links.new(dust.outputs["Fac"], speck.inputs["Value"])
        amount = nodes.new("ShaderNodeMath")
        amount.operation = "MULTIPLY"
        links.new(falloff.outputs["Result"], amount.inputs[0])
        links.new(speck.outputs["Result"], amount.inputs[1])
        mix = nodes.new("ShaderNodeMix")
        mix.data_type = "RGBA"
        colors = [s for s in mix.inputs if s.type == "RGBA"]
        colors[0].default_value = srgb_to_linear("1A2621")
        colors[1].default_value = srgb_to_linear(CHALK)
        links.new(amount.outputs["Value"], mix.inputs[0])
        links.new(next(s for s in mix.outputs if s.type == "RGBA"), bsdf.inputs["Base Color"])
        link("Floor", mesh, slate)
        wall = bpy.data.meshes.new("Wall")
        wall.from_pydata([(-size, 9, 0), (size, 9, 0), (size, 9, 30), (-size, 9, 30)], [], [(0, 1, 2, 3)])
        link("Wall", wall, material("Wall", "1B2A24", 0.9))

    # Camera ------------------------------------------------------------------------------------

    camera_data = bpy.data.cameras.new("Camera")
    camera = bpy.data.objects.new("Camera", camera_data)
    collection.objects.link(camera)
    scene.camera = camera
    if kind == "bell":
        camera_data.type = "ORTHO"
        camera_data.ortho_scale = 3.1
        eye, look_at = Vector((0, -12, 2.6)), focus
        scene.render.resolution_x, scene.render.resolution_y = 768, 1024
    elif kind == "welcome":
        camera_data.lens = 46
        eye, look_at = Vector((4.1, -9.6, 2.7)), Vector((4.1, 0, 1.75))
        scene.render.resolution_x, scene.render.resolution_y = WELCOME_SIZE
    else:
        camera_data.lens = 51
        eye, look_at = Vector((0, -21.5, 2.9)), Vector((0, 0, 1.62))
        scene.render.resolution_x, scene.render.resolution_y = PLATE[0] * 2, PLATE[1] * 2
    camera.location = eye
    camera.rotation_euler = (look_at - eye).to_track_quat("-Z", "Y").to_euler()

    # Lights: the key from the upper left where `STUDIO_LIGHT` has it, a warm rim behind, a low cool fill -------

    def light(name, offset, size, watts, color=(1, 1, 1), at=focus):
        data = bpy.data.lights.new(name, "AREA")
        data.shape, data.size, data.energy, data.color = "DISK", size, watts, color
        obj = bpy.data.objects.new(name, data)
        collection.objects.link(obj)
        obj.location = at + Vector(offset)
        obj.rotation_euler = (at - obj.location).to_track_quat("-Z", "Y").to_euler()
        return data

    warm, cool = (1.0, 0.72, 0.38), (0.72, 0.95, 0.86)
    world = bpy.data.worlds.new("World")
    world.use_nodes = True
    background = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
    scene.world = world
    if kind == "bell":
        light("Key", (-4.2, -5.5, 5.2), 4.5, 620)
        light("Rim", (3.4, 3.6, 3.0), 2.4, 620, warm)
        light("Kicker", (-4.0, 3.2, 1.2), 2.6, 420, cool)
        background.inputs["Color"].default_value = (1, 1, 1, 1)
        background.inputs["Strength"].default_value = 0.34
    else:
        light("Key", (-3.2, -4.0, 5.6), 2.6, 520)
        light("Rim", (3.8, 3.6, 3.2), 1.8, 900, warm)
        light("Edge", (-4.6, 3.0, 1.8), 2.0, 420, cool)
        light("Pool", (0.8, 6.2, 5.0), 3.0, 260, warm, at=focus + Vector((0.8, 8.6, 0.6)))
        background.inputs["Color"].default_value = srgb_to_linear(GROUND)
        background.inputs["Strength"].default_value = 0.35

    # Render ------------------------------------------------------------------------------------

    scene.render.engine = "CYCLES"
    scene.cycles.samples = samples
    scene.cycles.use_denoising = True
    try:
        preferences = bpy.context.preferences.addons["cycles"].preferences
        preferences.compute_device_type = "METAL"
        preferences.get_devices()
        for device in preferences.devices:
            device.use = True
        scene.cycles.device = "GPU"
    except Exception as error:  # noqa: BLE001
        print("rendering on the CPU:", error)
    scene.render.film_transparent = kind == "bell"
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.view_settings.view_transform = "Standard"
    scene.view_settings.look = "None"
    scene.render.filepath = out
    bpy.ops.render.render(write_still=True)


# Compose ---------------------------------------------------------------------------------------


def find_blender():
    # The app's own binary before a `blender` on the path: a bare symlink to it can't find its data and crashes.
    for candidate in (os.environ.get("BLENDER"), "/Applications/Blender.app/Contents/MacOS/Blender",
                      shutil.which("blender")):
        if candidate and Path(candidate).exists():
            return candidate
    sys.exit("Blender not found: install it, or set BLENDER to its executable.")


def compose(name):
    from PIL import Image

    layer = Image.open(LAYERS / f"{name}.png")
    if name == "bell":
        bell = layer.convert("RGBA")
        bell = bell.crop(bell.getchannel("A").getbbox())
        width = round(bell.width * BELL_HEIGHT / bell.height)
        bell = bell.convert("RGBa").resize((width, BELL_HEIGHT), Image.LANCZOS).convert("RGBA")
        out = RACK / "kettlebell_iron.webp"
        out.parent.mkdir(parents=True, exist_ok=True)
        bell.save(out, quality=86, method=6)
    elif name == "welcome_art":
        out = WELCOME / f"{name}.jpg"
        layer.convert("RGB").save(out, quality=PLATE_QUALITY, optimize=True, progressive=True)
    else:
        plate = layer.convert("RGB").resize(PLATE, Image.LANCZOS)
        # The left falls to the plate's own ground, so a headline stands on one colour however wide the card is.
        ground = Image.new("RGB", PLATE, tuple(int(GROUND[i : i + 2], 16) for i in (0, 2, 4)))
        ramp = Image.new("L", (PLATE[0], 1))
        ramp.putdata([round(255 * min(1, max(0, (x / PLATE[0] - 0.18) / 0.42)) ** 1.4) for x in range(PLATE[0])])
        plate = Image.composite(plate, ground, ramp.resize(PLATE))
        out = PLATES / f"{name}.jpg"
        out.parent.mkdir(parents=True, exist_ok=True)
        plate.save(out, quality=PLATE_QUALITY, optimize=True, progressive=True)
    print(f"wrote {out.relative_to(ROOT)} ({out.stat().st_size // 1024} KB)")


def main():
    asked = [a for a in sys.argv[1:] if not a.startswith("--")] or list(SCENES)
    samples = 48 if "--draft" in sys.argv else 320
    LAYERS.mkdir(parents=True, exist_ok=True)

    def render(name):
        subprocess.run([find_blender(), "--background", "--factory-startup", "--python", __file__, "--",
                        SCENES[name], str(LAYERS / f"{name}.png"), str(samples)], check=True,
                       stdout=subprocess.DEVNULL)
        compose(name)

    with ThreadPoolExecutor(3) as pool:
        list(pool.map(render, asked))


if __name__ == "__main__":
    try:
        import bpy  # noqa: F401: only Blender's Python has it
    except ImportError:
        bpy = None
    if bpy and "--" in sys.argv:
        scene_kind, path, sample_count = sys.argv[sys.argv.index("--") + 1 :]
        render_scene(scene_kind, path, int(sample_count))
    else:
        main()
