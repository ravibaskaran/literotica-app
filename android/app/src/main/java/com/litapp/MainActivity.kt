package com.litapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.filterNotNull
import com.litapp.core.DownloadConnection
import com.litapp.core.EndpointConfig
import com.litapp.core.LiteroticaApiClient
import com.litapp.core.Repo
import com.litapp.account.MemberVaultOwnerRegistry
import com.litapp.core.TokenVault
import com.litapp.listen.ListenPlaybackRuntime
import com.litapp.litxdb.LocalOnlyLitxdbAgeHandoff
import com.litapp.ui.AppRoot
import com.litapp.ui.AppState
import com.litapp.ui.DarkPalette
import com.litapp.ui.LightPalette
import com.litapp.ui.LitxdbTermsPreferences
import com.litapp.ui.MemberSeenMarkerPreferences
import com.litapp.ui.Palette
import com.litapp.ui.ReaderSettingsStore
import com.litapp.ui.ThemeMode
import com.litapp.ui.ThemeStore
import com.litapp.ui.luminance
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/**
 * The theme override is read once, synchronously, and applied to the window
 * before any content is composed, so a cold start never flashes the wrong
 * palette.
 */
private data class SharedStoryIntent(val id: Long, val text: String)

/** Retains the in-memory AppState across configuration changes only, never process death. */
private data class RetainedApp(
    val state: AppState,
    val connectionRef: AtomicReference<DownloadConnection>,
)

class MainActivity : ComponentActivity() {
    private var sharedStoryCounter = 0L
    private val sharedStoryIntent = mutableStateOf<SharedStoryIntent?>(null)
    private var appState: AppState? = null
    private var connectionRef: AtomicReference<DownloadConnection>? = null

    override fun onStart() {
        super.onStart()
        appState?.onAppForeground()
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            sharedTextFromIntent(intent)?.let { text ->
                sharedStoryIntent.value = SharedStoryIntent(++sharedStoryCounter, text)
            }
        }

        val themeStore = ThemeStore(applicationContext)
        val systemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val dark = when (themeStore.mode) {
            ThemeMode.System -> systemDark
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
        applyWindowColors(this, if (dark) DarkPalette else LightPalette)

        val retained = lastCustomNonConfigurationInstance as? RetainedApp
        val connectionRef = retained?.connectionRef ?: AtomicReference(currentDownloadConnection(this))
        this.connectionRef = connectionRef
        val state = retained?.state ?: run {
            val repo = Repo(File(filesDir, "litapp.db").absolutePath)
            val endpointConfig = EndpointConfig.load(this)
            val debugBuild = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
            val apiClient = LiteroticaApiClient(endpointConfig, diagnosticsAllowed = debugBuild)
            if (debugBuild && intent?.getBooleanExtra("page_diagnostics", false) == true) {
                apiClient.setStoryPageDiagnosticsEnabled(true)
            }
            val vaultOwner = MemberVaultOwnerRegistry.forProcess {
                TokenVault(applicationContext)
            }
            val seenMarkerStore = MemberSeenMarkerPreferences(applicationContext)
            AppState(
                repo = repo,
                themeStore = themeStore,
                readerSettingsStore = ReaderSettingsStore(applicationContext),
                apiClient = apiClient,
                vaultOwner = vaultOwner,
                seenMarkerStore = seenMarkerStore,
                networkStatus = { connectionRef.get() },
                listenController = ListenPlaybackRuntime.controller(applicationContext),
                litxdbTermsStore = LitxdbTermsPreferences(applicationContext),
                litxdbProviderEnabled = true,
                litxdbNetworkPolicyApproved = true,
                litxdbMechanism = LocalOnlyLitxdbAgeHandoff,
            )
        }
        appState = state

        setContent {
            DisposableEffect(state) {
                val connectivityManager =
                    getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val callback = object : ConnectivityManager.NetworkCallback() {
                    private fun refresh() {
                        connectionRef.set(currentDownloadConnection(this@MainActivity))
                        runOnUiThread { state.onNetworkChanged() }
                    }

                    override fun onAvailable(network: Network) = refresh()
                    override fun onLost(network: Network) = refresh()
                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) = refresh()
                }
                val registered = connectivityManager != null && runCatching {
                    connectivityManager.registerNetworkCallback(
                        NetworkRequest.Builder()
                            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            .build(),
                        callback,
                    )
                }.isSuccess
                onDispose {
                    if (registered) {
                        runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
                    }
                    // Rotation keeps the reading/search/account state for onRetainCustomNonConfigurationInstance;
                    // finish or process death closes it.
                    if (!isChangingConfigurations) {
                        if (appState === state) appState = null
                        state.close()
                        state.closeSearch()
                    }
                }
            }
            // The capture harness names a route through an intent extra. It is
            // honoured only in debuggable builds.
            val debuggable = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
            val route = if (debuggable) intent?.getStringExtra("route") else null
            com.litapp.ui.DebugRouteEffect(state, route)
            val handledSharedId = remember { mutableStateOf(0L) }
            LaunchedEffect(state.ready) {
                if (!state.ready) return@LaunchedEffect
                snapshotFlow { sharedStoryIntent.value }
                    .filterNotNull()
                    .collect { event ->
                        if (event.id != handledSharedId.value) {
                            handledSharedId.value = event.id
                            state.handleSharedText(event.text)
                        }
                    }
            }
            AppRoot(state)
        }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onRetainCustomNonConfigurationInstance(): Any? {
        val state = appState ?: return null
        val ref = connectionRef ?: return null
        return RetainedApp(state, ref)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedTextFromIntent(intent)?.let { text ->
            sharedStoryIntent.value = SharedStoryIntent(++sharedStoryCounter, text)
        }
    }
}

private fun sharedTextFromIntent(intent: Intent?): String? {
    if (intent?.action != Intent.ACTION_SEND) return null
    val mime = intent.type?.lowercase().orEmpty()
    if (!mime.startsWith("text/plain")) return null
    return intent.getStringExtra(Intent.EXTRA_TEXT)
}

private fun currentDownloadConnection(context: Context): DownloadConnection {
    val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return DownloadConnection.Offline
    val network = connectivityManager.activeNetwork ?: return DownloadConnection.Offline
    val capabilities = connectivityManager.getNetworkCapabilities(network)
        ?: return DownloadConnection.Offline
    if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
        return DownloadConnection.Offline
    }
    return when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> DownloadConnection.Wifi
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> DownloadConnection.Metered
        else -> DownloadConnection.Offline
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
