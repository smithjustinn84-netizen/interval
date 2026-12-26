package dev.justinsmith.lift.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import dev.justinsmith.interval.ui.Choice
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.NameField
import dev.justinsmith.interval.ui.QuietTextButton
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.SecondaryButton
import dev.justinsmith.interval.ui.SheetList
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.cardRow
import dev.justinsmith.interval.ui.enterExpanding
import dev.justinsmith.interval.ui.exitShrinking
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.pressScale
import dev.justinsmith.lift.domain.CustomExercise
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.ExerciseFilters
import dev.justinsmith.lift.domain.Focus
import dev.justinsmith.lift.domain.Measure
import dev.justinsmith.lift.domain.nameMatches
import dev.justinsmith.lift.domain.toggled
import dev.justinsmith.lift.library.resources.Res
import dev.justinsmith.lift.library.resources.library_add_named
import dev.justinsmith.lift.library.resources.library_all
import dev.justinsmith.lift.library.resources.library_archived
import dev.justinsmith.lift.library.resources.library_clear
import dev.justinsmith.lift.library.resources.library_count
import dev.justinsmith.lift.library.resources.library_empty
import dev.justinsmith.lift.library.resources.library_empty_hint
import dev.justinsmith.lift.library.resources.library_empty_query
import dev.justinsmith.lift.library.resources.library_filters
import dev.justinsmith.lift.library.resources.library_filters_count
import dev.justinsmith.lift.library.resources.library_focus
import dev.justinsmith.lift.library.resources.library_measured
import dev.justinsmith.lift.library.resources.library_owned_only
import dev.justinsmith.lift.library.resources.library_recent
import dev.justinsmith.lift.library.resources.library_search
import dev.justinsmith.lift.library.resources.library_show_archived
import dev.justinsmith.lift.library.resources.library_yours
import dev.justinsmith.lift.library.resources.library_yours_only
import dev.justinsmith.lift.ui.demo.ExerciseThumb
import dev.justinsmith.lift.ui.demo.rep
import dev.justinsmith.lift.ui.equipmentName
import dev.justinsmith.lift.ui.exerciseFacts
import dev.justinsmith.lift.ui.exerciseName
import dev.justinsmith.lift.ui.focusName
import dev.justinsmith.lift.ui.iconRes
import dev.justinsmith.lift.ui.measureName
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/**
 * What the library lists: [exercises] in the catalogue's order, the [recents] first, narrowed by [filters],
 * [owned] being the equipment the user has.
 */
data class LibraryList(
    val exercises: List<Exercise>,
    val recents: List<Exercise> = emptyList(),
    val filters: ExerciseFilters = ExerciseFilters(),
    val owned: Set<Equipment> = Equipment.entries.toSet(),
)

/** What a picker holds while it is open: the search typed, and whether the facets besides equipment show. */
@Stable
class PickerState(val query: TextFieldState, more: MutableState<Boolean>) {
    var more by more
}

/** A [PickerState] kept across a configuration change and process death. */
@Composable
fun rememberPickerState(): PickerState {
    val query = rememberTextFieldState()
    val more = rememberSaveable { mutableStateOf(false) }
    return remember(query, more) { PickerState(query, more) }
}

/**
 * What a picker shows of [LibraryList]: each exercise's [names], the exercises in [shown] that pass the
 * filters and the search, and whether either one [narrowed] them.
 */
@Immutable
data class PickerMatches(val names: Map<String, String>, val shown: List<Exercise>, val narrowed: Boolean)

/** The exercises of [list] that pass its filters and the search in [picker]. */
@Composable
fun pickerMatches(list: LibraryList, picker: PickerState): PickerMatches {
    val names = list.exercises.associate { it.key to exerciseName(it) }
    val text = picker.query.text.toString()
    // Kept while neither the list, the names nor the search change: the picker composes again for more than that.
    val shown = remember(list, names, text) {
        list.exercises.filter {
            list.filters.matches(it, list.owned) &&
                nameMatches(names.getValue(it.key), text)
        }
    }
    return PickerMatches(names, shown, narrowed = text.isNotBlank() || !list.filters.isEmpty)
}

