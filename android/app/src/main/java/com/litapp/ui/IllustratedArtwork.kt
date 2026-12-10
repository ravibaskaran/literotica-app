package com.litapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.litapp.data.EligibleAttachment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The inline frame and optional, explicitly opened full-size artwork. The caller
 * supplies cache-only loaders. No work runs on composition's main thread, and
 * the full-size loader is not called until the user activates the button.
 *
 * Keeping the full-size image in a Dialog leaves the reader/list composed behind
 * it, so dismissing it cannot replace or reset the reader's logical anchor.
 */
@Composable
fun IllustratedArtwork(
    attachment: EligibleAttachment?,
    imagesEnabled: Boolean,
    coverKey: String,
    title: String,
    category: String,
    palette: Palette,
    loadThumbnail: suspend (EligibleAttachment) -> ImageBitmap?,
    loadFullSize: suspend (EligibleAttachment) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    var thumbnail by remember(attachment?.mediaId) { mutableStateOf<ImageBitmap?>(null) }
    var fullSizeOpen by remember(attachment?.mediaId) { mutableStateOf(false) }
    var fullSizeImage by remember(attachment?.mediaId) { mutableStateOf<ImageBitmap?>(null) }
    var fullSizeFailed by remember(attachment?.mediaId) { mutableStateOf(false) }
    val currentThumbnailLoader by rememberUpdatedState(loadThumbnail)
    val currentFullSizeLoader by rememberUpdatedState(loadFullSize)

    LaunchedEffect(attachment?.mediaId, imagesEnabled) {
        thumbnail = null
        if (attachment != null && shouldLoadThumbnail(imagesEnabled, true)) {
            thumbnail = try {
                withContext(Dispatchers.IO) { currentThumbnailLoader(attachment) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
    }

    // This effect is the only full-size load site. Its key changes only after an
    // explicit button click, never because an attachment was composed or tapped.
    LaunchedEffect(attachment?.mediaId, fullSizeOpen, imagesEnabled) {
        fullSizeImage = null
        fullSizeFailed = false
        if (shouldLoadFullSize(fullSizeOpen && imagesEnabled, attachment != null)) {
            try {
                val selected = attachment ?: return@LaunchedEffect
                fullSizeImage = withContext(Dispatchers.IO) { currentFullSizeLoader(selected) }
                fullSizeFailed = fullSizeImage == null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fullSizeFailed = true
            }
        }
    }

    val aspect = remember(attachment?.width, attachment?.height) {
        frameAspect(attachment?.let { ImageSource(available = true, width = it.width, height = it.height) })
    }
    val showingAttachment = shouldShowInlineArtwork(imagesEnabled, attachment != null, thumbnail != null)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .semantics {
                    contentDescription = if (showingAttachment) {
                        "Illustration for $title"
                    } else {
                        "Title jacket reserved for illustration of $title"
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // Draw the jacket first. A miss, disabled preference or failed decode
            // therefore keeps the exact same frame size and never shifts prose.
            Jacket(
                coverKey = coverKey,
                title = title,
                category = category,
                surface = palette.panel,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 12.dp,
            )
            if (showingAttachment) {
                Image(
                    bitmap = thumbnail!!,
                    contentDescription = "Illustration for $title",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (attachment != null) {
            Text(
                text = attachment.attribution,
                color = palette.mut,
                fontSize = 14.sp,
            )
            if (showingAttachment) {
                TextButton(
                    onClick = { fullSizeOpen = true },
                    modifier = Modifier.semantics { contentDescription = "View full-size illustration" },
                ) {
                    Text("View full-size illustration", color = palette.act, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Text(
                    text = if (imagesEnabled) "Illustration unavailable · showing title jacket" else "Images off · showing title jacket",
                    color = palette.mut,
                    fontSize = 13.sp,
                )
            }
        }
    }

    if (fullSizeOpen && attachment != null) {
        BackHandler(enabled = true) { fullSizeOpen = false }
        Dialog(
            onDismissRequest = { fullSizeOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bg)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { fullSizeOpen = false }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back to story", tint = palette.ink)
                    }
                    Text("Illustration", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        fullSizeImage != null -> Image(
                            bitmap = fullSizeImage!!,
                            contentDescription = "Full-size illustration for $title",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        fullSizeFailed -> Text(
                            "Full-size illustration is unavailable offline.",
                            color = palette.mut,
                            modifier = Modifier.padding(24.dp),
                        )
                        else -> Text("Loading illustration…", color = palette.mut)
                    }
                }
                Text(
                    text = attachment.attribution,
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}

/** Cache loaders should call this only after validating/decode-bound policy. */
fun shouldLoadThumbnail(imagesEnabled: Boolean, attachmentAvailable: Boolean): Boolean =
    imagesEnabled && attachmentAvailable

/** A failed decode and a disabled image preference both keep the jacket visible. */
fun shouldShowInlineArtwork(imagesEnabled: Boolean, attachmentAvailable: Boolean, decoded: Boolean): Boolean =
    imagesEnabled && attachmentAvailable && decoded

/** Cache loaders should call this only after validating/decode-bound policy. */
fun shouldLoadFullSize(explicitlyRequested: Boolean, attachmentAvailable: Boolean): Boolean =
    explicitlyRequested && attachmentAvailable
