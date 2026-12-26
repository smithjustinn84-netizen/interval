package dev.justinsmith.interval.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.justinsmith.interval.platform.ClassSensor
import dev.justinsmith.interval.platform.DEFAULT_MAX_BPM
import dev.justinsmith.interval.platform.LOW_SENSOR_BATTERY
import dev.justinsmith.interval.platform.LiveHeartRate
import dev.justinsmith.interval.platform.LiveHeartRateState
import dev.justinsmith.interval.platform.SensorStatus
import dev.justinsmith.interval.platform.heartRateZone
import dev.justinsmith.interval.resources.Res
import dev.justinsmith.interval.resources.sensor_sheet_battery
import dev.justinsmith.interval.resources.sensor_sheet_battery_low
import dev.justinsmith.interval.resources.sensor_sheet_look_again
import dev.justinsmith.interval.resources.sensor_sheet_looking
import dev.justinsmith.interval.resources.sensor_sheet_no_bluetooth
import dev.justinsmith.interval.resources.sensor_sheet_no_contact
import dev.justinsmith.interval.resources.sensor_sheet_recording
import dev.justinsmith.interval.resources.sensor_sheet_settings
import dev.justinsmith.interval.resources.sensor_sheet_settings_hint
import dev.justinsmith.interval.resources.sensor_sheet_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * [content] with the paired heart-rate sensor on every tab's title bar ([LocalSensorPulse], which the gear
 * draws): its heart rate live, and a tap away the sheet that says the rest ([SensorSheet]), whose row opens
 * Settings ([onOpenSettings]). The zones go by [maxHeartRate], null for the default.
 *
 * The heart rate is streamed for as long as the app is on show with a sensor paired, and let go as it leaves
 * the screen: a workout or a Lift session holds the stream for itself, so one under way reads on. A sensor
 * forgotten drops every hold, which is why the hold is taken again whenever one is paired.
 */
@Composable
internal fun WithSensorPulse(maxHeartRate: Int?, onOpenSettings: () -> Unit, content: @Composable () -> Unit) {
    val live = koinInject<LiveHeartRate>()
    val sensor = koinInject<ClassSensor>()
    val status by sensor.status.collectAsStateWithLifecycle()
    val battery by sensor.battery.collectAsStateWithLifecycle()
    val reading by live.reading.collectAsStateWithLifecycle()
    val holder = remember { Any() }
    val paired = status is SensorStatus.Paired
    LifecycleStartEffect(live, paired) {
        if (paired) live.start(holder)
        onStopOrDispose { if (paired) live.stop(holder) }
    }
    var open by rememberSaveable { mutableStateOf(false) }
    val show = remember { { open = true } }
    val name = when (val it = status) {
        is SensorStatus.Paired -> it.name
        is SensorStatus.Recording -> it.name
        SensorStatus.Unavailable, SensorStatus.Unpaired -> null
    }
    val pulse = name?.let {
        SensorPulse(
            state = reading,
            name = it,
            maxBpm = maxHeartRate ?: DEFAULT_MAX_BPM,
            recording = status is SensorStatus.Recording,
            lowBattery = battery.isLow,
            onOpen = show,
        )
    }
    CompositionLocalProvider(LocalSensorPulse provides pulse, content = content)
    val lookAgain = {
        live.stop(holder)
        live.start(holder)
    }
    if (open && pulse != null) SensorSheet(pulse, battery, lookAgain, onOpenSettings, onDismiss = { open = false })
}

private val Int?.isLow: Boolean get() = this != null && this < LOW_SENSOR_BATTERY

/**
 * The paired sensor in full, from a tap on its pulse in a title bar: its name, the heart rate with its zone
 * by number and name (or, with none read, why not and what to do about it), the [battery] as the sensor last
 * said it, all in one card; the way to look for one that dropped again ([onLookAgain]); and the way to where it is
 * paired and forgotten. [onOpenSettings] is heard once the sheet is away.
 */
