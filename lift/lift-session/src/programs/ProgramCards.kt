package dev.justinsmith.lift.programs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import dev.justinsmith.interval.ui.BesideOrUnder
import dev.justinsmith.interval.ui.IconAction
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.JoinedText
import dev.justinsmith.interval.ui.LapBar
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.PhaseColors
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StudioTitlePlate
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.longestWordWidth
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramFamily
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.domain.dayMinutes
import dev.justinsmith.lift.domain.family
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.program_finished
import dev.justinsmith.lift.session.resources.program_following
import dev.justinsmith.lift.session.resources.programs_art_barbell
import dev.justinsmith.lift.session.resources.programs_art_beginner
import dev.justinsmith.lift.session.resources.programs_art_classic
import dev.justinsmith.lift.session.resources.programs_art_dumbbell
import dev.justinsmith.lift.session.resources.programs_art_functional
import dev.justinsmith.lift.session.resources.programs_art_grappling
import dev.justinsmith.lift.session.resources.programs_art_mixed
import dev.justinsmith.lift.session.resources.programs_art_pair
import dev.justinsmith.lift.session.resources.programs_barbell
import dev.justinsmith.lift.session.resources.programs_beginner
import dev.justinsmith.lift.session.resources.programs_classics
import dev.justinsmith.lift.session.resources.programs_dan_john
import dev.justinsmith.lift.session.resources.programs_dumbbell
import dev.justinsmith.lift.session.resources.programs_edit_cd
import dev.justinsmith.lift.session.resources.programs_functional
import dev.justinsmith.lift.session.resources.programs_grappling
import dev.justinsmith.lift.session.resources.programs_minutes
import dev.justinsmith.lift.session.resources.programs_minutes_range
import dev.justinsmith.lift.session.resources.programs_minutes_unit
import dev.justinsmith.lift.session.resources.programs_mixed
import dev.justinsmith.lift.ui.LiftSizes
import dev.justinsmith.lift.ui.demo.ExerciseThumb
import dev.justinsmith.lift.ui.demo.rep
import dev.justinsmith.lift.ui.estimateLine
import dev.justinsmith.lift.ui.programAbout
import dev.justinsmith.lift.ui.programDayLine
import dev.justinsmith.lift.ui.programFor
import dev.justinsmith.lift.ui.programName
import dev.justinsmith.lift.ui.programPace
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** The studio plate over a family's card: the gear its programs are done with. */
internal val ProgramFamily.plate: DrawableResource
    get() = when (this) {
        ProgramFamily.Beginner -> Res.drawable.programs_art_beginner
        ProgramFamily.Classic -> Res.drawable.programs_art_classic
        ProgramFamily.DanJohn -> Res.drawable.programs_art_pair
        ProgramFamily.Grappling -> Res.drawable.programs_art_grappling
        ProgramFamily.Mixed -> Res.drawable.programs_art_mixed
        ProgramFamily.Barbell -> Res.drawable.programs_art_barbell
        ProgramFamily.Dumbbell -> Res.drawable.programs_art_dumbbell
        ProgramFamily.Functional -> Res.drawable.programs_art_functional
    }

/** The plate for one program: its family's, or for one the user made, the gear it leans on. */
internal val Program.plate: DrawableResource
    get() {
        family?.let { return it.plate }
        val gear = days.flatten().map { it.exercise.equipment }
        return when {
            Equipment.Barbell in gear -> ProgramFamily.Barbell
            Equipment.Dumbbell in gear -> ProgramFamily.Dumbbell
            Equipment.Kettlebell in gear -> ProgramFamily.Classic
            else -> ProgramFamily.Mixed
        }.plate
    }

/**
 * The program followed, over every family: its name on its gear's plate, the [day] it is at (null once it is over)
 * and its days as a run of laps. It opens as its row would, and stands in that row's place, so the page names it once.
 */
@Composable
internal fun FollowingCard(
    program: Program,
    day: ProgramDay?,
    onOpen: (ProgramKey) -> Unit,
    actions: ProgramsActions,
    modifier: Modifier = Modifier,
) {
    val palette = IntervalTheme.palette
    ListCard(modifier.semantics { selected = true }) {
        Column(Modifier.clickable(role = Role.Button) { onOpen(program.key) }) {
            StudioTitlePlate(
                program.plate,
                programName(program),
                tone = PhaseColors.done,
                height = LiftSizes.programFollowingPlate,
                eyebrow = stringResource(Res.string.program_following),
                dissolveBottom = false,
            )
            Row(
                Modifier.fillMaxWidth().heightIn(
                    min = Sizes.listRow,
                ).padding(start = Spacing.space16, end = Spacing.space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier.weight(1f).padding(vertical = Spacing.space12),
                    verticalArrangement = Arrangement.spacedBy(Spacing.space8),
                ) {
                    JoinedText(
                        day?.let { programDayLine(it) } ?: stringResource(Res.string.program_finished),
                        style = IntervalTheme.type.label,
                        color = palette.text,
                    )
                    LapBar(
                        program.totalDays,
                        day?.let { it.number - 1 } ?: program.totalDays,
                        palette.accent,
                        current = day != null,
                    )
                }
                RowEnd(program, actions)
            }
        }
    }
}