/**
 * The exercise library as a sheet's lazy list ([SheetList]), for a sheet that shows nothing else while it picks:
 * a search, the equipment to narrow to, and behind Filters the focus, what it is measured by and only the user's
 * own; then the recent ones, while nothing narrows, and all that match. A row picks its exercise with [onPick]
 * ([canPick] says which can be), the [selected] one ticked; with [onAdd], a search that finds nothing offers to
 * add it as the user's own. Only an [archivable] picker offers the user's archived exercises among its filters.
 * Laid out a row at a time, so the sheet composes only the rows in view rather than the whole library as it
 * opens; the library's page lays the same parts out as a grid. With [closeOnPick] a pick also hides the sheet.
 */
@Composable
fun rememberPickerList(
    list: LibraryList,
    onFilters: ((ExerciseFilters) -> ExerciseFilters) -> Unit,
    selected: Exercise? = null,
    onPick: ((Exercise) -> Unit)? = null,
    canPick: (Exercise) -> Boolean = { true },
    onAdd: ((name: String) -> Unit)? = null,
    archivable: Boolean = false,
    closeOnPick: Boolean = false,
): SheetList {
    val picker = rememberPickerState()
    val matches = pickerMatches(list, picker)
    val fill = IntervalTheme.palette.surface
    val group = if (onPick != null) Modifier.selectableGroup() else Modifier
    return SheetList(group) { hide ->
        val pick = onPick?.let { picked ->
            { exercise: Exercise ->
                picked(exercise)
                if (closeOnPick) hide()
            }
        }
        // The picker's column is spaced by eight between its parts, with eight above and below it all.
        val gap = Modifier.padding(top = Spacing.space8)
        item(key = "header", contentType = "header") {
            PickerHeader(list, matches, picker, onFilters, gap, archivable = archivable)
        }
        if (!matches.narrowed && list.recents.isNotEmpty()) {
            item(key = "recent", contentType = "label") {
                GroupLabel(stringResource(Res.string.library_recent), gap)
            }
            exerciseRows("recent", list.recents, matches.names, selected, pick, canPick, fill)
            item(key = "all", contentType = "label") {
                GroupLabel(stringResource(Res.string.library_all), gap)
            }
        }
        if (matches.shown.isEmpty()) {
            item(key = "none", contentType = "none") {
                NoMatch(picker.query.text.toString(), onAdd, gap)
            }
        } else {
            exerciseRows("shown", matches.shown, matches.names, selected, pick, canPick, fill)
        }
        item(key = "foot", contentType = "foot") { Spacer(Modifier.height(Spacing.space8)) }
    }
}

/** [exercises] a row an item, keyed by [group] and the exercise, each its part of one card in [fill]. */
private fun LazyListScope.exerciseRows(
    group: String,
    exercises: List<Exercise>,
    names: Map<String, String>,
    selected: Exercise?,
    onPick: ((Exercise) -> Unit)?,
    canPick: (Exercise) -> Boolean,
    fill: Color,
) {
    itemsIndexed(
        exercises,
        key = { _, exercise -> "$group:${exercise.key}" },
        contentType = { _, _ -> "exercise" },
    ) { i, exercise ->
        Column(
            Modifier
                .then(if (i == 0) Modifier.padding(top = Spacing.space8) else Modifier)
                .cardRow(first = i == 0, last = i == exercises.lastIndex, fill = fill),
        ) {
            if (i > 0) RowDivider()
            ExerciseRow(
                exercise,
                names.getValue(exercise.key),
                equipment = true,
                selected = exercise.key == selected?.key,
                onPick = onPick?.takeIf { canPick(exercise) },
                opens = false,
                tagYours = true,
            )
        }
    }
}

/**
 * A picker's head: the search, a chip for each kind of equipment, how many match with Clear while anything
 * narrows them, and Filters, which opens the other facets under it.
 */
