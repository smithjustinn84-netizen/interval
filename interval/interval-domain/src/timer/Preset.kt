package dev.justinsmith.interval.timer

/**
 * A named configuration. Built-ins ship with the app; custom ones are saved by the user and carry the
 * [id] they are stored under. [alternateHands] has every work after the first called with "Switch hands", for a
 * bell worked one hand at a time; it is how the preset is spoken, not its shape, so it never decides [matching].
 */
data class Preset(
    val name: String,
    val config: IntervalConfig,
    val id: Long? = null,
    val alternateHands: Boolean = false,
) {
    /** One of the user's own, which can be edited and deleted; built-ins have no [id]. */
    val custom: Boolean get() = id != null

    companion object {
        /** The longest name a preset can be saved under. */
        const val MAX_NAME_LENGTH = 24
    }
}

/**
 * The preset [config] counts as, if any: the first of the user's own with its shape, else the first
 * built-in. One rule, so the Timer, the summary, History and the Presets list all name the same one,
 * and only one card on the list says it is on the Timer.
 */
fun List<Preset>.matching(config: IntervalConfig): Preset? {
    val same = filter { it.config.sameShape(config) }
    return same.firstOrNull { it.custom } ?: same.firstOrNull()
}

/** Whether a workout of [config] switches hands each work: the flag of the preset it counts as ([matching]). */
fun List<Preset>.alternateHands(config: IntervalConfig): Boolean = matching(config)?.alternateHands == true

/**
 * Whether a finished workout of [config] is asked about how many snatches a set it held: kettlebell intervals that
 * switch hands, 15:15 MVO2 or one of the user's own with the switch on, which Lift counts as snatches. Never one
 * with a time cap: its work is one interval, not a set a work, so Lift could not read it as sets.
 */
fun List<Preset>.asksSnatches(config: IntervalConfig): Boolean =
    config.activity == Activity.Kettlebell && !config.hasCap && alternateHands(config)

/**
 * The name a preset gets when the user gives it none: its shape, "40/20 ×6", with a whole number of
 * minutes as "1m", a ladder's first and last work, "20→60/10 ×5" ("1m→3m" when both are whole minutes), and
 * its sets when it has more than one, "20/10 ×8, 4 sets"; a time cap its minutes, "20m cap"; a sequence its blocks
 * one after another, "20/10 ×8, then 1m/30 ×5". A stored name rather than a label, so it is built here, like a clock
 * string.
 */
fun IntervalConfig.defaultPresetName(): String = blocks.joinToString(", then ") { it.name() }

private fun Block.name(): String {
    if (capped) return "${nameLabel(workSeconds)} cap"
    val work = if (isLadder) ladderLabel(workSeconds, workOf(rounds)) else nameLabel(workSeconds)
    val rounds = "$work/${nameLabel(restSeconds)} ×$rounds"
    return if (sets > 1) "$rounds, $sets sets" else rounds
}

/** A ladder's ends, "20→60", in minutes only when both are whole minutes ("1m→3m"), so the two read alike. */
private fun ladderLabel(first: Int, last: Int): String {
    val minutes = shortDuration(first) is ShortDuration.Minutes && shortDuration(last) is ShortDuration.Minutes
    return if (minutes) "${nameLabel(first)}→${nameLabel(last)}" else "$first→$last"
}

private fun nameLabel(seconds: Int): String = when (val duration = shortDuration(seconds)) {
    is ShortDuration.Seconds -> duration.seconds.toString()
    is ShortDuration.Minutes -> "${duration.minutes}m"
}

/**
 * The name this preset is stored under beside [presets]: its own trimmed, a blank one becoming its shape's
 * ("40/20 ×6"), and one another preset has numbered ("Tabata 2"). The preset its [Preset.id] names is not
 * "another": keeping its own name is no clash. One rule for the editor's hint and the stored name.
 */
fun Preset.storedName(presets: List<Preset>): String {
    val wanted = name.trim().ifEmpty { config.defaultPresetName() }.take(Preset.MAX_NAME_LENGTH)
    val taken = presets.filterNot { id != null && it.id == id }.map { it.name }
    return uniquePresetName(wanted, taken)
}

/**
 * [name] as it can be stored beside [taken]: itself when no other preset has it, else with " 2", " 3"…
 * appended, the name cut to keep the whole within [Preset.MAX_NAME_LENGTH].
 */