/** A [family] of the built-ins on one card: its name on its gear's plate, then a row a program. */
@Composable
internal fun ProgramGroup(
    family: ProgramFamily,
    programs: List<Program>,
    restSeconds: Int,
    onOpen: (ProgramKey) -> Unit,
    actions: ProgramsActions,
    modifier: Modifier = Modifier,
) {
    ListCard(modifier) {
        StudioTitlePlate(
            family.plate,
            familyName(family),
            tone = PhaseColors.done,
            height = LiftSizes.programFamilyPlate,
            dissolveBottom = false,
        )
        programs.forEachIndexed { i, program ->
            if (i > 0) RowDivider()
            ProgramRow(program, restSeconds, onOpen, actions)
        }
    }
}

/**
 * A program, opened on a tap, told by what one is chosen by: its lead lift drawn, its name, who it is for and how
 * often for how long, and at the end how many minutes a day takes, large, so a list is scanned by time. One the user
 * made says what it asks for, and ends in a way to change it.
 */
@Composable
internal fun ProgramRow(
    program: Program,
    restSeconds: Int,
    onOpen: (ProgramKey) -> Unit,
    actions: ProgramsActions,
) {
    val palette = IntervalTheme.palette
    val name = programName(program)
    val custom = program.key is ProgramKey.Custom
    val large = isLargeText()
    val lead = remember(program) { program.days.flatten().firstNotNullOfOrNull { it.exercise.rep } }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRow)
            .clickable(role = Role.Button) { onOpen(program.key) }
            // The edit action brings its own room to the end.
            .padding(
                start = Spacing.space16,
                top = Spacing.space12,
                bottom = Spacing.space12,
                end = if (custom) Spacing.space4 else Spacing.space16,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        // The words need its room with large text, and it says nothing they don't.
        if (!large) lead?.let { ExerciseThumb(it, Modifier.size(Sizes.figureThumbHeight)) }
        BesideOrUnder(
            main = {
                Column {
                    Text(name, style = IntervalTheme.type.label, color = palette.text)
                    Text(
                        programFor(program) ?: programAbout(program),
                        style = IntervalTheme.type.meta,
                        color = palette.text,
                    )
                    JoinedText(programPace(program), style = IntervalTheme.type.meta, color = palette.textDim)
                }
            },
            trailing = { DayMinutes(remember(program, restSeconds) { program.dayMinutes(restSeconds) }) },
            gap = Spacing.space8,
            modifier = Modifier.weight(1f),
            mainMinWidth = longestWordWidth(name, IntervalTheme.type.label),
            under = large,
        )
        if (custom) RowEnd(program, actions)
    }
}

/** How long a day takes, as the figure a program is picked by: "15–20" over "min a day", read as "about 15–20 min". */
@Composable
private fun DayMinutes(minutes: IntRange, modifier: Modifier = Modifier) {
    val spoken = estimateLine(minutes)
    val figure = if (minutes.first == minutes.last) {
        stringResource(Res.string.programs_minutes, minutes.first)
    } else {
        stringResource(Res.string.programs_minutes_range, minutes.first, minutes.last)
    }
    Column(
        modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = if (isLargeText()) Alignment.Start else Alignment.End,
    ) {
        Text(figure, style = IntervalTheme.type.value, color = IntervalTheme.palette.text)
        Text(
            stringResource(Res.string.programs_minutes_unit),
            style = IntervalTheme.type.caption,
            color = IntervalTheme.palette.textDim,
        )
    }
}

/** A row's end: the way to change a program the user made, else the chevron of one that opens. */
@Composable
private fun RowEnd(program: Program, actions: ProgramsActions) {
    val key = program.key
    if (key is ProgramKey.Custom) {
        IconAction(IntervalIcons.Describe, stringResource(Res.string.programs_edit_cd, programName(program)), {
            actions.onEdit(key.uid)
        })
    } else {
        Icon(
            IntervalIcons.Chevron,
            contentDescription = null,
            tint = IntervalTheme.palette.textDim,
            modifier = Modifier.padding(horizontal = Spacing.space12).size(Sizes.icon),
        )
    }
}

/** The heading over a family of built-in programs. */
@Composable
internal fun familyName(family: ProgramFamily): String = stringResource(
    when (family) {
        ProgramFamily.Beginner -> Res.string.programs_beginner
        ProgramFamily.Classic -> Res.string.programs_classics
        ProgramFamily.DanJohn -> Res.string.programs_dan_john
        ProgramFamily.Grappling -> Res.string.programs_grappling
        ProgramFamily.Mixed -> Res.string.programs_mixed
        ProgramFamily.Barbell -> Res.string.programs_barbell
        ProgramFamily.Dumbbell -> Res.string.programs_dumbbell
        ProgramFamily.Functional -> Res.string.programs_functional
    },
)
