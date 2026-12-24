package dev.justinsmith.lift.gear

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.justinsmith.core.resources.ic_equip_bands
import dev.justinsmith.core.resources.ic_equip_dumbbell
import dev.justinsmith.core.resources.ic_equip_kettlebell
import dev.justinsmith.interval.ui.AccentButton
import dev.justinsmith.interval.ui.BackAction
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IntervalSheet
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.LinkRow
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.LocalWeightUnit
import dev.justinsmith.interval.ui.NameField
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.RowDivider
import dev.justinsmith.interval.ui.SecondaryButton
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.TabGrid
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.BandColour
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.MAX_BAND_NAME
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.domain.bands
import dev.justinsmith.lift.domain.bars
import dev.justinsmith.lift.domain.dumbbellSizes
import dev.justinsmith.lift.domain.offeredBands
import dev.justinsmith.lift.domain.personalRecords
import dev.justinsmith.lift.domain.standardBells
import dev.justinsmith.lift.today.resources.Res
import dev.justinsmith.lift.today.resources.band_add
import dev.justinsmith.lift.today.resources.band_archive
import dev.justinsmith.lift.today.resources.band_colour
import dev.justinsmith.lift.today.resources.band_delete
import dev.justinsmith.lift.today.resources.band_editor_edit
import dev.justinsmith.lift.today.resources.band_editor_new
import dev.justinsmith.lift.today.resources.band_heavier
import dev.justinsmith.lift.today.resources.band_lighter
import dev.justinsmith.lift.today.resources.band_name
import dev.justinsmith.lift.today.resources.band_name_needed
import dev.justinsmith.lift.today.resources.band_name_placeholder
import dev.justinsmith.lift.today.resources.band_restore
import dev.justinsmith.lift.today.resources.band_save
import dev.justinsmith.lift.today.resources.bands_archived
import dev.justinsmith.lift.today.resources.bands_owned
import dev.justinsmith.lift.today.resources.bands_owned_hint
import dev.justinsmith.lift.today.resources.bar_none
import dev.justinsmith.lift.today.resources.bar_owned
import dev.justinsmith.lift.today.resources.bar_owned_hint
import dev.justinsmith.lift.today.resources.bells_owned
import dev.justinsmith.lift.today.resources.bells_owned_hint
import dev.justinsmith.lift.today.resources.bells_records
import dev.justinsmith.lift.today.resources.bells_records_empty
import dev.justinsmith.lift.today.resources.bells_title
import dev.justinsmith.lift.today.resources.dumbbells_owned
import dev.justinsmith.lift.today.resources.dumbbells_owned_hint
import dev.justinsmith.lift.ui.Choice
import dev.justinsmith.lift.ui.ChoiceRow
import dev.justinsmith.lift.ui.KettlebellRack
import dev.justinsmith.lift.ui.RecordRow
import dev.justinsmith.lift.ui.bandColourName
import dev.justinsmith.lift.ui.bandName
import dev.justinsmith.lift.ui.weightValue
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import dev.justinsmith.core.resources.Res as CoreRes

/** What the page does with a band: changes it, moves it, removes or restores it. */
class BandActions(
    val onSave: (band: Band?, name: String, colour: BandColour) -> Unit = { _, _, _ -> },
    val onMove: (Band, by: Int) -> Unit = { _, _ -> },
    val onRemove: (Band) -> Unit = {},
    val onRestore: (Band) -> Unit = {},
)

@Composable
fun GearRoute(onBack: () -> Unit) {
    val viewModel = koinViewModel<GearViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = remember(viewModel) {
        BandActions(viewModel::saveBand, viewModel::move, viewModel::remove, viewModel::restore)
    }
    GearScreen(
        state,
        onToggle = viewModel::toggle,
        onBack = onBack,
        bandActions = actions,
        onBar = viewModel::setBar,
        onDumbbell = viewModel::toggleDumbbell,
    )
}

