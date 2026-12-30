package com.picasothedeal.threatmatrix.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.picasothedeal.threatmatrix.BuildConfig
import com.picasothedeal.threatmatrix.ui.theme.LocalPalette
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

// the widget only works on pages from a domain listed for the site key
private const val TURNSTILE_ORIGIN = "https://threat-matrix.pages.dev"

@Stable
class TurnstileState {
    var generation by mutableStateOf(0)
        private set
    var failed by mutableStateOf(false)
        private set
    private var pending = CompletableDeferred<String>()

    // waits briefly if the check is still running, null when there is no token
    suspend fun getToken(): String? = withTimeoutOrNull(12_000) { pending.await() }

    // tokens are single use, call after every submit
    fun reset() {
        pending = CompletableDeferred()
        failed = false
        generation += 1
    }

    internal fun onToken(token: String) {
        if (!pending.complete(token)) pending = CompletableDeferred(token)
    }

    internal fun onExpired() {
        if (pending.isCompleted) pending = CompletableDeferred()
    }

    internal fun onFailed() {
        onExpired()
        failed = true
    }
}

@Composable
fun rememberTurnstileState(): TurnstileState = remember { TurnstileState() }

// called by the page on a background thread, so everything moves to the main thread first
class TurnstileJsInterface(private val state: TurnstileState) {
    private val main = Handler(Looper.getMainLooper())

    @Suppress("unused")
    @JavascriptInterface
    fun token(value: String) {
        main.post { state.onToken(value) }
    }

    @Suppress("unused")
    @JavascriptInterface
    fun expired() {
        main.post { state.onExpired() }
    }

    @Suppress("unused")
    @JavascriptInterface
    fun failed() {
        main.post { state.onFailed() }
    }
}

private fun page(siteKey: String, dark: Boolean): String = """
    <!DOCTYPE html>
    <html>
    <head>
      <meta name="viewport" content="width=device-width, initial-scale=1">
      <style>html, body { margin: 0; background: transparent; }</style>
      <script>
        function ready() {
          turnstile.render('#box', {
            sitekey: '$siteKey',
            theme: '${if (dark) "dark" else "light"}',
            callback: function (token) { Android.token(token); },
            'expired-callback': function () { Android.expired(); },
            'error-callback': function () { Android.failed(); }
          });
        }
      </script>
    </head>
    <body>
      <div id="box"></div>
      <script src="https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit&onload=ready" onerror="Android.failed()"></script>
    </body>
    </html>
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TurnstileWidget(state: TurnstileState, dark: Boolean, modifier: Modifier = Modifier) {
    val siteKey = BuildConfig.TURNSTILE_SITE_KEY
    if (siteKey.isEmpty()) {
        Label("Human verification is not set up (turnstile.site.key is missing).", modifier, color = LocalPalette.current.critical)
        return
    }
    if (state.failed) {
        LinkButton("Verification could not load. Try again", modifier) { state.reset() }
        return
    }
    // a new generation loads a fresh widget and with it a fresh token
    key(state.generation, dark) {
        AndroidView(
            modifier = modifier.fillMaxWidth().height(68.dp),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    addJavascriptInterface(TurnstileJsInterface(state), "Android")
                    loadDataWithBaseURL(TURNSTILE_ORIGIN, page(siteKey, dark), "text/html", "utf-8", null)
                }
            },
            onRelease = { it.destroy() }
        )
    }
}
