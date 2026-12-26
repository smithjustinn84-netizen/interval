package dev.justinsmith.interval.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.composeunstyled.DialogPanel
import com.composeunstyled.DragIndication
import com.composeunstyled.ModalBottomSheetState
import com.composeunstyled.Scrim
import com.composeunstyled.Sheet
import com.composeunstyled.SheetDetent
import com.composeunstyled.UnstyledDialog
import com.composeunstyled.UnstyledModalBottomSheet
import com.composeunstyled.rememberModalBottomSheetState
import dev.justinsmith.core.resources.Res
import dev.justinsmith.core.resources.sheet_close_cd
import dev.justinsmith.core.resources.sheet_drag_handle_cd
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * A modal sheet drawn from Interval tokens: the surface, and [content] spaced as a form under a way
 * out. The content gets [hide] for its own way out (Done, Cancel, Save). Every way out, back, Esc
 * and a tap on the scrim included, ends with the sheet slid away, and only then does the caller hear
 * [onDismiss]. Screen readers announce it by [title].
 *
 * On a phone it rises from the bottom under a drag handle, and a swipe down closes it too. A window
 * at least Material's medium width and height (a tablet, a desktop, an unfolded foldable) gets a
 * side sheet instead: full height at the end edge, under a close button. Either one scrolls content
 * taller than its room (a phone on its side, or the keyboard up over the preset editor), so its last
 * button is always reachable. A form whose choices can run longer than the screen puts its action in [foot], which
 * stays in view under them.
 */
@Composable
fun IntervalSheet(
    title: String,
    onDismiss: () -> Unit,
    list: SheetList? = null,
    foot: (@Composable (hide: () -> Unit) -> Unit)? = null,
    content: @Composable ColumnScope.(hide: () -> Unit) -> Unit,
) {
    // Read here, not inside the modal, which may be a window of its own. Kept for as long as the
    // sheet is open, so resizing the window mid-edit does not swap the sheet and lose its content.
    val windowSize = currentWindowAdaptiveInfoV2().windowSizeClass
    val beside = remember { opensBeside(windowSize) }
    if (beside) SideSheet(title, onDismiss, list, foot, content) else BottomSheet(title, onDismiss, list, foot, content)
}

/**
 * What a sheet shows in place of its content while it is a long list: [items] in a lazy list, composed only as
 * far as they are in view, under [modifier]. The items space themselves; the sheet adds only its top padding.
 */
@Immutable
class SheetList(
    val modifier: Modifier = Modifier,
    val items: LazyListScope.(hide: () -> Unit) -> Unit,
)

/**
 * A sheet's form in two parts, [first] (what it is) then [second] (how much, and the action): one column, or
 * on a phone on its side ([sideways], from [sheetIsSideways]) two side by side, so the action shows without
 * scrolling. Each part's items are [spacing] apart.
 */
@Composable
fun SheetColumns(
    sideways: Boolean,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = Spacing.space8,
) {
    val arrangement = Arrangement.spacedBy(spacing)
    if (sideways) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.space20)) {
            Column(Modifier.weight(1f), verticalArrangement = arrangement, content = first)
            Column(Modifier.weight(1f), verticalArrangement = arrangement, content = second)
        }
    } else {
        Column(modifier, verticalArrangement = arrangement) {
            first()
            second()
        }
    }
}

