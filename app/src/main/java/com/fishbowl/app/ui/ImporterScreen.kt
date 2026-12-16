package com.fishbowl.app.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView

object ImporterViews {
    @JvmStatic
    fun importer(context: Context, ui: ImporterUi, actions: ImporterActions): View =
        ComposeView(context).apply {
            setContent { PocketfinTheme(systemIsDark()) { ImporterScreen(ui, actions) } }
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImporterScreen(ui: ImporterUi, actions: ImporterActions, modifier: Modifier = Modifier) {
    ScrollingScreen(modifier) {
        ScreenHeader("Movie importer", "Films and TV series", actions::close)
        SectionCard {
            Button(actions::chooseVideo, Modifier.fillMaxWidth()) { Text("Choose a video") }
            FilledTonalButton(actions::scanDownloads, Modifier.fillMaxWidth()) { Text("Scan Downloads") }
            Muted("Movies go to ${ui.moviesDir}")
            Muted("TV series go to ${ui.tvDir}")
        }
        SectionCard {
            Toggle(
                "Detect new downloads", "Tells you when a browser download finishes. Never moves files by itself.",
                ui.detect, actions::setDetect,
            )
            Toggle(
                "Keep screen on while importing", "Stops the phone sleeping during long transfers.",
                ui.keepScreenOn, actions::setKeepScreenOn,
            )
        }
        Text("Found in Downloads", style = MaterialTheme.typography.titleMediumEmphasized)
        if (ui.found.isEmpty()) Muted(ui.scanMessage)
        ui.found.forEach { Found(it, actions) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recent imports", Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized)
            TextButton(actions::clearHistory) { Text("Clear") }
        }
        if (ui.history.isEmpty()) Muted("No imports yet.")
        ui.history.forEach { History(it) }
    }
}

@Composable
private fun Toggle(
    title: String,
    detail: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        trailingContent = { Switch(checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Found(item: ScanItem, actions: ImporterActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(item.name, style = MaterialTheme.typography.titleSmallEmphasized)
        Text(
            if (item.isTv) "TV series" else "Movie",
            color = toneColor(if (item.isTv) Tone.ACCENT else Tone.GOOD),
            style = MaterialTheme.typography.labelLarge,
        )
        Muted(item.details)
        Muted("From: ${item.from}")
        Muted("To: ${item.to}")
        Button({ actions.review(item.key) }, Modifier.fillMaxWidth()) { Text("Review and import") }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun History(entry: ImportEntry, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(entry.title, style = MaterialTheme.typography.titleSmallEmphasized)
        Text(
            "${entry.operation} • ${entry.status}",
            color = toneColor(entry.tone),
            style = MaterialTheme.typography.labelLarge,
        )
        entry.from?.let { Muted("From: $it") }
        Muted("To: ${entry.to}")
        entry.error?.let {
            Text("Error: $it", color = toneColor(Tone.BAD), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
