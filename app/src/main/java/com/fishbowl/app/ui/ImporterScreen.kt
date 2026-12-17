package com.fishbowl.app.ui

import android.content.Context
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType

object ImporterViews {
    @JvmStatic
    fun importer(context: Context, ui: ImporterUi, actions: ImporterActions): View =
        ComposeView(context).apply {
            setContent { PocketfinTheme(systemIsDark()) { ImporterScreen(ui, actions) } }
        }
}

@Composable
private fun ImporterScreen(ui: ImporterUi, actions: ImporterActions, modifier: Modifier = Modifier) {
    ScrollingScreen(modifier) {
        // Elsewhere back leaves the screen, which Android does itself and can preview
        BackHandler(ui.page == ImportPage.RESULTS || ui.page == ImportPage.REVIEW || ui.page == ImportPage.DONE) {
            actions.back()
        }
        when (ui.page) {
            ImportPage.SOURCE -> SourcePage(ui, actions)
            ImportPage.RESULTS -> ResultsPage(ui, actions)
            ImportPage.REVIEW -> ReviewPage(ui, actions)
            ImportPage.IMPORTING -> ImportingPage(ui, actions)
            ImportPage.DONE -> DonePage(ui, actions)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SourcePage(ui: ImporterUi, actions: ImporterActions) {
    var options by rememberSaveable { mutableStateOf(false) }
    ScreenHeader("Import media", "Movies and TV series", actions::close)
    SectionCard {
        Button(actions::scanDownloads, Modifier.fillMaxWidth()) { Text("Look in Downloads") }
        FilledTonalButton(actions::chooseFolder, Modifier.fillMaxWidth()) { Text("Choose a folder") }
        OutlinedButton(actions::chooseFiles, Modifier.fillMaxWidth()) { Text("Choose files") }
    }
    TextButton({ options = !options }) { Text(if (options) "Hide options" else "Options") }
    if (options) {
        SectionCard {
            Toggle(
                "Detect new downloads", "Tells you when a browser download finishes. Never moves files by itself.",
                ui.detect, actions::setDetect,
            )
            Toggle(
                "Keep screen on while importing", "Stops the phone sleeping during long transfers.",
                ui.keepScreenOn, actions::setKeepScreenOn,
            )
            Muted("Movies go to ${ui.moviesDir}")
            Muted("TV series go to ${ui.tvDir}")
        }
    }
    if (ui.history.isNotEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recent imports", Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized)
            TextButton(actions::clearHistory) { Text("Clear") }
        }
        ui.history.forEach { History(it) }
    }
}

@Composable
private fun ResultsPage(ui: ImporterUi, actions: ImporterActions, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.m)) {
        ScreenHeader("Choose what to import", ui.sourceName, actions::back)
        if (ui.searching) Muted("Looking for videos…")
        if (ui.resultNote.isNotEmpty()) Muted(ui.resultNote)
        if (ui.groups.isEmpty()) return@Column
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ui.selection, Modifier.weight(1f))
            TextButton({ actions.setAllChecked(true) }) { Text("Select all") }
            TextButton({ actions.setAllChecked(false) }) { Text("None") }
        }
        Button(actions::review, Modifier.fillMaxWidth(), enabled = ui.selectedCount > 0) { Text("Continue") }
        ui.groups.forEach { Group(it, actions) }
        if (ui.groups.size > 1 || ui.groups.first().expanded) {
            Button(actions::review, Modifier.fillMaxWidth(), enabled = ui.selectedCount > 0) { Text("Continue") }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Group(group: ResultGroup, actions: ImporterActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TriStateCheckbox(
                state = when (group.ticked) {
                    Ticked.ALL -> ToggleableState.On
                    Ticked.SOME -> ToggleableState.Indeterminate
                    Ticked.NONE -> ToggleableState.Off
                },
                onClick = { actions.setGroupChecked(group.id, group.ticked != Ticked.ALL) },
            )
            Column(Modifier.weight(1f).clickable { actions.toggleGroup(group.id) }) {
                Text(group.title, style = MaterialTheme.typography.titleMediumEmphasized)
                Muted(group.detail)
            }
            TextButton({ actions.toggleGroup(group.id) }) { Text(if (group.expanded) "Hide" else "Show") }
        }
        if (group.expanded) group.rows.forEach { ResultLine(it, actions) }
    }
}

