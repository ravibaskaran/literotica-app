package com.litapp.account

import java.lang.reflect.Modifier
import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinationRegistryTest {
    @Test
    fun every_account_destination_has_static_origin_and_target_or_breadcrumb() {
        assertEquals(16, DestinationRegistry.destinations.size)
        assertTrue(DestinationRegistry.validationErrors().toString(),
            DestinationRegistry.validationErrors().isEmpty())
        assertTrue(DestinationRegistry.destinations.all { it.officialOrigin != null && it.label.isNotBlank() })
        assertTrue(DestinationRegistry.destinations.all { it.target != null || !it.breadcrumb.isNullOrBlank() })
    }

    @Test
    fun only_the_documented_control_panel_root_has_an_actionable_target() {
        val targets = DestinationRegistry.destinations.filter { it.target != null }
        assertEquals(listOf(DestinationKey.CONTROL_PANEL), targets.map { it.key })
        assertEquals(URI("https://www.literotica.com/my/"), targets.single().target)
        assertEquals("2026-12-08", targets.single().lastValidated.toString())
        assertEquals(SignedOutTarget.SIGN_IN_PAGE, targets.single().signedOutTarget)
    }

    @Test
    fun required_session_is_static_metadata_with_explicit_unobserved_fallback() {
        val required = DestinationRegistry.destinations.filter { it.sessionDependency == SessionDependency.REQUIRED }
        assertTrue(required.isNotEmpty())
        assertTrue(required.all { it.signedOutTarget != null })
        assertTrue(required.any { it.signedOutTarget == SignedOutTarget.NOT_OBSERVED })
        assertTrue(required.none { it.signedOutTarget == SignedOutTarget.SIGN_IN_PAGE && it.key != DestinationKey.CONTROL_PANEL })
    }

    @Test
    fun destination_records_contain_only_navigation_metadata() {
        assertEquals(
            setOf("key", "label", "officialOrigin", "target", "breadcrumb", "lastValidated", "sessionDependency", "signedOutTarget"),
            Destination::class.java.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }
                .map { it.name }.toSet(),
        )
    }

    @Test
    fun rejects_missing_origin_and_missing_signed_out_observation() {
        val panel = DestinationRegistry.destinations.single { it.key == DestinationKey.CONTROL_PANEL }
        assertTrue(DestinationRegistry.validationErrors(listOf(panel.copy(officialOrigin = null)))
            .any { it.contains("official HTTPS Literotica origin is required") })
        assertTrue(DestinationRegistry.validationErrors(listOf(panel.copy(signedOutTarget = null)))
            .any { it.contains("explicit signed-out target observation") })
    }

    @Test
    fun rejects_non_https_or_unapproved_target_origins() {
        val panel = DestinationRegistry.destinations.single { it.key == DestinationKey.CONTROL_PANEL }
        val outside = panel.copy(target = URI("https://example.invalid/my/"))
        assertTrue(DestinationRegistry.validationErrors(listOf(outside)).any { it.contains("only the exact control panel root") })
        assertTrue(DestinationRegistry.validationErrors(listOf(outside)).any { it.contains("target must match its official origin") })

        val badOrigin = panel.copy(officialOrigin = URI("http://www.literotica.com"))
        assertTrue(DestinationRegistry.validationErrors(listOf(badOrigin)).any { it.contains("official HTTPS Literotica origin is required") })
    }

    @Test
    fun unverified_hash_routes_stay_breadcrumbs_without_validation_dates() {
        val unverified = DestinationRegistry.destinations.filter { it.target == null }
        assertTrue(unverified.isNotEmpty())
        assertFalse(unverified.any { it.lastValidated != null })
        val lists = DestinationRegistry.destinations.single { it.key == DestinationKey.LISTS }
        assertEquals("Account → My Favorites and Lists", lists.breadcrumb)
        assertTrue(lists.target == null)
    }
}