/**
 * What the user has, opened from Lift: every standard bell size, the owned ones selected; their bar; the sizes
 * dumbbells come in, the owned ones selected; their bands, lightest first, each opening to rename, recolour, move
 * or archive, and a new one to add; then the records. Each sits in a card under its label, as a column's cell: on a
 * wider window the bar sits beside the bells, and the rest fill whichever column is shorter.
 */
@Composable
fun GearScreen(
    state: GearUiState,
    onToggle: (Double) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    bandActions: BandActions = BandActions(),
    onBar: (Double?) -> Unit = {},
    onDumbbell: (Double) -> Unit = {},
) {
    val palette = IntervalTheme.palette
    val card = Modifier.padding(horizontal = Spacing.space16)
    // The band being changed, by id; NEW_BAND for one being added.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    TabGrid(stringResource(Res.string.bells_title), modifier, navigation = { BackAction(onBack) }) {
        item(key = "owned") {
            BellsSection(state.owned, onToggle, card)
        }
        item(key = "bar") {
            BarSection(state.bar, onBar, card)
        }
        item(key = "dumbbells") {
            DumbbellsSection(state.dumbbells, onDumbbell, card)
        }
        item(key = "bands") {
            BandsSection(state.bands, onOpen = { editing = it.id }, onAdd = { editing = NEW_BAND }, modifier = card)
        }
        item(key = "records") {
            Column(card) {
                GroupLabel(stringResource(Res.string.bells_records))
                ListCard {
                    if (state.records.isEmpty()) {
                        Text(
                            stringResource(Res.string.bells_records_empty),
                            style = IntervalTheme.type.body,
                            color = palette.textDim,
                            modifier = Modifier.padding(Spacing.space16),
                        )
                    }
                    state.records.forEachIndexed { i, record ->
                        if (i > 0) RowDivider()
                        RecordRow(record)
                    }
                }
            }
        }
    }
    val id = editing
    if (id != null) {
        val band = state.bands.firstOrNull { it.id == id }
        if (band == null && id != NEW_BAND) {
            // Deleted meanwhile.
            editing = null
        } else {
            BandSheet(
                band,
                used = band != null && (band.level != null || band.id in state.usedBands),
                lightest = band == offeredBands(state.bands).firstOrNull(),
                heaviest = band == offeredBands(state.bands).lastOrNull(),
                actions = bandActions,
                onDismiss = { editing = null },
            )
        }
    }
}

/** Every standard bell size in even rows of [BELL_COLUMNS], the owned ones selected. */
@Composable
private fun BellsSection(owned: Set<Double>, onToggle: (Double) -> Unit, modifier: Modifier = Modifier) {
    // On the rack's floor until there is a bell to stand on it, then under the card.
    val hint = stringResource(Res.string.bells_owned_hint)
    Column(modifier) {
        GroupLabel(stringResource(Res.string.bells_owned), icon = CoreRes.drawable.ic_equip_kettlebell)
        ListCard {
            KettlebellRack(owned, empty = hint)
            Column(
                Modifier.padding(Spacing.space16),
                verticalArrangement = Arrangement.spacedBy(Spacing.space8),
            ) {
                SizeRows(standardBells) { kg, cell ->
                    Choice(
                        weightValue(kg, Equipment.Kettlebell),
                        kg in owned,
                        onClick = { onToggle(kg) },
                        modifier = cell,
                        role = Role.Checkbox,
                    )
                }
            }
        }
        if (owned.isNotEmpty()) {
            Text(
                hint,
                style = IntervalTheme.type.meta,
                color = IntervalTheme.palette.textDim,
                modifier = Modifier.padding(top = Spacing.space8),
            )
        }
    }
}

/**
 * The sizes dumbbells come in for the unit the user counts in, in even rows of [BELL_COLUMNS], the owned ones
 * selected; one owned under the other unit stays among them, so it can be let go.
 */
