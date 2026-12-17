package com.fishbowl.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.termux.R

/** What the update card is showing. */
enum class UpdatePhase { IDLE, CHECKING, DOWNLOADING, VERIFYING, ERROR }

/** A line of the release notes, without its Markdown marks. */
data class NoteLine(val text: String, val heading: Boolean, val bullet: Boolean)

/** Just enough Markdown for our release notes: headings, bullets, bold and code marks. */
fun releaseNoteLines(notes: String): List<NoteLine> = notes.lines().mapNotNull { raw ->
    val line = raw.trim()
    if (line.isEmpty()) return@mapNotNull null
    val heading = line.startsWith("#") || (line.length > 4 && line.startsWith("**") && line.endsWith("**"))
    val bullet = line.startsWith("- ") || line.startsWith("* ")
    val body = if (bullet) line.substring(2) else line.trimStart('#')
    NoteLine(body.replace("**", "").replace("`", "").trim(), heading, bullet)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UpdatePanel(ui: SettingsUi, actions: SettingsActions) {
    val error = ui.updatePhase == UpdatePhase.ERROR
    Surface(
        Modifier.fillMaxWidth(),
        color = if (error) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        shape = MaterialTheme.shapes.largeIncreased,
    ) {
        Column(Modifier.padding(Dimens.l), verticalArrangement = Arrangement.spacedBy(Dimens.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ui.updatePhase == UpdatePhase.CHECKING) {
                    LoadingIndicator(Modifier.size(56.dp))
                } else {
                    Surface(
                        Modifier.size(56.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_fishbowl_logo), null,
                            Modifier.padding(12.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Spacer(Modifier.width(Dimens.m))
                Column(Modifier.weight(1f)) {
                    Text(ui.updateTitle, style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(ui.updateDetail, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (ui.updatePhase == UpdatePhase.DOWNLOADING) {
                LinearWavyProgressIndicator(progress = { ui.updateProgress }, Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${(ui.updateProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                    Text(ui.updateSize, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = actions::cancelUpdate, Modifier.fillMaxWidth()) { Text("Cancel") }
            } else if (ui.updatePhase == UpdatePhase.VERIFYING) {
                LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            }
            ui.updateButton?.let {
                Button(
                    onClick = actions::runUpdateAction,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.button),
                ) { Text(it, style = MaterialTheme.typography.titleMedium) }
            }
            ui.forceDownloadButton?.let {
                FilledTonalButton(onClick = actions::forceDownload, Modifier.fillMaxWidth()) { Text(it) }
            }
        }
    }
    if (ui.updateNotes.isNotBlank()) ReleaseNotes(ui.updateNotes)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReleaseNotes(notes: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        TextButton(onClick = { open = !open }) { Text(if (open) "Hide what's new" else "What's new") }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.s)) {
                releaseNoteLines(notes).forEach { line ->
                    when {
                        line.heading -> Text(line.text, style = MaterialTheme.typography.titleSmallEmphasized)
                        line.bullet -> Row {
                            Text("•", Modifier.width(Dimens.l), style = MaterialTheme.typography.bodyMedium)
                            Text(line.text, style = MaterialTheme.typography.bodyMedium)
                        }
                        else -> Text(line.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
