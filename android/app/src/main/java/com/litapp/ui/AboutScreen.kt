package com.litapp.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat

private const val SOURCE_URL = "https://gitlab.com/zephyrxircon/literotica-app"

@Composable
internal fun AboutScreen(palette: Palette) {
    val context = LocalContext.current
    val version = remember(context) {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "Version ${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
    }
    var unavailable by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LocalDensityTokens.current.gutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "About LitApp",
            color = palette.ink,
            style = AppType.screenTitle,
            modifier = Modifier.semantics { heading() },
        )
        Text(version, color = palette.mut, style = AppType.supporting)
        Text(
            "An unofficial Android reader for adults (18+). LitApp is not affiliated with Literotica or LitXDB.",
            color = palette.ink,
        )
        Text(
            "You can use the app code under MIT or Apache 2.0. These licences do not cover stories or other third-party content.",
            color = palette.ink,
        )
        AppButton(
            label = "View source on GitLab",
            palette = palette,
            onClick = {
                unavailable = try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_URL)))
                    false
                } catch (_: ActivityNotFoundException) {
                    true
                } catch (_: SecurityException) {
                    true
                }
            },
        )
        if (unavailable) {
            Text(
                "Could not open GitLab. Copy the address below.",
                color = palette.ink,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        SelectionContainer {
            Text(SOURCE_URL, color = palette.mut, style = AppType.supporting)
        }
    }
}