@Composable
fun PickerHeader(
    list: LibraryList,
    matches: PickerMatches,
    picker: PickerState,
    onFilters: ((ExerciseFilters) -> ExerciseFilters) -> Unit,
    modifier: Modifier = Modifier,
    archivable: Boolean = false,
) {
    val filters = list.filters
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        val search = stringResource(Res.string.library_search)
        NameField(
            picker.query,
            placeholder = search,
            label = search,
            maxLength = SEARCH_LENGTH,
            imeAction = ImeAction.Search,
        )
        FilterChips(Equipment.entries, filters.equipment, { equipmentName(it) }, icon = { it.iconRes() }) { e ->
            onFilters { it.copy(equipment = it.equipment.toggled(e)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pluralStringResource(Res.plurals.library_count, matches.shown.size, matches.shown.size),
                style = IntervalTheme.type.meta,
                color = IntervalTheme.palette.textDim,
                modifier = Modifier.weight(1f),
            )
            if (matches.narrowed) {
                QuietTextButton(stringResource(Res.string.library_clear), {
                    picker.query.clearText()
                    onFilters { ExerciseFilters() }
                })
            }
            QuietTextButton(
                if (filters.moreCount > 0) {
                    stringResource(Res.string.library_filters_count, filters.moreCount)
                } else {
                    stringResource(Res.string.library_filters)
                },
                { picker.more = !picker.more },
                expanded = picker.more,
            )
        }
        AnimatedVisibility(picker.more, enter = enterExpanding(), exit = exitShrinking()) {
            MoreFilters(filters, onFilters, archivable)
        }
    }
}

/** The facets besides equipment: focus, measure, only yours, only what you own, and archived if [archivable]. */
@Composable
private fun MoreFilters(
    filters: ExerciseFilters,
    onFilters: ((ExerciseFilters) -> ExerciseFilters) -> Unit,
    archivable: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        GroupLabel(stringResource(Res.string.library_focus))
        FilterChips(Focus.entries, filters.focus, {
            focusName(it)
        }) { f -> onFilters { it.copy(focus = it.focus.toggled(f)) } }
        GroupLabel(stringResource(Res.string.library_measured))
        FilterChips(Measure.entries, filters.measure, { measureName(it) }) { m ->
            onFilters { it.copy(measure = it.measure.toggled(m)) }
        }
        Choice(
            stringResource(Res.string.library_yours_only),
            filters.yoursOnly,
            onClick = { onFilters { it.copy(yoursOnly = !it.yoursOnly) } },
            role = Role.Checkbox,
        )
        Choice(
            stringResource(Res.string.library_owned_only),
            filters.ownedOnly,
            onClick = { onFilters { it.copy(ownedOnly = !it.ownedOnly) } },
            role = Role.Checkbox,
        )
        if (archivable) {
            Choice(
                stringResource(Res.string.library_show_archived),
                filters.showArchived,
                onClick = { onFilters { it.copy(showArchived = !it.showArchived) } },
                role = Role.Checkbox,
            )
        }
    }
}

/** A chip for each of [options], any number of them on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> FilterChips(
    options: List<T>,
    on: Set<T>,
    label: @Composable (T) -> String,
    icon: (T) -> DrawableResource? = { null },
    onToggle: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
        verticalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        options.forEach { option ->
            Choice(label(option), option in on, { onToggle(option) }, role = Role.Checkbox, icon = icon(option))
        }
    }
}

/**
 * [exercises] in a card, one row each, by their [names]. [onPick] and [canPick] say which rows can be tapped;
 * with [opens] those lead somewhere, so they end in a chevron. Without [equipment] the facts leave out what
 * each is done with, for a card that is already one kind of equipment's; without [tagYours] the user's own go
 * untagged, unless archived, for a card that is already theirs.
 */
@Composable
internal fun ExerciseList(
    exercises: List<Exercise>,
    names: Map<String, String>,
    selected: Exercise?,
    onPick: ((Exercise) -> Unit)?,
    canPick: (Exercise) -> Boolean,
    modifier: Modifier = Modifier,
    opens: Boolean = false,
    equipment: Boolean = true,
    tagYours: Boolean = true,
) {
    ListCard(modifier.then(if (!opens && onPick != null) Modifier.selectableGroup() else Modifier)) {
        exercises.forEachIndexed { i, exercise ->
            // Keyed, so a search that narrows the list moves the rows still shown rather than composing each
            // again as the exercise that came to its place.
            key(exercise.key) {
                if (i > 0) RowDivider()
                ExerciseRow(
                    exercise,
                    names.getValue(exercise.key),
                    equipment = equipment,
                    selected = exercise.key == selected?.key,
                    onPick = onPick?.takeIf { canPick(exercise) },
                    opens = opens,
                    tagYours = tagYours,
                )
            }
        }
    }
}

