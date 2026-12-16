package com.fishbowl.app.ui

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat

/** The phone's own light or dark setting. The app forces night mode on the activity, so ask the system. */
fun systemIsDark(): Boolean =
    Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

enum class Tone { NORMAL, MUTED, ACCENT, GOOD, WARNING, BAD }

enum class ButtonKind { PRIMARY, TONAL, PLAIN, DANGER }

class TextBlock(text: String, tone: Tone, val mono: Boolean) {
    var text by mutableStateOf(text)
    var visible by mutableStateOf(true)
    var tone by mutableStateOf(tone)
}

class FieldBlock(val label: String, initial: String) {
    var value by mutableStateOf(initial)
    var visible by mutableStateOf(true)
    var numeric = false
    var onChange: Runnable? = null
}

class ChoiceBlock(val options: List<String>, selected: Int, val onSelect: (Int) -> Unit) {
    var selected by mutableIntStateOf(selected)
}

class ProgressBlock {
    var percent by mutableIntStateOf(0)
}

class ButtonBlock(label: String, val kind: ButtonKind, val onClick: Runnable) {
    var label by mutableStateOf(label)
    var enabled by mutableStateOf(true)
}

class SwitchBlock(val title: String, val detail: String, checked: Boolean, val onChange: (Boolean) -> Unit) {
    var checked by mutableStateOf(checked)
}

private class HeadingBlock(val text: String)

private class RowBlock(
    val title: String,
    val detail: String,
    val value: String,
    val tone: Tone,
    val onClick: Runnable?,
)

private object LoadingBlock

private class DialogButton(val label: String, val kind: ButtonKind, val onClick: Runnable?)

/**
 * A dialog the Java screens fill with blocks. Blocks may be added or changed while it is showing.
 */
class PocketfinDialog @JvmOverloads constructor(context: Context, private val fullScreen: Boolean = false) {
    private val dialog = ComponentDialog(context)
    private val blocks = mutableStateListOf<Any>()
    private val buttons = mutableStateListOf<DialogButton>()
    private var title by mutableStateOf("")
    private var subtitle by mutableStateOf("")

    val isShowing: Boolean get() = dialog.isShowing

    fun title(text: String) = apply { title = text }

    fun subtitle(text: String?) = apply { subtitle = text.orEmpty() }

    fun cancelable(cancelable: Boolean) = apply { dialog.setCancelable(cancelable) }

    @JvmOverloads
    fun text(text: String, tone: Tone = Tone.MUTED, mono: Boolean = false): TextBlock =
        TextBlock(text, tone, mono).also { blocks.add(it) }

    fun heading(text: String) {
        blocks.add(HeadingBlock(text))
    }

    @JvmOverloads
    fun field(label: String, initial: String? = null): FieldBlock =
        FieldBlock(label, initial.orEmpty()).also { blocks.add(it) }

    @JvmOverloads
    fun row(title: String, detail: String = "", value: String = "", tone: Tone = Tone.NORMAL, onClick: Runnable? = null) {
        blocks.add(RowBlock(title, detail, value, tone, onClick))
    }

    @JvmOverloads
    fun action(label: String, kind: ButtonKind = ButtonKind.TONAL, onClick: Runnable): ButtonBlock =
        ButtonBlock(label, kind, onClick).also { blocks.add(it) }

    fun toggle(title: String, detail: String, checked: Boolean, onChange: java.util.function.Consumer<Boolean>): SwitchBlock =
        SwitchBlock(title, detail, checked) { onChange.accept(it) }.also { blocks.add(it) }

    /** A row of buttons of which one is picked. */
    fun choice(options: Array<String>, selected: Int, onSelect: java.util.function.IntConsumer): ChoiceBlock =
        ChoiceBlock(options.toList(), selected) { onSelect.accept(it) }.also { blocks.add(it) }

    fun progress(): ProgressBlock = ProgressBlock().also { blocks.add(it) }

    fun loading() {
        blocks.add(LoadingBlock)
    }

    /** How many blocks there are, to cut back to later. */
    fun mark(): Int = blocks.size

    fun cutTo(mark: Int) {
        while (blocks.size > mark) blocks.removeAt(blocks.size - 1)
    }

    /** A button at the foot of the dialog. It closes the dialog, then runs. */
    @JvmOverloads
    fun button(label: String, kind: ButtonKind = ButtonKind.PLAIN, onClick: Runnable? = null) = apply {
        buttons.add(DialogButton(label, kind, onClick))
    }

    fun onDismiss(action: Runnable) = apply { dialog.setOnDismissListener { action.run() } }

    fun keepScreenOn() = apply { dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }

    fun dismiss() {
        if (dialog.isShowing) runCatching { dialog.dismiss() }
    }

