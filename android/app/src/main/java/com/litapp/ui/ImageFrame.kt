package com.litapp.ui

/**
 * What the reserved image frame of a work draws. The frame keeps the same
 * dimensions either way, so the layout below it never shifts.
 */
enum class ImageFrame { Jacket, Attachment }

/**
 * An eligible attachment as stored with a revision. Nothing in this build
 * produces one, so every frame currently falls back to the jacket; the type
 * exists so the decision is testable and the future path has a shape.
 */
data class ImageSource(
    val available: Boolean,
    val width: Int,
    val height: Int,
)

/** The baseline jacket aspect, measured from the renders at about 100 by 145 dp. */
const val JACKET_ASPECT = 0.69f

/**
 * An image is shown only when one is eligible, the reader has images on, and
 * its dimensions are known. Every other case draws the title jacket in the
 * same frame.
 */
fun imageFrame(source: ImageSource?, imagesEnabled: Boolean): ImageFrame =
    if (imagesEnabled && source != null && source.available && source.width > 0 && source.height > 0) {
        ImageFrame.Attachment
    } else {
        ImageFrame.Jacket
    }

/** The frame's aspect ratio, preserved from the image when it is known. */
fun frameAspect(source: ImageSource?): Float {
    val width = source?.width ?: 0
    val height = source?.height ?: 0
    return if (width > 0 && height > 0) width.toFloat() / height.toFloat() else JACKET_ASPECT
}