/**
 * What leads an exercise's row: the lift itself, or for one with no figure (the user's own) its equipment's glyph in
 * the same place, as every row has with large text, where the words need the room.
 */
@Composable
private fun RowLead(exercise: Exercise, selected: Boolean) {
    val palette = IntervalTheme.palette
    val largeText = isLargeText()
    val figure = exercise.rep?.takeIf { !largeText }
    if (figure != null) {
        ExerciseThumb(figure)
        return
    }
    Box(
        Modifier.widthIn(min = if (largeText) Sizes.icon else Sizes.figureThumbWidth),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            vectorResource(exercise.iconRes()),
            contentDescription = null,
            tint = if (selected) palette.accent else palette.textDim,
            modifier = Modifier.size(Sizes.icon),
        )
    }
}

/**
 * An exercise's name over its facts ([exerciseFacts], without what it is done with unless [equipment]), tagged
 * when the user added it (or archived it), ticked when [selected]. One that [opens] on [onPick] ends in a
 * chevron; one with no [onPick] takes no tap and shows none.
 */
@Composable
private fun ExerciseRow(
    exercise: Exercise,
    name: String,
    equipment: Boolean,
    selected: Boolean,
    onPick: ((Exercise) -> Unit)?,
    opens: Boolean,
    tagYours: Boolean,
) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val pick = onPick?.let { { it(exercise) } }
    val tap = when {
        pick == null -> Modifier

        opens ->
            Modifier
                .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = pick)
                // After the ripple, so the content shrinks while the ripple keeps the card's full width.
                .pressScale(interaction)

        else ->
            Modifier
                .selectable(selected, interaction, LocalIndication.current, role = Role.RadioButton, onClick = pick)
                .pressScale(interaction)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRow)
            .then(tap)
            .padding(start = Spacing.space16, end = Spacing.space12, top = Spacing.space8, bottom = Spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        RowLead(exercise, selected)
        Column(Modifier.weight(1f)) {
            Text(name, style = IntervalTheme.type.label, color = palette.text)
            Text(exerciseFacts(exercise, equipment), style = IntervalTheme.type.meta, color = palette.textDim)
        }
        if (exercise is CustomExercise && (tagYours || exercise.archived)) {
            Text(
                stringResource(if (exercise.archived) Res.string.library_archived else Res.string.library_yours),
                style = IntervalTheme.type.caption,
                color = if (exercise.archived) palette.textDim else palette.accent,
            )
        }
        when {
            selected -> Icon(
                IntervalIcons.Check,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(Sizes.icon),
            )

            opens && pick != null -> Icon(
                IntervalIcons.Chevron,
                contentDescription = null,
                tint = palette.textDim,
                modifier = Modifier.size(Sizes.icon),
            )
        }
    }
}

/** Nothing matches: the search, if there is one, how to find more, and with [onAdd] Add it as an exercise. */
@Composable
internal fun NoMatch(query: String, onAdd: ((name: String) -> Unit)?, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    Column(modifier.padding(vertical = Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
        Text(
            if (query.isBlank()) {
                stringResource(Res.string.library_empty)
            } else {
                stringResource(Res.string.library_empty_query, query.trim())
            },
            style = IntervalTheme.type.label,
            color = palette.text,
        )
        Text(stringResource(Res.string.library_empty_hint), style = IntervalTheme.type.meta, color = palette.textDim)
        if (onAdd != null && query.isNotBlank()) {
            SecondaryButton(
                stringResource(Res.string.library_add_named, query.trim()),
                { onAdd(query.trim()) },
                Modifier.fillMaxWidth().padding(top = Spacing.space8),
            )
        }
    }
}

/** The longest search the field takes. */
private const val SEARCH_LENGTH = 40
