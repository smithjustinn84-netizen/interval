package dev.justinsmith.interval.presets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.justinsmith.interval.data.PresetStore
import dev.justinsmith.interval.data.SettingsStore
import dev.justinsmith.interval.model.AppSettings
import dev.justinsmith.interval.timer.Activity
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.interval.timer.PresetPurpose
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.timer.matching
import dev.justinsmith.interval.timer.purpose
import dev.justinsmith.interval.timer.sameShape
import dev.justinsmith.interval.timer.withPreset
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PresetRowItem(
    val preset: Preset,
    /** The whole workout's length with the user's own get-ready countdown: "4:00". */
    val total: String,
    /** This is the preset the Timer's settings count as ([matching]): at most one row is. */
    val selected: Boolean,
    /** The estimated calories it will burn, with the user's get-ready countdown; null without a body weight. */
    val calories: Int? = null,
    /**
     * The Timer's activity, when the estimate is worked out with it because the preset names none of its
     * own; null when the preset has one, or the Timer's is General too.
     */
    val estimatedAs: Activity? = null,
)

data class PresetsUiState(
    /** The user's own presets, shortest first, as [builtIn] are: the totals read as a scale down the list. */
    val custom: List<PresetRowItem>,
    val builtIn: List<PresetRowItem>,
    /**
     * False when the current settings already match a preset, so saving would duplicate it, or are the Timer's own
     * out of the box, which are nothing to keep.
     */
    val canSaveCurrent: Boolean,
    /** The settings on the Timer: shown to save when they match no preset, and the shape a new preset starts from. */
    val current: IntervalConfig,
) {
    /** Every row the screen shows, the user's own first. */
    val rows: List<PresetRowItem> get() = custom + builtIn

    /** [builtIn] by what each is for, in [PresetPurpose]'s order, each still shortest first; none left empty. */
    val builtInGroups: List<Pair<PresetPurpose, List<PresetRowItem>>>
        get() = builtIn.groupBy { it.preset.purpose }.toList().sortedBy { it.first.ordinal }
}

class PresetsViewModel(private val presetStore: PresetStore, private val settingsStore: SettingsStore) : ViewModel() {
    val state: StateFlow<PresetsUiState> =
        combine(settingsStore.config, presetStore.presets, settingsStore.appSettings, ::buildState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = buildState(
                    settingsStore.config.value,
                    presetStore.presets.value,
                    settingsStore.appSettings.value,
                ),
            )

    /** Puts [preset]'s shape on the Timer. */
    fun putOnTimer(preset: Preset) {
        presetStore.applyPreset(preset)
    }

    /**
     * Saves [preset]: a new one of the user's own, or the changes to the one its id names. Changes to
     * the preset on the Timer go onto the Timer too, so the two stay in step rather than leaving the
     * old shape there, unsaved.
     */
    fun save(preset: Preset) {
        if (preset.custom) presetStore.updatePreset(preset) else presetStore.savePreset(preset)
    }

    /** Saves [preset] as a new one of the user's own and puts its shape on the Timer, which it came from. */
    fun saveCurrent(preset: Preset) {
        presetStore.saveAndApplyPreset(preset)
    }

    fun delete(preset: Preset) {
        presetStore.deletePreset(preset)
    }

    /** Undo on [delete]: the preset comes back under its own id. */
    fun restore(preset: Preset) {
        presetStore.restorePreset(preset)
    }

    private fun buildState(config: IntervalConfig, presets: List<Preset>, app: AppSettings): PresetsUiState {
        // Every total and estimate is the preset as it would run from the Timer: with the user's own
        // get-ready countdown, and the Timer's activity unless the preset names one.
        fun asRun(preset: Preset) = config.withPreset(preset)
        fun totalOf(preset: Preset) = asRun(preset).offeredSeconds
        val onTimer = presets.matching(config)
        // The Timer's own settings, as a new install has them, are nothing to keep: saved, or lost to a preset.
        val canSaveCurrent = onTimer == null && !config.sameShape(IntervalConfig())
        val rows = presets.sortedBy { totalOf(it) }.map { preset ->
            PresetRowItem(
                preset = preset,
                total = formatClock(totalOf(preset)),
                selected = preset == onTimer,
                calories = app.body.plannedCalories(asRun(preset)),
                estimatedAs = config.activity.takeIf {
                    preset.config.activity == Activity.General && it != Activity.General
                },
            )
        }
        return PresetsUiState(
            custom = rows.filter { it.preset.custom },
            builtIn = rows.filterNot { it.preset.custom },
            canSaveCurrent = canSaveCurrent,
            current = config,
        )
    }
}
