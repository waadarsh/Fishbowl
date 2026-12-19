package com.fishbowl.app.ui

import android.content.Context
import android.os.Build
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import com.fishbowl.app.LiveUpdate

object SettingsViews {
    @JvmStatic
    fun settings(context: Context, home: HomeUi, ui: SettingsUi, actions: SettingsActions): View =
        ComposeView(context).apply {
            setContent { PocketfinTheme(home.dark) { SettingsScreen(ui, actions) } }
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsScreen(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxSize()) {
        Box(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .statusBarsPadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.widthIn(max = Dimens.contentMax).fillMaxWidth().padding(Dimens.l),
                verticalArrangement = Arrangement.spacedBy(Dimens.m),
            ) {
                Text(
                    "Settings",
                    Modifier.padding(vertical = Dimens.s),
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                )
                General(ui, actions)
                Storage(ui, actions)
                ui.drives.forEach { DriveCard(it, ui.syncing, actions) }
                RemoteSection(ui, actions)
                PermissionsSection(ui, actions)
                SecuritySection(ui, actions)
                DiagnosticsCard(actions)
                PlaybackSection(ui, actions)
                MemorySection(ui, actions)
                UpdatesSection(ui, actions)
                BackupSection(ui, actions)
                ImporterSection(ui, actions)
                AboutSection(ui, actions)
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
                    val half = Modifier.weight(1f).heightIn(min = Dimens.button)
                    OutlinedButton(onClick = actions::openGithub, modifier = half) { Text("GitHub") }
                    OutlinedButton(onClick = actions::reportBug, modifier = half) { Text("Report a bug") }
                }
            }
        }
    }
}

/** A card that opens on a tap, telling the activity so it can refresh what is inside. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Section(
    section: SettingsSection,
    title: String,
    subtitle: String,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    reveal: Boolean = false,
    onRevealed: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(reveal) {
        if (reveal) {
            open = true
            actions.sectionOpened(section)
            delay(400) // let the card finish opening before scrolling to it
            place.bringIntoView()
            onRevealed()
        }
    }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    Surface(
        modifier.fillMaxWidth().bringIntoViewRequester(place),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) {
                        open = !open
                        if (open) actions.sectionOpened(section)
                    }
                    .padding(Dimens.l),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                    Secondary(subtitle)
                }
                Icon(Icons.Filled.KeyboardArrowDown, if (open) "Close $title" else "Open $title", Modifier.rotate(turn))
            }
            AnimatedVisibility(open) {
                Column(
                    Modifier.padding(start = Dimens.l, end = Dimens.l, bottom = Dimens.l),
                    verticalArrangement = Arrangement.spacedBy(Dimens.s),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun Secondary(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(top = Dimens.s),
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** A title and explanation with something to act on at the end. */
@Composable
private fun SettingRow(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier,
    )
}

