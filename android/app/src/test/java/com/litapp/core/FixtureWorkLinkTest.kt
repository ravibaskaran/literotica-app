package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FixtureWorkLinkTest {
    @Test fun bothPreviewsCarryOnlyTheExactCanonicalFixtureUrl() {
        val url = "https://fixture.invalid/work/lantern-crossing"
        val link = requireNotNull(FixtureWorkLink.fromCanonicalUrl(url))
        FixtureLinkAction.entries.forEach { action ->
            assertEquals(FixtureLinkPreview(action, url), link.preview(action))
        }
    }

    @Test fun rejectsOtherOriginsAndNonCanonicalFixtureLinks() {
        listOf(
            "https://example.com/work/one",
            "https://fixture.invalid/work/one?query=test",
            "https://fixture.invalid/work/one#section",
            "https://fixture.invalid:443/work/one",
            "https://fixture.invalid/work/./one",
        ).forEach { assertNull(FixtureWorkLink.fromCanonicalUrl(it)) }
    }
}
