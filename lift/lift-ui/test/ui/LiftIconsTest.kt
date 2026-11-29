package dev.justinsmith.lift.ui

import dev.justinsmith.core.resources.Res
import dev.justinsmith.core.resources.ic_equip_bands
import dev.justinsmith.core.resources.ic_equip_barbell
import dev.justinsmith.core.resources.ic_equip_bodyweight
import dev.justinsmith.core.resources.ic_equip_double_kb
import dev.justinsmith.core.resources.ic_equip_kettlebell
import dev.justinsmith.core.resources.ic_equip_mat
import dev.justinsmith.core.resources.ic_equip_pullup_bar
import dev.justinsmith.core.resources.ic_pattern_core
import dev.justinsmith.core.resources.ic_pattern_lunge
import dev.justinsmith.core.resources.ic_pattern_pull
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.CustomExercise
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Focus
import dev.justinsmith.lift.domain.Measure
import dev.justinsmith.lift.domain.Pattern
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LiftIconsTest {
    @Test
    fun `every kind of equipment has its own vector icon`() {
        val distinct = Equipment.entries.map { it.iconRes() }.toSet()
        assertEquals(Equipment.entries.size, distinct.size)
        assertEquals(Res.drawable.ic_equip_kettlebell, Equipment.Kettlebell.iconRes())
        assertEquals(Res.drawable.ic_equip_double_kb, Equipment.Kettlebell.iconRes(doubleBell = true))
        assertEquals(Res.drawable.ic_equip_barbell, Equipment.Barbell.iconRes())
        assertEquals(Res.drawable.ic_equip_bodyweight, Equipment.Bodyweight.iconRes())
        assertEquals(Res.drawable.ic_equip_bands, Equipment.Band.iconRes())
        assertEquals(Res.drawable.ic_equip_mat, Equipment.Mat.iconRes())
    }

    @Test
    fun `every movement pattern except Other has a distinct vector icon`() {
        val named = Pattern.entries.filter { it != Pattern.Other }
        val icons = named.map { pattern ->
            assertNotNull(pattern.iconRes(), "$pattern is missing an icon")
        }
        assertEquals(named.size, icons.toSet().size)
        assertEquals(Res.drawable.ic_pattern_lunge, Pattern.Lunge.iconRes())
        assertEquals(Res.drawable.ic_pattern_pull, Pattern.Pull.iconRes())
        assertEquals(Res.drawable.ic_pattern_core, Pattern.Core.iconRes())
        assertNull(Pattern.Other.iconRes())
    }

    @Test
    fun `pull-ups take the bar and every built-in or custom exercise resolves an icon`() {
        assertEquals(Res.drawable.ic_equip_pullup_bar, BuiltInExercise.PullUp.iconRes())
        assertEquals(Res.drawable.ic_equip_pullup_bar, BuiltInExercise.ChinUp.iconRes())
        assertEquals(Res.drawable.ic_pattern_pull, BuiltInExercise.Row.iconRes())
        assertEquals(Res.drawable.ic_pattern_lunge, BuiltInExercise.WalkingLunge.iconRes())
        assertEquals(Res.drawable.ic_pattern_core, BuiltInExercise.Plank.iconRes())
        assertEquals(Res.drawable.ic_equip_bodyweight, BuiltInExercise.Burpee.iconRes())

        BuiltInExercise.entries.forEach { exercise ->
            assertNotNull(exercise.iconRes(), "$exercise resolved no icon")
        }
        Equipment.entries.forEach { equipment ->
            val custom = CustomExercise("c-$equipment", "Custom", equipment, Measure.Reps, false, Focus.FullBody)
            assertEquals(equipment.iconRes(), custom.iconRes())
        }
    }
}
