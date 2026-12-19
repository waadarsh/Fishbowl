package com.fishbowl.app.ui

import androidx.compose.ui.unit.dp

/** The only place raw sizes are written down. Everything else in the Compose screens uses these. */
internal object Dimens {
    val hair = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp

    val logo = 40.dp
    val icon = 20.dp
    val statusBadge = 56.dp
    val statusGlyph = 28.dp
    val primaryButton = 72.dp
    val button = 56.dp
    val vitalRing = 40.dp
    val vitalGlyph = 20.dp
    val contentMax = 640.dp

    /** How far from the end the log may be and still follow new lines. */
    val followSlack = 140.dp
}
