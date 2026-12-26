package dev.justinsmith.interval.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import dev.justinsmith.interval.platform.HeartRateZone
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pins the contrast the Interval design system promises (WCAG 2: 4.5:1 for text, 3:1 for marks).
 * Every text pair on both screens passes; there are no documented exceptions left.
 */
class ThemeContrastTest {
    private val palettes = mapOf("light" to lightPalette, "dark" to darkPalette)

    private fun contrast(foreground: Color, background: Color): Double {
        val fg = foreground.compositeOver(background).luminance() + 0.05
        val bg = background.luminance() + 0.05
        return max(fg, bg) / min(fg, bg)
    }

    private fun assertContrast(minimum: Double, foreground: Color, background: Color, pair: String) {
        val ratio = contrast(foreground, background)
        assertTrue(ratio >= minimum, "$pair is ${(ratio * 100).toInt() / 100.0}:1, needs $minimum:1")
    }

    @Test
    fun `setup text reads on every setup ground`() {
        palettes.forEach { (theme, p) ->
            val grounds = mapOf(
                "background" to p.background,
                "surface" to p.surface,
                "surfaceVariant" to p.surfaceVariant,
                "accentTint" to p.accentTint,
            )
            grounds.forEach { (name, ground) ->
                assertContrast(4.5, p.text, ground, "$theme text on $name")
                assertContrast(4.5, p.textDim, ground, "$theme textDim on $name")
                assertContrast(4.5, p.danger, ground, "$theme danger on $name")
            }
        }
    }

    @Test
    fun `labels read on accent`() {
        palettes.forEach { (theme, p) ->
            assertContrast(4.5, p.onAccent, p.accent, "$theme onAccent on accent")
            assertContrast(4.5, p.onFill(p.accentFill), p.accentFill, "$theme label on accentFill")
            listOf(p.workMark, p.restMark, p.sportMark).forEach {
                assertContrast(4.5, p.onFill(it), it, "$theme label on $it")
            }
            assertContrast(4.5, p.onDanger, p.danger, "$theme onDanger on danger")
        }
    }

    @Test
    fun `a day's tone reads as a caption on its card`() {
        palettes.forEach { (theme, p) ->
            assertContrast(4.5, p.accent, p.surface, "$theme accent caption on surface")
            assertContrast(4.5, p.workMark, p.surface, "$theme workMark caption on surface")
            assertContrast(4.5, p.restMark, p.surface, "$theme restMark caption on surface")
            assertContrast(4.5, p.sportMark, p.surface, "$theme sportMark caption on surface")
        }
    }

    @Test
    fun `accent marks stand out from setup grounds`() {
        palettes.forEach { (theme, p) ->
            assertContrast(3.0, p.accent, p.background, "$theme accent on background")
            assertContrast(3.0, p.accent, p.surface, "$theme accent on surface")
            assertContrast(3.0, p.accent, p.accentTint, "$theme accent on accentTint")
        }
    }

    @Test
    fun `an exercise demo's figure and bell stand out and its reference lines stay behind them`() {
        palettes.forEach { (theme, p) ->
            val demo = ExerciseDemoColors.of(p)
            listOf(p.background, p.surface, p.surfaceVariant).forEach { ground ->
                assertContrast(4.5, demo.body, ground, "$theme demo body on $ground")
                assertContrast(3.0, demo.bell, ground, "$theme demo bell on $ground")
                assertContrast(3.0, demo.far, ground, "$theme demo far side on $ground")
                assertTrue(
                    contrast(demo.reference, ground) < contrast(demo.bell, ground),
                    "$theme demo reference lines are louder than the bell on $ground",
                )
            }
            assertContrast(3.0, demo.joint, demo.body, "$theme demo joint on the body")
        }
    }

    @Test
    fun `workout text reads where the system says it does`() {
        mapOf("light" to lightWorkoutColors, "dark" to darkWorkoutColors).forEach { (theme, w) ->
            listOf(w.ground, w.control).forEach { ground ->
                assertContrast(4.5, w.onGround, ground, "$theme onGround on $ground")
                assertContrast(4.5, w.onGroundDim, ground, "$theme onGroundDim on $ground")
            }
            // The phase word and the ring sit on the ground; onFill labels the primary control filled with them.
            listOf(w.prep, w.work, w.rest, w.setRest, w.done).forEach { phase ->
                assertContrast(4.5, phase, w.ground, "$theme $phase on ground")
                assertContrast(4.5, w.onFill(phase), phase, "$theme label on $phase")
            }
            // Paused, the primary control fills with onGround, since no label reads on the paused grey.
            assertContrast(4.5, w.onFill(w.onGround), w.onGround, "$theme label on onGround")
            assertContrast(3.0, w.paused, w.ground, "$theme paused ring on ground")
        }
    }

    @Test
    fun `dark workout labels stay ink`() {
        val w = darkWorkoutColors
        listOf(w.prep, w.work, w.rest, w.setRest, w.done, w.onGround).forEach {
            assertEquals(PhaseColors.ink, w.onFill(it))
        }
    }

    @Test
    fun `values read on their phase tints`() {
        palettes.forEach { (theme, p) ->
            assertContrast(3.0, p.workMark, p.tint(p.workMark), "$theme work on its tint")
            assertContrast(3.0, p.restMark, p.tint(p.restMark), "$theme rest on its tint")
            assertContrast(3.0, p.onPrepTint, p.tint(p.prepMark), "$theme onPrepTint on the prep tint")
            assertContrast(4.5, p.text, p.tint(p.workMark), "$theme text on the work tint")
        }
    }

    @Test
    fun `a zone's badge reads in white on it in light`() {
        HeartRateZone.entries.forEach { zone ->
            assertContrast(4.5, Color.White, lightPalette.heartZones.of(zone), "light white on $zone")
        }
    }

    @Test
    fun `accent tint matches the design system`() {
        assertEquals(Color(0xFFFAEDD5).toArgb(), lightPalette.accentTint.toArgb())
        assertEquals(Color(0xFF272A1E).toArgb(), darkPalette.accentTint.toArgb())
    }
}