@Composable
private fun SpecRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.m)) {
        Secondary(label, Modifier.weight(1f))
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun General(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        SettingRow("Start on app launch", "Start the Jellyfin server when you open Pocketfin") {
            Switch(checked = ui.autoStart, onCheckedChange = actions::setAutoStart)
        }
        SettingRow("Pocketfin look for Jellyfin", "Themes the Jellyfin pages in this app and in other Jellyfin apps that use your server. Takes effect after a server restart.") {
            Switch(checked = ui.webTheme, onCheckedChange = actions::setWebTheme)
        }
        SettingRow("Quick Settings tile", "Start, stop and check the server from the notification shade") {
            FilledTonalButton(onClick = actions::addQuickSettingsTile) { Text("Add tile") }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun sliceColor(kind: SliceKind): Color = when (kind) {
    SliceKind.RUNTIME -> MaterialTheme.colorScheme.secondary
    SliceKind.DATA -> MaterialTheme.colorScheme.primary
    SliceKind.CACHE -> MaterialTheme.colorScheme.tertiary
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Storage(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(ui.storageTitle, style = MaterialTheme.typography.titleLargeEmphasized)
        Secondary(ui.storageSubtitle)
        if (ui.storage.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().height(Dimens.m).clip(MaterialTheme.shapes.small),
                horizontalArrangement = Arrangement.spacedBy(Dimens.hair),
            ) {
                ui.storage.filter { it.fraction > 0f }.forEach {
                    Box(Modifier.weight(it.fraction).fillMaxHeight().background(sliceColor(it.kind)))
                }
            }
        }
        ui.storage.forEach { slice ->
            val open: (() -> Unit)? = when (slice.kind) {
                SliceKind.DATA -> actions::showDatabaseBreakdown
                SliceKind.CACHE -> actions::showCacheBreakdown
                SliceKind.RUNTIME -> null
            }
            ListItem(
                headlineContent = { Text(slice.title) },
                supportingContent = { Text(slice.detail) },
                leadingContent = {
                    Box(Modifier.size(Dimens.m).clip(MaterialTheme.shapes.small).background(sliceColor(slice.kind)))
                },
                trailingContent = { Text("${slice.size}\n${slice.percent}%") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = if (open != null) Modifier.clickable(onClick = open) else Modifier,
            )
        }
        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
            val half = Modifier.weight(1f)
            FilledTonalButton(onClick = actions::openMediaStorage, modifier = half) { Text("Manage") }
            OutlinedButton(onClick = actions::clearCache, modifier = half) { Text("Clear cache") }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DriveCard(drive: Drive, syncing: Boolean, actions: SettingsActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(drive.name, style = MaterialTheme.typography.titleMediumEmphasized)
        Secondary(drive.path)
        Text(if (drive.readOnly) "Read-only" else "Mounted, read and write", style = MaterialTheme.typography.labelLarge)
        Secondary(drive.stats)
        drive.usedFraction?.let { used -> LinearWavyProgressIndicator(progress = { used }, Modifier.fillMaxWidth()) }
        Secondary("Buffered atomic writes protect FAT and exFAT drives. Safe flush writes everything to the drive.")
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
            val half = Modifier.weight(1f)
            FilledTonalButton(onClick = actions::syncStorage, modifier = half, enabled = !syncing) {
                Text(if (syncing) "Syncing…" else "Safe flush")
            }
            OutlinedButton(onClick = actions::openMediaStorage, modifier = half) { Text("Manage drive") }
        }
    }
}

@Composable
private fun PermissionsSection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Section(
        SettingsSection.PERMISSIONS, "Permissions and background survival",
        "Storage access, battery optimisation, autostart", actions, modifier,
    ) {
        val state = ui.permissions ?: return@Section
        Secondary("What Android needs to allow so streaming is not interrupted.")
        Button(onClick = actions::grantNextPermission, Modifier.fillMaxWidth(), enabled = !state.allGranted) {
            Text(if (state.allGranted) "All permissions granted" else state.nextLabel)
        }
        PermissionRow(
            "All files and media storage", "Lets Jellyfin read movies, music and shows on internal and external drives.",
            if (state.storage) "Granted" else "Required", state.storage, onClick = actions::grantStorage,
        )
        OutlinedButton(onClick = actions::openMediaStorage, Modifier.fillMaxWidth()) {
            Text("Configure media drives and storage")
        }
        PermissionRow(
            "Battery optimisation exemption", "Stops Android pausing or ending the server in the background.",
            if (state.battery) "Exempt" else "Required", state.battery, onClick = actions::grantBattery,
        )
        PermissionRow(
            "Server notification", "Keeps the server's notification, which protects it in the background.",
            if (state.notifications) "Granted" else "Required", state.notifications, onClick = actions::grantNotifications,
        )
        state.liveUpdate?.let { on ->
            val limited = LiveUpdate.limitedByMaker(Build.MANUFACTURER)
            PermissionRow(
                "Live Update",
                if (limited) {
                    "Samsung shows only apps it has approved in the status bar and Now Bar, so the server may not appear there."
                } else {
                    "Shows the server in the status bar and on the lock screen, where the phone allows it."
                },
                when {
                    !on -> "Off"
                    limited -> "Limited"
                    else -> "On"
                },
                if (on && !limited) true else null, onClick = actions::openLiveUpdateSettings,
            )
        }
        PermissionRow(
            "Background survival and autostart", "Open the phone's battery and autostart manager.",
            "Configure", null, onClick = actions::openBackgroundSettings,
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    detail: String,
    state: String,
    granted: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingRow(title, detail, modifier.clickable(onClick = onClick)) {
        Text(
            state,
            style = MaterialTheme.typography.labelLarge,
            color = when (granted) {
                true -> MaterialTheme.colorScheme.tertiary
                false -> MaterialTheme.colorScheme.error
                null -> MaterialTheme.colorScheme.primary
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SecuritySection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Section(
        SettingsSection.SECURITY, "Security and identity",
        "Jellyfin accounts and passwords", actions, modifier,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading("Jellyfin accounts", Modifier.weight(1f))
            TextButton(onClick = actions::refreshAccounts) { Text("Refresh") }
        }
        val accounts = ui.accounts
        if (accounts != null && accounts.isEmpty()) {
            Secondary("No Jellyfin accounts yet. Finish setup in the Jellyfin web page.")
        }
        accounts?.forEach { account ->
            Surface(
                Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.large,
            ) {
                Column(Modifier.padding(Dimens.m), verticalArrangement = Arrangement.spacedBy(Dimens.s)) {
                    Text(account.name, style = MaterialTheme.typography.titleMediumEmphasized)
                    Secondary(
                        (if (account.admin) "Administrator • " else "") +
                            if (account.hasPassword) "Password set" else "No password",
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
                        FilledTonalButton(onClick = { actions.setAccountPassword(account.name) }) { Text("Set password") }
                        TextButton(
                            onClick = { actions.resetAccountPassword(account.name) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("Reset to blank") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiagnosticsCard(actions: SettingsActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text("System and port diagnostics", style = MaterialTheme.typography.titleMediumEmphasized)
        Secondary("Check the server port, processor compatibility and free space.")
        FilledTonalButton(onClick = actions::runDiagnostics, Modifier.fillMaxWidth()) { Text("Run diagnostics") }
    }
}

private fun chipSummary(ui: SettingsUi): String {
    val decoded = ui.videoFormats.filter { it.decode != null }.joinToString { it.name }
    return if (decoded.isEmpty()) "Video and audio conversion" else "Video chip decodes $decoded"
}

@Composable
private fun PlaybackSection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Section(
        SettingsSection.PLAYBACK, "Playback and codecs",
        chipSummary(ui), actions, modifier,
    ) {
        Heading("Video chip on this phone")
        Secondary("Used when a player can't play a video as it is.")
        ui.videoFormats.forEach { format ->
            SpecRow(
                format.name,
                listOfNotNull(
                    format.decode?.let { "Decodes $it" },
                    format.encode?.let { "Encodes $it" },
                ).joinToString("\n").ifEmpty { "Processor only" },
            )
        }
        SpecRow("Audio codecs", "AAC, Opus, FLAC, MP3, AC3")
        SpecRow("Subtitles", "Embedded subtitles (libass)")
        SettingRow(
            "Use phone's video chip",
            "Transcode with less processor use and heat. Falls back to software if the chip cannot handle a video. HEVC output follows this switch after a server restart.",
        ) {
            Switch(checked = ui.videoChip, onCheckedChange = actions::setVideoChip)
        }
        SettingRow("Engine diagnostics", "Benchmark video and audio transcoding") {
            FilledTonalButton(onClick = actions::showBenchmarks) { Text("Benchmarks") }
        }
    }
}

@Composable
private fun RemoteSection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    val remote = ui.remoteAccess
    Section(
        SettingsSection.REMOTE, "Remote access",
        when {
            remote.url != null -> "Tailscale is connected"
            remote.installed -> "Tailscale is not connected"
            else -> "Watch away from home with Tailscale"
        },
        actions, modifier,
    ) {
        if (remote.url != null) {
            SettingRow("Address away from home", remote.url) {
                FilledTonalButton(onClick = actions::copyRemoteAddress) { Text("Copy") }
            }
            Text(
                "On the device you watch from, install Tailscale, sign in to the same account " +
                    "and connect. Then add this address in your Jellyfin player. " +
                    "Keep the server running here.",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Text(
                "Tailscale is a free app that links your own devices privately, with no router " +
                    "setup.\n\n1. Install it on this phone and on each device you watch from.\n" +
                    "2. Sign in to the same account on all of them.\n" +
                    "3. Connect, then come back here for the address.\n\n" +
                    "To stay reachable, turn on Always-on VPN for Tailscale in Android's VPN settings. " +
                    "Android allows one VPN at a time.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Button(onClick = actions::openTailscale, Modifier.fillMaxWidth()) {
            Text(if (remote.installed || remote.url != null) "Open Tailscale" else "Get Tailscale")
        }
    }
}

@Composable
private fun UpdatesSection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Section(
        SettingsSection.UPDATES, "Software updates",
        "Channel: ${if (ui.beta) "Beta" else "Stable"}", actions, modifier,
        reveal = ui.showUpdates, onRevealed = { ui.showUpdates = false },
    ) {
        UpdatePanel(ui, actions)
        Heading("Channel")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(false to "Stable", true to "Beta").forEachIndexed { index, (beta, label) ->
                SegmentedButton(
                    selected = ui.beta == beta,
                    onClick = { actions.setBetaChannel(beta) },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                ) { Text(label) }
            }
        }
        Heading("Server")
        ui.versions.forEach { version ->
            SettingRow(
                version.name,
                "v${version.version} • ${version.notes}",
                if (version.id.equals("jellyfin", ignoreCase = true)) {
                    Modifier.clickable(onClick = actions::showCompatibility)
                } else {
                    Modifier
                },
            ) { Text(version.badge, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun BackupSection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Section(
        SettingsSection.BACKUP, "Backup and restore",
        "Export, import and move your setup", actions, modifier,
    ) {
        Secondary("Save your Pocketfin settings, accounts and server configuration to one file, or restore from one.")
        SpecRow("Backup snapshot", ui.backupStatus)
        SpecRow("Folder", ui.backupFolder)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
            val half = Modifier.weight(1f)
            Button(onClick = actions::exportBackup, modifier = half) { Text("Export backup") }
            OutlinedButton(onClick = actions::restoreBackup, modifier = half) { Text("Restore…") }
        }
        Secondary("Start Jellyfin again from its setup page. Your videos are kept.")
        OutlinedButton(
            onClick = actions::resetJellyfin,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text("Reset Jellyfin…") }
    }
}

@Composable
private fun ImporterSection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Section(
        SettingsSection.IMPORTER, "Movie importer",
        "Sort downloads, match details, detect new files", actions, modifier,
    ) {
        Secondary("Sort downloaded videos into Jellyfin's movie folders, with details matched automatically.")
        Button(onClick = actions::openMovieImporter, Modifier.fillMaxWidth()) { Text("Open movie importer") }
        SettingRow("Detect new downloads", "Alerts you when a download finishes. Never moves files by itself.") {
            Switch(checked = ui.detectDownloads, onCheckedChange = actions::setDetectDownloads)
        }
        SettingRow("Keep screen awake while importing", "Stops the screen timing out while media is moved or copied.") {
            Switch(checked = ui.keepScreenOn, onCheckedChange = actions::setKeepScreenOn)
        }
        SettingRow("Metadata provider (TMDB)", "Optional API key for posters and overviews.") {
            FilledTonalButton(onClick = actions::editTmdbKey) { Text("Key") }
        }
        Secondary(
            "Naming: Movie Title (Year)/Movie Title (Year).ext\n" +
                "If it already exists: keep both. The original is kept.",
        )
    }
}

@Composable
private fun MemorySection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Section(SettingsSection.MEMORY, "Memory profile", ui.memorySummary, actions, modifier) {
        Secondary("Limits how much memory Jellyfin uses. Applies the next time the server starts.")
        MemoryChoice("auto", "Auto", "Limits only phones with less than 4 GB", ui, actions)
        MemoryChoice("ultra_low", "Ultra-low", "For phones with 1 to 2 GB", ui, actions)
        MemoryChoice("low", "Low", "For phones with 3 GB", ui, actions)
        MemoryChoice("balanced", "Balanced", "No limits", ui, actions)
        Secondary("A limit that is too tight can stop Jellyfin while it scans a large library.")
    }
}

@Composable
private fun MemoryChoice(
    key: String,
    title: String,
    detail: String,
    ui: SettingsUi,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    val selected = ui.memoryProfile == key
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        leadingContent = { RadioButton(selected, onClick = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.selectable(selected, role = Role.RadioButton) { actions.setMemoryProfile(key) },
    )
}

@Composable
private fun AboutSection(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    Section(
        SettingsSection.ABOUT, "About Pocketfin",
        "v${ui.appVersion} • Components and licences", actions, modifier,
    ) {
        Secondary("A Jellyfin media server that runs on your phone, with no trackers.")
        SpecRow("Author", "Aadarsh Unni Wilson (waadarsh)")
        SpecRow("Source", "github.com/waadarsh/Pocketfin")
        Heading("Runtime")
        Text(
            ui.runtimeStatus,
            style = MaterialTheme.typography.bodyMedium,
            color = when (ui.runtimeTone) {
                RuntimeTone.OK -> MaterialTheme.colorScheme.tertiary
                RuntimeTone.BUSY -> MaterialTheme.colorScheme.secondary
                RuntimeTone.FAILED -> MaterialTheme.colorScheme.error
            },
        )
        if (ui.retryVisible) {
            Button(onClick = actions::retrySetup, Modifier.fillMaxWidth(), enabled = ui.runtimeIdle) { Text("Retry setup") }
        }
        FilledTonalButton(onClick = actions::viewSetup, Modifier.fillMaxWidth()) { Text("View setup overview and logs") }
        OutlinedButton(onClick = actions::reinstallRuntime, Modifier.fillMaxWidth(), enabled = ui.runtimeIdle) {
            Text("Reinstall runtime")
        }
        OutlinedButton(onClick = actions::addQuickSettingsTile, Modifier.fillMaxWidth()) {
            Text("Add Quick Settings tile")
        }

        Heading("Components")
        SpecRow("Jellyfin server", "v12.4.0 (.NET 10 ARM64)")
        SpecRow(".NET runtime", "v10.0.12 Linux Bionic")
        SpecRow("Transcoder", "FFmpeg 7.1.4-Jellyfin ARM64")
        SpecRow("Processor", "ARM64 (aarch64)")
        SpecRow("Database", "SQLite3 (on this phone)")
        SpecRow("Security", "OpenSSL 3.x")
        SpecRow("Isolation", "Android app sandbox")
        SpecRow("Package", ui.packageName)
        SpecRow("Privacy", "Everything stays on the phone, no trackers")

        Heading("Server version")
        ui.versions.forEach { SpecRow(it.name, "v${it.version}") }

        Heading("Open source licences")
        SpecRow("Pocketfin", "GNU GPL v3.0")
        SpecRow("Fishbowl (original work)", "GNU GPL v3.0")
        SpecRow("Jellyfin server", "GNU GPL v2.0")
        SpecRow("FFmpeg", "LGPL v2.1+ / GPL v2.0+")
        SpecRow(".NET runtime", "MIT")
        SpecRow("Termux", "Apache 2.0")
        SettingRow("Licence text and notices", "Third-party notices and legal disclaimers") {
            FilledTonalButton(onClick = actions::showLicenses) { Text("View") }
        }
    }
}