/** The phone's sheet: it rises whole from the bottom, stops under the status bar and above the keyboard. */
@Composable
private fun BottomSheet(
    title: String,
    onDismiss: () -> Unit,
    list: SheetList?,
    foot: (@Composable (hide: () -> Unit) -> Unit)?,
    content: @Composable ColumnScope.(hide: () -> Unit) -> Unit,
) {
    val palette = IntervalTheme.palette
    val dragHandle = stringResource(Res.string.sheet_drag_handle_cd)
    // No half-open stop: a sheet opens whole, and scrolls inside when it has less room than it needs.
    // It arrives as anything arriving does, and leaves quicker, whether by a way out or a tap outside.
    val sheetState = rememberModalBottomSheetState(
        initialDetent = SheetDetent.Hidden,
        animationSpec = tween(Motion.ENTER_MILLIS, easing = EnterEasing),
        dismissAnimationSpec = sheetExitSpec(),
    )
    val scope = rememberCoroutineScope()
    val hide: () -> Unit = {
        scope.launch {
            // The modal's own animateTo takes no spec: slide away first, then let it close behind.
            sheetState.bottomSheetState.animateTo(SheetDetent.Hidden, sheetExitSpec())
            sheetState.animateTo(SheetDetent.Hidden)
        }
    }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(sheetState) {
        launch { sheetState.animateTo(SheetDetent.FullyExpanded) }
        snapshotFlow { sheetState.currentDetent }
            .dropWhile { it == SheetDetent.Hidden }
            .first { it == SheetDetent.Hidden }
        currentOnDismiss()
    }
    UnstyledModalBottomSheet(
        state = sheetState,
        overlay = {
            // The dim follows the sheet, opening, closing and dragged alike. A tap outside hides the
            // overlay at once, so it fades too.
            Scrim(
                modifier = Modifier.graphicsLayer { alpha = sheetState.shownShare() },
                scrimColor = scrimColor(),
                exit = fadeOut(tween(Motion.EXIT_MILLIS)),
            )
        },
    ) {
        Sheet(Modifier.fillMaxWidth()) {
            ModalBackHandler(hide)
            Box(Modifier.fillMaxWidth().withinBarsAndKeyboard(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .holdInitialFocus()
                        .semantics { paneTitle = title }
                        .widthIn(max = Sizes.sheet)
                        .fillMaxWidth()
                        .clip(Corners.sheet)
                        .background(palette.surface)
                        // The navigation bar. The keyboard's inset never reaches here: the modal
                        // sheet lifts itself over the keyboard and keeps that inset from its content.
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(start = Spacing.space16, end = Spacing.space16, bottom = Spacing.space24),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    DragIndication(
                        Modifier
                            .size(Sizes.dragHandleWidth, Sizes.dragHandleHeight)
                            .semantics { contentDescription = dragHandle }
                            .handle(palette.textDim.copy(alpha = Opacity.HANDLE)),
                    )
                    // A list is bounded by what is left under the handle, as it must be to scroll lazily.
                    val body = if (list != null) Modifier.weight(1f, fill = false) else Modifier
                    SheetBody(hide, list, foot, body, content)
                }
            }
        }
    }
}

/**
 * The wide window's sheet: full height at the end edge, sliding in over the scrim. It has no drag
 * handle, so a close button heads it; the safe-drawing inset keeps its content clear of the bars
 * and the keyboard.
 */
@Composable
private fun SideSheet(
    title: String,
    onDismiss: () -> Unit,
    list: SheetList?,
    foot: (@Composable (hide: () -> Unit) -> Unit)?,
    content: @Composable ColumnScope.(hide: () -> Unit) -> Unit,
) {
    val palette = IntervalTheme.palette
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Opened after the first frame, so the slide in plays.
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val hide: () -> Unit = { visible = false }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    UnstyledDialog(
        visible = visible,
        onDismissRequest = hide,
        overlay = {
            Scrim(
                scrimColor = scrimColor(),
                enter = fadeIn(tween(Motion.ENTER_MILLIS)),
                exit = fadeOut(tween(Motion.EXIT_MILLIS)),
            )
        },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            DialogPanel(
                Modifier
                    .fillMaxHeight()
                    .width(Sizes.sideSheet)
                    .clip(Corners.sideSheet)
                    .background(palette.surface),
                paneTitle = title,
                enter = enterFromEnd(rtl),
                exit = exitToEnd(rtl),
            ) {
                ModalBackHandler(hide)
                // The panel leaves only once its slide out has played: that is when the caller hears.
                // A caller that drops the sheet while it is open has closed it already.
                DisposableEffect(Unit) { onDispose { if (!visible) currentOnDismiss() } }
                Column(
                    Modifier
                        .holdInitialFocus()
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End),
                        )
                        .padding(
                            start = Spacing.space16,
                            top = Spacing.space8,
                            end = Spacing.space16,
                            bottom = Spacing.space24,
                        ),
                ) {
                    IconAction(
                        IntervalIcons.Close,
                        stringResource(Res.string.sheet_close_cd),
                        onClick = hide,
                        modifier = Modifier.align(Alignment.End),
                    )
                    SheetBody(hide, list, foot, Modifier.weight(1f, fill = false), content)
                }
            }
        }
    }
}

