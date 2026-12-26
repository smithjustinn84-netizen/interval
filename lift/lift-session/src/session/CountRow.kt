package dev.justinsmith.lift.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.lift.ui.Stepper

/** A count from 1 to [max] on its [label]'s own row. */
@Composable
internal fun CountStepper(label: String, value: Int, fewer: String, more: String, max: Int, onStep: (Int) -> Unit) {
    CountRow(label, value.toString(), fewer, more, canLower = value > 1, canRaise = value < max, onStep = onStep)
}

/** [label], then its [value], large, beside the − and + that change it and repeat while held. */
@Suppress("detekt.LongParameterList") // The label, and all that a Stepper takes.
@Composable
internal fun CountRow(
    label: String,
    value: String,
    fewer: String,
    more: String,
    canLower: Boolean,
    canRaise: Boolean,
    onStep: (Int) -> Unit,
) {
    Row(
        // In line with the labels over the sheet's other choices, which stand a little in.
        Modifier.fillMaxWidth().padding(start = Spacing.space4, top = Spacing.space8, bottom = Spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        Text(
            label,
            style = IntervalTheme.type.label,
            color = IntervalTheme.palette.textDim,
            modifier = Modifier.weight(1f),
        )
        Stepper(
            value,
            fewer,
            more,
            canLower,
            canRaise,
            onStep,
            Modifier.weight(COUNT_SHARE),
            compact = true,
            atEnd = true,
        )
    }
}

/** The stepper's share of its row, beside a label's one. */
private const val COUNT_SHARE = 2f
