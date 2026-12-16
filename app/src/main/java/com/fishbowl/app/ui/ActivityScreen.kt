package com.fishbowl.app.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

object ActivityViews {
    @JvmStatic
    fun activity(context: Context, home: HomeUi, ui: ActivityUi, actions: ActivityActions): View =
        ComposeView(context).apply {
            setContent { PocketfinTheme(home.dark) { ActivityScreen(ui, home.dark, actions) } }
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActivityScreen(ui: ActivityUi, dark: Boolean, actions: ActivityActions, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxSize()) {
        Box(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.widthIn(max = Dimens.contentMax).fillMaxSize().padding(Dimens.l),
                verticalArrangement = Arrangement.spacedBy(Dimens.m),
            ) {
                Column {
                    Text("Activity", style = MaterialTheme.typography.headlineMediumEmphasized)
                    Text(
                        "Live server log and errors",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Filters(ui.filter, actions)
                LogActions(ui.autoScroll, actions)
                LogCard(ui, dark, Modifier.weight(1f))
                Text(
                    ui.status,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Filters(selected: LogFilter, actions: ActivityActions, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        LogFilter.entries.forEachIndexed { index, filter ->
            ToggleButton(
                checked = filter == selected,
                onCheckedChange = { actions.setLogFilter(filter) },
                // The longer label gets more room so none of them wraps
                modifier = Modifier.weight(filter.label.length + 2f).semantics { role = Role.RadioButton },
                contentPadding = ButtonDefaults.TextButtonContentPadding,
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    LogFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) { Text(filter.label, maxLines = 1) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LogActions(autoScroll: Boolean, actions: ActivityActions, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.s)) {
        ToggleButton(
            checked = autoScroll,
            onCheckedChange = { actions.toggleAutoScroll() },
        ) { Text(if (autoScroll) "Auto-scroll on" else "Auto-scroll off") }
        FilledTonalButton(onClick = actions::copyLogs) { Text("Copy") }
        TextButton(
            onClick = actions::clearLogs,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text("Clear") }
    }
}

@Composable
private fun LogCard(ui: ActivityUi, dark: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        val scroll = rememberScrollState()
        val slack = with(LocalDensity.current) { Dimens.followSlack.roundToPx() }
        var lastEnd by remember { mutableIntStateOf(0) }

        // Follow new lines only while the reader is near the bottom
        LaunchedEffect(scroll, ui.autoScroll) {
            snapshotFlow { scroll.maxValue }.collect { end ->
                // Int.MAX_VALUE means the text has not been measured yet
                if (end == Int.MAX_VALUE) return@collect
                if (ui.autoScroll && lastEnd - scroll.value <= slack) scroll.scrollTo(end)
                lastEnd = end
            }
        }
        LaunchedEffect(ui.jump) {
            if (ui.autoScroll && scroll.maxValue != Int.MAX_VALUE) scroll.scrollTo(scroll.maxValue)
        }

        val colors = MaterialTheme.colorScheme
        val warning = warningColor(dark)
        val log = remember(ui.lines, colors, warning) {
            buildAnnotatedString {
                ui.lines.forEachIndexed { index, line ->
                    if (index > 0) append('\n')
                    withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold)) { append("[JELLYFIN] ") }
                    val color = when (line.level) {
                        LogLevel.ERROR -> colors.error
                        LogLevel.WARNING -> warning
                        LogLevel.INFO -> colors.onSurface
                        LogLevel.DEBUG -> colors.onSurfaceVariant
                    }
                    withStyle(SpanStyle(color = color)) { append(line.text) }
                }
            }
        }
        SelectionContainer(Modifier.verticalScroll(scroll).padding(Dimens.m)) {
            if (ui.lines.isEmpty()) {
                Text(ui.emptyText, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(log, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
        }
    }
}
