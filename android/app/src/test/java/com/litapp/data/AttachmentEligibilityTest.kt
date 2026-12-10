package com.litapp.data

import org.junit.Assert.*
import org.junit.Test

class AttachmentEligibilityTest {
    private val policy = AttachmentEligibility(
        categoryVerifiedIllustrated = true,
        imagePreferenceEnabled = true,
        targetWorkId = FixtureAttachment.WORK_ID,
        approvedHosts = setOf("media.example.test", "assets.example.test"),
    )

    @Test fun wrongWorkAndUnverifiedCategoryAreRejected() {
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(workId = "another-work")))
        assertNull(policy.copy(categoryVerifiedIllustrated = false).firstEligible(listOf(FixtureAttachment.candidate())))
    }

    @Test fun firstEligibleAttachmentInSourceOrderWins() {
        val later = FixtureAttachment.candidate(sourceOrder = 9).copy(mediaId = "later")
        val first = FixtureAttachment.candidate(sourceOrder = 2).copy(mediaId = "first")
        assertEquals("first", policy.firstEligible(listOf(later, first))?.mediaId)
    }

    @Test fun decorativeAndUnapprovedRedirectsAreRejected() {
        for (role in listOf(AttachmentRole.BANNER, AttachmentRole.AVATAR, AttachmentRole.RELATED_WORK, AttachmentRole.AD, AttachmentRole.TRACKER)) {
            assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(role = role)))
        }
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(finalUrl = "https://elsewhere.example/image.png")))
        assertTrue(policy.isEligible(FixtureAttachment.candidate().copy(finalUrl = "https://assets.example.test/image.png")))
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(originalUrl = "http://media.example.test/image.png")))
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(originalUrl = "https://user@media.example.test/image.png")))
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(finalUrl = "https://media.example.test:8443/image.png")))
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(finalUrl = "https://media.example.test/image.png#fragment")))
    }

    @Test fun formatDecodedSizeAndImagePreferenceAreEnforced() {
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(mimeType = "image/gif")))
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(declaredWidth = 5000, declaredHeight = 5000)))
        assertFalse(policy.isEligible(FixtureAttachment.candidate().copy(encodedBytes = 9L * 1024 * 1024)))
        assertNull(policy.copy(imagePreferenceEnabled = false).firstEligible(listOf(FixtureAttachment.candidate())))
        val candidate = FixtureAttachment.candidate()
        assertTrue(policy.isEligible(candidate))
        assertFalse(policy.canAcquire(candidate, networkAllowed = false))
        assertTrue(policy.canAcquire(candidate, networkAllowed = true))
    }

    @Test fun syntheticPositiveFixturePasses() {
        val candidate = FixtureAttachment.candidate()
        assertTrue(policy.isEligible(candidate))
        assertEquals(candidate, policy.firstEligible(listOf(candidate)))
        assertEquals("Illustration by Nora Field · Sample work attachment", FixtureAttachment.eligible().attribution)
    }
}
