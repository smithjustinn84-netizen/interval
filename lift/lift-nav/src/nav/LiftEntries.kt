@file:OptIn(ExperimentalMaterial3AdaptiveApi::class)

package dev.justinsmith.lift.nav

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.justinsmith.interval.nav.push
import dev.justinsmith.interval.ui.PageKind
import dev.justinsmith.interval.ui.pageKind
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.domain.TestId
import dev.justinsmith.lift.gear.GearRoute
import dev.justinsmith.lift.history.LiftDetailRoute
import dev.justinsmith.lift.library.ExerciseLibraryRoute
import dev.justinsmith.lift.programs.ProgramEditorRoute
import dev.justinsmith.lift.programs.ProgramProgressRoute
import dev.justinsmith.lift.programs.ProgramsRoute
import dev.justinsmith.lift.session.SessionRoute
import dev.justinsmith.lift.tests.TestsRoute
import dev.justinsmith.lift.today.TodayRoute

/**
 * The screen for each Lift key, and what each screen's actions do to the [backStack]. A finished session
 * opened from History sits in [historyScene]'s detail pane, beside the log when [twoPane]. [onOpenSettings] is the
 * Lift tab's gear: Settings is the app's page, not Lift's, so the app says what opens it. The app also says what
 * the tab is part of: [tabMetadata] joins it to the app's other tabs (Train's pillars are one group), and
 * [tabHeader] is drawn under its title (the picker between them).
 */
fun EntryProviderScope<NavKey>.liftEntries(
    backStack: NavBackStack<NavKey>,
    twoPane: Boolean,
    historyScene: String,
    onOpenSettings: () -> Unit,
    tabMetadata: Map<String, Any> = emptyMap(),
    tabHeader: (@Composable () -> Unit)? = null,
) {
    entry<LiftTab>(metadata = pageKind(PageKind.Tab) + tabMetadata) {
        TodayRoute(
            header = tabHeader,
            onStartSession = { backStack.push(Lifting) },
            onChooseProgram = { backStack.push(Programs) },
            onOpenBells = { backStack.push(OwnedBells) },
            onOpenSession = { backStack.push(LiftDetail(it)) },
            onOpenExercises = { backStack.push(ExerciseLibrary) },
            onOpenProgram = { backStack.push(ProgramProgress) },
            onOpenSettings = onOpenSettings,
            onNewProgram = { backStack.push(ProgramEditor()) },
            onOpenProgramSheet = { backStack.push(ProgramSheet(it.stored)) },
            onOpenTests = { backStack.push(Tests(it?.name)) },
        )
    }
    entry<Lifting>(metadata = pageKind(PageKind.Mode)) {
        SessionRoute(
            onExit = { backStack.removeLastOrNull() },
            onRecap = {
                backStack.removeLastOrNull()
                backStack.push(ProgramProgress)
            },
        )
    }
    entry<Programs> { ProgramsEntry(backStack) }
    entry<ProgramSheet> { key -> ProgramsEntry(backStack, open = key.program) }
    entry<ProgramEditor> { key ->
        ProgramEditorRoute(
            uid = key.uid,
            copyOf = ProgramId.entries.firstOrNull { it.name == key.copyOf },
            onBack = { backStack.removeLastOrNull() },
        )
    }
    entry<ProgramProgress> {
        ProgramProgressRoute(
            // In place of the page, so leaving the session lands on Lift, as a session started there does.
            onStartSession = {
                backStack.removeLastOrNull()
                backStack.push(Lifting)
            },
            onOpenSession = { backStack.push(LiftDetail(it)) },
            // In place of the page, so Back from Programs lands on Lift, whichever page opened it.
            onPickAnother = {
                backStack.removeLastOrNull()
                backStack.push(Programs)
            },
            onBack = { backStack.removeLastOrNull() },
        )
    }
    entry<OwnedBells> { GearRoute(onBack = { backStack.removeLastOrNull() }) }
    entry<Tests> { key ->
        TestsRoute(
            open = TestId.entries.firstOrNull { it.name == key.open },
            // In place of the page, so leaving the session lands on Lift, as a session started there does.
            onStart = {
                backStack.removeLastOrNull()
                backStack.push(Lifting)
            },
            onBack = { backStack.removeLastOrNull() },
        )
    }
    entry<ExerciseLibrary> {
        ExerciseLibraryRoute(
            onBack = { backStack.removeLastOrNull() },
            onOpenSession = { backStack.push(LiftDetail(it)) },
        )
    }
    entry<LiftDetail>(
        metadata = { if (it.fromHistory) ListDetailSceneStrategy.detailPane(historyScene) else emptyMap() },
    ) { key ->
        LiftDetailRoute(
            uid = key.uid,
            onBack = { backStack.removeLastOrNull() },
            inPane = twoPane && key.fromHistory,
        )
    }
}

/** Programs, with the sheet of the program stored as [open] up when one is. */
@Composable
private fun ProgramsEntry(backStack: NavBackStack<NavKey>, open: String? = null) {
    ProgramsRoute(
        onNew = { backStack.push(ProgramEditor()) },
        onEdit = { backStack.push(ProgramEditor(it)) },
        onOpenProgress = { backStack.push(ProgramProgress) },
        onCopy = { backStack.push(ProgramEditor(copyOf = it.name)) },
        onBack = { backStack.removeLastOrNull() },
        open = open,
    )
}