@Composable
private fun DumbbellsSection(owned: Set<Double>, onToggle: (Double) -> Unit, modifier: Modifier = Modifier) {
    val unit = LocalWeightUnit.current
    val sizes = remember(unit, owned) { (dumbbellSizes(unit) + owned).distinct().sorted() }
    Column(modifier) {
        GroupLabel(stringResource(Res.string.dumbbells_owned), icon = CoreRes.drawable.ic_equip_dumbbell)
        ListCard {
            Column(
                Modifier.padding(Spacing.space16),
                verticalArrangement = Arrangement.spacedBy(Spacing.space8),
            ) {
                SizeRows(sizes) { kg, cell ->
                    Choice(
                        weightValue(kg, Equipment.Dumbbell),
                        kg in owned,
                        onClick = { onToggle(kg) },
                        modifier = cell,
                        role = Role.Checkbox,
                    )
                }
            }
        }
        Text(
            stringResource(Res.string.dumbbells_owned_hint),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.palette.textDim,
            modifier = Modifier.padding(top = Spacing.space8),
        )
    }
}

/**
 * [sizes] in even rows, [BELL_COLUMNS] to a row or, with large text, half as many, where "12.5 kg" would break; each
 * is drawn by [choice], handed the cell's modifier. A short last row keeps the columns.
 */
@Composable
private fun <T> SizeRows(sizes: List<T>, choice: @Composable (size: T, cell: Modifier) -> Unit) {
    val columns = if (isLargeText()) BELL_COLUMNS / 2 else BELL_COLUMNS
    sizes.chunked(columns).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
            row.forEach { choice(it, Modifier.weight(1f)) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** The user's bar by what it weighs empty, or None: a tap on another picks it ([onBar]). */
@Composable
private fun BarSection(bar: Double?, onBar: (Double?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        GroupLabel(stringResource(Res.string.bar_owned))
        val none = stringResource(Res.string.bar_none)
        ListCard {
            Column(
                Modifier.padding(Spacing.space16).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(Spacing.space8),
            ) {
                SizeRows(listOf(null) + bars) { kg, cell ->
                    Choice(
                        kg?.let { weightValue(it, Equipment.Barbell) } ?: none,
                        kg == bar,
                        onClick = { onBar(kg) },
                        modifier = cell,
                    )
                }
            }
        }
        Text(
            stringResource(Res.string.bar_owned_hint),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.palette.textDim,
            modifier = Modifier.padding(top = Spacing.space8),
        )
    }
}

/** The bands offered, lightest first, Add band, then any archived: a tap opens one ([onOpen]). */
@Composable
private fun BandsSection(bands: List<Band>, onOpen: (Band) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        GroupLabel(stringResource(Res.string.bands_owned), icon = CoreRes.drawable.ic_equip_bands)
        BandList(offeredBands(bands), onOpen)
        Text(
            stringResource(Res.string.bands_owned_hint),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.palette.textDim,
            modifier = Modifier.padding(top = Spacing.space8),
        )
        SecondaryButton(
            stringResource(Res.string.band_add),
            onAdd,
            Modifier.fillMaxWidth().padding(top = Spacing.space8),
        )
        val archived = bands.filter { it.archived }
        if (archived.isNotEmpty()) {
            GroupLabel(stringResource(Res.string.bands_archived))
            BandList(archived, onOpen)
        }
    }
}

@Composable
private fun BandList(bands: List<Band>, onOpen: (Band) -> Unit) {
    ListCard {
        bands.forEachIndexed { i, band ->
            if (i > 0) RowDivider()
            LinkRow(bandName(band), bandColourName(band.colour), { onOpen(band) })
        }
    }
}

/**
 * A band to change, or a new one with a null [band]: its name (blank keeps a starting band's words) and
 * colour, Lighter and Heavier unless it is already the [lightest] or [heaviest], and Archive (Delete for one
 * the user added and never [used]), or Restore for one archived.
 */
@Composable
private fun BandSheet(
    band: Band?,
    used: Boolean,
    lightest: Boolean,
    heaviest: Boolean,
    actions: BandActions,
    onDismiss: () -> Unit,
) {
    val title = stringResource(if (band == null) Res.string.band_editor_new else Res.string.band_editor_edit)
    IntervalSheet(title, onDismiss = onDismiss) { hide ->
        val name = rememberTextFieldState(band?.name.orEmpty())
        var colour by rememberSaveable { mutableStateOf(band?.colour ?: BandColour.Purple) }
        Column(
            Modifier.padding(vertical = Spacing.space8),
            verticalArrangement = Arrangement.spacedBy(Spacing.space8),
        ) {
            GroupLabel(stringResource(Res.string.band_name))
            NameField(
                name,
                placeholder =
                band?.let { bandName(it.copy(name = "")) } ?: stringResource(Res.string.band_name_placeholder),
                label = stringResource(Res.string.band_name),
                maxLength = MAX_BAND_NAME,
                capitalization = KeyboardCapitalization.Words,
            )
            GroupLabel(stringResource(Res.string.band_colour))
            ChoiceRow(BandColour.entries, colour, { bandColourName(it) }, { colour = it })
            if (band != null && !band.archived) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
                    if (!lightest) {
                        SecondaryButton(
                            stringResource(Res.string.band_lighter),
                            { actions.onMove(band, -1) },
                            Modifier.weight(1f),
                        )
                    }
                    if (!heaviest) {
                        SecondaryButton(
                            stringResource(Res.string.band_heavier),
                            { actions.onMove(band, 1) },
                            Modifier.weight(1f),
                        )
                    }
                }
            }
            val typed = name.text.toString()
            // A band the user adds needs a name; one they started with keeps its words while blank.
            val canSave = band != null || typed.isNotBlank()
            AccentButton(
                stringResource(Res.string.band_save),
                {
                    actions.onSave(band, typed, colour)
                    hide()
                },
                Modifier.fillMaxWidth().padding(top = Spacing.space8),
                enabled = canSave,
            )
            if (!canSave) {
                Text(
                    stringResource(Res.string.band_name_needed),
                    style = IntervalTheme.type.meta,
                    color = IntervalTheme.palette.textDim,
                )
            }
            if (band != null) BandRemoveAction(band, used, actions, hide)
        }
    }
}

