package dev.justinsmith.lift.today

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.PhaseColors
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StudioTitlePlate
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.pressScale
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.today.resources.Res
import dev.justinsmith.lift.today.resources.lift_art_barbell
import dev.justinsmith.lift.today.resources.lift_art_bodyweight
import dev.justinsmith.lift.today.resources.lift_art_kettlebell
import dev.justinsmith.lift.today.resources.program_finished
import dev.justinsmith.lift.today.resources.program_open_cd
import dev.justinsmith.lift.ui.LiftSizes
import dev.justinsmith.lift.ui.estimateLine
import dev.justinsmith.lift.ui.iconRes
import dev.justinsmith.lift.ui.programDayLine
import dev.justinsmith.lift.ui.programName
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/** Which gear [ProgramPlate] shows. */
internal enum class ProgramArt {
    Kettlebell,
    Barbell,
    Bodyweight,
}

/** Picks the studio plate matching the day's lead equipment (barbell, kettlebell, or bodyweight/rings). */
internal fun ProgramDay?.heroArt(): ProgramArt {
    val equipment = this?.blocks?.map { it.exercise.equipment }.orEmpty()
    return when {
        // Dumbbells have no plate of their own yet: the bar's iron stands in.
        Equipment.Barbell in equipment || Equipment.Dumbbell in equipment -> ProgramArt.Barbell

        Equipment.Kettlebell in equipment -> ProgramArt.Kettlebell

        equipment.isNotEmpty() -> ProgramArt.Bodyweight

        else -> ProgramArt.Kettlebell
    }
}

/**
 * The top of Strength's Following card, a studio plate of the day's own gear that says what the card is of, as the
 * plates of Today and the other pillars do: where the program stands over its name, and about how long the day takes
 * ([minutes]). A tap opens the program ([onOpen]). With large text the words stand alone in the card's ink.
 */
@Composable
internal fun ProgramPlate(
    program: Program,
    day: ProgramDay?,
    minutes: Int?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val art = remember(day) { day.heroArt() }
    Box(
        modifier
            .fillMaxWidth()
            .clickable(
                interaction,
                LocalIndication.current,
                onClickLabel = stringResource(Res.string.program_open_cd),
                role = Role.Button,
                onClick = onOpen,
            )
            .pressScale(interaction),
    ) {
        StudioTitlePlate(
            art.drawable,
            title = programName(program),
            tone = PhaseColors.done,
            height = LiftSizes.programHeroHeight,
            eyebrow = if (day == null) stringResource(Res.string.program_finished) else programDayLine(day),
            detail = minutes?.let { estimateLine(it) },
        )
        Icon(
            IntervalIcons.Chevron,
            contentDescription = null,
            tint = if (isLargeText()) IntervalTheme.palette.textDim else PhaseColors.onGroundDim,
            modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.space16).size(Sizes.icon),
        )
    }
}

/** The glyph of an [exercise] with no figure, in the room a figure takes. */
@Composable
internal fun LiftIconTile(exercise: Exercise, doubleBell: Boolean, modifier: Modifier = Modifier) {
    val icon = exercise.iconRes(doubleBell)
    val palette = IntervalTheme.palette
    Box(
        modifier
            .size(Sizes.figureThumbWidth, Sizes.figureThumbHeight)
            .clip(Corners.radius12)
            .background(palette.surfaceVariant)
            .border(Sizes.hairline, palette.line, Corners.radius12)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            vectorResource(icon),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(Sizes.iconInline),
        )
    }
}

private val ProgramArt.drawable: DrawableResource
    get() = when (this) {
        ProgramArt.Kettlebell -> Res.drawable.lift_art_kettlebell
        ProgramArt.Barbell -> Res.drawable.lift_art_barbell
        ProgramArt.Bodyweight -> Res.drawable.lift_art_bodyweight
    }
