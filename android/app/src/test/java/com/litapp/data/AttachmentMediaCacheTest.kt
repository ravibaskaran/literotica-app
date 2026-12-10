package com.litapp.data

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class AttachmentMediaCacheTest {
    private class FakeDecoder(var fail: Boolean = false) : AttachmentDecoder {
        var calls = 0
        var lastPixelLimit = 0L
        override fun decodeThumbnail(encoded: ByteArray, maxDecodedPixels: Long): DecodedThumbnail? {
            calls++
            lastPixelLimit = maxDecodedPixels
            return if (fail || encoded.contentEquals(byteArrayOf(0))) null else DecodedThumbnail(
                bytes = byteArrayOf(4, 5, 6), width = 20, height = 10,
            )
        }
    }

    @Test fun offlineMissDoesNotPopulateOrDecode() = withCache { cache, decoder, _ ->
        assertNull(cache.openThumbnail(FixtureAttachment.eligible()))
        assertEquals(0, decoder.calls)
    }

    @Test fun explicitCacheAllowsOfflineThumbnailAndFullSizeIsSeparate() = withCache { cache, decoder, _ ->
        val attachment = FixtureAttachment.eligible()
        assertTrue(cache.cacheThumbnail(attachment, byteArrayOf(1, 2)))
        assertEquals(1, decoder.calls)
        assertEquals(1_500_000L, decoder.lastPixelLimit)

        val thumbnail = cache.openThumbnail(attachment)
        assertNotNull(thumbnail)
        assertEquals(20, thumbnail!!.width)
        assertArrayEquals(byteArrayOf(4, 5, 6), thumbnail.bytes)
        assertEquals(2, decoder.calls)

        assertNull("thumbnail save does not read or populate full size", cache.openFullSize(attachment))
        assertTrue(cache.cacheFullSize(attachment, byteArrayOf(8, 9, 10)))
        assertArrayEquals(byteArrayOf(8, 9, 10), cache.openFullSize(attachment))
        assertEquals("opening full size does not decode", 2, decoder.calls)
    }

    @Test fun failedDecodeAndOversizeInputsFallBackWithoutPublishing() = withCache { cache, decoder, dir ->
        decoder.fail = true
        val attachment = FixtureAttachment.eligible()
        assertFalse(cache.cacheThumbnail(attachment, byteArrayOf(1)))
        assertNull(cache.openThumbnail(attachment))
        assertNull(cache.openFullSize(attachment))
        assertTrue(dir.listFiles().orEmpty().isEmpty())

        decoder.fail = false
        val limited = AttachmentMediaCache(dir, decoder, maxEncodedBytes = 2)
        assertFalse(limited.cacheThumbnail(attachment, byteArrayOf(1, 2, 3)))
        assertNull(limited.openThumbnail(attachment))
    }

    @Test fun malformedCachedThumbnailReturnsNull() = withCache { cache, decoder, dir ->
        val attachment = FixtureAttachment.eligible()
        assertTrue(cache.cacheThumbnail(attachment, byteArrayOf(1)))
        decoder.fail = true
        assertNull(cache.openThumbnail(attachment))
    }

    private fun withCache(test: (AttachmentMediaCache, FakeDecoder, File) -> Unit) {
        val directory = createTempDir(prefix = "litapp-attachment-test-")
        try {
            val decoder = FakeDecoder()
            test(AttachmentMediaCache(directory, decoder), decoder, directory)
        } finally {
            directory.deleteRecursively()
        }
    }
}