@Composable
private fun BandRemoveAction(band: Band, used: Boolean, actions: BandActions, hide: () -> Unit) {
    if (band.archived) {
        SecondaryButton(
            stringResource(Res.string.band_restore),
            {
                actions.onRestore(band)
                hide()
            },
            Modifier.fillMaxWidth(),
        )
    } else {
        SecondaryButton(
            stringResource(if (used) Res.string.band_archive else Res.string.band_delete),
            {
                actions.onRemove(band)
                hide()
            },
            Modifier.fillMaxWidth(),
            destructive = !used,
        )
    }
}

/** What [editing] holds while a band is being added. */
private const val NEW_BAND = ""

/** Bell sizes on a row, so every pill in the card shares the width evenly. */
private const val BELL_COLUMNS = 4
private const val PREVIEW_DUMBBELL = 10.0

@PreviewFormFactors
@Composable
private fun GearScreenPreview() {
    val sets = listOf(
        SetLog.of(1, BuiltInExercise.TwoHandSwing, kg = 24.0, reps = 20, side = null, loggedAtEpochMillis = 0),
        SetLog.of(2, BuiltInExercise.GobletSquat, kg = 16.0, reps = 12, side = null, loggedAtEpochMillis = 0),
        SetLog.of(3, BuiltInExercise.GetUp, kg = 16.0, reps = 1, side = null, loggedAtEpochMillis = 0),
    )
    IntervalTheme {
        GearScreen(
            GearUiState(
                owned = sets.map { it.load.kg }.toSet(),
                bar = 20.0,
                records = personalRecords(sets),
                dumbbells = setOf(PREVIEW_DUMBBELL, PREVIEW_DUMBBELL + PREVIEW_DUMBBELL),
            ),
            onToggle = {},
            onBack = {},
        )
    }
}

/** Before a size is picked: the rack's floor says what to do, and keeps the room the bells will take. */
@PreviewFormFactors
@Composable
private fun GearScreenEmptyPreview() {
    IntervalTheme {
        GearScreen(GearUiState(), onToggle = {}, onBack = {})
    }
}
