package com.litapp.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.account.BrowserDestination

@Composable
internal fun BrowserEntryScreen(destination: BrowserDestination, palette: Palette) {
    val context = LocalContext.current
    var showError by remember(destination) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp)) {
        Text(destination.title, color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
        Button(
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(destination.url))
                    .addCategory(Intent.CATEGORY_BROWSABLE)
                showError = try {
                    context.startActivity(intent)
                    false
                } catch (_: ActivityNotFoundException) {
                    true
                } catch (_: SecurityException) {
                    true
                }
            },
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
        ) { Text(destination.action) }
        if (showError) {
            Text("No browser could open this link. Check your default browser and try again.",
                color = palette.acc,
                modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}
