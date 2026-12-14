package com.litapp

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import com.litapp.core.EndpointConfig
import com.litapp.core.LiteroticaApiClient
import com.litapp.core.Repo
import com.litapp.core.TokenVault
import com.litapp.ui.AppRoot
import com.litapp.ui.AppState
import com.litapp.ui.DarkPalette
import com.litapp.ui.ImagesStore
import com.litapp.ui.LightPalette
import com.litapp.ui.Palette
import com.litapp.ui.ReaderSettingsStore
import com.litapp.ui.ThemeMode
import com.litapp.ui.ThemeStore
import com.litapp.ui.luminance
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
        val endpointConfig = EndpointConfig.load(this)
        val apiClient = LiteroticaApiClient(endpointConfig)
        val tokenVault = TokenVault(this)
        val seedJson = runCatching {
            assets.open("seed.json").bufferedReader().use { it.readText() }
        }.getOrNull()

        setContent {
            val state = androidx.compose.runtime.remember {
                AppState(
                    repo = repo,
                    themeStore = themeStore,
                    readerSettingsStore = ReaderSettingsStore(this),
                    imagesStore = ImagesStore(this),
                    seedJson = seedJson,
                    apiClient = apiClient,
                    tokenVault = tokenVault,
                )
            }
            DisposableEffect(state) { onDispose { state.closeSearch() } }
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
    // The baseline draws dark status icons on the light palette and light icons
    // on the dark one, so the bars stay readable against the window colour.
    val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    val lightSurface = luminance(palette.bg) > 0.4
    controller.isAppearanceLightStatusBars = lightSurface
    controller.isAppearanceLightNavigationBars = lightSurface
}
