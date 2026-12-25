package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderTypographyProfilesTest {

    private val white = ReaderColor(0xFFFFFFFF)
    private val black = ReaderColor(0xFF000000)

    private fun safeCustom(colors: ReaderProfileColors? = null) =
        ReaderTypographyProfile(
            fontFamily = ReaderFontFamily.Sans,
            fontWeight = 600,
            fontScale = 1.1f,
            lineSpacing = 1.7f,
            margin = 24f,
            paragraphSpacing = 20f,
            wordSpacing = 1f,
            characterSpacing = 0.2f,
            alignment = ReaderTextAlignment.Justified,
            colors = colors ?: ReaderProfileColors(background = white, text = black),
        )

    @Test
    fun defaultDayAndNightProfilesMatchCurrentReaderBehavior() {
        val profiles = ReaderTypographyProfiles.Default
        val day = profiles.day
        val night = profiles.night

        assertEquals(ReaderProfileMode.Day, profiles.active)
        assertEquals(ReaderTypographyProfile(), day)
        assertEquals(ReaderTypographyProfile.Day, day)
        assertEquals(ReaderTypographyProfile.Night, night)

        listOf(day, night).forEach { profile ->
            assertEquals(ReaderFontFamily.Serif, profile.fontFamily)
            assertEquals(400, profile.fontWeight)
            assertEquals(1.0f, profile.fontScale, 0.0001f)
            assertEquals(1.5f, profile.lineSpacing, 0.0001f)
            assertEquals(20f, profile.margin, 0.0001f)
            assertEquals(18f, profile.paragraphSpacing, 0.0001f)
            assertEquals(0f, profile.wordSpacing, 0.0001f)
            assertEquals(0f, profile.characterSpacing, 0.0001f)
            assertEquals(ReaderTextAlignment.Start, profile.alignment)
            assertTrue(profile.isValid())
            assertNull(profile.validationError())
        }
        assertEquals(ReaderProfileColorsDefaults.Day, day.colors)
        assertEquals(ReaderProfileColorsDefaults.Night, night.colors)
        assertEquals(profileCopy(day), day)
        assertEquals(ReaderTypographyProfiles(), profiles)
    }

    @Test
    fun contrastValidatorChecksWcagRatioForBodyText() {
        assertEquals(21.0, ReaderContrast.ratio(white, black), 0.05)
        assertEquals(1.0, ReaderContrast.ratio(white, white), 0.0001)
        assertNull(ReaderContrast.validateBodyText(ReaderProfileColors(background = white, text = black)))
        assertTrue(ReaderContrast.meetsBodyTextMinimum(ReaderProfileColors(background = white, text = black)))

        val lowContrast = ReaderProfileColors(
            background = white,
            text = ReaderColor(0xFF999999),
        )
        assertFalse(ReaderContrast.meetsBodyTextMinimum(lowContrast))
        val error = ReaderContrast.validateBodyText(lowContrast)
        assertNotNull(error)
        assertTrue(error!!.contains("4.5:1"))

        val translucent = ReaderProfileColors(
            background = white,
            text = ReaderColor(0x80FFFFFF),
        )
        assertTrue(ReaderContrast.validateBodyText(translucent)!!.contains("opaque"))

        assertThrows(IllegalArgumentException::class.java) {
            ReaderColor(0x100000000L)
        }
    }

    @Test
    fun previewDoesNotMutateAndSaveRequiresValidContrast() {
        val profiles = ReaderTypographyProfiles.Default
        val candidate = safeCustom()
        val preview = profiles.preview(ReaderProfileMode.Day, candidate)

        assertTrue(preview.isValid)
        assertNull(preview.validationError)
        assertNull(preview.contrastError)
        assertEquals(candidate, preview.profile)
        assertEquals(ReaderTypographyProfiles.Default, profiles)

        val saved = profiles.save(ReaderProfileMode.Day, candidate)
        assertNotNull(saved)
        assertEquals(candidate, saved!!.day)
        assertEquals(profiles.night, saved.night)
        assertEquals(profiles.active, saved.active)
        assertEquals(saved, preview.commit(profiles))

        val bad = candidate.copy(
            colors = ReaderProfileColors(background = white, text = ReaderColor(0xFFAAAAAA)),
        )
        assertFalse(bad.isValid())
        val badPreview = profiles.preview(ReaderProfileMode.Day, bad)
        assertFalse(badPreview.isValid)
        assertNotNull(badPreview.contrastError)
        assertNull(badPreview.commit(profiles))
        assertNull(profiles.save(ReaderProfileMode.Day, bad))
        assertEquals(ReaderTypographyProfiles.Default, profiles)
    }

    @Test
    fun dayAndNightSaveSelectAndResetIndependently() {
        val dayCustom = safeCustom()
        val nightCustom = safeCustom(
            colors = ReaderProfileColorsDefaults.Night,
        ).copy(fontFamily = ReaderFontFamily.Monospace, fontWeight = 500)

        val savedDay = ReaderTypographyProfiles.Default.save(ReaderProfileMode.Day, dayCustom)!!
        val selectedNight = savedDay.select(ReaderProfileMode.Night)
        assertEquals(ReaderProfileMode.Night, selectedNight.active)
        assertEquals(ReaderTypographyProfile.Night, selectedNight.activeProfile())

        val savedBoth = selectedNight.save(ReaderProfileMode.Night, nightCustom)!!
        assertEquals(dayCustom, savedBoth.day)
        assertEquals(nightCustom, savedBoth.night)
        assertEquals(ReaderProfileMode.Night, savedBoth.active)
        assertEquals(nightCustom, savedBoth.activeProfile())

        val resetDay = savedBoth.reset(ReaderProfileMode.Day)
        assertEquals(ReaderTypographyProfile.Day, resetDay.day)
        assertEquals(nightCustom, resetDay.night)
        assertEquals(savedBoth.active, resetDay.active)

        val resetNight = savedBoth.reset(ReaderProfileMode.Night)
        assertEquals(dayCustom, resetNight.day)
        assertEquals(ReaderTypographyProfile.Night, resetNight.night)

        assertEquals(ReaderTypographyProfiles.Default, savedBoth.resetAll())
    }

    @Test
    fun legacyDefaultsMigrateWithoutChangingDefaults() {
        val migrated = migrateLegacyReaderSettings()
        assertEquals(ReaderTypographyProfiles.Default, migrated)
        assertEquals(1.0f, migrated.day.fontScale, 0.0001f)
        assertEquals(1.5f, migrated.day.lineSpacing, 0.0001f)
        assertEquals(20f, migrated.day.margin, 0.0001f)
        assertEquals(18f, migrated.day.paragraphSpacing, 0.0001f)
        assertEquals(ReaderProfileMode.Day, migrated.active)
        assertEquals(ReaderProfileColorsDefaults.Day, migrated.day.colors)
        assertEquals(ReaderProfileColorsDefaults.Night, migrated.night.colors)

        val fromSnapshot = migrateLegacyReaderSettings(LegacyReaderSettings())
        assertEquals(ReaderTypographyProfiles.Default, fromSnapshot)
    }

    @Test
    fun legacyCustomTypographyAppliesAndClampsLikeTheOldStore() {
        val migrated = migrateLegacyReaderSettings(
            palette = "Night",
            fontScale = 1.2f,
            lineSpacing = 1.7f,
            margin = 28f,
        )
        assertEquals(ReaderProfileMode.Night, migrated.active)
        assertEquals(ReaderProfileColorsDefaults.Night, migrated.night.colors)
        assertEquals(ReaderProfileColorsDefaults.Day, migrated.day.colors)
        listOf(migrated.day, migrated.night).forEach { profile ->
            assertEquals(1.2f, profile.fontScale, 0.0001f)
            assertEquals(1.7f, profile.lineSpacing, 0.0001f)
            assertEquals(28f, profile.margin, 0.0001f)
            assertEquals(20.4f, profile.paragraphSpacing, 0.001f)
            assertEquals(ReaderFontFamily.Serif, profile.fontFamily)
            assertEquals(400, profile.fontWeight)
            assertEquals(ReaderTextAlignment.Start, profile.alignment)
            assertEquals(0f, profile.wordSpacing, 0.0001f)
            assertEquals(0f, profile.characterSpacing, 0.0001f)
            assertTrue(profile.isValid())
        }

        val clamped = migrateLegacyReaderSettings(
            palette = "AppTheme",
            fontScale = 9f,
            lineSpacing = 0.1f,
            margin = 100f,
        )
        assertEquals(1.35f, clamped.day.fontScale, 0.0001f)
        assertEquals(1.2f, clamped.day.lineSpacing, 0.0001f)
        assertEquals(32f, clamped.day.margin, 0.0001f)
        assertEquals(14.4f, clamped.day.paragraphSpacing, 0.001f)
        assertEquals(1.2f, clamped.night.lineSpacing, 0.0001f)

        val missing = migrateLegacyReaderSettings(
            fontScale = Float.NaN,
            lineSpacing = Float.POSITIVE_INFINITY,
            margin = null,
        )
        assertEquals(ReaderTypographyProfiles.Default, missing)
    }

    @Test
    fun legacyPaletteRemapsOnlyItsProfileAndKeepsTheOther() {
        val paper = migrateLegacyReaderSettings(palette = "paper")
        assertEquals(ReaderProfileMode.Day, paper.active)
        assertEquals(ReaderProfileColorsDefaults.Paper, paper.day.colors)
        assertEquals(ReaderProfileColorsDefaults.Night, paper.night.colors)

        val sepia = migrateLegacyReaderSettings(palette = "Sepia")
        assertEquals(ReaderProfileColorsDefaults.Sepia, sepia.day.colors)
        assertEquals(ReaderProfileColorsDefaults.Night, sepia.night.colors)

        val night = migrateLegacyReaderSettings(palette = "Night")
        assertEquals(ReaderProfileMode.Night, night.active)
        assertEquals(ReaderProfileColorsDefaults.Night, night.night.colors)

        val unknown = migrateLegacyReaderSettings(palette = "SomethingElse")
        assertEquals(ReaderProfileMode.Day, unknown.active)
        assertEquals(ReaderProfileColorsDefaults.Day, unknown.day.colors)
        assertEquals(ReaderProfileColorsDefaults.Night, unknown.night.colors)

        val base = ReaderTypographyProfiles.Default.copy(
            night = ReaderTypographyProfile.Night.copy(
                fontFamily = ReaderFontFamily.Monospace,
                colors = ReaderProfileColorsDefaults.Night,
            ),
            active = ReaderProfileMode.Night,
        )
        val preserved = migrateLegacyReaderSettings(base = base)
        assertEquals(ReaderFontFamily.Monospace, preserved.night.fontFamily)
        assertEquals(ReaderTypographyProfile.Day, preserved.day)
        assertEquals(ReaderProfileMode.Day, preserved.active)
    }

    @Test
    fun validationRejectsOutOfRangeValuesAndSanitizedRestoresDefaults() {
        val invalid = safeCustom().copy(fontScale = 2f, fontWeight = 50, margin = 1f)
        assertFalse(invalid.isValid())
        assertNotNull(invalid.validationError())

        val sanitized = invalid.sanitized()
        assertEquals(1.35f, sanitized.fontScale, 0.0001f)
        assertEquals(400, sanitized.fontWeight)
        assertEquals(12f, sanitized.margin, 0.0001f)
        assertTrue(sanitized.isValid())

        val badColors = safeCustom(
            colors = ReaderProfileColors(background = black, text = ReaderColor(0xFF222222)),
        )
        assertFalse(badColors.isValid())
        assertNotNull(ReaderContrast.validateBodyText(badColors.colors))
    }
}

private fun profileCopy(profile: ReaderTypographyProfile): ReaderTypographyProfile =
    ReaderTypographyProfile(
        fontFamily = profile.fontFamily,
        fontWeight = profile.fontWeight,
        fontScale = profile.fontScale,
        lineSpacing = profile.lineSpacing,
        margin = profile.margin,
        paragraphSpacing = profile.paragraphSpacing,
        wordSpacing = profile.wordSpacing,
        characterSpacing = profile.characterSpacing,
        alignment = profile.alignment,
        colors = profile.colors,
    )
