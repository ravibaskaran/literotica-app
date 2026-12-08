package com.litapp.ui

import androidx.compose.ui.graphics.Color

/** One reader palette: the reading surface and the four roles drawn on it. */
data class ReaderPalette(
    val name: ReaderPaletteName,
    val background: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val rule: Color,
)

/**
 * The reader palette for [name]. `AppTheme` follows [app] and changes nothing;
 * Paper, Sepia and Night are derived values, not from the handoff, and need the
 * owner's sign-off:
 * - Paper is a warm off-white just off LightPalette.bg #FAF7EF, with the green
 *   cast pulled out, #F7F2E6.
 * - Sepia is that same surface warmed and darkened toward tan, #E9D9BE, for a
 *   longer session at lower screen light.
 * - Night is DarkPalette.bg #152521 flattened toward a neutral dark, #14161A,
 *   so a page does not glow green in a dark room.
 * Text, muted, accent and rule are then chosen per surface to clear the
 * thresholds ReaderPalettesTest enforces: 7.0:1 text, 4.5:1 muted, 3.0:1
 * accent and 1.5:1 rule against the background. The measured ratio is recorded
 * beside each value.
 */
fun readerPalette(name: ReaderPaletteName, app: Palette): ReaderPalette = when (name) {
    ReaderPaletteName.AppTheme -> appPaletteAsReader(app)
    ReaderPaletteName.Paper -> ReaderPalette(
        name = name,
        background = Color(0xFFF7F2E6),
        text = Color(0xFF23201A), // 14.54:1
        muted = Color(0xFF54503F), // 7.24:1
        accent = Color(0xFF98462B), // 5.79:1
        rule = Color(0xFFC4BBA4), // 1.71:1
    )
    ReaderPaletteName.Sepia -> ReaderPalette(
        name = name,
        background = Color(0xFFE9D9BE),
        text = Color(0xFF2F2318), // 11.01:1
        muted = Color(0xFF5F4C34), // 5.89:1
        accent = Color(0xFF85431F), // 5.37:1
        rule = Color(0xFFB79C74), // 1.89:1
    )
    ReaderPaletteName.Night -> ReaderPalette(
        name = name,
        background = Color(0xFF14161A),
        text = Color(0xFFEAE6DC), // 14.53:1
        muted = Color(0xFFADAAA1), // 7.80:1
        accent = Color(0xFFE7A87A), // 8.87:1
        rule = Color(0xFF3D434B), // 1.81:1
    )
}
