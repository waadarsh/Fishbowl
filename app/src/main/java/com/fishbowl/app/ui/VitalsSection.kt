package com.fishbowl.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import com.termux.R

/** Phone and server vitals as a two-column grid of tonal cards. Hidden until the first reading. */
@Composable
internal fun VitalsSection(cards: List<VitalCard>, modifier: Modifier = Modifier) {
    if (cards.isEmpty()) return
    Column(modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Dimens.s)) {
        Text(
            "Vitals",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = Dimens.xs, top = Dimens.s),
        )
        cards.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
                pair.forEach { VitalTile(it, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VitalTile(card: VitalCard, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(Dimens.l), verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(Dimens.vitalRing), contentAlignment = Alignment.Center) {
                    val progress = card.progress
                    if (progress != null) {
                        CircularWavyProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(Dimens.vitalRing),
                            color = scheme.primary,
                            trackColor = scheme.surfaceContainerHighest,
                        )
                    } else {
                        Surface(
                            Modifier.size(Dimens.vitalRing),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = scheme.surfaceContainerHighest,
                        ) {}
                    }
                    Icon(
                        painterResource(iconFor(card.id)),
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.vitalGlyph),
                        tint = scheme.primary,
                    )
                }
                Text(
                    card.label,
                    modifier = Modifier.padding(start = Dimens.s),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                card.value,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                card.sub,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun iconFor(id: String): Int = when (id) {
    "battery" -> R.drawable.ic_vital_battery
    "temperature" -> R.drawable.ic_vital_temperature
    "cpu" -> R.drawable.ic_vital_cpu
    "memory" -> R.drawable.ic_vital_memory
    "storage" -> R.drawable.ic_vital_storage
    "network" -> R.drawable.ic_vital_network
    "streams" -> R.drawable.ic_vital_streams
    else -> R.drawable.ic_vital_chip
}
