package dev.justinsmith.interval.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.justinsmith.core.resources.Res
import dev.justinsmith.core.resources.common_back
import dev.justinsmith.core.resources.common_settings
import org.jetbrains.compose.resources.stringResource

/**
 * A pushed page that scrolls as one: About, Licenses, Settings in its pane beside the Timer. Its [TitleBar] and
 * [content] share one centred column of [Sizes.content] at most, inside the horizontal and top safe area, while
 * scrolling on under the gesture bar and clearing the keyboard. A form longer than the screen puts what finishes it
 * in [foot], which stays in view under it (Save), the form fading into it while there is more below.
 */
@Composable
fun ScrollPage(
    title: String,
    modifier: Modifier = Modifier,
    navigation: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    foot: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val safe = WindowInsets.safeDrawing
    val insets = safe.asPaddingValues()
    val top = insets.calculateTopPadding()
    val bottom = insets.calculateBottomPadding()
    val scroll = rememberScrollState()
    Box(modifier.fillMaxSize().background(IntervalTheme.palette.background), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = Sizes.content)
                .fillMaxSize()
                .windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal))
                .imePadding(),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .then(if (foot != null) Modifier.fadeWhenMoreBelow(scroll) else Modifier)
                    .verticalScroll(scroll)
                    .padding(top = top),
            ) {
                TitleBar(title, navigation = navigation, actions = actions)
                Column(
                    Modifier.padding(
                        start = Spacing.space16,
                        end = Spacing.space16,
                        bottom = Spacing.space24 + (if (foot == null) bottom else 0.dp),
                    ),
                    horizontalAlignment = horizontalAlignment,
                    content = content,
                )
            }
            if (foot != null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.space16)
                        .padding(top = Spacing.space8, bottom = Spacing.space16 + bottom),
                    verticalArrangement = Arrangement.spacedBy(Spacing.space8),
                    content = foot,
                )
            }
        }
        StatusBarProtection(Modifier.align(Alignment.TopCenter))
    }
}

/** A page's Back action, for a [TitleBar]'s navigation slot. */
@Composable
fun BackAction(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconAction(IntervalIcons.Back, stringResource(Res.string.common_back), onBack, modifier)
}

/**
 * The way to Settings, for a tab's [TitleBar]: the gear, the last of its actions on every tab. Before it, since
 * it is the one thing every tab's bar has, the paired heart-rate sensor's pulse where the app provides one
 * ([LocalSensorPulse]).
 */
@Composable
fun SettingsAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
    LocalSensorPulse.current?.let { SensorPulseBadge(it) }
    IconAction(IntervalIcons.Settings, stringResource(Res.string.common_settings), onClick, modifier, bordered = true)
}

/**
 * A page of cards, a tab's (History, Lift) or one pushed from it (Presets, the bells, Settings): the lanes
 * behind, filling the window rather than stopping at the column's edge, then a grid of one column on a phone and
 * more as the window widens, its [TitleBar] across the top.
 * [content] adds the grid's items under it. A pushed page passes [navigation], its Back. The page keeps inside
 * the safe area, though its cards scroll on under the gesture bar rather than stopping above it; under a tab the
 * scene has taken the system's and the navigation bar's share already, so nothing is left to keep out of.
 * [bottomBar] stays pinned under the grid, over the same lanes, for an action that must never scroll away
 * (Lift's Start). [header] sits across the grid under the title, for what a tab shares with its neighbours
 * (Train's pillars), and [eyebrow] over the title, for a line that says what the title is of today (Today's day
 * and its kind).
 */
@Composable
fun TabGrid(
    title: String,
    modifier: Modifier = Modifier,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    eyebrow: (@Composable () -> Unit)? = null,
    content: LazyStaggeredGridScope.() -> Unit,
) {
    val safe = WindowInsets.safeDrawing
    // With nothing pinned under it, the grid runs to the window's foot and keeps the inset as padding instead.
    val under = bottomBar == null
    val insets = safe.asPaddingValues()
    val top = insets.calculateTopPadding()
    val foot = insets.calculateBottomPadding()
    val palette = IntervalTheme.palette
    Box(
        modifier.fillMaxSize().background(palette.background).ambientGlow(palette.glow),
        contentAlignment = Alignment.TopCenter,
    ) {
        SetupLanes(Modifier.matchParentSize())
        Column(
            Modifier
                .widthIn(max = Sizes.listMax)
                .fillMaxSize()
                .windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val gridState = rememberLazyStaggeredGridState()
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(Sizes.listColumn),
                state = gridState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(if (bottomBar != null) Modifier.fadeWhenMoreBelow(gridState) else Modifier),
                contentPadding = PaddingValues(
                    top = top,
                    bottom = if (under) Spacing.space24 + foot else Spacing.space24,
                ),
            ) {
                item(key = "title", span = StaggeredGridItemSpan.FullLine) {
                    // One item with the title: an item of its own that came once the page had loaded would land
                    // above what the grid already shows, scrolled up under the status bar.
                    Column {
                        eyebrow?.invoke()
                        TitleBar(title, navigation = navigation ?: {}, actions = actions)
                    }
                }
                header?.let { item(key = "tab-header", span = StaggeredGridItemSpan.FullLine) { it() } }
                content()
            }
            bottomBar?.let { bar ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(IntervalTheme.palette.background)
                        .windowInsetsPadding(safe.only(WindowInsetsSides.Bottom)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HorizontalDivider(color = IntervalTheme.palette.line, thickness = Sizes.hairline)
                    bar()
                }
            }
        }
        StatusBarProtection(Modifier.align(Alignment.TopCenter))
    }
}

/**
 * A translucent gradient scrim covering the status bar so system icons stay legible as content scrolls behind it.
 * Draws nothing when the window has no status bar inset (desktop, headless tests).
 */
@Composable
fun StatusBarProtection(
    modifier: Modifier = Modifier,
    color: Color = IntervalTheme.palette.background,
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (top <= 0.dp) return
    Spacer(
        modifier
            .fillMaxWidth()
            .height(top * STATUS_BAR_PROTECTION_SCALE)
            .background(
                Brush.verticalGradient(
                    listOf(color, color.copy(alpha = STATUS_BAR_MID_ALPHA), Color.Transparent),
                ),
            ),
    )
}

private const val STATUS_BAR_PROTECTION_SCALE = 1.2f
private const val STATUS_BAR_MID_ALPHA = 0.8f
