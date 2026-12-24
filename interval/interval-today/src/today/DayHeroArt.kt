package dev.justinsmith.interval.today

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.today.resources.Res
import dev.justinsmith.interval.today.resources.today_art_bjj
import dev.justinsmith.interval.today.resources.today_art_climbing
import dev.justinsmith.interval.today.resources.today_art_conditioning
import dev.justinsmith.interval.today.resources.today_art_done
import dev.justinsmith.interval.today.resources.today_art_empty
import dev.justinsmith.interval.today.resources.today_art_mobility
import dev.justinsmith.interval.today.resources.today_art_rest
import dev.justinsmith.interval.today.resources.today_art_running
import dev.justinsmith.interval.today.resources.today_art_sport
import dev.justinsmith.interval.today.resources.today_art_strength
import dev.justinsmith.interval.ui.IntervalSizes
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.StudioHeroPlate
import dev.justinsmith.interval.ui.StudioTitlePlate
import org.jetbrains.compose.resources.DrawableResource

/**
 * The studio editorial header plate shown at the top of Today's primary card, one per training mood or state.
 * The photograph is decoration; the words on it are the day's own.
 */
internal enum class DayArt {
    Strength,
    Conditioning,
    Mobility,
    Bjj,
    Climbing,
    Running,
    Sport,
    Rest,
    Done,
    Empty,
}

/** Which editorial plate fits this [DayKind]: each sport has its own, with [DayArt.Sport] for custom sports. */
internal val DayKind.art: DayArt
    get() = when (this) {
        DayKind.Strength -> DayArt.Strength

        DayKind.Conditioning -> DayArt.Conditioning

        DayKind.Mobility -> DayArt.Mobility

        DayKind.Rest -> DayArt.Rest

        DayKind.Done -> DayArt.Done

        is DayKind.SportDay -> when (sport) {
            Sport.Bjj -> DayArt.Bjj
            Sport.Climbing -> DayArt.Climbing
            Sport.Running -> DayArt.Running
            is Sport.Custom -> DayArt.Sport
        }
    }

/**
 * The studio plate at the top of Today's primary card, saying what the day comes to: [title], over a [detail] where
 * there is more to it. A plate with nothing to say is the photograph alone.
 */
@Composable
internal fun DayHeroBand(
    art: DayArt,
    tone: Color,
    title: String?,
    modifier: Modifier = Modifier,
    detail: String? = null,
    style: TextStyle = IntervalTheme.type.value,
) {
    if (title == null) {
        StudioHeroPlate(art.drawable, tone, IntervalSizes.todayArtHeight, modifier)
    } else {
        StudioTitlePlate(
            art.drawable,
            title,
            tone,
            IntervalSizes.todayArtHeight,
            modifier,
            detail = detail,
            style = style,
        )
    }
}

private val DayArt.drawable: DrawableResource
    get() = when (this) {
        DayArt.Strength -> Res.drawable.today_art_strength
        DayArt.Conditioning -> Res.drawable.today_art_conditioning
        DayArt.Mobility -> Res.drawable.today_art_mobility
        DayArt.Bjj -> Res.drawable.today_art_bjj
        DayArt.Climbing -> Res.drawable.today_art_climbing
        DayArt.Running -> Res.drawable.today_art_running
        DayArt.Sport -> Res.drawable.today_art_sport
        DayArt.Rest -> Res.drawable.today_art_rest
        DayArt.Done -> Res.drawable.today_art_done
        DayArt.Empty -> Res.drawable.today_art_empty
    }
