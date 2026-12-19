package com.fishbowl.app.ui

import android.content.Context
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import com.termux.R

/** Entry points for the Java activity. */
object HomeViews {
    @JvmStatic
    fun home(context: Context, ui: HomeUi, actions: HomeActions): View = ComposeView(context).apply {
        setContent { PocketfinTheme(ui.dark) { HomeScreen(ui, actions) } }
    }

    @JvmStatic
    fun navigationBar(context: Context, ui: HomeUi, actions: HomeActions): View = ComposeView(context).apply {
        setContent { PocketfinTheme(ui.dark) { PocketfinNavBar(ui, actions) } }
    }
}

@Composable
private fun PocketfinNavBar(ui: HomeUi, actions: HomeActions, modifier: Modifier = Modifier) {
    if (!ui.navVisible) return
    val items = listOf(
        Triple(0, R.drawable.ic_home, "Home"),
        Triple(2, R.drawable.ic_activity, "Activity"),
        Triple(3, R.drawable.ic_settings, "Settings"),
    )
    NavigationBar(modifier) {
        items.forEach { (tab, icon, label) ->
            NavigationBarItem(
                selected = ui.tab == tab,
                onClick = { actions.selectTab(tab) },
                icon = { Icon(painterResource(icon), contentDescription = null, Modifier.size(Dimens.icon)) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun HomeScreen(ui: HomeUi, actions: HomeActions, modifier: Modifier = Modifier) {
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
                Header(ui.version)
                ui.passwordReset?.let { PasswordResetCard(it, actions) }
                StatusCard(ui)
                ui.startup?.let { StartupCard(it) }
                ui.error?.let { ErrorCard(it, actions) }
                ServerButtons(ui, actions)
                VitalsSection(ui.vitals)
                ConnectCard(ui, actions)
                Tools(actions)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Header(version: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(vertical = Dimens.s), verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.ic_fishbowl_logo),
            contentDescription = null,
            modifier = Modifier.size(Dimens.logo),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
        )
        Column(Modifier.padding(start = Dimens.m)) {
            Text("Pocketfin", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                version,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusCard(ui: HomeUi, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        when (ui.status) {
            ServerStatus.RUNNING -> scheme.primaryContainer
            ServerStatus.STARTING, ServerStatus.STOPPING -> scheme.secondaryContainer
            ServerStatus.FAILED -> scheme.errorContainer
            ServerStatus.STOPPED -> scheme.surfaceContainerHigh
        },
        label = "status",
    )
    Surface(
        modifier.fillMaxWidth(),
        color = container,
        contentColor = when (ui.status) {
            ServerStatus.RUNNING -> scheme.onPrimaryContainer
            ServerStatus.STARTING, ServerStatus.STOPPING -> scheme.onSecondaryContainer
            ServerStatus.FAILED -> scheme.onErrorContainer
            ServerStatus.STOPPED -> scheme.onSurface
        },
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(Modifier.padding(Dimens.xl), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(ui.status, label = "badge") { status ->
                when (status) {
                    ServerStatus.STARTING, ServerStatus.STOPPING ->
                        LoadingIndicator(Modifier.size(Dimens.statusBadge))
                    ServerStatus.RUNNING -> Badge(
                        MaterialShapes.Cookie9Sided.toShape(), scheme.tertiaryContainer,
                        scheme.onTertiaryContainer, Icons.Filled.CheckCircle,
                    )
                    ServerStatus.FAILED -> Badge(
                        MaterialShapes.SoftBurst.toShape(), scheme.error, scheme.onError, Icons.Filled.Warning,
                    )
                    ServerStatus.STOPPED -> Badge(
                        MaterialShapes.Circle.toShape(), scheme.surfaceContainerHighest,
                        scheme.onSurfaceVariant, Icons.Filled.PlayArrow,
                    )
                }
            }
            Column(Modifier.padding(start = Dimens.l)) {
                Text(ui.statusTitle, style = MaterialTheme.typography.headlineSmallEmphasized)
                Text(
                    if (ui.status == ServerStatus.RUNNING && ui.uptime.isNotEmpty()) "Up ${ui.uptime}"
                    else "Jellyfin on this phone",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Badge(shape: Shape, color: Color, content: Color, icon: ImageVector, modifier: Modifier = Modifier) {
    Surface(modifier.size(Dimens.statusBadge), shape = shape, color = color, contentColor = content) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, Modifier.size(Dimens.statusGlyph))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerButtons(ui: HomeUi, actions: HomeActions, modifier: Modifier = Modifier) {
    Column(modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Dimens.s)) {
        val big = Modifier.fillMaxWidth().heightIn(min = Dimens.primaryButton)
        if (ui.openVisible) {
            Button(onClick = actions::openJellyfin, shapes = ButtonDefaults.shapes(), modifier = big, enabled = ui.openReady) {
                Text(
                    if (ui.openReady) "Open Jellyfin" else "Starting web page…",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            }
        } else {
            Button(onClick = actions::startServer, shapes = ButtonDefaults.shapes(), modifier = big, enabled = ui.startEnabled) {
                Text(ui.startLabel, style = MaterialTheme.typography.titleLargeEmphasized)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
            val half = Modifier.weight(1f).heightIn(min = Dimens.button)
            FilledTonalButton(onClick = actions::restartServer, shapes = ButtonDefaults.shapes(), modifier = half, enabled = ui.restartEnabled) {
                Icon(Icons.Filled.Refresh, contentDescription = null, Modifier.size(Dimens.icon))
                Text("Restart", Modifier.padding(start = Dimens.s))
            }
            OutlinedButton(onClick = actions::stopServer, shapes = ButtonDefaults.shapes(), modifier = half, enabled = ui.stopEnabled) {
                Icon(painterResource(R.drawable.ic_stop), contentDescription = null, Modifier.size(Dimens.icon))
                Text("Stop", Modifier.padding(start = Dimens.s))
            }
        }
        ui.resetCrashLabel?.let {
            Button(
                onClick = actions::resetCrashLoop,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) { Text(it) }
        }
        AnimatedVisibility(ui.reinstallVisible) {
            TextButton(onClick = actions::reinstallRuntime, modifier = Modifier.fillMaxWidth(), enabled = ui.reinstallEnabled) {
                Text("Reinstall runtime")
            }
        }
    }
}

@Composable
internal fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(Dimens.l), verticalArrangement = Arrangement.spacedBy(Dimens.s), content = content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectCard(ui: HomeUi, actions: HomeActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text("Connect from another device", style = MaterialTheme.typography.titleMediumEmphasized)
        ui.endpoints.forEach { EndpointRow(it, actions) }
        ui.account?.let { EndpointRow(it, actions) }
    }
}

@Composable
private fun EndpointRow(endpoint: Endpoint, actions: HomeActions, modifier: Modifier = Modifier) {
    ListItem(
        headlineContent = {
            Text(endpoint.value, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        overlineContent = { Text(endpoint.label) },
        trailingContent = endpoint.copyText?.let { text ->
            {
                IconButton(onClick = { actions.copy(endpoint.label, text) }) {
                    Icon(painterResource(R.drawable.ic_copy), "Copy ${endpoint.label}", Modifier.size(Dimens.icon))
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier,
    )
}

@Composable
private fun Tools(actions: HomeActions, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
        val half = Modifier.weight(1f).heightIn(min = Dimens.button)
        val padding = PaddingValues(horizontal = Dimens.m)
        FilledTonalButton(onClick = actions::openMovieImporter, modifier = half, contentPadding = padding) {
            Text("Movie importer")
        }
        FilledTonalButton(onClick = actions::openMediaStorage, modifier = half, contentPadding = padding) {
            Text("Media storage")
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StartupCard(startup: Startup, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text(startup.title, style = MaterialTheme.typography.titleMediumEmphasized)
        if (startup.finished) {
            LinearWavyProgressIndicator(progress = { 1f }, Modifier.fillMaxWidth())
        } else {
            LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        }
        startup.steps.forEach { step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(Dimens.icon), contentAlignment = Alignment.Center) {
                    if (step.done) {
                        Icon(Icons.Filled.CheckCircle, "Done", tint = MaterialTheme.colorScheme.tertiary)
                    } else if (step.active) {
                        CircularWavyProgressIndicator(Modifier.size(Dimens.icon))
                    }
                }
                Text(
                    step.label,
                    Modifier.padding(start = Dimens.s),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (step.done || step.active) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ErrorCard(error: ErrorReport, actions: HomeActions, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(Dimens.l), verticalArrangement = Arrangement.spacedBy(Dimens.s)) {
            Text(error.category, style = MaterialTheme.typography.labelLargeEmphasized)
            Text(error.what, style = MaterialTheme.typography.titleMediumEmphasized)
            Text(error.why, style = MaterialTheme.typography.bodyMedium)
            Text(error.fix, style = MaterialTheme.typography.bodyMedium)
            Text(
                error.raw,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
                if (error.storageFull) {
                    Button(onClick = actions::clearCache) { Text("Clear cache") }
                    OutlinedButton(onClick = actions::openStorageSettings) { Text("Storage settings") }
                }
                FilledTonalButton(onClick = actions::copyDiagnostics) { Text("Copy diagnostics") }
                TextButton(onClick = actions::dismissError) { Text("Dismiss") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PasswordResetCard(reset: PasswordReset, actions: HomeActions, modifier: Modifier = Modifier) {
    SectionCard(modifier) {
        Text("Password reset requested for ${reset.user}", style = MaterialTheme.typography.titleMediumEmphasized)
        Text(reset.pin, style = MaterialTheme.typography.displaySmallEmphasized, fontFamily = FontFamily.Monospace)
        Text(reset.expires, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.size(Dimens.xs))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
            Button(onClick = { actions.copy("Reset PIN", reset.pin) }) { Text("Copy PIN") }
            FilledTonalButton(onClick = actions::openPasswordResetPage) { Text("Open reset page") }
            TextButton(onClick = actions::dismissPasswordReset) { Text("Dismiss") }
        }
    }
}
