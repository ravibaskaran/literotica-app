package com.litapp.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun openPinnedSiteBrowser(context: Context, url: String): Boolean {
    val parsed = Uri.parse(url)
    if (!parsed.scheme.equals("https", ignoreCase = true)) return false
    val host = parsed.host?.lowercase().orEmpty()
    if (host != "www.literotica.com" && host != "literotica.com" && host != "auth.literotica.com") {
        return false
    }
    val intent = Intent(Intent.ACTION_VIEW, parsed).addCategory(Intent.CATEGORY_BROWSABLE)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

@Composable
internal fun LiveStatusBanner(
    error: String?,
    challengeUrl: String?,
    palette: Palette,
    onRetry: (() -> Unit)? = null,
    onVerifyInApp: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (error == null && challengeUrl == null) return
    val context = LocalContext.current
    var browserFailed by remember(challengeUrl) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.soft, RoundedCornerShape(12.dp))
            .padding(14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (challengeUrl != null) "Cloudflare verification required" else "Couldn’t complete request",
            color = palette.ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        error?.let {
            Text(it, color = palette.mut, fontSize = 14.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (challengeUrl != null) {
                if (onVerifyInApp != null) {
                    Button(
                        onClick = { onVerifyInApp(challengeUrl) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                    ) {
                        Text("Verify in app", fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = { browserFailed = !openPinnedSiteBrowser(context, challengeUrl) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Browser", color = palette.act, fontSize = 14.sp)
                    }
                } else {
                    Button(
                        onClick = { browserFailed = !openPinnedSiteBrowser(context, challengeUrl) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                    ) {
                        Text("Verify in browser", fontSize = 14.sp)
                    }
                }
            }
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Retry", color = palette.act, fontSize = 14.sp)
                }
            }
        }
        if (browserFailed) {
            Text(
                "No browser could open Literotica. Check your default browser and retry.",
                color = palette.acc,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
internal fun LiveStoryLoadingNotice(
    loading: Boolean,
    error: String?,
    challengeUrl: String?,
    palette: Palette,
    onDismiss: () -> Unit,
    onRetry: (() -> Unit)? = null,
    onVerifyInApp: ((String) -> Unit)? = null,
) {
    if (loading) {
        Text(
            "Opening story…",
            color = palette.mut,
            fontSize = 14.sp,
            modifier = Modifier.padding(vertical = 8.dp),
        )
    }
    if (error != null || challengeUrl != null) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            LiveStatusBanner(
                error = error,
                challengeUrl = challengeUrl,
                palette = palette,
                onRetry = onRetry,
                onVerifyInApp = onVerifyInApp,
            )
            TextButton(onClick = onDismiss) { Text("Dismiss", color = palette.mut) }
        }
    }
}
