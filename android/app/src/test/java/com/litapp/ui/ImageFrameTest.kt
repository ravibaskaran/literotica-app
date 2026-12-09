package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageFrameTest {

    private val eligible = ImageSource(available = true, width = 1200, height = 800)

    @Test
    fun an_eligible_image_with_images_on_draws_the_attachment() {
        assertEquals(ImageFrame.Attachment, imageFrame(eligible, imagesEnabled = true))
    }

    @Test
    fun images_off_draws_the_jacket_even_for_an_eligible_image() {
        assertEquals(ImageFrame.Jacket, imageFrame(eligible, imagesEnabled = false))
    }

    @Test
    fun a_missing_denied_or_dimensionless_image_keeps_the_jacket() {
        assertEquals(ImageFrame.Jacket, imageFrame(null, imagesEnabled = true))
        assertEquals(
            ImageFrame.Jacket,
            imageFrame(ImageSource(available = false, width = 1200, height = 800), imagesEnabled = true),
        )
        assertEquals(
            ImageFrame.Jacket,
            imageFrame(ImageSource(available = true, width = 0, height = 0), imagesEnabled = true),
        )
    }

    @Test
    fun the_frame_keeps_the_image_aspect_and_falls_back_to_the_jacket_aspect() {
        assertEquals(1.5f, frameAspect(eligible), 0.0001f)
        assertEquals(JACKET_ASPECT, frameAspect(null), 0.0001f)
        assertEquals(
            JACKET_ASPECT,
            frameAspect(ImageSource(available = true, width = 0, height = 0)),
            0.0001f,
        )
    }
}