@Composable
private fun ResultLine(row: ResultRow, actions: ImporterActions, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(row.checked, onCheckedChange = { actions.setChecked(row.key, it) })
            Column(Modifier.weight(1f).clickable { actions.toggleRow(row.key) }) {
                Text(row.label)
                Muted(row.detail)
            }
        }
        if (row.open) {
            Muted("From: ${row.from}")
            Muted("To: ${row.to}")
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReviewPage(ui: ImporterUi, actions: ImporterActions) {
    ScreenHeader("Check the names", ui.selection, actions::back)
    ui.review.forEach { Review(it, actions) }
    SectionCard {
        Text("How to import", style = MaterialTheme.typography.titleMediumEmphasized)
        Choice(listOf("Copy", "Move"), if (ui.move) 1 else 0) { actions.setMove(it == 1) }
        Muted(if (ui.move) "Each original is deleted after its copy is verified." else "Your original files stay where they are.")
        Text("If a file is already there", style = MaterialTheme.typography.labelLarge)
        Choice(listOf("Skip", "Keep both", "Replace"), ui.conflict, actions::setConflict)
        Text(
            ui.spaceLine,
            color = if (ui.spaceShort) toneColor(Tone.BAD) else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Button(actions::startImport, Modifier.fillMaxWidth(), enabled = !ui.spaceShort) {
        val count = if (ui.selectedCount == 1) "1 file" else "${ui.selectedCount} files"
        Text("${if (ui.move) "Move" else "Copy"} $count")
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Review(entry: ReviewEntry, actions: ImporterActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(if (entry.isTv) "TV series" else "Movie", style = MaterialTheme.typography.labelLarge)
        Muted(entry.detail)
        if (entry.single) Choice(listOf("Movie", "TV series"), if (entry.isTv) 1 else 0) { actions.setIsTv(entry.id, it == 1) }
        Field(entry.id, if (entry.isTv) "Series name" else "Title", entry.name) { actions.setName(entry.id, it) }
        Field(entry.id, "Year (optional)", entry.year, number = true) { actions.setYear(entry.id, it) }
        if (entry.single && entry.isTv) {
            Field(entry.id, "Season", entry.season, number = true) { actions.setSeason(entry.id, it) }
            Field(entry.id, "Episode", entry.episode, number = true) { actions.setEpisode(entry.id, it) }
        }
        Muted(entry.example)
    }
}

/** A text box that keeps what is typed; [onChange] passes each change on. */
@Composable
private fun Field(id: String, label: String, initial: String, number: Boolean = false, onChange: (String) -> Unit) {
    var value by rememberSaveable(id, label) { mutableStateOf(initial) }
    OutlinedTextField(
        value,
        {
            value = it
            onChange(it)
        },
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
    )
}

@Composable
private fun Choice(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { index, label ->
            SegmentedButton(
                selected = index == selected,
                onClick = { onSelect(index) },
                shape = SegmentedButtonDefaults.itemShape(index, labels.size),
            ) { Text(label) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImportingPage(ui: ImporterUi, actions: ImporterActions) {
    ScreenHeader("Importing", ui.progressTitle, actions::back)
    SectionCard {
        LinearWavyProgressIndicator(progress = { ui.percent / 100f }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(ui.progressTitle)
            Text("${ui.percent}%")
        }
        Muted(ui.progressDetail)
        OutlinedButton(actions::cancelImport, Modifier.fillMaxWidth(), enabled = !ui.cancelling) {
            Text(if (ui.cancelling) "Cancelling…" else "Cancel")
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DonePage(ui: ImporterUi, actions: ImporterActions) {
    ScreenHeader("Import finished", ui.summaryTitle, actions::done)
    if (ui.summaryLines.isNotEmpty()) {
        SectionCard { ui.summaryLines.forEach { Muted(it) } }
    }
    Button(actions::done, Modifier.fillMaxWidth()) { Text("Done") }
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
private fun History(entry: ImportEntry, modifier: Modifier = Modifier) {
    var open by rememberSaveable(entry.to) { mutableStateOf(false) }
    SectionCard(modifier.clickable { open = !open }) {
        Text(entry.title, style = MaterialTheme.typography.titleSmallEmphasized)
        Text(
            "${entry.operation} • ${entry.status}",
            color = toneColor(entry.tone),
            style = MaterialTheme.typography.labelLarge,
        )
        if (open) {
            entry.from?.let { Muted("From: $it") }
            Muted("To: ${entry.to}")
        }
        entry.error?.let {
            Text("Error: $it", color = toneColor(Tone.BAD), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
