package com.litapp.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.litapp.data.AndroidAttachmentDecoder
import com.litapp.data.AttachmentEligibility
import com.litapp.data.AttachmentMediaCache
import com.litapp.data.FixtureAttachment
import com.litapp.data.Work
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Bundled fixture only. Reading a thumbnail never reads the full-size asset. */
@Composable
internal fun FixtureArtworkSlot(work: Work, palette: Palette, imagesEnabled: Boolean, allowSaving: Boolean) {
    val context = LocalContext.current.applicationContext
    val cache = remember(context) { AttachmentMediaCache(File(context.filesDir, "fixture-artwork")) }
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val fixture = remember(work.id, work.category) {
        val eligibility = AttachmentEligibility(
            categoryVerifiedIllustrated = work.category == "ILLUSTRATED",
            imagePreferenceEnabled = true, // Presentation and acquisition are gated independently below.
            targetWorkId = work.id,
            approvedHosts = setOf("media.example.test"),
        )
        FixtureAttachment.eligible().takeIf { eligibility.isEligible(FixtureAttachment.candidate()) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        key(reload) {
            IllustratedArtwork(
                attachment = fixture,
                imagesEnabled = imagesEnabled,
                coverKey = work.coverKey,
                title = work.title,
                category = work.category,
                palette = palette,
                loadThumbnail = { attachment ->
                    cache.openThumbnail(attachment)?.bytes?.let { encoded ->
                        BitmapFactory.decodeByteArray(encoded, 0, encoded.size)?.asImageBitmap()
                    }
                },
                loadFullSize = { attachment ->
                    val cached = cache.openFullSize(attachment)
                    val encoded = cached ?: context.assets.open(attachment.fullSizePath).use { it.readBytes() }
                    val decoded = AndroidAttachmentDecoder.decodeThumbnail(encoded, 2_000_000L)
                        ?: return@IllustratedArtwork null
                    if (cached == null) cache.cacheFullSize(attachment, encoded)
                    BitmapFactory.decodeByteArray(decoded.bytes, 0, decoded.bytes.size)?.asImageBitmap()
                },
            )
        }

        if (allowSaving && imagesEnabled && fixture != null) {
            OutlinedButton(
                onClick = {
                    busy = true
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) {
                            runCatching {
                                context.assets.open(fixture.thumbnailPath).use { cache.cacheThumbnail(fixture, it.readBytes()) }
                            }.getOrDefault(false)
                        }
                        busy = false
                        notice = if (saved) "Fixture illustration saved on this device." else "Could not save the fixture illustration."
                        if (saved) reload++
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(if (busy) "Saving fixture illustration" else "Save fixture illustration offline", color = palette.act) }
            notice?.let { Text(it, color = palette.mut) }
        }
    }
}
