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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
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
    var currentUserAgent by remember(initialUrl) {
        mutableStateOf(runCatching { WebSettings.getDefaultUserAgent(context) }.getOrDefault(""))
    }
    var browserFailed by remember(initialUrl) { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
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
                    fontSize = 24.sp,
                    fontFamily = FontFamily.Serif,
                )
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = palette.mut)
                }
            }
            Text(
                if (clearanceReady) {
                    "Verification cookie detected. Tap Done & retry to return to LitApp."
                } else {
                    "Complete the security check below if prompted, then tap Done & retry."
                },
                color = if (clearanceReady) palette.act else palette.mut,
                fontSize = 13.sp,
                fontWeight = if (clearanceReady) FontWeight.SemiBold else FontWeight.Normal,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val (ua, cookies) = readClearance()
                        onVerified(ua, cookies)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                ) {
                    Text("Done & retry", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { browserFailed = !openPinnedSiteBrowser(context, initialUrl) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Browser", color = palette.act, fontSize = 14.sp)
                }
            }
            if (browserFailed) {
                Text(
                    "No browser could open Literotica. Use the verification page above and tap Done & retry.",
                    color = palette.acc,
                    fontSize = 12.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadsImagesAutomatically = true
                    currentUserAgent = settings.userAgentString.orEmpty()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val target = request?.url ?: return true
                            return !isAllowedChallengeNavigation(target)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            val (_, cookies) = readClearance()
                            clearanceReady = cookies.containsKey("cf_clearance")
                        }
                    }
                    webViewRef = this
                    loadUrl(initialUrl)
                }
            },
        )
    }
}

internal fun isPinnedLiteroticaPage(uri: Uri): Boolean {
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase().orEmpty()
    return host == "literotica.com" || host == "www.literotica.com" || host == "auth.literotica.com"
}

private fun isAllowedChallengeNavigation(uri: Uri): Boolean {
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase().orEmpty()
    return host == "literotica.com" ||
        host.endsWith(".literotica.com") ||
        host == "challenges.cloudflare.com" ||
        host.endsWith(".challenges.cloudflare.com")
}
