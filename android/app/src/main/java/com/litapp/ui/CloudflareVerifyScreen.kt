package com.litapp.ui

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.litapp.core.isClearanceCookieName

/**
 * Interactive, user-owned Cloudflare verification WebView restricted strictly to
 * pinned Literotica origins. Never automates or solves challenges, never saves
 * cookies to backups/logs, and never reads DOM content.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun CloudflareVerifyScreen(
    challengeUrl: String,
    palette: Palette,
    onVerified: (userAgent: String, cookies: Map<String, String>) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val initialUrl = remember(challengeUrl) {
        if (isPinnedLiteroticaPage(Uri.parse(challengeUrl))) challengeUrl else "https://literotica.com/"
    }
    var clearanceReady by remember(initialUrl) { mutableStateOf(false) }
    var missingClearance by remember(initialUrl) { mutableStateOf(false) }
    var currentUserAgent by remember(initialUrl) {
        mutableStateOf(runCatching { WebSettings.getDefaultUserAgent(context) }.getOrDefault(""))
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val gate = remember(initialUrl) { CloudflareCookieGate() }
    var gateState by remember(initialUrl) { mutableStateOf(gate.state) }
    var pageAllowed by remember(initialUrl) { mutableStateOf(false) }
    val latestOnVerified by rememberUpdatedState(onVerified)
    val latestOnCancel by rememberUpdatedState(onCancel)

    fun dispatch(steps: List<CloudflareCookieStep>) {
        gateState = gate.state
        steps.forEach { step ->
            when (step) {
                is CloudflareCookieStep.ClearCookies -> {
                    // The callback Boolean reports only whether cookies were removed;
                    // receiving the callback itself marks completion of the async clear.
                    clearWebViewCookies(step.token) { token ->
                        dispatch(gate.onClearComplete(token))
                    }
                }
                CloudflareCookieStep.LoadPage -> pageAllowed = true
                is CloudflareCookieStep.Verified ->
                    latestOnVerified(step.clearance.userAgent, step.clearance.cookies)
                CloudflareCookieStep.Cancelled -> latestOnCancel()
            }
        }
    }

    DisposableEffect(initialUrl) {
        val startStep = gate.start()
        gateState = gate.state
        if (startStep != null) {
            clearWebViewCookies(startStep.token) { token ->
                dispatch(gate.onClearComplete(token))
            }
        }
        onDispose {
            val webView = webViewRef
            webViewRef = null
            webView?.apply {
                stopLoading()
                destroy()
            }
            gate.onDispose()?.let { step ->
                clearWebViewCookies(step.token) { _ -> }
            }
            gateState = gate.state
        }
    }

    fun readClearance(): Pair<String, Map<String, String>> {
        val ua = webViewRef?.settings?.userAgentString?.takeIf { it.isNotBlank() } ?: currentUserAgent
        val cm = CookieManager.getInstance()
        val parsed = LinkedHashMap<String, String>()
        val origins = listOf(
            initialUrl,
            "https://literotica.com/",
            "https://www.literotica.com/",
            "https://auth.literotica.com/",
        )
        origins.forEach { origin ->
            val raw = cm.getCookie(origin).orEmpty()
            raw.split(';').forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val key = part.substring(0, idx).trim()
                    val value = part.substring(idx + 1).trim()
                    if (key.isNotEmpty() && value.isNotEmpty() && isClearanceCookieName(key)) {
                        parsed[key] = value
                    }
                }
            }
        }
        return ua to parsed
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.panel)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Security check",
                    color = palette.ink,
                    style = AppType.sectionTitle,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                TextButton(
                    onClick = {
                        dispatch(listOfNotNull(gate.requestCancel()))
                    },
                    enabled = gateState == CloudflareCookieGate.State.Starting ||
                        gateState == CloudflareCookieGate.State.Ready,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel", color = palette.mut)
                }
            }
            Text(
                when {
                    clearanceReady -> "Tap Done & retry to continue."
                    missingClearance -> "Still waiting for the security check. Complete it below, then tap Done & retry."
                    else -> "Complete the security check below if prompted, then tap Done & retry."
                },
                color = if (clearanceReady) palette.act else palette.mut,
                style = AppType.supporting,
                fontWeight = if (clearanceReady) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (gate.canVerify()) {
                            val (ua, cookies) = readClearance()
                            if (cookies.containsKey("cf_clearance")) {
                                clearanceReady = true
                                missingClearance = false
                                dispatch(listOfNotNull(gate.requestVerify(ua, cookies)))
                            } else {
                                clearanceReady = false
                                missingClearance = true
                            }
                        }
                    },
                    enabled = gateState == CloudflareCookieGate.State.Ready,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                ) {
                    Text("Done & retry", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        if (pageAllowed) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, false)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = false
                        settings.loadsImagesAutomatically = true
                        currentUserAgent = settings.userAgentString.orEmpty()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val target = request?.url ?: return true
                                return !isAllowedChallengeNavigation(target, request.isForMainFrame)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (gate.state != CloudflareCookieGate.State.Ready) return
                                val (_, cookies) = readClearance()
                                clearanceReady = cookies.containsKey("cf_clearance")
                                if (clearanceReady) missingClearance = false
                            }
                        }
                        webViewRef = this
                        loadUrl(initialUrl)
                    }
                },
            )
        }
    }
}

private val PINNED_LITEROTICA_HOSTS = setOf(
    "literotica.com",
    "www.literotica.com",
    "auth.literotica.com",
)
private const val CHALLENGE_WIDGET_HOST = "challenges.cloudflare.com"

internal fun isPinnedLiteroticaPage(uri: Uri): Boolean =
    isPinnedLiteroticaOrigin(uri.scheme, uri.host, uri.port, uri.userInfo)

internal fun isPinnedLiteroticaOrigin(
    scheme: String?,
    host: String?,
    port: Int,
    userInfo: String?,
): Boolean {
    if (!scheme.equals("https", ignoreCase = true)) return false
    if (port != -1 && port != 443) return false
    if (!userInfo.isNullOrEmpty()) return false
    val normalizedHost = host?.lowercase() ?: return false
    return normalizedHost in PINNED_LITEROTICA_HOSTS
}

internal fun isAllowedChallengeNavigation(
    scheme: String?,
    host: String?,
    port: Int,
    userInfo: String?,
    isForMainFrame: Boolean,
): Boolean {
    if (isPinnedLiteroticaOrigin(scheme, host, port, userInfo)) return true
    if (isForMainFrame) return false
    if (!scheme.equals("https", ignoreCase = true)) return false
    if (port != -1 && port != 443) return false
    if (!userInfo.isNullOrEmpty()) return false
    return host?.lowercase() == CHALLENGE_WIDGET_HOST
}

private fun isAllowedChallengeNavigation(uri: Uri, isForMainFrame: Boolean): Boolean =
    isAllowedChallengeNavigation(uri.scheme, uri.host, uri.port, uri.userInfo, isForMainFrame)

// shortcut: Android WebView CookieManager has a persistent cookie store and
// removeAllCookies is asynchronous; this orders cleanup but cannot prove no
// transient disk write, and process death before removal is persisted may leave
// old cookies. Revisit if policy requires proven in-memory-only clearance.
private fun clearWebViewCookies(
    token: Long,
    onComplete: (Long) -> Unit,
) {
    CookieManager.getInstance().removeAllCookies { _ -> onComplete(token) }
}
