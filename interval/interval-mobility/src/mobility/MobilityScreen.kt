package dev.justinsmith.interval.mobility

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.justinsmith.interval.mobility.resources.Res
import dev.justinsmith.interval.mobility.resources.mobility_after
import dev.justinsmith.interval.mobility.resources.mobility_before
import dev.justinsmith.interval.mobility.resources.mobility_build
import dev.justinsmith.interval.mobility.resources.mobility_open_cd
import dev.justinsmith.interval.mobility.resources.mobility_start
import dev.justinsmith.interval.mobility.resources.train_art_mobility
import dev.justinsmith.interval.timer.Flow
import dev.justinsmith.interval.ui.Corners
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IconAction
import dev.justinsmith.interval.ui.IntervalIcons
import dev.justinsmith.interval.ui.IntervalSizes
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.MiniTimeline
import dev.justinsmith.interval.ui.PreviewFormFactors
import dev.justinsmith.interval.ui.SettingsAction
import dev.justinsmith.interval.ui.Sizes
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.StartButton
import dev.justinsmith.interval.ui.StudioTitlePlate
import dev.justinsmith.interval.ui.TabGrid
import dev.justinsmith.interval.ui.curvedAccentEdge
import dev.justinsmith.interval.ui.isLargeText
import dev.justinsmith.interval.ui.joined
import dev.justinsmith.interval.ui.movesText
import dev.justinsmith.interval.ui.surfaceButton
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The flows as a tab's page: Train's Mobility pillar. It goes under the tab's [title], with [header] across the
 * top (the picker of Train's pillars), and its actions end in the gear, [onOpenSettings], as every tab's do.
 */
class MobilityPage(val title: String, val onOpenSettings: () -> Unit, val header: @Composable () -> Unit)

/**
 * What the page's flows lead to: [onStart] runs the flow a key names; [onBuild] opens the editor on a new flow,
 * [onCopy] on a copy of the shipped one a key names, [onEdit] on the user's own by its id.
 */
class MobilityActions(
    val onStart: (String) -> Unit = {},
    val onBuild: () -> Unit = {},
    val onCopy: (String) -> Unit = {},
    val onEdit: (Long) -> Unit = {},
)

/** Resolves the ViewModel and binds it to [MobilityScreen]. */
@Composable
fun MobilityRoute(page: MobilityPage, actions: MobilityActions, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<MobilityViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    MobilityScreen(state, page, actions, modifier)
}

/**
 * The flows in two groups, by when each is for, the user's own after the shipped ones: a row is its name, its moves
 * and when or where it is for ("6 moves · before lifting"), and how long it runs. Tapping one opens its
 * [FlowSheet], which lists its moves and starts it, and leads to a copy of a shipped one or the editor of one's own.
 * The title bar's + leads to a new one, as Strength's and Conditioning's do.
 */
@Composable
fun MobilityScreen(
    state: MobilityUiState,
    page: MobilityPage,
    actions: MobilityActions,
    modifier: Modifier = Modifier,
) {
    // The key rather than the flow: it is what saves, and the sheet follows the get-ready as it changes.
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    val largeText = isLargeText()
    TabGrid(
        page.title,
        modifier,
        actions = {
            IconAction(
                IntervalIcons.Add,
                stringResource(Res.string.mobility_build),
                actions.onBuild,
                bordered = true,
            )
            SettingsAction(page.onOpenSettings)
        },
        header = page.header,
    ) {
        // The one for any day leads, a tap from starting; with large text it is a row among the others.
        val daily = state.daily.takeIf { !largeText }
        daily?.let { flow ->
            item(key = "hero", span = StaggeredGridItemSpan.FullLine) {
                DailyFlow(flow, onOpen = { openKey = flow.flow.key }, onStart = { actions.onStart(flow.flow.key) })
            }
        }
        item(key = "before") {
            FlowGroup(stringResource(Res.string.mobility_before), state.before, onOpen = { openKey = it })
        }
        item(key = "after") {
            FlowGroup(stringResource(Res.string.mobility_after), state.after - setOfNotNull(daily), onOpen = {
                openKey =
                    it
            })
        }
    }
    state.item(openKey)?.let { open ->
        FlowSheet(
            item = open,
            prepSeconds = state.prepSeconds,
            onStart = {
                openKey = null
                actions.onStart(open.flow.key)
            },
            onChange = {
                openKey = null
                val id = open.flow.id
                if (id == null) actions.onCopy(open.flow.key) else actions.onEdit(id)
            },
            onDismiss = { openKey = null },
        )
    }
}

/** The flow for any day, on the page's plate: its name, moves and note, a tap from a look, and its Start under them. */
@Composable
private fun DailyFlow(item: FlowItem, onOpen: () -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier) {
    ListCard(modifier.padding(horizontal = Spacing.space16, vertical = Spacing.space4)) {
        StudioTitlePlate(
            Res.drawable.train_art_mobility,
            item.flow.name,
            tone = IntervalTheme.palette.restMark,
            height = IntervalSizes.trainArtHeight,
            detail = flowLine(item.flow),
            dissolveBottom = false,
            modifier = Modifier.clickable(
                onClickLabel = stringResource(Res.string.mobility_open_cd),
                role = Role.Button,
                onClick = onOpen,
            ),
        )
        StartButton(
            onStart,
            Modifier.fillMaxWidth().padding(Spacing.space16),
            label = stringResource(Res.string.mobility_start),
            trailing = item.total,
        )
    }
}

@Composable
private fun FlowGroup(label: String, flows: List<FlowItem>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(horizontal = Spacing.space16, vertical = Spacing.space4),
        verticalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        GroupLabel(label)
        flows.forEach { item ->
            FlowRow(item, onOpen = { onOpen(item.flow.key) })
        }
    }
}

/** What a flow is in a line: its moves and when or where it is for, "6 moves · before lifting". */
@Composable
private fun flowLine(flow: Flow): String = joined(listOfNotNull(movesText(flow), flow.note))

/** One flow as its own Track & Chalk card: a curved infield-green edge, name, moves, waveform, and length. */
@Composable
private fun FlowRow(item: FlowItem, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val palette = IntervalTheme.palette
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRow)
            .surfaceButton(
                interaction,
                Corners.radius18,
                palette.surface,
                onClick = onOpen,
                onClickLabel = stringResource(Res.string.mobility_open_cd),
            )
            .border(Sizes.hairline, palette.line, Corners.radius18)
            .curvedAccentEdge(palette.restMark)
            .padding(start = Spacing.space20, end = Spacing.space16, top = Spacing.space12, bottom = Spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space12),
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.flow.name, style = IntervalTheme.type.label, color = palette.text)
            Text(
                flowLine(item.flow),
                style = IntervalTheme.type.meta,
                color = palette.textDim,
            )
            MiniTimeline(
                item.flow.config(prepSeconds = 0),
                Modifier.padding(top = Spacing.space8),
                work = palette.restMark,
            )
        }
        Text(item.total, style = IntervalTheme.type.value, color = palette.text)
    }
}

@PreviewFormFactors
@Composable
private fun MobilityScreenPreview() {
    IntervalTheme {
        MobilityScreen(
            state = mobilityState(prepSeconds = 10),
            page = MobilityPage("Train", onOpenSettings = {}, header = {}),
            actions = MobilityActions(),
        )
    }
}
