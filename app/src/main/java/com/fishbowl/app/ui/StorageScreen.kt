package com.fishbowl.app.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontFamily

object StorageViews {
    @JvmStatic
    fun storage(context: Context, ui: StorageUi, actions: StorageActions): View =
        ComposeView(context).apply {
            setContent { PocketfinTheme(systemIsDark()) { StorageScreen(ui, actions) } }
        }
}

/** Back button, title and a line under it, for the screens opened on top of the main one. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ScreenHeader(title: String, subtitle: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        TextButton(onBack) { Text("‹ Back") }
        Text(title, style = MaterialTheme.typography.headlineMediumEmphasized)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A scrolling screen of cards, clear of the system bars and keyboard. */
@Composable
internal fun ScrollingScreen(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxSize()) {
        Box(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.widthIn(max = Dimens.contentMax).fillMaxWidth().padding(Dimens.l),
                verticalArrangement = Arrangement.spacedBy(Dimens.m),
            ) { content() }
        }
    }
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StorageScreen(ui: StorageUi, actions: StorageActions, modifier: Modifier = Modifier) {
    ScrollingScreen(modifier) {
        ScreenHeader("Media storage", "Drives and library folders", actions::close)
        AccessCard(ui.hasPermission, actions)
        ActivePath(ui, actions)
        Text("Connected drives", style = MaterialTheme.typography.titleMediumEmphasized)
        ui.drives.forEach { Drive(it, actions) }
        Text("Saved media paths", style = MaterialTheme.typography.titleMediumEmphasized)
        if (ui.saved.isEmpty()) Muted("No saved folders yet. Tap a folder or browse above.")
        ui.saved.forEach { Saved(it, actions) }
        SectionCard {
            Text("Add it in Jellyfin", style = MaterialTheme.typography.titleMediumEmphasized)
            Muted(
                "1. Tap Copy path above.\n" +
                    "2. In Jellyfin, open Dashboard, Libraries, Add media library.\n" +
                    "3. Paste the path into the Folder field and tap OK.",
            )
        }
    }
}

@Composable
private fun AccessCard(granted: Boolean, actions: StorageActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        if (granted) {
            Text("All-files access granted", color = toneColor(Tone.GOOD), style = MaterialTheme.typography.titleSmall)
        } else {
            Text("Storage access restricted", color = toneColor(Tone.WARNING), style = MaterialTheme.typography.titleMedium)
            Muted("Grant all-files access so Jellyfin can index movies and music on internal and external drives.")
            Button(actions::grantAccess, Modifier.fillMaxWidth()) { Text("Grant all-files access") }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActivePath(ui: StorageUi, actions: StorageActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Active media path", Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized)
            TextButton(actions::enterPath) { Text("Enter path") }
        }
        SelectionContainer {
            Text(ui.activePath, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace))
        }
        Text(ui.activeStatus, color = toneColor(ui.activeTone), style = MaterialTheme.typography.bodyMedium)
        Button(actions::copyActivePath, Modifier.fillMaxWidth()) {
            Text(if (ui.copied) "Copied" else "Copy path for Jellyfin")
        }
        FilledTonalButton(actions::openWebUi, Modifier.fillMaxWidth()) { Text("Open web page") }
        OutlinedButton(actions::purgeOrphans, Modifier.fillMaxWidth()) { Text("Purge orphan movie folders") }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Drive(drive: StorageDrive, actions: StorageActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(drive.name, style = MaterialTheme.typography.titleMediumEmphasized)
        Text(
            "${drive.type} • ${if (drive.inUse) "In use" else "Mounted"}",
            color = toneColor(if (drive.inUse) Tone.GOOD else Tone.MUTED),
            style = MaterialTheme.typography.labelLarge,
        )
        Muted(drive.path)
        drive.capacity?.let {
            Muted(it)
            LinearWavyProgressIndicator(progress = { drive.usedFraction }, Modifier.fillMaxWidth())
        }
        if (drive.folders.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
                drive.folders.forEach { folder ->
                    FilterChip(
                        selected = folder.selected,
                        onClick = { actions.selectPath(folder.path) },
                        label = { Text(folder.label) },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
            FilledTonalButton(actions::browseFolder, Modifier.weight(1f)) { Text("Browse") }
            OutlinedButton({ actions.selectPath(drive.path) }, Modifier.weight(1f)) { Text("Use drive root") }
        }
    }
}

@Composable
private fun Saved(saved: SavedPath, actions: StorageActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(saved.path, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
        Text(saved.status, color = toneColor(saved.tone), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
            FilledTonalButton({ actions.selectPath(saved.path) }) { Text("Use") }
            TextButton({ actions.removeSaved(saved.path) }) { Text("Remove") }
        }
    }
}
