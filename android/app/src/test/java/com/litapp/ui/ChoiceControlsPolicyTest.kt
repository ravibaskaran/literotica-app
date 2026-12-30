package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChoiceControlsPolicyTest {

    private val steps = listOf(15f, 17f, 19f, 21f, 24f, 28f)

    @Test
    fun stepper_availability_marks_both_limits_and_intermediate_values() {
        val low = stepperAvailability(steps, 15f)
        assertEquals(0, low.index)
        assertFalse(low.canDecrease)
        assertTrue(low.canIncrease)

        val middle = stepperAvailability(steps, 21f)
        assertEquals(3, middle.index)
        assertTrue(middle.canDecrease)
        assertTrue(middle.canIncrease)

        val high = stepperAvailability(steps, 28f)
        assertEquals(5, high.index)
        assertTrue(high.canDecrease)
        assertFalse(high.canIncrease)
    }

    @Test
    fun stepper_availability_and_steps_handle_older_values_between_steps() {
        val lowOld = stepperAvailability(steps, 17.4f)
        assertEquals(17f, steps[lowOld.index], 0f)
        val highOld = stepperAvailability(steps, 22.6f)
        assertEquals(24f, steps[highOld.index], 0f)

        assertEquals(15f, steppedValue(steps, 15f, -1), 0f)
        assertEquals(17f, steppedValue(steps, 15f, 1), 0f)
        assertEquals(28f, steppedValue(steps, 28f, 1), 0f)
        assertEquals(24f, steppedValue(steps, 28f, -1), 0f)
        assertEquals(24f, steppedValue(steps, 22.4f, 1), 0f)
        assertEquals(28f, steppedValue(steps, 22.6f, 1), 0f)
    }

    @Test
    fun stepper_handles_empty_lists_and_non_finite_values_without_crashing() {
        val empty = stepperAvailability(emptyList(), 21f)
        assertEquals(0, empty.index)
        assertFalse(empty.canDecrease)
        assertFalse(empty.canIncrease)
        assertEquals(21f, steppedValue(emptyList(), 21f, 1), 0f)

        val nonFinite = stepperAvailability(steps, Float.NaN)
        assertEquals(0, nonFinite.index)
        assertFalse(nonFinite.canDecrease)
        assertTrue(nonFinite.canIncrease)
    }

    @Test
    fun tag_chip_description_preserves_long_labels_and_does_not_duplicate_selection() {
        val longLabel = "A deliberately long translated filter label that must wrap completely"
        val selectable = tagChipDescription(longLabel, count = null, variant = TagChipVariant.Selectable)
        assertEquals(longLabel, selectable)
        assertFalse(selectable.contains("selected", ignoreCase = true))

        assertEquals("office, 42, opens story search", tagChipDescription("office", 42, TagChipVariant.Navigation))
        assertEquals("office, 42, remove filter", tagChipDescription("office", 42, TagChipVariant.Removable))
        assertEquals("custom", tagChipDescription("office", 42, TagChipVariant.Navigation, a11yLabel = "custom"))
    }
}