fun uniquePresetName(name: String, taken: Collection<String>): String {
    if (name !in taken) return name
    return generateSequence(2) { it + 1 }
        .map { number ->
            val suffix = " $number"
            name.take(Preset.MAX_NAME_LENGTH - suffix.length).trimEnd() + suffix
        }
        .first { it !in taken }
}

/**
 * [preset]'s work, rest and rounds as they go onto the Timer over [current]: the get-ready countdown stays
 * the user's own setting, and so does the activity unless the preset names one ([Activity.General] is no
 * particular activity) or it was sparring, which only a preset that says so is.
 */
fun IntervalConfig.withPreset(preset: Preset): IntervalConfig {
    // Sparring is never carried over to a preset that names nothing: it would ring its bell and log a class.
    val kept = activity.takeUnless { it == Activity.Grappling } ?: Activity.General
    val activity = preset.config.activity.takeUnless { it == Activity.General } ?: kept
    return preset.config.copy(prepSeconds = prepSeconds, activity = activity)
}

/**
 * 15 seconds of snatches and 15 of rest, 40 times, a hand at a time: the kettlebell's VO2 max intervals, which Set
 * up plans beside a grappler's program.
 */
val snatchIntervals: Preset = Preset(
    "15:15 MVO2",
    IntervalConfig(prepSeconds = 10, workSeconds = 15, restSeconds = 15, rounds = 40, activity = Activity.Kettlebell),
    alternateHands = true,
)

/** Five five-minute rounds with a minute between, run as sparring ([isSparring]): [SparringSetup]'s own start. */
val matRoundsIntervals: Preset = Preset("Mat rounds", SparringSetup().config)

/** Classic 20s on / 10s off × 8 Tabata intervals. */
val tabataIntervals: Preset =
    Preset("Tabata", IntervalConfig(prepSeconds = 10, workSeconds = 20, restSeconds = 10, rounds = 8))

/** Ten 30s/30s work-rest intervals. */
val hiitIntervals: Preset =
    Preset("HIIT 30/30", IntervalConfig(prepSeconds = 10, workSeconds = 30, restSeconds = 30, rounds = 10))

/** Six 10s hangs with 50s rest for climbers. */
val hangboardIntervals: Preset = Preset(
    "Hangboard",
    IntervalConfig(prepSeconds = 10, workSeconds = 10, restSeconds = 50, rounds = 6, activity = Activity.Climbing),
)

/** Twelve 45s on / 15s off intervals. */
val longEffortsIntervals: Preset =
    Preset("Long efforts", IntervalConfig(prepSeconds = 5, workSeconds = 45, restSeconds = 15, rounds = 12))

/** As many rounds as you can in twenty minutes: a circuit of the user's own, each round tapped as it is done. */
val twentyMinuteCapIntervals: Preset = Preset(
    "20-minute cap",
    IntervalConfig(prepSeconds = 10, workSeconds = 1200, restSeconds = 0, rounds = 1, capped = true),
)

/** What a preset is for, which Train's Conditioning groups the built-ins by, in its order. */
enum class PresetPurpose {
    /** Nothing but a timer: anywhere, with anything. */
    Anywhere,

    /** With a kettlebell. */
    Bell,

    /** For the mat or the wall: rounds of rolling, a hangboard. */
    MatAndWall,
}

/** What [this] is for, by what it is done with. */
val Preset.purpose: PresetPurpose
    get() = when {
        config.activity == Activity.Kettlebell -> PresetPurpose.Bell
        config.activity == Activity.Climbing || config.isSparring -> PresetPurpose.MatAndWall
        else -> PresetPurpose.Anywhere
    }

/**
 * The presets the app ships with. Their names are stored names, like a user's own or
 * [defaultPresetName]'s, not labels, so they are data here rather than strings.xml text.
 */
val builtInPresets: List<Preset> = listOf(
    tabataIntervals,
    hiitIntervals,
    hangboardIntervals,
    longEffortsIntervals,
    snatchIntervals,
    matRoundsIntervals,
    // Ten swings at the top of each minute for ten: hard enough, with most of every minute to recover.
    Preset(
        "Swings on the minute",
        IntervalConfig(
            prepSeconds = 10,
            workSeconds = 20,
            restSeconds = 40,
            rounds = 10,
            activity = Activity.Kettlebell,
        ),
    ),
    twentyMinuteCapIntervals,
)
