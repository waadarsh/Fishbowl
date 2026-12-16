package com.fishbowl.app.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.termux.R

/** What the loading view over the Jellyfin page says. */
class WebUi {
    var message by mutableStateOf("Starting Pocketfin...")
}

/** The bar and loading view around the Jellyfin web page. Always dark, like the page itself. */
object WebViews {
    @JvmStatic
    fun header(context: Context, back: Runnable, reload: Runnable, browser: Runnable, close: Runnable): View =
        ComposeView(context).apply {
            setContent { PocketfinTheme(dark = true) { Header(back::run, reload::run, browser::run, close::run) } }
        }

    @JvmStatic
    fun loading(context: Context, ui: WebUi): View =
        ComposeView(context).apply {
            setContent { PocketfinTheme(dark = true) { Loading(ui.message) } }
        }
}

@Composable
private fun Header(
    onBack: () -> Unit,
    onReload: () -> Unit,
    onBrowser: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = Dimens.s)) {
            IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), "Back", Modifier.size(Dimens.icon)) }
            Spacer(Modifier.weight(1f))
            IconButton(onReload) { Icon(painterResource(R.drawable.ic_restart), "Refresh", Modifier.size(Dimens.icon)) }
            IconButton(onBrowser) {
                Icon(painterResource(R.drawable.ic_open_in_browser), "Open in browser", Modifier.size(Dimens.icon))
            }
            IconButton(onClose) { Icon(painterResource(R.drawable.ic_close), "Close", Modifier.size(Dimens.icon)) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Loading(message: String, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.l, Alignment.CenterVertically),
        ) {
            LoadingIndicator(Modifier.size(Dimens.primaryButton))
            Text(message, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}