@Composable
internal fun SensorSheet(
    pulse: SensorPulse,
    battery: Int?,
    onLookAgain: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var toSettings by remember { mutableStateOf(false) }
    IntervalSheet(
        title = stringResource(Res.string.sensor_sheet_title),
        onDismiss = {
            onDismiss()
            if (toSettings) onOpenSettings()
        },
    ) { hide ->
        SensorSheetContent(pulse, battery, onLookAgain) {
            toSettings = true
            hide()
        }
    }
}

@Composable
private fun SensorSheetContent(
    pulse: SensorPulse,
    battery: Int?,
    onLookAgain: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = IntervalTheme.palette
    val bpm = pulse.bpm
    ListCard {
        Column(Modifier.padding(Spacing.space16), verticalArrangement = Arrangement.spacedBy(Spacing.space12)) {
            BesideOrUnder(
                main = { SensorName(pulse.name) },
                trailing = { battery?.let { BatteryText(it) } },
                gap = Spacing.space12,
            )
            if (bpm != null && !pulse.recording) {
                val zone = heartRateZone(bpm, pulse.maxBpm, LocalRestingHeartRate.current)
                HeartReading(bpm, zone, onWorkoutGround = false)
                HeartZoneBars(zone, onWorkoutGround = false)
            } else {
                Text(
                    stringResource(
                        when {
                            pulse.recording -> Res.string.sensor_sheet_recording
                            pulse.state is LiveHeartRateState.Reading -> Res.string.sensor_sheet_no_contact
                            pulse.state.isSearching -> Res.string.sensor_sheet_looking
                            else -> Res.string.sensor_sheet_no_bluetooth
                        },
                    ),
                    style = IntervalTheme.type.body,
                    color = palette.text,
                )
                if (!pulse.recording && pulse.state == LiveHeartRateState.Disconnected) {
                    SecondaryButton(
                        stringResource(Res.string.sensor_sheet_look_again),
                        onLookAgain,
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        RowDivider()
        LinkRow(
            stringResource(Res.string.sensor_sheet_settings),
            stringResource(Res.string.sensor_sheet_settings_hint),
            onClick = onOpenSettings,
        )
    }
}

/** The sensor's [name] as its maker has it, its model large and the serial that ends it small, read as one. */
@Composable
private fun SensorName(name: String) {
    val palette = IntervalTheme.palette
    val serial = name.substringAfterLast(' ', "").takeIf { it.length >= SERIAL_LENGTH && it.any(Char::isDigit) }
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            serial?.let { name.removeSuffix(it).trim() } ?: name,
            style = IntervalTheme.type.value,
            color = palette.text,
        )
        serial?.let { Text(it, style = IntervalTheme.type.caption, color = palette.textDim) }
    }
}

/** How long a name's last word has to be to be a serial ("1A2B3C4D") and not a model ("H10"). */
private const val SERIAL_LENGTH = 6

/** What is left in the sensor's battery, in the colour of a warning once it is low enough to charge before a class. */
@Composable
private fun BatteryText(battery: Int) {
    val low = battery < LOW_SENSOR_BATTERY
    Text(
        stringResource(if (low) Res.string.sensor_sheet_battery_low else Res.string.sensor_sheet_battery, battery),
        style = IntervalTheme.type.meta,
        color = if (low) IntervalTheme.palette.danger else IntervalTheme.palette.textDim,
    )
}

/** Being looked for: the stream is up and has no connection yet, or lost the one it had. */
private val LiveHeartRateState.isSearching: Boolean
    get() = this == LiveHeartRateState.Connecting || this == LiveHeartRateState.Disconnected

@PreviewFormFactors
@Composable
private fun SensorSheetPreview() {
    IntervalTheme {
        Column(
            Modifier.fillMaxSize().background(IntervalTheme.palette.surface).padding(Spacing.space24),
            verticalArrangement = Arrangement.spacedBy(Spacing.space16),
        ) {
            SensorSheetContent(
                SensorPulse(LiveHeartRateState.Reading(bpm = 142), "Polar Sense 1A2B3C4D"),
                battery = 64,
                onLookAgain = {},
                onOpenSettings = {},
            )
            SensorSheetContent(
                SensorPulse(LiveHeartRateState.Disconnected, "Polar H10 5E6F7A8B"),
                battery = 12,
                onLookAgain = {},
                onOpenSettings = {},
            )
        }
    }
}
