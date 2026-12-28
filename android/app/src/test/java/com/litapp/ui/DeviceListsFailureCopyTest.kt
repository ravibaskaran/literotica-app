package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceListsFailureCopyTest {

    @Test
    fun failureMessagesAreDistinctAndNeverMislabelInputErrors() {
        val messages = DeviceListFailureAction.entries.map(::deviceListFailureMessage)
        assertEquals(messages.size, messages.toSet().size)
        for (message in messages) {
            assertTrue(message.isNotBlank())
            assertFalse(message.contains("Already in this list"))
            assertFalse(message.contains("Enter a name"))
        }
    }

    @Test
    fun nameDialogSeparatesBlankNameFromRepositoryFailure() {
        assertNull(
            deviceListNameDialogMessage(
                accepted = true,
                failed = false,
                action = DeviceListFailureAction.Create,
            ),
        )
        assertEquals(
            deviceListFailureMessage(DeviceListFailureAction.Create),
            deviceListNameDialogMessage(
                accepted = false,
                failed = false,
                action = DeviceListFailureAction.Create,
            ),
        )
        val failed = deviceListNameDialogMessage(
            accepted = false,
            failed = true,
            action = DeviceListFailureAction.Rename,
        )
        assertEquals(deviceListFailureMessage(DeviceListFailureAction.Rename), failed)
        assertFalse(failed!!.contains("Enter a name"))
    }

    @Test
    fun addDialogOnlyShowsAlreadyInListWhenRepositoryReportsNotAdded() {
        assertNull(deviceListAddDialogMessage(added = true, failed = false))
        assertEquals("Already in this list.", deviceListAddDialogMessage(added = false, failed = false))
        assertEquals(
            deviceListFailureMessage(DeviceListFailureAction.Add),
            deviceListAddDialogMessage(added = false, failed = true),
        )
        assertFalse(
            deviceListAddDialogMessage(added = false, failed = true)!!.contains("Already in this list"),
        )
    }
}