/** The drag handle's pill, drawn in [color] at the middle of a larger target. */
private fun Modifier.handle(color: Color) = drawBehind {
    val handle = Size(Sizes.handleWidth.toPx(), Sizes.handleHeight.toPx())
    drawRoundRect(
        color = color,
        topLeft = Offset((size.width - handle.width) / 2, (size.height - handle.height) / 2),
        size = handle,
        cornerRadius = CornerRadius(handle.height / 2),
    )
}

private fun sheetExitSpec() = tween<Float>(Motion.EXIT_MILLIS, easing = ExitEasing)

/**
 * How much of the way open the sheet is, 0 hidden to 1 open. Before the sheet is first laid out it
 * has no offset, and the state's progress reads as fully open: that counts as hidden.
 */
private fun ModalBottomSheetState.shownShare(): Float =
    if (offset > 0f) progress(SheetDetent.Hidden, SheetDetent.FullyExpanded) else 0f

/**
 * A sheet's content under its handle or close button: it scrolls, its blocks spaced alike in every sheet, over the
 * [foot] when there is one, and fades out while there is more below.
 */
@Composable
private fun SheetBody(
    hide: () -> Unit,
    list: SheetList?,
    foot: (@Composable (hide: () -> Unit) -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(hide: () -> Unit) -> Unit,
) {
    if (list != null) {
        LazyColumn(modifier.fillMaxWidth().padding(top = Spacing.space8).then(list.modifier)) { list.items(this, hide) }
        return
    }
    val scroll = rememberScrollState()
    Column(modifier.fillMaxWidth().padding(top = Spacing.space8)) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                // Out to the sheet's edges and back in: the fade and the scroll cut what they hold to their own bounds,
                // which took a raised button's light off square at its sides and under it.
                .bleed(Spacing.space16)
                .fadeWhenMoreBelow(scroll)
                .verticalScroll(scroll)
                .padding(start = Spacing.space16, end = Spacing.space16, bottom = Spacing.space16),
            verticalArrangement = Arrangement.spacedBy(Spacing.space20),
        ) {
            content(hide)
        }
        if (foot != null) Box(Modifier.fillMaxWidth().padding(top = Spacing.space16)) { foot(hide) }
    }
}

/**
 * Caps the height at the room between the window's top inset and the keyboard. The modal sheet
 * lifts itself by the keyboard's height but never shrinks for it, and pins its top at the window's
 * edge once it runs out of room: without this cap a tall sheet loses its bottom behind the keyboard,
 * and runs under the status bar.
 */
@Composable
private fun Modifier.withinBarsAndKeyboard(): Modifier {
    val bars = WindowInsets.safeDrawing
    val keyboard = WindowInsets.ime
    return layout { measurable, constraints ->
        val room = if (constraints.hasBoundedHeight) {
            (constraints.maxHeight - bars.getTop(this) - keyboard.getBottom(this))
                .coerceIn(constraints.minHeight, constraints.maxHeight)
        } else {
            constraints.maxHeight
        }
        val placeable = measurable.measure(constraints.copy(maxHeight = room))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/** The dim laid over the app behind a dialog or sheet: `ink`, so it darkens without greying. */
@Composable
@ReadOnlyComposable
fun scrimColor(): Color = PhaseColors.ink.copy(alpha = Opacity.SCRIM)

/**
 * Closes a dialog or sheet on the system back gesture. Unstyled dismisses on the Back and Esc keys,
 * but Android 13+ delivers back to the modal's window as a back event, never as a key.
 */
@Composable
fun ModalBackHandler(onBack: () -> Unit) {
    NavigationBackHandler(state = rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = onBack)
}

/**
 * Takes the focus a dialog or sheet panel hands its first focus target as it opens, so a text field in
 * it waits for a tap: on iOS a field focused this early gets no keyboard, and what is typed into it
 * surfaces later, doubled.
 */
fun Modifier.holdInitialFocus(): Modifier = focusTarget()
