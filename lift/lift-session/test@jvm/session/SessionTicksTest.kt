@file:OptIn(ExperimentalTestApi::class, ExperimentalComposeRuntimeApi::class)

package dev.justinsmith.lift.session

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ExperimentalComposeRuntimeApi
import androidx.compose.runtime.RecomposeScope
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.tooling.CompositionObserver
import androidx.compose.runtime.tooling.ObservableComposition
import androidx.compose.runtime.tooling.setObserver
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import dev.justinsmith.interval.ui.runUiTest
import dev.justinsmith.interval.ui.setThemedContent
import dev.justinsmith.lift.domain.HoldPhase
import dev.justinsmith.lift.domain.HoldState
import dev.justinsmith.lift.domain.RestState
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The timers tick four times a second, but what the session's page and its Log sheet say of them changes once a
 * second. So no part of either reads the clocks in composition as they stand, which would recompose it at every
 * tick: each reads a computed state of what it shows, which Compose recomposes only when that has changed, and the
 * ticks within a second move only what is drawn (the rest's bar).
 */
class SessionTicksTest {
    /** The states that invalidated a scope of a composition, or of one under it (the sheet's), as they came. */
    private class Invalidations : CompositionObserver {
        val states = mutableListOf<Any?>()

        override fun onBeginComposition(composition: ObservableComposition) = Unit

        override fun onScopeEnter(scope: RecomposeScope) = Unit

        override fun onReadInScope(scope: RecomposeScope, value: Any) = Unit

        override fun onScopeExit(scope: RecomposeScope) = Unit

        override fun onEndComposition(composition: ObservableComposition) = Unit

        override fun onScopeInvalidated(scope: RecomposeScope, value: Any?) {
            states += value
        }

        override fun onScopeDisposed(scope: RecomposeScope) = Unit
    }

    @Composable
    private fun Observed(observer: Invalidations, content: @Composable () -> Unit) {
        val composition = currentComposer.composition
        DisposableEffect(composition) {
            val handle = composition.setObserver(observer)
            onDispose { handle?.dispose() }
        }
        content()
    }

    @Test
    fun `a rest's ticks reach the page and the Log sheet only through what they show`() = runUiTest {
        val observer = Invalidations()
        val ticking = mutableStateOf(SessionClocks(elapsed = "1:40", sinceLast = "0:10", rest = RestState(90, 80, 0f)))
        setThemedContent {
            Observed(observer) { SessionScreen(SessionUiState(free = true), { ticking.value }, SessionActions()) }
        }
        waitForIdle()

        val onPage = ticksWithin(observer) { ticking.value = ticking.value.copy(rest = RestState(90, 80, it / 100f)) }
        assertTrue(onPage.isNotEmpty(), "Nothing on the page heard the ticks")
        assertTrue(onPage.none { it === ticking }, "Read as they tick on the page")

        onNodeWithContentDescription("Add set or EMOM").performClick()
        ticking.value = ticking.value.copy(holdState = HoldState(HoldPhase.Hold, 20))
        waitForIdle()
        val withSheet = ticksWithin(observer) {
            ticking.value = ticking.value.copy(rest = RestState(90, 80, 0.1f + it / 100f))
        }
        assertTrue(withSheet.none { it === ticking }, "Read as they tick with the sheet up")
    }

    /** What invalidated a scope over [TICKS] ticks of a second, each one [tick] of its number. */
    private fun DesktopComposeUiTest.ticksWithin(observer: Invalidations, tick: (Int) -> Unit): List<Any?> {
        val from = observer.states.size
        repeat(TICKS) {
            tick(it + 1)
            waitForIdle()
        }
        return observer.states.drop(from)
    }

    private companion object {
        const val TICKS = 3
    }
}
