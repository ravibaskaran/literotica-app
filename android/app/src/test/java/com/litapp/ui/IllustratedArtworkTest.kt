package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IllustratedArtworkTest {
    @Test
    fun thumbnail_load_is_cache_only_gated_by_attachment_and_image_preference() {
        assertFalse(shouldLoadThumbnail(imagesEnabled = true, attachmentAvailable = false))
        assertFalse(shouldLoadThumbnail(imagesEnabled = false, attachmentAvailable = true))
        assertTrue(shouldLoadThumbnail(imagesEnabled = true, attachmentAvailable = true))
    }

    @Test
    fun miss_disabled_images_and_decode_failure_keep_reserved_jacket_frame() {
        assertFalse(shouldShowInlineArtwork(imagesEnabled = true, attachmentAvailable = false, decoded = false))
        assertFalse(shouldShowInlineArtwork(imagesEnabled = false, attachmentAvailable = true, decoded = true))
        assertFalse(shouldShowInlineArtwork(imagesEnabled = true, attachmentAvailable = true, decoded = false))
        assertTrue(shouldShowInlineArtwork(imagesEnabled = true, attachmentAvailable = true, decoded = true))

        // When an attachment's declared dimensions are valid, fallback does not
        // collapse its frame. Unknown dimensions use the established jacket ratio.
        assertEquals(1.5f, frameAspect(ImageSource(available = true, width = 960, height = 640)), 0.0001f)
        assertEquals(JACKET_ASPECT, frameAspect(null), 0.0001f)
    }

    @Test
    fun full_size_loader_waits_for_an_explicit_action() {
        assertFalse(shouldLoadFullSize(explicitlyRequested = false, attachmentAvailable = true))
        assertFalse(shouldLoadFullSize(explicitlyRequested = true, attachmentAvailable = false))
        assertTrue(shouldLoadFullSize(explicitlyRequested = true, attachmentAvailable = true))
    }
}
