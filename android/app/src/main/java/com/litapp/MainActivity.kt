package com.litapp

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.toArgb
import com.litapp.core.Repo
import com.litapp.ui.AppRoot
import com.litapp.ui.AppState
import com.litapp.ui.DarkPalette
import com.litapp.ui.ImagesStore
import com.litapp.ui.LightPalette
import com.litapp.ui.Palette
import com.litapp.ui.ReaderSettingsStore
import com.litapp.ui.ThemeMode
import com.litapp.ui.ThemeStore
import java.io.File

/**
 * The theme override is read once, synchronously, and applied to the window
 * before any content is composed, so a cold start never flashes the wrong
 * palette.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val themeStore = ThemeStore(this)
        val systemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val dark = when (themeStore.mode) {
            ThemeMode.System -> systemDark
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
        applyWindowColors(this, if (dark) DarkPalette else LightPalette)

        val repo = Repo(File(filesDir, "litapp.db").absolutePath)
        val seedJson = runCatching {
            assets.open("seed.json").bufferedReader().use { it.readText() }
        }.getOrNull()

        setContent {
            val state = androidx.compose.runtime.remember {
                AppState(repo, themeStore, ReaderSettingsStore(this), ImagesStore(this), seedJson)
            }
            // The capture harness names a route through an intent extra. It is
            // honoured only in debuggable builds.
            val debuggable = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
            val route = if (debuggable) intent?.getStringExtra("route") else null
            com.litapp.ui.DebugRouteEffect(state, route)
            AppRoot(state)
        }
    }
}

fun applyWindowColors(activity: Activity, palette: Palette) {
    activity.window.setBackgroundDrawable(ColorDrawable(palette.bg.toArgb()))
    activity.window.statusBarColor = palette.bg.toArgb()
    activity.window.navigationBarColor = palette.bg.toArgb()
}