    fun show() = apply {
        val context = dialog.context
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(
            ComposeView(context).apply {
                setContent { PocketfinTheme(systemIsDark()) { DialogContent() } }
            },
        )
        dialog.window?.let { window ->
            window.setBackgroundDrawable(android.graphics.Color.TRANSPARENT.toDrawable())
            if (fullScreen) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !systemIsDark()
                    isAppearanceLightNavigationBars = !systemIsDark()
                }
            }
        }
        dialog.show()
        dialog.window?.setLayout(
            if (fullScreen) ViewGroup.LayoutParams.MATCH_PARENT
            else (context.resources.displayMetrics.widthPixels * DIALOG_WIDTH).toInt(),
            if (fullScreen) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT,
        )
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun DialogContent(modifier: Modifier = Modifier) {
        Surface(
            if (fullScreen) modifier.fillMaxSize() else modifier.fillMaxWidth(),
            color = if (fullScreen) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = if (fullScreen) androidx.compose.ui.graphics.RectangleShape else MaterialTheme.shapes.extraLarge,
        ) {
            Box(if (fullScreen) Modifier.safeDrawingPadding() else Modifier, contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = Dimens.contentMax).padding(if (fullScreen) Dimens.l else Dimens.xl),
                    verticalArrangement = Arrangement.spacedBy(Dimens.m),
                ) {
                    if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.headlineSmallEmphasized)
                    if (subtitle.isNotEmpty()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(
                        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Dimens.s),
                    ) {
                        blocks.forEach { Block(it) }
                    }
                    if (buttons.isNotEmpty()) Buttons()
                }
            }
        }
    }

    @Composable
    private fun Buttons(modifier: Modifier = Modifier) {
        FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.s, Alignment.End)) {
            buttons.forEach { button ->
                KindButton(button.label, button.kind, enabled = true, onClick = {
                    dismiss()
                    button.onClick?.run()
                })
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun Block(block: Any, modifier: Modifier = Modifier) {
        when (block) {
            is TextBlock -> if (block.visible) SelectionContainer(modifier) {
                Text(
                    block.text,
                    color = toneColor(block.tone),
                    style = if (block.mono) {
                        MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                )
            }
            is HeadingBlock -> Text(
                block.text,
                modifier.padding(top = Dimens.s),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
            )
            is FieldBlock -> if (block.visible) OutlinedTextField(
                value = block.value,
                onValueChange = {
                    block.value = it
                    block.onChange?.run()
                },
                keyboardOptions = if (block.numeric) {
                    KeyboardOptions(keyboardType = KeyboardType.Number)
                } else {
                    KeyboardOptions.Default
                },
                label = { Text(block.label) },
                singleLine = true,
                modifier = modifier.fillMaxWidth(),
            )
            is ButtonBlock -> KindButton(block.label, block.kind, block.enabled, block.onClick::run, modifier.fillMaxWidth())
            is SwitchBlock -> Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(block.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        block.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(block.checked, onCheckedChange = {
                    block.checked = it
                    block.onChange(it)
                })
            }
            is RowBlock -> Surface(
                onClick = { block.onClick?.run() },
                modifier = modifier.fillMaxWidth(),
                enabled = block.onClick != null,
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                ListItem(
                    headlineContent = { Text(block.title) },
                    supportingContent = if (block.detail.isEmpty()) null else ({ Text(block.detail) }),
                    trailingContent = if (block.value.isEmpty()) {
                        null
                    } else {
                        ({ Text(block.value, color = toneColor(block.tone), style = MaterialTheme.typography.labelLarge) })
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
            is ChoiceBlock -> SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
                block.options.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = block.selected == index,
                        onClick = {
                            block.selected = index
                            block.onSelect(index)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, block.options.size),
                    ) { Text(label) }
                }
            }
            is ProgressBlock -> LinearWavyProgressIndicator(progress = { block.percent / 100f }, modifier.fillMaxWidth())
            LoadingBlock -> Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LoadingIndicator(Modifier.size(Dimens.statusBadge))
            }
        }
    }
}

@Composable
@ReadOnlyComposable
internal fun toneColor(tone: Tone): Color = when (tone) {
    Tone.NORMAL -> MaterialTheme.colorScheme.onSurface
    Tone.MUTED -> MaterialTheme.colorScheme.onSurfaceVariant
    Tone.ACCENT -> MaterialTheme.colorScheme.primary
    Tone.GOOD -> MaterialTheme.colorScheme.tertiary
    Tone.WARNING -> warningColor(systemIsDark())
    Tone.BAD -> MaterialTheme.colorScheme.error
}

@Composable
internal fun KindButton(
    label: String,
    kind: ButtonKind,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (kind) {
        ButtonKind.PRIMARY -> Button(onClick, modifier, enabled) { Text(label) }
        ButtonKind.TONAL -> FilledTonalButton(onClick, modifier, enabled) { Text(label) }
        ButtonKind.PLAIN -> TextButton(onClick, modifier, enabled) { Text(label) }
        ButtonKind.DANGER -> OutlinedButton(
            onClick,
            modifier,
            enabled,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text(label) }
    }
}

private const val DIALOG_WIDTH = 0.92f
