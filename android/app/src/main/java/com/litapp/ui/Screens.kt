package com.litapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import com.litapp.core.LitLanguage
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.litapp.applyWindowColors
import com.litapp.core.DownloadFailureCategory
import com.litapp.core.DownloadFailureInput
import com.litapp.core.classifyDownloadFailure
import com.litapp.core.confirmedSeriesPartNumber
import com.litapp.core.downloadFailureUi
import com.litapp.core.downloadJobProgress
import com.litapp.core.downloadJobStateLabel
import com.litapp.core.downloadJobStatusText
import com.litapp.core.formatByteSize
import com.litapp.core.isDownloadStateActive
import com.litapp.core.ActionReason
import com.litapp.core.isPartialPageRevision
import com.litapp.core.pageNumberForOrdinal
import com.litapp.core.partialFooterLeft
import com.litapp.core.queueOfflineCount
import com.litapp.core.queueUnreadCount
import com.litapp.core.readerFetchFooterText
import com.litapp.core.readingHubCounts
import com.litapp.core.buildLibraryShelves
import com.litapp.core.buildLibraryShelfSections
import com.litapp.core.LibraryShelfKind
import com.litapp.core.ReadingSuggestion
import com.litapp.core.shouldMarkReachedEnd
import com.litapp.core.ReaderFontFamily
import com.litapp.core.ReaderTextAlignment
import com.litapp.core.DisplaySegment
import com.litapp.core.PaginatedReadingLayout
import com.litapp.core.PaginationOptions
import com.litapp.core.anchorForDisplayPage
import com.litapp.core.displayCoverageLabel
import com.litapp.core.displayPageForAnchor
import com.litapp.core.displayPageLabel
import com.litapp.core.paginateReading
import com.litapp.core.providerPageLabel
import com.litapp.core.resolveDisplayPage
import com.litapp.core.findCoverageMessage
import com.litapp.core.findCoverageMode
import com.litapp.data.Block
import com.litapp.data.DownloadJob
import com.litapp.data.ReadingEstimate
import com.litapp.data.ReadingQueueItem
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import com.litapp.data.readingStatusDetail
import com.litapp.data.readingStatusLabel
import com.litapp.data.wordCountLabel
import com.litapp.listen.ListenActiveRange
import com.litapp.listen.ListenConsentChoice
import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import kotlin.math.ceil
import kotlin.math.roundToInt

private val TOP_LEVEL = setOf(
    Route.Browse, Route.Search, Route.Library, Route.LiveAccount,
    Route.History, Route.DeviceLists, Route.Offline,
)

/** Screens reached from Library that keep the Library tab selected. */
private val LIBRARY_CHILDREN = setOf(
    Route.History, Route.DeviceLists, Route.Offline, Route.Journal, Route.ReadingInsights,
)

@Composable
fun AppRoot(state: AppState) {
    val configuration = LocalConfiguration.current
    val systemDark = (configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    val dark = when (state.themeMode) {
        ThemeMode.System -> systemDark
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val palette = if (dark) DarkPalette else LightPalette
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val libraryList = rememberLazyListState()
    val catalogue = remember { LiveCatalogueNavigation() }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var pendingLanguageChange by remember { mutableStateOf<Pair<LitLanguage, LanguageChangeWarning>?>(null) }
    val requestLanguageChange: (LitLanguage) -> Unit = { lang ->
        val decision = languageChangeDecision(
            current = state.language,
            requested = lang,
            narrationWouldStop = listenFollowSessionIsLive(state.listenState.workId, state.listenState.status),
        )
        when (decision.outcome) {
            LanguageChangeOutcome.Unchanged -> showLanguageSheet = false
            LanguageChangeOutcome.Apply -> {
                showLanguageSheet = false
                state.launchUiLoad { state.chooseLanguage(lang) }
            }
            LanguageChangeOutcome.Confirm -> decision.warning?.let { warning ->
                pendingLanguageChange = lang to warning
            }
        }
    }
    val back = {
        when (state.tab) {
            in liveCatalogueRoutes -> catalogue.back(state)
            Route.Reader -> state.closeReader()
            Route.CloudflareVerify -> state.cancelCloudflareVerify()
            else -> state.backToTab()
        }
    }
    BackHandler(enabled = state.tab == Route.LiveAccount && state.memberSelectedList != null) {
        state.closeMemberList()
    }
    // NX-12/NX-04: only the list actually hosting the open panel consumes Back for it.
    val storyInfoBackTarget = state.storyInfoPanelOnTab(state.tab)
    BackHandler(
        enabled = storyInfoBackTarget ||
            state.tab in liveCatalogueRoutes ||
            (state.tab == Route.Browse && state.browseHomeMode != BrowseHomeMode.New) ||
            (state.tab == Route.Search && state.searchFromBrowse) ||
            state.tab in setOf(
                Route.Details, Route.AdvancedFilters, Route.Reader, Route.ReaderSettings, Route.ListeningSettings,
                Route.Contents, Route.Find, Route.Privacy, Route.Appearance, Route.Settings, Route.About, Route.SaveDestination,
                Route.CloudflareVerify, Route.StoryComments, Route.HelpEditorial,
                Route.Journal, Route.ReadingInsights,
            ) || state.tab in LIBRARY_CHILDREN,
        onBack = {
            when {
                storyInfoBackTarget && state.collapseStoryInfo() -> Unit
                state.tab == Route.Browse && state.returnBrowseHomeToNew() -> Unit
                else -> back()
            }
        },
    )

    LaunchedEffect(Unit) { state.loadOnce() }
    SideEffect { activity?.let { applyWindowColors(it, palette) } }

    val densityTokens = densityTokensFor(state.layoutDensity)
    val selectDestination: (Route) -> Unit = { route ->
        if (route == Route.Search) {
            if (state.tab != Route.Search) state.openSearch(fromBrowse = false)
        } else {
            state.tab = route
        }
    }
    CompositionLocalProvider(
        LocalDensityTokens provides densityTokens,
        LocalIsDarkTheme provides dark,
    ) {
        MaterialTheme(colorScheme = materialColorScheme(palette, dark)) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val layout = navigationLayoutForWidth(maxWidth.value)
                when (layout) {
                    NavigationLayout.BottomBar -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.bg)
                                .systemBarsPadding()
                                .imePadding(),
                        ) {
                            AppRootContent(
                                state = state,
                                palette = palette,
                                scope = scope,
                                libraryList = libraryList,
                                catalogue = catalogue,
                                layout = layout,
                                onBack = back,
                                onOpenLanguage = { showLanguageSheet = true },
                                onSelectDestination = selectDestination,
                            )
                        }
                    }
                    NavigationLayout.NavigationRail -> {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.bg)
                                .systemBarsPadding()
                                .imePadding(),
                        ) {
                            if (state.tab in TOP_LEVEL) {
                                NavigationRail(
                                    current = state.tab,
                                    palette = palette,
                                    onSelect = selectDestination,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                val contentCap = contentMaxWidthDp(layout)
                                Column(
                                    modifier = if (contentCap != null) {
                                        Modifier.widthIn(max = contentCap.dp).fillMaxSize()
                                    } else {
                                        Modifier.fillMaxSize()
                                    },
                                ) {
                                    AppRootContent(
                                        state = state,
                                        palette = palette,
                                        scope = scope,
                                        libraryList = libraryList,
                                        catalogue = catalogue,
                                        layout = layout,
                                        onBack = back,
                                        onOpenLanguage = { showLanguageSheet = true },
                                        onSelectDestination = selectDestination,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (showLanguageSheet) {
                LanguageSheet(
                    selected = state.language,
                    palette = palette,
                    onSelect = requestLanguageChange,
                    onDismiss = { showLanguageSheet = false },
                )
            }
            pendingLanguageChange?.let { (lang, warning) ->
                AlertDialog(
                    onDismissRequest = { pendingLanguageChange = null },
                    title = { Text(warning.title, color = palette.ink, style = AppType.storyTitle) },
                    text = { Text(warning.message, color = palette.mut, style = AppType.body) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingLanguageChange = null
                                showLanguageSheet = false
                                state.launchUiLoad { state.chooseLanguage(lang) }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(warning.confirmLabel, color = palette.acc, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { pendingLanguageChange = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(warning.cancelLabel, color = palette.mut, fontSize = 14.sp)
                        }
                    },
                    containerColor = palette.panel,
                    titleContentColor = palette.ink,
                    textContentColor = palette.mut,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.AppRootContent(
    state: AppState,
    palette: Palette,
    scope: kotlinx.coroutines.CoroutineScope,
    libraryList: LazyListState,
    catalogue: LiveCatalogueNavigation,
    layout: NavigationLayout,
    onBack: () -> Unit,
    onOpenLanguage: () -> Unit,
    onSelectDestination: (Route) -> Unit,
) {
    // The reader and Cloudflare verification screen draw their own headers.
    if (state.tab != Route.Reader && state.tab != Route.CloudflareVerify) {
        when {
            state.tab == Route.Search && state.searchFromBrowse -> SubScreenBar(palette, onBack)
            state.tab in TOP_LEVEL -> WordmarkBar(state, palette, onOpenLanguage = onOpenLanguage)
            else -> SubScreenBar(palette, onBack)
        }
    }
    if (state.sharedStoryOpening) {
        Text(
            "Opening shared story…",
            color = palette.mut,
            fontSize = 12.5.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    state.sharedStoryNotice?.let { notice ->
        AccentStatusBanner(
            isChallenge = false,
            title = "Shared story",
            body = notice,
            palette = palette,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            TextButton(
                onClick = state::dismissSharedStoryNotice,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Dismiss", color = palette.act, fontWeight = FontWeight.Bold)
            }
        }
    }

    Box(modifier = Modifier.weight(1f)) {
        when {
            state.tab == Route.CloudflareVerify -> {
                val verifyUrl = state.cloudflareVerifyUrl ?: "https://literotica.com/"
                CloudflareVerifyScreen(
                    challengeUrl = verifyUrl,
                    palette = palette,
                    onVerified = { ua, cookies -> state.launchUiLoad { state.finishCloudflareVerify(ua, cookies) } },
                    onCancel = state::cancelCloudflareVerify,
                )
            }
            state.tab == Route.LiveAccount -> LiveAccountScreen(state, palette)
            state.tab == Route.About -> AboutScreen(palette)
            state.tab == Route.Settings -> SettingsDirectoryScreen(state, palette, onOpenLanguage)
            state.failure != null -> Column(Modifier.padding(22.dp)) {
                Text("Couldn’t load stories.", color = palette.ink)
                TextButton(onClick = { state.launchUiLoad { state.load() } }) { Text("Retry", color = palette.act) }
            }
            !state.ready -> Message("Loading…", palette)
            state.tab == Route.Browse || state.tab in liveCatalogueRoutes -> LiveCatalogueScreen(
                state,
                catalogue,
                palette,
                onOpenLanguage = onOpenLanguage,
            )
            state.tab == Route.Search -> SearchScreen(state, palette)
            state.tab == Route.AdvancedFilters -> SearchFiltersScreen(state, palette)
            state.tab == Route.Library -> LibraryScreen(state, palette, libraryList)
            state.tab == Route.Appearance -> AppearanceScreen(state, palette)
            state.tab == Route.Details -> DetailsScreen(state, palette, scope, catalogue)
            state.tab == Route.StoryComments -> StoryCommentsScreen(state, palette)
            state.tab == Route.HelpEditorial -> HelpAndEditorialScreen(palette)
            state.tab == Route.Reader -> ReaderScreen(
                state,
                palette,
                scope,
                proseMaxWidthDp = readerProseMaxWidthDp(layout),
            )
            state.tab == Route.Contents -> ContentsScreen(state, palette)
            state.tab == Route.Find -> FindScreen(state, palette)
            state.tab == Route.History -> HistoryScreen(state, palette)
            state.tab == Route.Privacy -> PrivacyScreen(state, palette)
            state.tab == Route.ReaderSettings -> ReaderSettingsScreen(state, palette)
            state.tab == Route.ListeningSettings -> ListenSettingsScreen(state, palette)
            state.tab == Route.SaveDestination -> SaveDestinationScreen(state, palette)
            state.tab == Route.DeviceLists -> DeviceListsScreen(state, palette)
            state.tab == Route.Offline -> OfflineScreen(state, palette)
            state.tab == Route.Journal -> JournalScreen(state, palette)
            state.tab == Route.ReadingInsights -> ReadingInsightsScreen(state, palette)
        }
    }

    if (state.tab in TOP_LEVEL && layout == NavigationLayout.BottomBar) {
        BottomBar(current = state.tab, palette = palette, onSelect = onSelectDestination)
    }
    LitxdbTermsDialog(state, palette)
}

@Composable
private fun WordmarkBar(state: AppState, palette: Palette, onOpenLanguage: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            "litapp.",
            color = palette.act,
            fontSize = 28.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Row {
            if (state.tab == Route.Browse) {
                IconButton(onClick = onOpenLanguage, modifier = Modifier.size(48.dp)) {
                    Icon(
                        LitIcons.Globe,
                        contentDescription = "Catalogue language, ${state.language.nativeName}",
                        tint = palette.act,
                    )
                }
            }
            IconButton(onClick = { state.openSettings() }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = palette.act)
            }
        }
    }
}

@Composable
internal fun SubScreenBar(palette: Palette, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.ink)
        }
    }
}

@Composable
private fun BottomBar(current: Route, palette: Palette, onSelect: (Route) -> Unit) {
    val items = listOf(
        Triple(Route.Browse, "Browse", Icons.Filled.Home),
        Triple(Route.Search, "Search", Icons.Filled.Search),
        Triple(Route.Library, "Library", Icons.AutoMirrored.Filled.List),
        Triple(Route.LiveAccount, "Account", Icons.Filled.Person),
    )
    Column(modifier = Modifier.fillMaxWidth().background(palette.bg)) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
        items.forEach { (route, label, icon) ->
            val selected = route == current ||
                (route == Route.Library && current in LIBRARY_CHILDREN)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onSelect(route) },
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            if (selected) palette.soft else Color.Transparent,
                            RoundedCornerShape(16.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (selected) palette.act else palette.mut,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    label,
                    color = if (selected) palette.act else palette.mut,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2,
                    softWrap = true,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        }
    }
}

@Composable
private fun NavigationRail(current: Route, palette: Palette, onSelect: (Route) -> Unit) {
    val items = listOf(
        Triple(Route.Browse, "Browse", Icons.Filled.Home),
        Triple(Route.Search, "Search", Icons.Filled.Search),
        Triple(Route.Library, "Library", Icons.AutoMirrored.Filled.List),
        Triple(Route.LiveAccount, "Account", Icons.Filled.Person),
    )
    Row(
        modifier = Modifier
            .width(88.dp)
            .fillMaxHeight()
            .background(palette.bg),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { (route, label, icon) ->
                val selected = route == current ||
                    (route == Route.Library && current in LIBRARY_CHILDREN)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelect(route) },
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                if (selected) palette.soft else Color.Transparent,
                                RoundedCornerShape(16.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (selected) palette.act else palette.mut,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        label,
                        color = if (selected) palette.act else palette.mut,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 2,
                        softWrap = true,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(palette.rule),
        )
    }
}

@Composable
private fun Message(text: String, palette: Palette) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = palette.mut, fontSize = 16.sp)
    }
}

@Composable
private fun Kicker(text: String, color: Color) {
    Text(
        text.uppercase(),
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun SerifTitle(text: String, palette: Palette, size: Int = 36) {
    Text(text, color = palette.ink, fontSize = size.sp, fontFamily = FontFamily.Serif)
}

@Composable
private fun DetailsScreen(
    state: AppState,
    palette: Palette,
    scope: kotlinx.coroutines.CoroutineScope,
    catalogue: LiveCatalogueNavigation,
) {
    val work = state.selected ?: return
    val partialIncomplete = state.isPartialWork(work.id)
    val wordCount = if (partialIncomplete) {
        state.loadedWordCount(work.id).takeIf { it > 0 } ?: work.wordCount
    } else {
        work.wordCount
    }
    val readingStatus = state.readingStatusFor(work.id)
    val readingEstimate = state.readingEstimateFor(work.id, wordCount)
    val minutes = readingEstimate?.totalMinutes?.takeIf {
        !partialIncomplete && readingStatus != ReadingStatus.Completed
    } ?: 0
    val liveSub = state.liveSubmissions[work.id]
    val isLiveWork = state.hasSiteIdentity(work)
    val activeJob = state.downloadJobFor(work.id)?.takeIf { isDownloadStateActive(it.state) }
    val actionStates = state.storyActionStatesFor(liveSub, work)
    LaunchedEffect(work.id) {
        state.loadDetailsSimilarIfNeeded()
    }

    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current
    val listState = catalogue.detailsList(work.id)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(density.sectionGap),
    ) {
        item {
            FieldLabel("Story details", palette, modifier = Modifier.padding(top = 4.dp))
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Jacket(
                    coverKey = work.coverKey,
                    title = work.title,
                    category = work.category,
                    surface = palette.soft,
                    modifier = Modifier.width(74.dp).height(74.dp / JACKET_ASPECT),
                )
                Column(modifier = Modifier.padding(start = 14.dp)) {
                    Text(
                        work.category,
                        color = palette.acc,
                        style = AppType.control,
                    )
                    Text(
                        work.title,
                        color = palette.ink,
                        style = AppType.screenTitle.copy(fontSize = 26.sp, lineHeight = 31.sp),
                        modifier = Modifier.padding(top = 3.dp),
                    )
                    Text(
                        work.author,
                        color = palette.act,
                        style = AppType.control,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (wordCount > 0) MetadataChicklet(wordCountLabel(formatWords(wordCount), partialIncomplete), palette)
                if (minutes > 0) MetadataChicklet("$minutes min", palette)
                MetadataChicklet(readingStatusDetail(readingStatus, readingEstimate, partialIncomplete), palette)
                if (liveSub != null && liveSub.rateAll > 0.0) {
                    MetadataChicklet(String.format(java.util.Locale.US, "%.1f ★", liveSub.rateAll), palette)
                }
                if (liveSub?.contestWinner == true) {
                    TagChip("Contest winner", TagChipVariant.Static, palette)
                }
            }
            val cleanedSynopsis = remember(liveSub?.description) {
                StorySynopsisPolicy.clean(liveSub?.description)
            }
            if (cleanedSynopsis.isNotBlank()) {
                Text(
                    cleanedSynopsis,
                    color = palette.mut,
                    style = AppType.body,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val storyTags = liveSub?.tags.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (storyTags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    storyTags.forEach { tag ->
                        TagChip(
                            label = tag,
                            variant = TagChipVariant.Navigation,
                            palette = palette,
                            leadingHash = true,
                            a11yLabel = "$tag, opens story search",
                            onClick = { state.openSearchFromTags(setOf(tag), Route.Details) },
                        )
                    }
                }
                Text(
                    "Tags open story search.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        item {
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
                onRetry = { state.launchUiLoad { state.retryLastLiveSubmission() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
            )
        }

        item {
            val canReadLocal = work.blockCount > 0 && actionStates.read.enabled
            val canReadLive = !canReadLocal && liveSub != null && actionStates.read.enabled && !work.isDeferredMedia()
            val downloadAllowed = state.selectedIsDownloaded ||
                (actionStates.download.enabled && state.detailsAvailabilityBlockedReason == null)
            val showSaveAction = actionStates.download.visible || actionStates.removeDownload.visible
            if (actionStates.read.visible || showSaveAction) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canReadLocal) {
                        Box(modifier = Modifier.weight(1f)) {
                            PrimaryButton(
                                label = state.storyPrimaryLabel(work.id),
                                palette = palette,
                                onClick = { state.launchUiLoad { state.openReader(work) } },
                            )
                        }
                    } else if (canReadLive && liveSub != null) {
                        Box(modifier = Modifier.weight(1f)) {
                            PrimaryButton(
                                label = state.storyPrimaryLabel(work.id),
                                palette = palette,
                                enabled = !state.liveReaderLoading,
                                onClick = { state.launchUiLoad { state.openLiveSubmission(liveSub) } },
                            )
                        }
                    } else if (actionStates.read.visible) {
                        Box(modifier = Modifier.weight(1f)) {
                            PrimaryButton(
                                label = if (actionStates.read.reason == ActionReason.Offline) "Read offline" else state.storyPrimaryLabel(work.id),
                                palette = palette,
                                enabled = false,
                                onClick = {},
                            )
                        }
                    }
                    if (showSaveAction) {
                        val saveEnabled = !state.detailsDownloadBusy && when {
                            state.selectedIsDownloaded -> actionStates.removeDownload.enabled
                            // Running/paused/error jobs are controlled by DownloadJobActions only.
                            activeJob != null -> false
                            else -> actionStates.download.enabled && state.detailsAvailabilityBlockedReason == null
                        }
                        val saveLabel = when {
                            state.detailsDownloadBusy && state.selectedIsDownloaded -> "Removing…"
                            state.detailsDownloadBusy -> "Saving…"
                            state.selectedIsDownloaded -> "Saved"
                            activeJob != null -> when (activeJob.state) {
                                "paused" -> "Paused"
                                "waiting" -> "Waiting"
                                "failed" -> "Failed"
                                else -> "Saving…"
                            }
                            actionStates.download.reason == ActionReason.DownloadDenied -> "Locked"
                            actionStates.download.reason == ActionReason.Offline -> "Offline"
                            state.detailsAvailabilityBlockedReason != null -> "Unavailable"
                            actionStates.download.enabled -> "Save"
                            else -> "Unavailable"
                        }
                        Row(
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (state.selectedIsDownloaded) palette.soft else ChickletPalettes.cardSurface(dark),
                                    RoundedCornerShape(12.dp),
                                )
                                .border(1.dp, ChickletPalettes.cardBorder(dark), RoundedCornerShape(12.dp))
                                .clickable(enabled = saveEnabled, role = Role.Button) {
                                    scope.launch {
                                        when {
                                            state.selectedIsDownloaded -> state.removeSelectedDownload()
                                            activeJob != null -> Unit
                                            else -> state.downloadSelectedWork()
                                        }
                                    }
                                }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = when {
                                        state.selectedIsDownloaded -> "Remove offline copy. Keeps reading position, history, bookmarks, and local lists."
                                        activeJob != null -> "Download ${downloadJobStatusText(activeJob)}"
                                        downloadAllowed -> "Download for offline reading"
                                        actionStates.download.reason == ActionReason.DownloadDenied -> "Downloads are off for this story"
                                        actionStates.download.reason == ActionReason.Offline -> "Offline. Connect to download this story"
                                        actionStates.download.reason == ActionReason.UnknownEligibility -> "Download availability is unknown. Use Check availability."
                                        else -> "Download is unavailable right now"
                                    }
                                }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                if (downloadAllowed || state.selectedIsDownloaded) LitIcons.Download else LitIcons.Lock,
                                contentDescription = null,
                                tint = if (saveEnabled) palette.act else palette.mut,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                saveLabel,
                                color = if (saveEnabled) palette.act else palette.mut,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (showSaveAction && !state.selectedIsDownloaded && activeJob == null &&
                    actionStates.download.reason == ActionReason.UnknownEligibility
                ) {
                    AppButton(
                        label = if (state.detailsAvailabilityChecking) "Checking…" else "Check availability",
                        onClick = { state.launchUiLoad { state.checkDownloadAvailability() } },
                        palette = palette,
                        enabled = !state.detailsAvailabilityChecking && !state.detailsDownloadBusy,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (actionStates.read.visible && !canReadLocal && !canReadLive) {
                    val readReason = when (actionStates.read.reason) {
                        ActionReason.Offline -> "Offline. Connect to read this story; no saved copy is on this device."
                        ActionReason.NetworkUnavailable -> "Literotica is unreachable right now. Try again when connected."
                        ActionReason.DeferredMedia -> "This format isn't supported in LitApp."
                        ActionReason.MissingPublicIdentity -> "Story details are incomplete, so reading is unavailable."
                        else -> "Reading is unavailable right now."
                    }
                    Text(
                        readReason,
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                val detailsChallengeUrl = state.detailsDownloadChallengeUrl
                    ?: activeJob?.let { state.downloadChallengeUrlFor(it.workId) }
                if (showSaveAction) {
                    activeJob?.let { job ->
                        Text(
                            downloadJobStatusText(job),
                            color = if (job.state == "failed") palette.acc else palette.mut,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        DownloadJobActions(
                            job = job,
                            palette = palette,
                            onPause = { scope.launch { state.pauseDownloadJob(work.id) } },
                            onResume = { scope.launch { state.resumeDownloadJob(work.id) } },
                            onRetry = { scope.launch { state.retryDownloadJob(work.id) } },
                            onCancel = { scope.launch { state.cancelDownloadJob(work.id) } },
                            challengeHandledExternally = state.detailsDownloadError != null || detailsChallengeUrl != null,
                            verifyUrl = detailsChallengeUrl,
                            onVerify = { url ->
                                state.openCloudflareVerify(url) {
                                    state.retryDetailsRecovery(work.id)
                                }
                            },
                        )
                    }
                    if (state.selectedIsDownloaded) {
                        Text(
                            "Offline copy saved.",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    } else if (!downloadAllowed && state.detailsDownloadMessage == null) {
                        val downloadReason = state.detailsAvailabilityBlockedReason ?: when (actionStates.download.reason) {
                            ActionReason.DownloadDenied -> "Downloads are off for this story."
                            ActionReason.Offline -> "Offline. Connect to download this story."
                            ActionReason.UnknownEligibility -> "Download availability is unknown."
                            else -> "Download is unavailable right now."
                        }
                        Text(
                            downloadReason,
                            color = palette.mut,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    state.detailsDownloadMessage?.let { msg ->
                        Text(msg, color = palette.act, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
                    }
                    val downloadFailure = state.detailsDownloadError?.let { message ->
                        classifyDownloadFailure(
                            DownloadFailureInput(
                                lastError = message,
                                challengeUrl = detailsChallengeUrl,
                                jobState = "failed",
                            ),
                        )
                    }
                    LiveStatusBanner(
                        error = state.detailsDownloadError,
                        challengeUrl = detailsChallengeUrl,
                        palette = palette,
                        onRetry = if (downloadFailure == null) {
                            null
                        } else {
                            downloadFailure.takeIf {
                                it.retryable ||
                                    (it.category == DownloadFailureCategory.Challenge && detailsChallengeUrl == null)
                            }?.let {
                                {
                                    state.launchUiLoad { state.retryDetailsRecovery(work.id) }
                                }
                            }
                        },
                        onVerifyInApp = { url ->
                            val workId = work.id
                            state.openCloudflareVerify(url) {
                                state.launchUiLoad { state.retryDetailsRecovery(workId) }
                            }
                        },
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        item {
            val label = if (readingStatus == ReadingStatus.Completed) "Mark as unread" else "Mark as read"
            TextButton(
                onClick = {
                    scope.launch {
                        val target = if (state.readingStatusFor(work.id) == ReadingStatus.Completed) {
                            ReadingStatus.Unread
                        } else {
                            ReadingStatus.Completed
                        }
                        state.markReadingStatus(work.id, target)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = label },
            ) {
                Text(label, color = palette.act, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (actionStates.removeFromQueue.visible) {
                    Text(
                        "In reading queue",
                        color = palette.mut,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 14.dp),
                    )
                    TextButton(
                        onClick = { scope.launch { state.removeFromReadingQueue(work.id) } },
                        enabled = actionStates.removeFromQueue.enabled,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Remove ${work.title} from reading queue" },
                    ) {
                        Text("Remove from queue", color = palette.acc, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else if (actionStates.addToQueue.visible) {
                    TextButton(
                        onClick = { scope.launch { state.addToReadingQueue(work) } },
                        enabled = actionStates.addToQueue.enabled,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Add ${work.title} to reading queue" },
                    ) {
                        Text("Add to reading queue", color = palette.act, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            GroupedCard(palette = palette) {
                val hasAuthor = actionStates.openAuthor.visible && liveSub != null
                val hasSeries = actionStates.openSeries.visible
                val showDeviceList = actionStates.addToDeviceList.visible || actionStates.removeFromDeviceList.visible
                if (showDeviceList) {
                    GroupedRow(
                        title = if (actionStates.removeFromDeviceList.visible) "Manage device reading lists" else "Save to reading list",
                        subtitle = "Device reading lists",
                        icon = LitIcons.Bookmark,
                        palette = palette,
                        showDivider = hasAuthor || hasSeries,
                        onClick = { state.openSaveDestination(work) },
                    )
                }
                if (hasAuthor && liveSub != null) {
                    GroupedRow(
                        title = liveSub.authorName.ifBlank { work.author },
                        subtitle = "View author profile",
                        icon = Icons.Filled.Person,
                        palette = palette,
                        showDivider = hasSeries,
                        onClick = {
                            if (actionStates.openAuthor.enabled) {
                                state.launchUiLoad { state.openLiveAuthor(liveSub.authorId, liveSub.authorName.ifBlank { work.author }) }
                            }
                        },
                    )
                }
                if (hasSeries && liveSub?.series != null) {
                    val series = liveSub.series
                    GroupedRow(
                        title = series.title.ifBlank { "Series" },
                        subtitle = "View series works",
                        icon = LitIcons.BookOpen,
                        palette = palette,
                        showDivider = false,
                        onClick = {
                            if (actionStates.openSeries.enabled) {
                                state.launchUiLoad { state.openLiveSeries(series.id, series.title) }
                            }
                        },
                    )
                }
            }
        }

        if (isLiveWork) {
            if (state.similarLoading) {
                item {
                    Text("Loading similar stories…", color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                }
            } else if (state.similarError != null || state.similarChallengeUrl != null) {
                item {
                    LiveStatusBanner(
                        error = state.similarError,
                        challengeUrl = state.similarChallengeUrl,
                        palette = palette,
                        onRetry = { state.launchUiLoad { state.loadDetailsSimilarIfNeeded() } },
                        onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.loadDetailsSimilarIfNeeded() } },
                    )
                }
            } else if (state.similarStories.isNotEmpty()) {
                val similarInfoKey = StoryDisclosureState.listKey("Details", "similar", query = state.selected?.id.orEmpty())
                item {
                    LaunchedEffect(similarInfoKey, state.similarStories.map { it.workId }) {
                        state.syncStoryInfo(similarInfoKey, state.similarStories.take(10).map { it.workId })
                    }
                    SerifTitle("Similar stories", palette, size = 24)
                }
                items(state.similarStories.take(10), key = { it.workId }) { sim ->
                    LiveSubmissionRow(
                        sim,
                        palette,
                        isSaved = sim.workId in state.downloadedIds,
                        expanded = state.storyInfoOpen(similarInfoKey, sim.workId),
                        withInfo = true,
                        primaryLabel = state.storyPrimaryLabel(sim.workId),
                        onToggleInfo = { state.toggleStoryInfo(similarInfoKey, sim.workId) },
                    ) { state.openLiveDetails(sim) }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetadataChicklet(text: String, palette: Palette) {
    TagChip(text, TagChipVariant.Static, palette)
}

@Composable
private fun PrimaryButton(label: String, palette: Palette, onClick: () -> Unit, enabled: Boolean = true) {
    AppButton(
        label = label,
        onClick = onClick,
        palette = palette,
        enabled = enabled,
        style = AppButtonStyle.Primary,
        modifier = Modifier.fillMaxWidth(),
    )
}

internal enum class OfflineLibraryViewState { Empty, DeferredOnly, Results }

internal fun offlineLibraryViewState(totalOfflineCount: Int, visibleCount: Int): OfflineLibraryViewState = when {
    totalOfflineCount <= 0 -> OfflineLibraryViewState.Empty
    visibleCount <= 0 -> OfflineLibraryViewState.DeferredOnly
    else -> OfflineLibraryViewState.Results
}

@Composable
private fun LibraryScreen(state: AppState, palette: Palette, listState: LazyListState) {
    val scope = rememberCoroutineScope()
    val stories = state.offline.filterNot(Work::isDeferredMedia)
    val offlineState = offlineLibraryViewState(state.offline.size, stories.size)
    var retry by remember { mutableStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(retry) {
        failed = false
        try {
            state.refreshDownloads()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    val density = LocalDensityTokens.current
    val discoveryResult = remember(
        state.explainableDiscoveryEnabled,
        state.discoveryHiddenIds,
        state.works,
        state.offline,
        state.history,
        state.saved,
        state.readingStates,
        state.searchSpec.filters,
        state.seriesInfoCache,
        state.liveSubmissions,
    ) { state.explainableDiscovery() }
    val shelves = remember(
        state.works,
        state.offline,
        state.readingStates,
        state.seriesInfoCache,
        state.readingInsightsEnabled,
        state.readingInsightsState.sessions.size,
    ) {
        buildLibraryShelves(
            works = (state.works + state.offline).distinctBy { it.id },
            readingStates = state.readingStates,
            series = state.seriesInfoCache.values.toList(),
            estimateMinutes = { work -> state.readingEstimateFor(work.id, work.wordCount)?.totalMinutes },
        ).filter { !it.empty }
    }
    val shelfSections = remember(
        state.works,
        state.saved,
        state.offline,
        state.history,
        state.readingQueue,
        state.readingStates,
        state.readingInsightsEnabled,
    ) {
        buildLibraryShelfSections(
            works = state.works,
            saved = state.saved,
            offline = state.offline,
            history = state.history,
            queue = state.readingQueue,
            resumeEntries = emptyList(),
            statusForWorkId = { workId -> state.readingStatusFor(workId) },
        )
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Library",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.semantics { heading() },
                )
                SourceBadge("On this device", SourceKind.Local, palette)
            }
        }
        item {
            Column(modifier = Modifier.padding(bottom = 10.dp)) {
                FlowChip(
                    label = "Wi-Fi only downloads",
                    selected = state.wifiOnlyDownloads,
                    palette = palette,
                    onClick = { state.setWifiOnlyDownloads(!state.wifiOnlyDownloads) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    a11yLabel = "Wi-Fi only downloads",
                )
            }
        }
        if (state.activeDownloadJobs.isNotEmpty()) {
            item {
                FieldLabel("Download jobs", palette, modifier = Modifier.padding(bottom = 4.dp))
            }
            items(state.activeDownloadJobs, key = { "job:${it.workId}" }) { job ->
                DownloadJobRowCard(job, palette, state, scope)
            }
        }
        item {
            Column {
                FieldLabel("Downloaded offline", palette, modifier = Modifier.padding(bottom = 4.dp))
                state.downloadStorage?.takeIf { it.savedBytes > 0 || it.cacheBytes > 0 }?.let { usage ->
                    Text(
                        "Saved offline: ${formatByteSize(usage.savedBytes)} · Temporary cache: ${formatByteSize(usage.cacheBytes)}",
                        color = palette.mut,
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
        }
        if (failed) item {
            AccentStatusBanner(
                isChallenge = false,
                title = "Couldn’t load downloads",
                body = null,
                palette = palette,
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                TextButton(onClick = { retry++ }) { Text("Retry", color = palette.act, fontWeight = FontWeight.Bold) }
            }
        }
        if (!failed && offlineState != OfflineLibraryViewState.Results) item {
            val deferredOnly = offlineState == OfflineLibraryViewState.DeferredOnly
            EmptyStateIllustration(
                icon = LitIcons.Download,
                title = if (deferredOnly) "No supported offline stories" else "No offline downloads yet",
                body = if (deferredOnly) {
                    "Saved audio and poetry aren't supported in LitApp. Save a text story from its details page."
                } else {
                    "Save a story for offline reading from its details page. Downloads stay on this device."
                },
                palette = palette,
                ctaLabel = "Browse stories",
                onCta = { state.tab = Route.Browse },
            )
        }
        val savedBytesByWork = state.downloadStorage?.works?.associate { it.workId to it.bytes }.orEmpty()
        val downloadsInfoKey = StoryDisclosureState.listKey("Library", "downloads")
        item(key = "downloads-info-sync") {
            LaunchedEffect(downloadsInfoKey, stories.map { it.id }) {
                state.syncStoryInfo(downloadsInfoKey, stories.map { it.id })
            }
        }
        items(stories, key = { it.id }) { work ->
            val savedBytes = savedBytesByWork[work.id]
            StoredRow(
                work = work,
                palette = palette,
                onOpen = { state.launchUiLoad { state.openReader(work) } },
                savedBytes = savedBytes,
                // Removing the local copy must not depend on storage-usage reporting being available.
                onRemove = { scope.launch { state.removeDownloadedCopy(work.id) } },
                status = state.readingStatusFor(work.id),
                estimate = state.readingEstimateFor(work.id, work.wordCount),
                partialIncomplete = state.isPartialWork(work.id),
                synopsis = state.synopsisForWork(work),
                expanded = state.storyInfoOpen(downloadsInfoKey, work.id),
                onToggleInfo = { state.toggleStoryInfo(downloadsInfoKey, work.id) },
            )
        }
        state.queueNotice?.let { notice ->
            item(key = "queue-notice") {
                AccentStatusBanner(
                    isChallenge = false,
                    title = "Reading hub",
                    body = notice,
                    palette = palette,
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    TextButton(
                        onClick = state::dismissQueueNotice,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Dismiss", color = palette.act, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        val queue = state.readingQueue
        val queueInfoKey = StoryDisclosureState.listKey("Library", "queue")
        val continueInfoKey = StoryDisclosureState.listKey("Library", "continue")
        val queueUnread = queueUnreadCount(queue) { state.readingStatusFor(it) }
        val queueOffline = queueOfflineCount(queue, state.downloadedIds)
        val continueEntries = state.continueReadingEntries
        val statuses = state.readingStatusesByWorkId()
        val hubWorksById = (
            state.works + state.offline + state.history + state.liveSubmissions.values.map { it.toWork() }
            ).associateBy { it.id }
        val hubCounts = readingHubCounts(statuses, hubWorksById)
        val inProgressCount = hubCounts.inProgress
        val completedCount = hubCounts.completed
        val savedOfflineCount = state.offline.count { !it.isDeferredMedia() }
        item(key = "reading-hub-header") {
            Column(modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)) {
                SectionKicker("Reading hub", palette)
                if (state.showReadingHubCounts) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TagChip("In progress $inProgressCount", TagChipVariant.Static, palette)
                        TagChip("Completed $completedCount", TagChipVariant.Static, palette)
                        TagChip("Saved offline $savedOfflineCount", TagChipVariant.Static, palette)
                    }
                }
            }
        }
        item(key = "continue-reading-header") {
            Column {
                SectionHeading("Continue reading", palette)
                if (continueEntries.isEmpty()) {
                    Text(
                        "No stories in progress.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                    )
                }
            }
        }
        if (continueEntries.isNotEmpty()) {
            item(key = "continue-info-sync") {
                LaunchedEffect(continueInfoKey, continueEntries.map { it.workId }) {
                    state.syncStoryInfo(continueInfoKey, continueEntries.map { it.workId })
                }
            }
            items(continueEntries, key = { "continue:${it.workId}" }) { entry ->
                ContinueReadingRow(
                    entry, state, palette,
                    work = entry.work ?: hubWorksById[entry.workId],
                    expanded = state.storyInfoOpen(continueInfoKey, entry.workId),
                    onToggleInfo = { state.toggleStoryInfo(continueInfoKey, entry.workId) },
                )
            }
        }
        item(key = "reading-queue-header") {
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) {
                SectionHeading("Reading queue", palette)
                if (queue.isNotEmpty()) {
                    Text(
                        "${queue.size} queued · $queueUnread unread · $queueOffline offline",
                        color = palette.mut,
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        if (queue.isEmpty()) {
            item(key = "reading-queue-empty") {
                Text(
                    "Nothing queued yet. Add from Details or Reader.",
                    color = palette.mut,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        } else {
            item(key = "queue-info-sync") {
                LaunchedEffect(queueInfoKey, queue.map { it.workId }) {
                    state.syncStoryInfo(queueInfoKey, queue.map { it.workId })
                }
            }
            itemsIndexed(queue, key = { _, item -> "queue:${item.workId}" }) { index, item ->
                ReadingQueueRow(
                    item = item,
                    index = index,
                    total = queue.size,
                    state = state,
                    palette = palette,
                    scope = scope,
                    work = hubWorksById[item.workId],
                    estimate = state.readingEstimateFor(
                        item.workId,
                        hubWorksById[item.workId]?.wordCount ?: 0L,
                    ),
                    expanded = state.storyInfoOpen(queueInfoKey, item.workId),
                    onToggleInfo = { state.toggleStoryInfo(queueInfoKey, item.workId) },
                )
            }
        }
        item(key = "reading-hub-options") {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                ChoiceFlowRow {
                    FlowChip(
                        label = "Reading counts",
                        selected = state.showReadingHubCounts,
                        palette = palette,
                        onClick = { state.updateReadingHubCounts(!state.showReadingHubCounts) },
                        a11yLabel = "Reading counts",
                    )
                    FlowChip(
                        label = "Reading suggestions",
                        selected = state.showReadingHubSuggestions,
                        palette = palette,
                        onClick = { state.updateReadingHubSuggestions(!state.showReadingHubSuggestions) },
                        a11yLabel = "Reading suggestions",
                    )
                }
            }
        }
        item(key = "reading-shelf-sections-header") {
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) {
                SectionHeading("Reading shelves", palette)
                Text(
                    "Additional shelves from your library.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
            }
        }
        shelfSections
            .filter { it.kind != LibraryShelfKind.Resume && it.kind != LibraryShelfKind.UpNext }
            .forEach { section ->
            item(key = "reading-shelf:${section.kind.name}") {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text("${section.title} (${section.items.size})", color = palette.ink, style = AppType.control)
                    section.emptyMessage?.let { message ->
                        Text(message, color = palette.mut, style = AppType.supporting)
                    }
                }
            }
            if (section.items.isNotEmpty()) {
                val shelfInfoKey = StoryDisclosureState.listKey("Library", "shelf:${section.kind.name}")
                item(key = "shelf-info-sync:${section.kind.name}") {
                    LaunchedEffect(shelfInfoKey, section.items.map { it.workId }) {
                        state.syncStoryInfo(shelfInfoKey, section.items.map { it.workId })
                    }
                }
                items(section.items, key = { "reading-shelf-item:${section.kind.name}:${it.workId}" }) { item ->
                    val work = (state.works + state.saved + state.offline + state.history)
                        .firstOrNull { it.id == item.workId }
                    val openShelfItem = {
                        state.launchUiLoad {
                            when {
                                work != null -> state.openStoryFromWork(work)
                                else -> state.readingQueue
                                    .firstOrNull { it.workId == item.workId }
                                    ?.let { queueItem -> state.openReadingQueueItem(queueItem) }
                            }
                        }
                        Unit
                    }
                    val shelfExpanded = state.storyInfoOpen(shelfInfoKey, item.workId)
                    Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = { openShelfItem() })
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${item.title} by ${item.author}. ${section.title}. Open."
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = palette.ink, style = AppType.storyTitle)
                            Text(
                                "${item.author} · ${readingStatusLabel(item.status)}" +
                                    if (item.savedOffline) " · On this device" else "",
                                color = palette.mut,
                                style = AppType.supporting,
                            )
                        }
                    }
                    StoryInfoButton(
                        expanded = shelfExpanded,
                        title = item.title,
                        onClick = { state.toggleStoryInfo(shelfInfoKey, item.workId) },
                        palette = palette,
                    )
                    }
                    if (shelfExpanded) {
                        StoryInfoPanel(
                            category = work?.category.orEmpty(),
                            duration = work?.let {
                                StoryDurationPolicy.label(it.wordCount.takeIf { w -> w in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0)
                            },
                            synopsis = work?.let { state.synopsisForWork(it) }.orEmpty(),
                            primaryLabel = StorySelectorPolicy.primaryActionLabel(
                                state.readingStatusFor(item.workId) == ReadingStatus.InProgress,
                            ),
                            onPrimary = { openShelfItem() },
                            onCollapse = { state.toggleStoryInfo(shelfInfoKey, item.workId) },
                            palette = palette,
                            tags = work?.let { state.tagsForWork(it) }.orEmpty(),
                        )
                    }
                    }
                    Hairline(palette)
                }
            }
        }
        if (state.showReadingHubSuggestions) {
            val suggestions = state.readingHubSuggestions
            item(key = "reading-suggestions-header") {
                SectionHeading("Suggested next", palette, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            }
            if (suggestions.isEmpty()) {
                item(key = "reading-suggestions-empty") {
                    Text(
                        "No suggestions yet.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            } else {
                val suggestionsInfoKey = StoryDisclosureState.listKey("Library", "suggestions")
                item(key = "suggestions-info-sync") {
                    LaunchedEffect(suggestionsInfoKey, suggestions.map { it.workId }) {
                        state.syncStoryInfo(suggestionsInfoKey, suggestions.map { it.workId })
                    }
                }
                items(suggestions, key = { "suggestion:${it.workId}" }) { suggestion ->
                    ReadingSuggestionRow(
                        suggestion,
                        state,
                        palette,
                        expanded = state.storyInfoOpen(suggestionsInfoKey, suggestion.workId),
                        onToggleInfo = { state.toggleStoryInfo(suggestionsInfoKey, suggestion.workId) },
                    )
                }
            }
        }
        if (shelves.isNotEmpty()) {
            item(key = "library-shelves-header") {
                Column(modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) {
                    SectionHeading("Shelves", palette)
                    Text(
                        "Estimates use ${state.readingInsightsPaceLabel().lowercase()}.",
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                }
            }
            items(shelves, key = { "shelf:${it.id}" }) { shelf ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(vertical = 6.dp),
                ) {
                    Text("${shelf.title} (${shelf.workIds.size})", color = palette.ink, style = AppType.control)
                    Text(shelf.reason, color = palette.mut, style = AppType.supporting)
                }
                Hairline(palette)
            }
        }
        item(key = "local-discovery") {
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) {
                SectionHeading("Local discovery", palette)
                ChoiceFlowRow(modifier = Modifier.padding(top = 4.dp)) {
                    FlowChip(
                        label = "Local discovery",
                        selected = state.explainableDiscoveryEnabled,
                        palette = palette,
                        onClick = {
                            scope.launch {
                                state.setExplainableDiscoveryEnabled(!state.explainableDiscoveryEnabled)
                            }
                        },
                        a11yLabel = "Local discovery",
                    )
                    if (state.discoveryHiddenIds.isNotEmpty()) {
                        TextButton(
                            onClick = { scope.launch { state.resetDiscoveryHiddenWorks() } },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Reset hidden (${state.discoveryHiddenIds.size})", color = palette.act, fontSize = 13.sp)
                        }
                    }
                }
                val discoveryInfoKey = StoryDisclosureState.listKey("Library", "discovery")
                LaunchedEffect(discoveryInfoKey, discoveryResult.suggestions.map { it.workId }) {
                    state.syncStoryInfo(discoveryInfoKey, discoveryResult.suggestions.map { it.workId })
                }
                when {
                    discoveryResult.disabled -> Unit
                    discoveryResult.empty -> Text(
                        "No local suggestions yet.",
                        color = palette.mut,
                        style = AppType.body,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    else -> discoveryResult.suggestions.forEach { suggestion ->
                        val work = (state.works + state.offline + state.history + state.saved)
                            .firstOrNull { it.id == suggestion.workId }
                        val discoveryExpanded = work != null && state.storyInfoOpen(discoveryInfoKey, suggestion.workId)
                        Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clickable(role = Role.Button) {
                                        if (work != null) state.launchUiLoad { state.openStoryFromWork(work) }
                                    }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "${suggestion.title} by ${suggestion.author}. ${suggestion.reason}. Open."
                                    },
                            ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(suggestion.title, color = palette.ink, style = AppType.storyTitle)
                                Text(
                                    "${suggestion.author} · ${suggestion.reason}",
                                    color = palette.mut,
                                    style = AppType.supporting,
                                )
                            }
                            }
                            if (work != null) {
                                StoryInfoButton(
                                    expanded = discoveryExpanded,
                                    title = suggestion.title,
                                    onClick = { state.toggleStoryInfo(discoveryInfoKey, suggestion.workId) },
                                    palette = palette,
                                )
                            }
                            TextButton(
                                onClick = { scope.launch { state.hideDiscoveryWork(suggestion.workId) } },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Hide ${suggestion.title} from local discovery" },
                            ) { Text("Hide", color = palette.mut, fontSize = 13.sp) }
                        }
                        if (discoveryExpanded) {
                            StoryInfoPanel(
                                category = work?.category.orEmpty(),
                                duration = work?.let {
                                    StoryDurationPolicy.label(it.wordCount.takeIf { w -> w in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0)
                                },
                                synopsis = work?.let { state.synopsisForWork(it) }.orEmpty(),
                                primaryLabel = state.storyPrimaryLabel(suggestion.workId),
                                onPrimary = { work?.let { w -> state.launchUiLoad { state.openStoryFromWork(w) } } },
                                onCollapse = { state.toggleStoryInfo(discoveryInfoKey, suggestion.workId) },
                                palette = palette,
                                tags = work?.let { state.tagsForWork(it) }.orEmpty(),
                            )
                        }
                        }
                        Hairline(palette)
                    }
                }
            }
        }
        item {
            SectionHeading("Local tools", palette, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
            GroupedCard(palette = palette) {
                GroupedRow(
                    title = "Reading lists",
                    subtitle = "Curated collections on device",
                    icon = LitIcons.Bookmark,
                    palette = palette,
                    onClick = { state.tab = Route.DeviceLists },
                )
                GroupedRow(
                    title = "Reading history",
                    subtitle = "Recently opened stories",
                    icon = LitIcons.Clock,
                    palette = palette,
                    onClick = { state.tab = Route.History },
                )
                GroupedRow(
                    title = "Search offline text",
                    subtitle = "Full-text search in downloads",
                    icon = Icons.Filled.Search,
                    palette = palette,
                    onClick = { state.openOffline() },
                )
                GroupedRow(
                    title = "Reading journal",
                    subtitle = "Local highlights and personal notes",
                    icon = LitIcons.BookOpen,
                    palette = palette,
                    showDivider = true,
                    onClick = {
                        state.launchUiLoad {
                            state.loadJournal()
                            state.openJournal()
                        }
                    },
                )
                GroupedRow(
                    title = "Reading insights",
                    subtitle = if (state.readingInsightsEnabled) "On · local only" else "Off · optional local insights",
                    icon = LitIcons.Clock,
                    palette = palette,
                    showDivider = true,
                    onClick = { state.tab = Route.ReadingInsights },
                )
                GroupedRow(
                    title = "Privacy & storage",
                    subtitle = "Backups and storage",
                    icon = LitIcons.Lock,
                    palette = palette,
                    showDivider = true,
                    onClick = { state.openPrivacy(from = Route.Library) },
                )
                GroupedRow(
                    title = "Help & archives",
                    subtitle = "Series, contests, FAQ & policies",
                    icon = LitIcons.BookOpen,
                    palette = palette,
                    showDivider = false,
                    onClick = { state.openHelpEditorial(from = Route.Library) },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ContinueReadingRow(
    entry: ContinueReadingEntry,
    state: AppState,
    palette: Palette,
    work: Work? = null,
    expanded: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
) {
    val density = LocalDensityTokens.current
    val detail = readingStatusDetail(entry.status, entry.estimate, entry.partialIncomplete)
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = density.rowVerticalPad)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { state.launchUiLoad { state.openContinueEntry(entry) } }
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${entry.title}. ${entry.author}. $detail. Resume."
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        entry.title,
                        color = palette.ink,
                        style = AppType.storyTitle.copy(fontSize = 17.sp, lineHeight = 22.sp),
                    )
                    Text(
                        "${entry.author} · $detail",
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (onToggleInfo != null) {
                StoryInfoButton(expanded = expanded, title = entry.title, onClick = onToggleInfo, palette = palette)
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.act,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (expanded && onToggleInfo != null) {
            val infoWork = work ?: entry.work
            StoryInfoPanel(
                category = infoWork?.category.orEmpty(),
                duration = entry.estimate?.takeIf { it.totalMinutes > 0 }?.let { "about ${it.totalMinutes} min" }
                    ?: infoWork?.let {
                        StoryDurationPolicy.label(
                            it.wordCount.takeIf { words -> words in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0,
                        )
                    },
                synopsis = infoWork?.let { state.synopsisForWork(it) }.orEmpty(),
                primaryLabel = StorySelectorPolicy.primaryActionLabel(entry.status == ReadingStatus.InProgress),
                onPrimary = { state.launchUiLoad { state.openContinueEntry(entry) } },
                onCollapse = onToggleInfo,
                palette = palette,
                tags = infoWork?.let { state.tagsForWork(it) }.orEmpty(),
            )
        }
        val nextUnread = entry.nextUnread
        val nextPart = entry.nextUnreadPartNumber
        if (nextUnread != null && nextPart != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TextButton(
                    onClick = { state.launchUiLoad { state.openSeriesItem(nextUnread) } },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = "Open next unread part $nextPart of ${entry.title}"
                        },
                ) {
                    Text(
                        "Next unread: Part $nextPart",
                        color = palette.act,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
private fun ReadingSuggestionRow(
    suggestion: ReadingSuggestion,
    state: AppState,
    palette: Palette,
    expanded: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
) {
    val density = LocalDensityTokens.current
    val work = state.works.firstOrNull { it.id == suggestion.workId }
        ?: state.offline.firstOrNull { it.id == suggestion.workId }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = density.rowVerticalPad)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .then(
                        if (work != null) Modifier.clickable(role = Role.Button) { state.openDetails(work) } else Modifier,
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Open details for ${suggestion.title}. ${suggestion.reason}."
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        suggestion.title,
                        color = palette.ink,
                        style = AppType.storyTitle.copy(fontSize = 17.sp, lineHeight = 22.sp),
                    )
                    Text(
                        suggestion.author,
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        suggestion.reason,
                        color = palette.acc,
                        style = AppType.supporting,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (onToggleInfo != null) {
                StoryInfoButton(expanded = expanded, title = suggestion.title, onClick = onToggleInfo, palette = palette)
            } else if (work != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.act,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (expanded && onToggleInfo != null) {
            StoryInfoPanel(
                category = work?.category.orEmpty(),
                duration = work?.let {
                    StoryDurationPolicy.label(it.wordCount.takeIf { w -> w in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0)
                },
                synopsis = work?.let { state.synopsisForWork(it) }.orEmpty(),
                primaryLabel = "Open",
                onPrimary = { work?.let { state.openDetails(it) } },
                onCollapse = onToggleInfo,
                palette = palette,
                tags = work?.let { state.tagsForWork(it) }.orEmpty(),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingQueueRow(
    item: ReadingQueueItem,
    index: Int,
    total: Int,
    state: AppState,
    palette: Palette,
    scope: kotlinx.coroutines.CoroutineScope,
    work: Work? = null,
    estimate: ReadingEstimate? = null,
    expanded: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
) {
    val density = LocalDensityTokens.current
    val status = state.readingStatusFor(item.workId)
    val offline = item.workId in state.downloadedIds
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = density.rowVerticalPad)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { state.launchUiLoad { state.openReadingQueueItem(item) } }
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${item.title}. ${item.author}. ${readingStatusLabel(status)}. Resume."
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.title,
                        color = palette.ink,
                        style = AppType.storyTitle.copy(fontSize = 17.sp, lineHeight = 22.sp),
                    )
                    val estimateText = estimate?.let { value ->
                        val remaining = value.remainingMinutes
                        if (status == ReadingStatus.InProgress && remaining != null) "$remaining min left"
                        else "${value.totalMinutes} min read"
                    }
                    Text(
                        "${item.author} · ${readingStatusLabel(status)}" +
                            (if (offline) " · On this device" else "") +
                            (if (estimateText != null) " · $estimateText" else ""),
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (onToggleInfo != null) {
                StoryInfoButton(expanded = expanded, title = item.title, onClick = onToggleInfo, palette = palette)
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.act,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (expanded && onToggleInfo != null) {
            StoryInfoPanel(
                category = work?.category ?: item.category,
                duration = estimate?.takeIf { it.totalMinutes > 0 }?.let { "about ${it.totalMinutes} min" }
                    ?: work?.let {
                        StoryDurationPolicy.label(
                            it.wordCount.takeIf { words -> words in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0,
                        )
                    },
                synopsis = work?.let { state.synopsisForWork(it) }
                    ?: state.liveSubmissions[item.workId]?.description.orEmpty(),
                primaryLabel = StorySelectorPolicy.primaryActionLabel(status == ReadingStatus.InProgress),
                onPrimary = { state.launchUiLoad { state.openReadingQueueItem(item) } },
                onCollapse = onToggleInfo,
                palette = palette,
                tags = work?.let { state.tagsForWork(it) }.orEmpty(),
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppButton(
                label = "Resume",
                onClick = { state.launchUiLoad { state.openReadingQueueItem(item) } },
                palette = palette,
                style = AppButtonStyle.Text,
                modifier = Modifier.semantics { contentDescription = "Resume ${item.title}" },
            )
            TextButton(
                onClick = { scope.launch { state.moveReadingQueueItem(item.workId, -1) } },
                enabled = index > 0,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Move ${item.title} up" },
            ) {
                Text(
                    "Move up",
                    color = if (index > 0) palette.act else palette.mut,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            TextButton(
                onClick = { scope.launch { state.moveReadingQueueItem(item.workId, 1) } },
                enabled = index < total - 1,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Move ${item.title} down" },
            ) {
                Text(
                    "Move down",
                    color = if (index < total - 1) palette.act else palette.mut,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            TextButton(
                onClick = { scope.launch { state.removeFromReadingQueue(item.workId) } },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Remove ${item.title} from reading queue" },
            ) {
                Text("Remove", color = palette.acc, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

internal enum class DownloadUiAction { Pause, Resume, Cancel, Retry, Verify }

internal data class DownloadUiActionButton(
    val action: DownloadUiAction,
    val label: String,
    val a11yLabel: String,
)

internal fun downloadJobActionButtons(
    state: String,
    lastError: String? = null,
    pagesDone: Int = 0,
    pagesTotal: Int = 0,
    allowDownload: Boolean? = null,
    verifyUrl: String? = null,
    verifyCallbackAvailable: Boolean = false,
    challengeHandledExternally: Boolean = false,
): List<DownloadUiActionButton> {
    fun button(action: DownloadUiAction, label: String, a11yLabel: String) =
        DownloadUiActionButton(action, label, a11yLabel)
    val cancel = button(DownloadUiAction.Cancel, "Cancel", "Cancel download")
    val primary = when (state) {
        "running", "queued" -> listOf(button(DownloadUiAction.Pause, "Pause", "Pause download"))
        "paused", "waiting" -> listOf(button(DownloadUiAction.Resume, "Resume", "Resume download"))
        "failed" -> {
            val failure = classifyDownloadFailure(
                DownloadFailureInput(
                    lastError = lastError,
                    jobState = state,
                    pagesDone = pagesDone,
                    pagesTotal = pagesTotal,
                    allowDownload = allowDownload,
                ),
            )
            when {
                failure.retryable -> listOf(
                    button(
                        DownloadUiAction.Retry,
                        downloadFailureUi(failure.category).actionLabel ?: "Retry",
                        "Retry download",
                    ),
                )
                failure.category == DownloadFailureCategory.Challenge && !challengeHandledExternally -> {
                    if (!verifyUrl.isNullOrBlank() && verifyCallbackAvailable) {
                        listOf(button(DownloadUiAction.Verify, "Verify", "Verify download in app"))
                    } else {
                        listOf(button(DownloadUiAction.Retry, "Retry", "Retry download to refresh verification"))
                    }
                }
                else -> emptyList()
            }
        }
        else -> emptyList()
    }
    val withCancel = state == "running" || state == "queued" ||
        state == "paused" || state == "waiting" || state == "failed"
    return if (withCancel) primary + cancel else primary
}

internal fun downloadActionHandler(
    action: DownloadUiAction,
    verifyUrl: String?,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onVerify: (String) -> Unit,
): () -> Unit = when (action) {
    DownloadUiAction.Pause -> onPause
    DownloadUiAction.Resume -> onResume
    DownloadUiAction.Retry -> onRetry
    DownloadUiAction.Cancel -> onCancel
    DownloadUiAction.Verify -> {
        val url = verifyUrl
        if (url.isNullOrBlank()) onRetry else { { onVerify(url) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadJobActions(
    job: DownloadJob,
    palette: Palette,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    verifyUrl: String? = null,
    onVerify: ((String) -> Unit)? = null,
    challengeHandledExternally: Boolean = false,
) {
    val actions = downloadJobActionButtons(
        state = job.state,
        lastError = job.lastError,
        pagesDone = job.pagesDone,
        pagesTotal = job.pagesTotal,
        allowDownload = job.allowDownload,
        verifyUrl = verifyUrl,
        verifyCallbackAvailable = onVerify != null,
        challengeHandledExternally = challengeHandledExternally,
    )
    if (actions.isEmpty()) return
    ChoiceFlowRow(modifier = modifier.padding(top = 4.dp)) {
        actions.forEach { action ->
            AppButton(
                label = action.label,
                onClick = downloadActionHandler(
                    action = action.action,
                    verifyUrl = verifyUrl,
                    onPause = onPause,
                    onResume = onResume,
                    onRetry = onRetry,
                    onCancel = onCancel,
                    onVerify = { url -> onVerify?.invoke(url) },
                ),
                palette = palette,
                style = if (action.action == DownloadUiAction.Cancel) {
                    AppButtonStyle.Destructive
                } else {
                    AppButtonStyle.Secondary
                },
                modifier = Modifier.semantics { contentDescription = action.a11yLabel },
            )
        }
    }
}

@Composable
private fun DownloadJobRowCard(
    job: DownloadJob,
    palette: Palette,
    state: AppState,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val density = LocalDensityTokens.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = density.rowVerticalPad)) {
        Text(
            job.title,
            color = palette.ink,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
        )
        val pagesText = if (job.pagesTotal > 0) {
            String.format(
                java.util.Locale.US,
                "%d of %d pages",
                job.pagesDone,
                job.pagesTotal,
            )
        } else {
            "Waiting for page count"
        }
        Text(
            "${downloadJobStateLabel(job.state)} · $pagesText",
            color = palette.mut,
            fontSize = 12.sp,
            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
            modifier = Modifier.padding(top = 2.dp),
        )
        val activeJob = isDownloadStateActive(job.state)
        if (activeJob || job.pagesDone > 0) {
            val progress = downloadJobProgress(job.pagesDone, job.pagesTotal)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(4.dp)
                    .background(palette.panel, RoundedCornerShape(2.dp))
                    .semantics {
                        contentDescription = if (progress != null) {
                            "Download progress, ${(progress * 100).toInt()} percent"
                        } else {
                            "Preparing download"
                        }
                    },
            ) {
                if (progress != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .background(palette.acc, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
        val detail = when (job.state) {
            "waiting" -> job.lastError?.takeIf { it.isNotBlank() } ?: "Waiting"
            "failed" -> "Failed: ${job.lastError?.takeIf { it.isNotBlank() } ?: "Download failed"}"
            else -> job.lastError?.takeIf { it.isNotBlank() }
        }
        if (detail != null) {
            Text(
                detail,
                color = if (job.state == "failed") palette.acc else palette.mut,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        DownloadJobActions(
            job = job,
            palette = palette,
            onPause = { scope.launch { state.pauseDownloadJob(job.workId) } },
            onResume = { scope.launch { state.resumeDownloadJob(job.workId) } },
            onRetry = { scope.launch { state.retryDownloadJob(job.workId) } },
            onCancel = { scope.launch { state.cancelDownloadJob(job.workId) } },
            verifyUrl = state.downloadChallengeUrlFor(job.workId),
            onVerify = { url ->
                state.openCloudflareVerify(url) { state.retryDownloadJob(job.workId) }
            },
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
internal fun StoredRow(
    work: Work,
    palette: Palette,
    onOpen: () -> Unit,
    savedBytes: Long? = null,
    onRemove: (() -> Unit)? = null,
    status: ReadingStatus? = null,
    estimate: ReadingEstimate? = null,
    partialIncomplete: Boolean = false,
    synopsis: String? = null,
    expanded: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
) {
    val density = LocalDensityTokens.current
    val baseDetail = storedDetail(work, partialIncomplete)
    val withStatus = if (status != null) {
        "$baseDetail · ${readingStatusDetail(status, estimate, partialIncomplete)}"
    } else baseDetail
    val detail = if (savedBytes != null) "$withStatus · ${formatByteSize(savedBytes)}" else withStatus
    val progress = if (partialIncomplete) 0f else (work.progressPercent ?: 0).coerceIn(0, 100) / 100f
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(
                        min = if (StoryRowDensityPolicy.usesJacket(density.density)) {
                            density.jacketHeight + density.rowVerticalPad * 2
                        } else {
                            48.dp
                        },
                    )
                    .clickable(role = Role.Button, onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${work.title}. ${work.author}. $detail. Open."
                    }
                    .padding(vertical = density.rowVerticalPad),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (StoryRowDensityPolicy.usesJacket(density.density)) {
                    Jacket(
                        coverKey = work.coverKey,
                        title = work.title,
                        category = work.category,
                        surface = palette.bg,
                        modifier = Modifier.width(density.jacketWidth).height(density.jacketHeight),
                        cornerRadius = 3.dp,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .width(3.dp)
                            .heightIn(min = 30.dp)
                            .background(palette.act, RoundedCornerShape(2.dp)),
                    )
                }
                Column(modifier = Modifier.padding(start = if (StoryRowDensityPolicy.usesJacket(density.density)) 12.dp else 0.dp, end = 8.dp).weight(1f)) {
                    Text(
                        work.title,
                        color = palette.ink,
                        style = AppType.storyTitle.copy(fontSize = 18.sp, lineHeight = 23.sp),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${work.author} · $detail",
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .height(3.dp)
                            .background(palette.rule, RoundedCornerShape(2.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(3.dp)
                                .background(palette.acc, RoundedCornerShape(2.dp)),
                        )
                    }
                }
            }
            if (onToggleInfo != null) {
                StoryInfoButton(expanded = expanded, title = work.title, onClick = onToggleInfo, palette = palette)
            } else {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act, modifier = Modifier.size(18.dp))
            }
        }
        if (expanded && onToggleInfo != null) {
            StoryInfoPanel(
                category = work.category,
                duration = estimate?.takeIf { it.totalMinutes > 0 }?.let { "about ${it.totalMinutes} min" }
                    ?: StoryDurationPolicy.label(work.wordCount.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0),
                synopsis = synopsis.orEmpty(),
                primaryLabel = if (status == ReadingStatus.InProgress) "Resume" else "Read",
                onPrimary = onOpen,
                onCollapse = onToggleInfo,
                palette = palette,
                tags = work.tags,
            )
        }
        if (onRemove != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onRemove,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        "Remove copy",
                        color = palette.acc,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

private fun storedDetail(work: Work, partialIncomplete: Boolean = false): String {
    val chapters = if (work.chapterCount == 1L) "1 chapter" else "${work.chapterCount} chapters"
    val words = String.format(java.util.Locale.US, "%,d", work.wordCount)
    val size = "$chapters · ${wordCountLabel(words, partialIncomplete)}"
    return if (partialIncomplete) size else work.progressPercent?.let { "$size · $it% read" } ?: size
}

@Composable
private fun ReaderScreen(
    state: AppState,
    palette: Palette,
    scope: kotlinx.coroutines.CoroutineScope,
    proseMaxWidthDp: Int? = null,
) {
    val reader = state.reader ?: return
    val settings = state.readerSettings
    var readerMenuExpanded by rememberSaveable(reader.epoch) { mutableStateOf(false) }
    var showQuickSheet by rememberSaveable(reader.epoch) { mutableStateOf(false) }
    var showComfortSheet by rememberSaveable(reader.epoch) { mutableStateOf(false) }
    var highlightTarget by remember(reader.epoch) { mutableStateOf<Pair<Long, Int>?>(null) }
    var highlightNoteDraft by remember(reader.epoch) { mutableStateOf("") }
    val activity = LocalActivity.current
    val noPendingListenStart = Long.MIN_VALUE
    val currentPassagePendingStart = Long.MIN_VALUE + 1
    var pendingListenOrdinal by rememberSaveable(reader.epoch) { mutableStateOf(noPendingListenStart) }
    var pendingListenOffset by rememberSaveable(reader.epoch) { mutableStateOf(0L) }
    var pendingListenEpoch by rememberSaveable(reader.epoch) { mutableStateOf(Long.MIN_VALUE) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        val pendingOrdinal = pendingListenOrdinal
        val pendingOffset = pendingListenOffset
        val pendingEpoch = pendingListenEpoch
        pendingListenOrdinal = noPendingListenStart
        pendingListenOffset = 0L
        pendingListenEpoch = Long.MIN_VALUE
        if (pendingOrdinal != noPendingListenStart && state.reader?.epoch == pendingEpoch) {
            if (pendingOrdinal == currentPassagePendingStart) {
                state.requestListenAtCurrentPassage()
            } else {
                state.requestListenAtParagraph(
                    pendingOrdinal,
                    pendingOffset.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
                )
            }
        }
    }
    val listenNotificationPermissionNeeded = {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            (activity != null &&
                ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED)
        requiresListenNotificationPermission(
            sdkInt = Build.VERSION.SDK_INT,
            hasActivity = activity != null,
            permissionGranted = granted,
        )
    }
    val requestListenStart: (Long?, Long) -> Unit = { ordinal, offset ->
        if (listenNotificationPermissionNeeded()) {
            pendingListenOrdinal = ordinal ?: currentPassagePendingStart
            pendingListenOffset = offset
            pendingListenEpoch = reader.epoch
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (ordinal == null) {
            state.requestListenAtCurrentPassage()
        } else {
            state.requestListenAtParagraph(
                ordinal,
                offset.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            )
        }
    }
    // ListenCompactBar routes through requestListenStart so the first-run permission prompt
    // resolves before playback starts.
    val baseReaderPalette = remember(settings.palette, palette) { readerPalette(settings.palette, palette) }
    val readerPalette = remember(baseReaderPalette, settings.customBackgroundArgb, settings.customTextArgb) {
        baseReaderPalette.copy(
            background = settings.customBackgroundArgb?.let { Color(it) } ?: baseReaderPalette.background,
            text = settings.customTextArgb?.let { Color(it) } ?: baseReaderPalette.text,
        )
    }
    val listState = rememberLazyListState()
    val readerDragged by listState.interactionSource.collectIsDraggedAsState()
    val liveListenSession = listenFollowSessionIsLive(state.listenState.workId, state.listenState.status)
    LaunchedEffect(readerDragged, liveListenSession) {
        if (readerDragged && liveListenSession) state.suspendListenFollow()
    }
    val layoutByOrdinal = remember(reader.epoch, settings) { mutableStateMapOf<Long, TextLayoutResult>() }
    var firstBlockReported by remember(reader.epoch) { mutableStateOf(false) }
    val restoreOrdinal = reader.focusOrdinal ?: reader.restored?.ordinal
    val focusOrdinal = readerResumeOrdinal(reader.passivePosition, reader.focusOrdinal, reader.restored?.ordinal)
    val restoreIndex = restoreOrdinal?.let { ordinal ->
        if (reader.window != null) ordinal.takeIf { it in 0 until reader.manifest.blockCount }?.toInt()
        else reader.blocks.indexOfFirst { it.ordinal == ordinal }.takeIf { it >= 0 }
    }
    // RD68: one budget for the paged page area, from measured chrome when the layout has it.
    // Disclosure state is never an input, so opening a panel cannot repaginate.
    val readerDensity = LocalDensity.current
    val readerWindowSize = LocalWindowInfo.current.containerSize
    val readerWindowWidthDp = with(readerDensity) { readerWindowSize.width.toDp().value }
    val readerWindowHeightDp = with(readerDensity) { readerWindowSize.height.toDp().value }
    val systemFontScale = readerDensity.fontScale
    var measuredPagedHeightPx by remember(reader.epoch) { mutableIntStateOf(0) }
    var measuredReaderTitlePx by remember(reader.epoch) { mutableIntStateOf(0) }
    var measuredDisclosureHeaderPx by remember(reader.epoch) { mutableIntStateOf(0) }
    var measuredReaderBottomPx by remember(reader.epoch) { mutableIntStateOf(0) }
    val measuredPagedHeightDp = with(readerDensity) { measuredPagedHeightPx.toDp().value }.takeIf { it > 0f }
    val measuredReaderTitleDp = with(readerDensity) { measuredReaderTitlePx.toDp().value }.takeIf { it > 0f }
    val measuredDisclosureHeaderDp = with(readerDensity) { measuredDisclosureHeaderPx.toDp().value }.takeIf { it > 0f }
    val measuredReaderBottomDp = with(readerDensity) { measuredReaderBottomPx.toDp().value }.takeIf { it > 0f }
    val pagedBudget = remember(
        readerWindowWidthDp,
        readerWindowHeightDp,
        systemFontScale,
        settings.fontScale,
        settings.lineSpacing,
        settings.margin,
        settings.paragraphSpacing,
        measuredPagedHeightDp,
        measuredReaderTitleDp,
        measuredDisclosureHeaderDp,
        measuredReaderBottomDp,
    ) {
        ReaderPagedLayoutPolicy.budget(
            viewportWidthDp = readerWindowWidthDp,
            viewportHeightDp = measuredPagedHeightDp
                ?: (readerWindowHeightDp - 56f).coerceAtLeast(1f),
            fontScale = settings.fontScale * systemFontScale,
            lineSpacing = settings.lineSpacing,
            marginDp = settings.margin,
            paragraphSpacingDp = settings.paragraphSpacing,
            titleHeightDp = measuredReaderTitleDp,
            disclosureHeaderHeightDp = measuredDisclosureHeaderDp,
            bottomHeightDp = measuredReaderBottomDp,
        )
    }
    val paginatedLayout: PaginatedReadingLayout? = remember(
        reader.epoch,
        reader.blocks,
        reader.manifest.revisionId,
        settings.pageMode,
        settings.fontScale,
        settings.lineSpacing,
        settings.margin,
        settings.paragraphSpacing,
        settings.fontFamily,
        settings.fontWeight,
        settings.wordSpacing,
        settings.characterSpacing,
        settings.alignment,
        pagedBudget,
    ) {
        if (settings.pageMode != ReaderPageMode.Paginated || reader.window != null || reader.blocks.isEmpty()) {
            null
        } else {
            // RD68: page size comes from ReaderPagedLayoutPolicy, the same policy that bounds the
            // disclosure region, so the two cannot disagree about how much page there is.
            paginateReading(
                reader.manifest,
                reader.blocks,
                PaginationOptions(
                    charBudget = pagedBudget.charBudget,
                    paragraphGapChars = (settings.paragraphSpacing * 1.4f).roundToInt().coerceAtLeast(4),
                ),
            )
        }
    }
    var displayPageIndex by remember(reader.epoch, paginatedLayout) {
        val initial = paginatedLayout?.let { current ->
            resolveReaderDisplayPageIndex(
                current,
                focusOrdinal,
                reader.selectedOrdinal,
                reader.selectedOffset,
                reader.passivePosition,
                reader.hasExplicitSelection,
                reader.passiveSinceSelection,
            )
        } ?: 0
        mutableStateOf(initial)
    }
    var manualPageTurnTarget by remember(reader.epoch, paginatedLayout) {
        mutableStateOf<Int?>(null)
    }
    LaunchedEffect(
        reader.epoch,
        focusOrdinal,
        reader.selectedOrdinal,
        reader.selectedOffset,
        reader.passivePosition,
        reader.hasExplicitSelection,
        reader.passiveSinceSelection,
        paginatedLayout,
        displayPageIndex,
    ) {
        val layout = paginatedLayout ?: return@LaunchedEffect
        if (manualPageTurnTarget == displayPageIndex) {
            manualPageTurnTarget = null
            return@LaunchedEffect
        }
        val target = resolveReaderDisplayPageIndex(
            layout,
            focusOrdinal,
            reader.selectedOrdinal,
            reader.selectedOffset,
            reader.passivePosition,
            reader.hasExplicitSelection,
            reader.passiveSinceSelection,
        )
        if (target != displayPageIndex) displayPageIndex = target
    }
    val chapter = remember(reader.manifest, focusOrdinal) {
        reader.manifest.chapters.lastOrNull { it.firstOrdinal <= (focusOrdinal ?: 0L) }
            ?: reader.manifest.chapters.firstOrNull()
    }
    val submission = state.liveSubmissions[reader.work.id]
    val readerActionStates = state.storyActionStatesFor(submission, reader.work)
    val fetchState = state.readerFetchState?.takeIf {
        it.workId == reader.work.id && it.revisionId == reader.manifest.revisionId
    }
    val fetchFooterMessage = readerFetchFooterText(fetchState)
    val quickSheetSlug = submission?.slug?.takeIf { it.isNotBlank() }
        ?: reader.work.id.removePrefix("lit:").takeIf { reader.work.id.startsWith("lit:") }
        ?: ""
    val partialIncomplete = isPartialPageRevision(
        reader.manifest.partial,
        reader.manifest.pagesDone,
        reader.manifest.pagesTotal,
    )
    val pagesLoaded = reader.manifest.pagesDone
    val pagesTotal = reader.manifest.pagesTotal
    // RD67: three independent inline disclosures, collapsed by default for this opening.
    var savedDisclosureWorkId by rememberSaveable(reader.epoch) { mutableStateOf(reader.work.id) }
    var savedDisclosureFlags by rememberSaveable(reader.epoch) { mutableStateOf(ReaderDisclosurePolicy.COLLAPSED) }
    val disclosure = ReaderDisclosurePolicy.restore(reader.work.id, savedDisclosureWorkId, savedDisclosureFlags)
    fun setDisclosure(next: ReaderDisclosureState) {
        savedDisclosureWorkId = next.workId
        savedDisclosureFlags = next.savedFlags
    }
    val storyTags = submission?.tags.orEmpty().ifEmpty { reader.work.tags }
    val tagsPanel = remember(storyTags) {
        ReaderDisclosurePolicy.tagsPanel(com.litapp.core.storyTagPreview(storyTags))
    }
    val detailsPanel = remember(submission, reader.work, reader.manifest.pagesDone) {
        val words = state.loadedWordCount(reader.work.id).takeIf { it > 0 } ?: reader.work.wordCount
        ReaderDisclosurePolicy.detailsPanel(
            author = submission?.authorName?.takeIf { it.isNotBlank() } ?: reader.work.author,
            category = submission?.categoryName?.takeIf { it.isNotBlank() } ?: reader.work.category,
            duration = StoryDurationPolicy.label(reader.work.wordCount.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0),
            stats = buildList {
                if (words > 0L) add(ReaderDetailFact("Words", formatQuickCount(words.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())))
                submission?.let { sub ->
                    if (sub.viewCount > 0) add(ReaderDetailFact("Views", formatQuickCount(sub.viewCount)))
                    if (sub.favoriteCount > 0) add(ReaderDetailFact("Favorites", formatQuickCount(sub.favoriteCount)))
                    if (sub.commentCount > 0) add(ReaderDetailFact("Comments", formatQuickCount(sub.commentCount)))
                }
            },
            synopsis = StorySynopsisPolicy.clean(submission?.description),
        )
    }
    val seriesPart = remember(submission?.series, submission?.id, state.seriesInfoCache) {
        val sub = submission ?: return@remember null
        val series = sub.series?.let { state.seriesInfoFor(it.id) } ?: sub.series ?: return@remember null
        val number = confirmedSeriesPartNumber(series, sub.id) ?: return@remember null
        ReaderSeriesPart(number, series.partCount)
    }
    val chaptersPanel = remember(reader.manifest, focusOrdinal, partialIncomplete, pagesLoaded, pagesTotal, seriesPart) {
        ReaderDisclosurePolicy.chaptersPanel(
            chapters = reader.manifest.chapters,
            anchorOrdinal = focusOrdinal,
            partial = partialIncomplete,
            pagesLoaded = pagesLoaded,
            pagesTotal = pagesTotal,
            series = seriesPart,
        )
    }
    val currentPage = pageNumberForOrdinal(
        reader.manifest.chapters,
        focusOrdinal ?: 0L,
    ).coerceAtLeast(1)
    val quickSheetPageIndex = if (reader.manifest.chapters.isEmpty()) 0 else {
        reader.manifest.chapters.indexOfLast { it.firstOrdinal <= (focusOrdinal ?: 0L) }.coerceAtLeast(0)
    }
    val quickSheetPageCount = if (partialIncomplete && pagesTotal > 0) {
        pagesTotal
    } else {
        reader.manifest.chapters.size.coerceAtLeast(1)
    }
    val percent = if (!partialIncomplete && reader.manifest.blockCount > 0) {
        (((focusOrdinal ?: 0L) + 1) * 100 / reader.manifest.blockCount).toInt().coerceIn(0, 100)
    } else {
        0
    }
    // NX-09: bounded cumulative word progress for complete text; page coverage only when partial.
    val completeText = !partialIncomplete && reader.window == null
    val blockWordCounts = remember(reader.blocks) { reader.blocks.map { countBlockWords(it.text) } }
    val blockWordPrefix = remember(blockWordCounts) { cumulativeWordCounts(blockWordCounts) }
    val focusBlockIndex = remember(reader.blocks, focusOrdinal) {
        reader.blocks.indexOfFirst { it.ordinal == (focusOrdinal ?: 0L) }
    }
    val wordsReadSoFar = if (completeText && focusBlockIndex >= 0) {
        wordsReadThroughBlock(blockWordPrefix, focusBlockIndex)
    } else null
    val hasReliableWordProgress = completeText && wordsReadSoFar != null && (blockWordPrefix.lastOrNull() ?: 0L) > 0L
    val progressLabel = readerProgressLabel(
        complete = completeText,
        wordCount = reader.work.wordCount.takeIf { it > 0L },
        wordsReadSoFar = wordsReadSoFar,
        currentPage = currentPage,
        loadedPages = pagesLoaded,
        pagesTotal = pagesTotal,
        hasReliableWordProgress = hasReliableWordProgress,
    )
    val progressBarPercent = if (hasReliableWordProgress && wordsReadSoFar != null) {
        readerProgressPercent(wordsReadSoFar, reader.work.wordCount)
    } else {
        percent
    }

    // Scroll to the stored or requested position on open, and again whenever the
    // typography changes, because a reflow moves every paragraph after it.
    var resumeReady by remember(reader.epoch, restoreIndex, settings) {
        mutableStateOf(false)
    }
    var latestCandidate by remember(reader.epoch) {
        mutableStateOf<ProseViewportCandidate?>(null)
    }
    var latestCandidateSelectionGeneration by remember(reader.epoch) {
        mutableStateOf(reader.selectionGeneration)
    }
    var lastCommittedCandidate by remember(reader.epoch) {
        mutableStateOf<ProseViewportCandidate?>(null)
    }
    val restoreTriggerTracker = remember(reader.epoch) { ReaderRestoreTriggerTracker() }
    fun flushCandidate(
        workId: String,
        revisionId: Long,
        epoch: Long,
        candidate: ProseViewportCandidate?,
        selectionGeneration: Long,
    ) {
        val currentSelectionGeneration = state.reader?.selectionGeneration ?: reader.selectionGeneration
        if (candidate != null &&
            shouldCommitProseViewportSave(
                candidate,
                lastCommittedCandidate,
                selectionGeneration,
                currentSelectionGeneration,
            ) &&
            state.saveProsePosition(
                workId,
                revisionId,
                epoch,
                candidate.ordinal,
                candidate.utf16Offset,
                selectionGeneration,
            )
        ) lastCommittedCandidate = candidate
    }
    DisposableEffect(reader.epoch) {
        onDispose {
            // Rotation/route exit disposes this reader composition before the
            // replacement restore runs; persist its accepted pending scroll
            // synchronously so the replacement reads the post-flush position.
            latestCandidate?.let { candidate ->
                flushCandidate(
                    reader.work.id,
                    reader.manifest.revisionId,
                    reader.epoch,
                    candidate,
                    latestCandidateSelectionGeneration,
                )
            }
        }
    }
    LaunchedEffect(reader.epoch, restoreIndex, settings) {
        // Settings changes cancel the old sampler; commit its accepted pending
        // scroll before choosing the restore target so the reader restores to
        // the same position that was just persisted.
        if (restoreTriggerTracker.shouldFlushPendingCandidate(settings)) {
            latestCandidate?.let { candidate ->
                flushCandidate(
                    reader.work.id,
                    reader.manifest.revisionId,
                    reader.epoch,
                    candidate,
                    latestCandidateSelectionGeneration,
                )
            }
        }
        if (paginatedLayout != null) return@LaunchedEffect
        val liveReader = state.reader?.takeIf { it.epoch == reader.epoch } ?: reader
        val target = resolveProseRestoreTarget(
            liveReader.passivePosition,
            liveReader.focusOrdinal,
            liveReader.restored?.ordinal,
            liveReader.selectedOffset,
            selectedOrdinal = liveReader.selectedOrdinal,
            hasExplicitSelection = liveReader.hasExplicitSelection,
            passiveSinceSelection = liveReader.passiveSinceSelection,
        )
        if (target != null) {
            val targetIndex = target.ordinal.let { ordinal ->
                if (liveReader.window != null) {
                    ordinal.takeIf { it in 0 until liveReader.manifest.blockCount }?.toInt()
                } else {
                    liveReader.blocks.indexOfFirst { it.ordinal == ordinal }.takeIf { it >= 0 }
                }
            }
            if (targetIndex != null) {
                listState.scrollToItem(targetIndex + 1)
                val layout = snapshotFlow { layoutByOrdinal[target.ordinal] }.filterNotNull().first()
                val offset = target.utf16Offset.coerceIn(0L, layout.layoutInput.text.text.length.toLong()).toInt()
                val y = layout.getCursorRect(offset).top.roundToInt().coerceAtLeast(0)
                if (y > 0) listState.scrollToItem(targetIndex + 1, y)
            }
        }
        resumeReady = true
    }

    // Persist the paragraph and UTF-16 character nearest the top of the visible
    // prose. Ignore the initial/programmatic restoration viewport until its
    // scroll has completed, and only accept rows whose text has actually laid out.
    if (reader.work.contentType != "poetry" && paginatedLayout == null) {
        LaunchedEffect(reader.epoch, reader.selectionGeneration, restoreIndex, settings) {
            val workId = reader.work.id
            val revisionId = reader.manifest.revisionId
            val epoch = reader.epoch
            val selectionGeneration = reader.selectionGeneration
            var localLatestCandidate: ProseViewportCandidate? = null
            val sampleGate = ProseViewportSampleGate()
            try {
                collectProseViewportSaves(
                    candidates = snapshotFlow {
                        if (!resumeReady) null else {
                            val info = listState.layoutInfo
                            info.visibleItemsInfo.asSequence()
                                .filter { it.index > 0 }
                                .mapNotNull { item ->
                                    val ordinal = (item.index - 1).toLong()
                                    val layout = layoutByOrdinal[ordinal] ?: return@mapNotNull null
                                    val y = (info.viewportStartOffset - item.offset).coerceIn(0, layout.size.height)
                                    ProseViewportCandidate(ordinal, layout.getOffsetForPosition(Offset(0f, y.toFloat())).toLong())
                                }
                                .firstOrNull()
                        }
                    },
                    gate = sampleGate,
                    debounceMillis = 300L,
                    onAccepted = { candidate ->
                        localLatestCandidate = candidate
                        latestCandidate = candidate
                        latestCandidateSelectionGeneration = selectionGeneration
                    },
                    onSave = { candidate ->
                        flushCandidate(workId, revisionId, epoch, candidate, selectionGeneration)
                    },
                )
            } finally {
                // A route, selection or settings change cancels this effect;
                // commit only the sample this effect accepted, never a shared
                // candidate accepted by another sampler.
                withContext(NonCancellable) {
                    flushCandidate(workId, revisionId, epoch, localLatestCandidate, selectionGeneration)
                }
            }
        }
    }
    DisposableEffect(activity, reader.epoch) {
        val workId = reader.work.id
        val revisionId = reader.manifest.revisionId
        val epoch = reader.epoch
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityPaused(paused: Activity) {
                if (paused === activity) {
                    flushCandidate(workId, revisionId, epoch, latestCandidate, latestCandidateSelectionGeneration)
                    state.pauseReaderInsightsForBackground()
                }
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(resumed: Activity) {
                if (resumed === activity) state.resumeReaderInsightsFromBackground()
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        }
        activity?.application?.registerActivityLifecycleCallbacks(callbacks)
        onDispose { activity?.application?.unregisterActivityLifecycleCallbacks(callbacks) }
    }

    LaunchedEffect(showQuickSheet, submission?.authorId) {
        if (showQuickSheet && submission != null && submission.authorId > 0) {
            state.loadQuickSheetAuthor(submission.authorId, submission.authorName)
        }
    }

    // Mark completion only after the visible block reaches the end of a complete
    // revision, once per reader epoch. Partial sessions never auto-complete.
    var endReported by remember(reader.epoch) { mutableStateOf(false) }
    LaunchedEffect(reader.epoch, reader.manifest.revisionId, partialIncomplete) {
        if (partialIncomplete) return@LaunchedEffect
        snapshotFlow {
            val current = state.reader ?: return@snapshotFlow null
            if (current.epoch != reader.epoch || current.manifest.revisionId != reader.manifest.revisionId) {
                return@snapshotFlow null
            }
            val info = listState.layoutInfo
            val lastVisibleOrdinal = info.visibleItemsInfo.asSequence()
                .filter { it.index > 0 }
                .mapNotNull { item ->
                    if (current.window != null) (item.index - 1).toLong()
                    else current.blocks.getOrNull(item.index - 1)?.ordinal
                }
                .maxOrNull()
            shouldMarkReachedEnd(
                partial = current.manifest.partial,
                pagesDone = current.manifest.pagesDone,
                pagesTotal = current.manifest.pagesTotal,
                blockCount = current.manifest.blockCount,
                visibleOrdinal = lastVisibleOrdinal,
            )
        }.filterNotNull().distinctUntilChanged().collect { atEnd ->
            if (atEnd && !endReported) {
                endReported = true
                state.markReachedEnd(reader.work.id)
            }
        }
    }
    LaunchedEffect(reader.epoch, displayPageIndex, paginatedLayout) {
        val layout = paginatedLayout ?: return@LaunchedEffect
        if (layout.sourceComplete && displayPageIndex >= layout.displayPageCount - 1 && !endReported) {
            endReported = true
            state.markReachedEnd(reader.work.id)
        }
        val page = layout.page(displayPageIndex.coerceIn(0, (layout.displayPageCount - 1).coerceAtLeast(0)))
        val providerPage = pageNumberForOrdinal(
            reader.manifest.chapters,
            page?.startAnchor?.ordinal ?: 0L,
        )
        state.onReaderPageVisible(reader.work.id, reader.manifest.revisionId, reader.epoch, providerPage)
    }

    // Report the visible page so a partial session prefetches at most the next
    // adjacent page when the reader reaches the last loaded page.
    LaunchedEffect(reader.epoch, reader.manifest.revisionId) {
        snapshotFlow {
            val current = state.reader ?: return@snapshotFlow null
            if (current.epoch != reader.epoch || current.manifest.revisionId != reader.manifest.revisionId) {
                return@snapshotFlow null
            }
            val info = listState.layoutInfo
            val firstItem = info.visibleItemsInfo.firstOrNull { it.index > 0 } ?: return@snapshotFlow null
            val ordinal = if (current.window != null) {
                (firstItem.index - 1).toLong()
            } else {
                current.blocks.getOrNull(firstItem.index - 1)?.ordinal ?: return@snapshotFlow null
            }
            pageNumberForOrdinal(current.manifest.chapters, ordinal)
        }.filterNotNull().distinctUntilChanged().collect { page ->
            state.onReaderPageVisible(reader.work.id, reader.manifest.revisionId, reader.epoch, page)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(readerPalette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = { state.closeReader() }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = readerPalette.text)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { requestListenStart(null, 0L) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        LitIcons.Listen,
                        contentDescription = "Listen to story",
                        tint = if (state.listenState.isActive) readerPalette.accent else readerPalette.text,
                    )
                }
                IconButton(
                    onClick = { showQuickSheet = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Info, contentDescription = "Story info", tint = readerPalette.text)
                }
                IconButton(
                    onClick = { state.launchUiLoad { state.openContents(reader.work) } },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Contents", tint = readerPalette.text)
                }
                IconButton(
                    onClick = { showComfortSheet = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    // The baseline uses an "Aa" glyph for reading appearance.
                    Text(
                        "Aa",
                        color = readerPalette.text,
                        fontSize = 19.sp,
                        fontFamily = FontFamily.Serif,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = "Reading appearance" },
                    )
                }
                IconButton(
                    onClick = {
                        latestCandidate?.let { candidate ->
                            flushCandidate(
                                reader.work.id,
                                reader.manifest.revisionId,
                                reader.epoch,
                                candidate,
                                latestCandidateSelectionGeneration,
                            )
                        }
                        scope.launch { state.bookmark("Reader bookmark") }
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(LitIcons.Bookmark, contentDescription = "Bookmark current position", tint = readerPalette.text, modifier = Modifier.size(21.dp))
                }
                Box {
                    IconButton(
                        onClick = { readerMenuExpanded = true },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Reader actions", tint = readerPalette.text)
                    }
                    DropdownMenu(
                        expanded = readerMenuExpanded,
                        onDismissRequest = { readerMenuExpanded = false },
                        containerColor = readerPalette.background,
                    ) {
                        if (state.canReturnReaderJump) {
                            DropdownMenuItem(
                                text = { Text("Return to position", color = readerPalette.text) },
                                onClick = {
                                    readerMenuExpanded = false
                                    state.launchUiLoad { state.returnReaderJump() }
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Find in story", color = readerPalette.text) },
                            onClick = {
                                readerMenuExpanded = false
                                state.openFind(reader.work)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Listening settings", color = readerPalette.text) },
                            onClick = {
                                readerMenuExpanded = false
                                state.openListeningSettings(from = Route.Reader)
                            },
                        )
                        if (readerActionStates.removeFromQueue.visible) {
                            DropdownMenuItem(
                                text = { Text("In reading queue", color = readerPalette.muted) },
                                onClick = {},
                                enabled = false,
                            )
                            DropdownMenuItem(
                                text = { Text("Remove from queue", color = readerPalette.text) },
                                enabled = readerActionStates.removeFromQueue.enabled,
                                onClick = {
                                    readerMenuExpanded = false
                                    scope.launch { state.removeFromReadingQueue(reader.work.id) }
                                },
                            )
                        } else if (readerActionStates.addToQueue.visible) {
                            DropdownMenuItem(
                                text = { Text("Add to reading queue", color = readerPalette.text) },
                                enabled = readerActionStates.addToQueue.enabled,
                                onClick = {
                                    readerMenuExpanded = false
                                    scope.launch { state.addToReadingQueue(reader.work) }
                                },
                            )
                        }
                    }
                }
            }
        }

        state.bookmarkFeedback?.takeIf { it.workId == reader.work.id }?.let { feedback ->
            Text(
                feedback.message,
                color = readerPalette.text,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        reader.message?.takeIf { it.isNotBlank() }?.let { message ->
            Text(
                message,
                color = readerPalette.muted,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        if (state.liveReaderError != null || state.liveReaderChallengeUrl != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                LiveStatusBanner(
                    error = state.liveReaderError,
                    challengeUrl = state.liveReaderChallengeUrl,
                    palette = palette,
                    onRetry = { state.launchUiLoad { state.retryLastLiveSubmission() } },
                    onVerifyInApp = { url ->
                        state.openCloudflareVerify(url) { state.retryLastLiveSubmission() }
                    },
                )
                TextButton(
                    onClick = state::dismissLiveReaderError,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Dismiss", color = palette.act, fontWeight = FontWeight.Bold)
                }
            }
        }

        val proseWidthModifier = if (proseMaxWidthDp != null) {
            Modifier
                .widthIn(max = proseMaxWidthDp.dp)
                .align(Alignment.CenterHorizontally)
        } else {
            Modifier
        }
        if (paginatedLayout != null) {
            val layout = paginatedLayout
            val page = layout.page(displayPageIndex.coerceIn(0, (layout.displayPageCount - 1).coerceAtLeast(0)))
            val pageScrollState = rememberScrollState()
            val scrollFallback = pagedBudget.useScrollFallback
            LaunchedEffect(displayPageIndex) { pageScrollState.scrollTo(0) }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(proseWidthModifier)
                    .fillMaxWidth()
                    .padding(horizontal = settings.margin.dp)
                    .onSizeChanged {
                        if (it.height != measuredPagedHeightPx) measuredPagedHeightPx = it.height
                    }
                    .then(
                        if (scrollFallback) {
                            Modifier.verticalScroll(pageScrollState)
                        } else {
                            Modifier
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacing.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged {
                            if (it.height != measuredReaderTitlePx) measuredReaderTitlePx = it.height
                        },
                    verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacing.dp),
                ) {
                    Text(
                        "${reader.work.title} / ${chapter?.title ?: "Chapter 1"}",
                        color = readerPalette.accent,
                        style = AppType.supporting,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        chapter?.title ?: reader.work.title,
                        color = readerPalette.text,
                        fontSize = 30.sp,
                        fontFamily = readerFontFamily(settings.fontFamily),
                        fontWeight = FontWeight(settings.fontWeight),
                        modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                    )
                }
                // RD67 paged mode: the disclosure group stays before the prose and outside the
                // weighted page area, so expanded bodies scroll inside themselves while the page
                // area remains scrollable and the Previous/Next row stays pinned and reachable.
                // RD68 extreme constraints: the whole paged column becomes one bounded scroll
                // with inline disclosure bodies; this flag never depends on disclosure state.
                ReaderDisclosureGroup(
                    disclosure = disclosure,
                    tags = tagsPanel,
                    details = detailsPanel,
                    chapters = chaptersPanel,
                    bounded = !scrollFallback,
                    maxBodyHeight = pagedBudget.disclosureMaxHeightDp.dp,
                    onHeaderHeightPx = {
                        if (it != measuredDisclosureHeaderPx) measuredDisclosureHeaderPx = it
                    },
                    readerPalette = readerPalette,
                    palette = palette,
                    allTags = storyTags,
                    onToggle = { section -> setDisclosure(disclosure.toggle(section)) },
                    onOpenAllChapters = { state.launchUiLoad { state.openContents(reader.work) } },
                    onLoadNextPage = { state.launchUiLoad { state.retryPartialReaderFetch() } },
                    onOpenChapter = { entry -> jumpToReaderChapter(state, reader, entry) },
                )
                Column(
                    modifier = if (scrollFallback) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(pageScrollState)
                    },
                    verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacing.dp),
                ) {
                    page?.segments?.forEach { segment ->
                        PaginatedSegmentText(
                            segment = segment,
                            readerPalette = readerPalette,
                            settings = settings,
                            listenRange = state.listenActiveRange?.takeIf { it.ordinal == segment.ordinal },
                            onTap = { localOffset ->
                                state.select(segment.ordinal, (segment.startOffset + localOffset).toLong())
                            },
                            onLongPress = { localOffset ->
                                val absoluteOffset = segment.startOffset + localOffset
                                state.select(segment.ordinal, absoluteOffset.toLong())
                                highlightTarget = segment.ordinal to absoluteOffset
                                highlightNoteDraft = ""
                            },
                        )
                    }
                    displayCoverageLabel(layout)?.let { note ->
                        Text(note, color = readerPalette.muted, style = AppType.supporting)
                    }
                    providerPageLabel(
                        providerPage = pageNumberForOrdinal(reader.manifest.chapters, page?.startAnchor?.ordinal ?: 0L),
                        providerPagesTotal = layout.providerPagesTotal,
                        providerPagesLoaded = layout.providerPagesLoaded,
                        partial = layout.providerPartial,
                    )?.let { label ->
                        Text(label, color = readerPalette.muted, style = AppType.supporting)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged {
                            if (it.height != measuredReaderBottomPx) measuredReaderBottomPx = it.height
                        },
                    verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacing.dp),
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            state.suspendListenFollow()
                            val next = (displayPageIndex - 1).coerceAtLeast(0)
                            if (next != displayPageIndex) {
                                displayPageIndex = next
                                manualPageTurnTarget = next
                                anchorForDisplayPage(layout, next)?.let { anchor ->
                                    state.select(anchor.ordinal, anchor.utf16Offset.toLong())
                                    state.saveProsePosition(
                                        reader.work.id,
                                        reader.manifest.revisionId,
                                        reader.epoch,
                                        anchor.ordinal,
                                        anchor.utf16Offset.toLong(),
                                    )
                                }
                            }
                        },
                        enabled = displayPageIndex > 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text(
                            "Previous page",
                            color = readerPalette.accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        displayPageLabel(layout, displayPageIndex.coerceIn(0, (layout.displayPageCount - 1).coerceAtLeast(0))),
                        color = readerPalette.muted,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(
                        onClick = {
                            state.suspendListenFollow()
                            val next = (displayPageIndex + 1).coerceAtMost((layout.displayPageCount - 1).coerceAtLeast(0))
                            if (next != displayPageIndex) {
                                displayPageIndex = next
                                manualPageTurnTarget = next
                                anchorForDisplayPage(layout, next)?.let { anchor ->
                                    state.select(anchor.ordinal, anchor.utf16Offset.toLong())
                                    state.saveProsePosition(
                                        reader.work.id,
                                        reader.manifest.revisionId,
                                        reader.epoch,
                                        anchor.ordinal,
                                        anchor.utf16Offset.toLong(),
                                    )
                                }
                            }
                        },
                        enabled = displayPageIndex < layout.displayPageCount - 1,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text(
                            "Next page",
                            color = readerPalette.accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (fetchFooterMessage != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = fetchFooterMessage,
                            color = readerPalette.muted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (fetchState?.failedPage != null) {
                                TextButton(
                                    onClick = { state.launchUiLoad { state.retryPartialReaderFetch() } },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Retry", color = readerPalette.accent, fontWeight = FontWeight.SemiBold) }
                            }
                            fetchState?.challengeUrl?.let { challengeUrl ->
                                TextButton(
                                    onClick = {
                                        state.openCloudflareVerify(challengeUrl) {
                                            state.retryPartialReaderFetch()
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Verify in app", color = readerPalette.accent, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }
                }
                state.readerSeriesEndOffer()?.takeIf { it.offer && it.target != null }?.let { offer ->
                    SeriesEndOfferCard(offer, readerPalette, palette) {
                        offer.target?.let { target -> state.launchUiLoad { state.openSeriesEndTarget(target) } }
                    }
                }
                }
            }
        } else LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .then(proseWidthModifier)
                .fillMaxWidth()
                .padding(horizontal = settings.margin.dp),
            verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacing.dp),
        ) {
            item {
                Column {
                    Kicker(
                        "${reader.work.title} / ${chapter?.title ?: "Chapter 1"}",
                        readerPalette.accent,
                    )
                    Text(
                        chapter?.title ?: reader.work.title,
                        color = readerPalette.text,
                        fontSize = 30.sp,
                        fontFamily = FontFamily.Serif,
                        modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                    )
                    ReaderDisclosureGroup(
                        disclosure = disclosure,
                        tags = tagsPanel,
                        details = detailsPanel,
                        chapters = chaptersPanel,
                        bounded = false,
                        readerPalette = readerPalette,
                        palette = palette,
                        allTags = storyTags,
                        onToggle = { section -> setDisclosure(disclosure.toggle(section)) },
                        onOpenAllChapters = { state.launchUiLoad { state.openContents(reader.work) } },
                        onLoadNextPage = { state.launchUiLoad { state.retryPartialReaderFetch() } },
                        onOpenChapter = { entry -> jumpToReaderChapter(state, reader, entry) },
                    )
                }
            }

            val count = if (reader.window != null) reader.manifest.blockCount.toInt() else reader.blocks.size
            items(count, key = { index -> reader.blocks.getOrNull(index)?.ordinal ?: index.toLong() }) { index ->
                val window = reader.window
                var retry by remember(window, index) { mutableStateOf(0) }
                var loaded by remember(window, index) { mutableStateOf<Block?>(null) }
                var loadFailed by remember(window, index) { mutableStateOf(false) }
                LaunchedEffect(window, index, retry) {
                    if (window != null) {
                        try {
                            loaded = state.loadReaderBlock(window, index.toLong())
                            loadFailed = loaded == null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            loadFailed = true
                        }
                    }
                }
                val block = reader.blocks.getOrNull(index) ?: loaded
                if (block == null) {
                    if (loadFailed) {
                        Column {
                            Text("This passage could not be loaded.", color = readerPalette.muted)
                            TextButton(
                                onClick = {
                                    loadFailed = false
                                    loaded = null
                                    retry += 1
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Retry", color = readerPalette.accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Spacer(Modifier.height(64.dp))
                    }
                    return@items
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BlockText(
                        block = block,
                        readerPalette = readerPalette,
                        settings = settings,
                        selected = reader.selectedOrdinal == block.ordinal,
                        markerOffset = if (reader.selectedOrdinal == block.ordinal) reader.selectedOffset.toInt() else null,
                        listenRange = state.listenActiveRange?.takeIf { it.ordinal == block.ordinal },
                        onTap = { offset -> state.select(block.ordinal, offset.toLong()) },
                        onLongPress = { offset ->
                            state.select(block.ordinal, offset.toLong())
                            highlightTarget = block.ordinal to offset
                            highlightNoteDraft = ""
                        },
                        layoutEpoch = reader.epoch,
                        onLayout = { layout ->
                            if (layout == null) {
                                layoutByOrdinal.remove(block.ordinal)
                            } else {
                                layoutByOrdinal[block.ordinal] = layout
                                val focusBlock = restoreIndex?.let { reader.blocks.getOrNull(it)?.ordinal }
                                val firstBlock = focusBlock ?: reader.blocks.firstOrNull()?.ordinal
                                if (!firstBlockReported && (firstBlock == null || block.ordinal == firstBlock)) {
                                    firstBlockReported = true
                                    state.reportReaderFirstParagraphLaidOut(reader.epoch)
                                }
                            }
                        },
                    )
                }
            }

            state.readerSeriesEndOffer()?.takeIf { it.offer && it.target != null }?.let { offer ->
                item(key = "reader-series-end-offer") {
                    SeriesEndOfferCard(offer, readerPalette, palette) {
                        offer.target?.let { target -> state.launchUiLoad { state.openSeriesEndTarget(target) } }
                    }
                }
            }

            if (fetchFooterMessage != null) {
                item(key = "reader-fetch-footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 24.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = fetchFooterMessage,
                            color = readerPalette.muted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        )
                        val failedPage = fetchState?.failedPage
                        val challengeUrl = fetchState?.challengeUrl
                        if (failedPage != null || challengeUrl != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (failedPage != null) {
                                    TextButton(
                                        onClick = { state.launchUiLoad { state.retryPartialReaderFetch() } },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text(
                                            "Retry",
                                            color = readerPalette.accent,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                if (challengeUrl != null) {
                                    TextButton(
                                        onClick = {
                                            state.openCloudflareVerify(challengeUrl) {
                                                state.retryPartialReaderFetch()
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text(
                                            "Verify in app",
                                            color = readerPalette.accent,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            // NX-08: compact local Listen transport above the footer and bottom inset.
            ListenCompactBar(
                state = state,
                palette = palette,
                readerPalette = readerPalette,
                modifier = Modifier.padding(bottom = 8.dp),
                onRequestListen = { requestListenStart(null, 0L) },
            )
            if (!partialIncomplete) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(readerPalette.rule, RoundedCornerShape(2.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressBarPercent / 100f)
                            .height(3.dp)
                            .background(readerPalette.accent, RoundedCornerShape(2.dp)),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = if (partialIncomplete) 0.dp else 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (partialIncomplete) {
                        partialFooterLeft(currentPage, pagesLoaded, pagesTotal)
                    } else {
                        "Chapter ${(chapter?.index ?: 0) + 1} of ${reader.manifest.chapters.size}"
                    },
                    color = readerPalette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!partialIncomplete && progressLabel.isNotBlank()) {
                    Text(
                        progressLabel,
                        color = readerPalette.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    highlightTarget?.let { (ordinal, offset) ->
        HighlightNoteDialog(
            palette = palette,
            draft = highlightNoteDraft,
            onDraft = { highlightNoteDraft = it },
            onDismiss = { highlightTarget = null },
            onSave = { note ->
                highlightTarget = null
                scope.launch {
                    state.select(ordinal, offset.toLong())
                    state.addReaderHighlight(color = "amber", note = note)
                }
            },
            onListenFromHere = {
                highlightTarget = null
                state.select(ordinal, offset.toLong())
                requestListenStart(ordinal, offset.toLong())
            },
        )
    }

    if (state.listenConsentPrompt) {
        ListenConsentDialog(
            palette = palette,
            onGoogleOnline = { state.answerListenConsent(ListenConsentChoice.GoogleOnline) },
            onLocalOnly = { state.answerListenConsent(ListenConsentChoice.LocalOnly) },
            onCancel = { state.dismissListenConsentPrompt() },
        )
    }

    if (showQuickSheet) {
        ReaderQuickSheet(
            submission = submission,
            work = reader.work,
            slug = quickSheetSlug,
            pagesCount = quickSheetPageCount,
            currentPageIndex = quickSheetPageIndex,
            partial = partialIncomplete,
            pagesLoaded = pagesLoaded,
            loadedWords = state.loadedWordCount(reader.work.id).takeIf { it > 0 } ?: reader.work.wordCount,
            authorProfile = state.quickSheetAuthor?.takeIf { it.userId == submission?.authorId },
            palette = palette,
            onDismiss = { showQuickSheet = false },
            onOpenTag = { tag ->
                showQuickSheet = false
                state.openSearchFromTags(setOf(tag), origin = Route.Reader)
            },
            onJumpToPage = { index ->
                showQuickSheet = false
                state.launchUiLoad {
                    state.recordReaderJumpFor(reader.work.id, "contents", "Website page ${index + 1}")
                    state.openReaderPage(reader.work, index + 1)
                }
            },
            onOpenSeries = { series ->
                showQuickSheet = false
                state.launchUiLoad {
                    state.openLiveSeries(
                        series.id,
                        series.title,
                        from = Route.Reader,
                        fallbackOrder = series.order,
                    )
                }
            },
            onOpenNextPart = { part ->
                showQuickSheet = false
                val base = submission
                if (base != null) {
                    state.launchUiLoad {
                        state.openStoryFromSubmission(
                            base.copy(id = part.id, title = part.title, slug = part.slug),
                            cacheBeforeFetch = false,
                        )
                    }
                }
            },
            onOpenAuthor = { id, name ->
                showQuickSheet = false
                state.launchUiLoad { state.openLiveAuthor(id, name, from = Route.Reader) }
            },
            onOpenComments = if (quickSheetSlug.isNotBlank()) {
                {
                    showQuickSheet = false
                    state.launchUiLoad {
                        state.openStoryComments(
                            slug = quickSheetSlug,
                            storyTitle = submission?.title ?: reader.work.title,
                            from = Route.Reader,
                        )
                    }
                }
            } else null,
            seriesInfo = submission?.series?.let { state.seriesInfoFor(it.id) },
            seriesLoading = submission?.series?.let { state.seriesInfoStateFor(it.id)?.loading } == true,
            seriesError = submission?.series?.let { state.seriesInfoStateFor(it.id)?.error },
            seriesOffline = submission?.series?.let { state.seriesInfoStateFor(it.id)?.offline } == true,
            seriesChallengeUrl = submission?.series?.let { state.seriesInfoStateFor(it.id)?.challengeUrl },
            savedOfflineIds = state.downloadedIds,
            statusForWorkId = { workId -> state.readingStatusFor(workId) },
            onLoadSeries = { series ->
                state.launchUiLoad { state.loadSeriesInfo(series.id, series.title, seed = series) }
            },
            onRetrySeries = { series ->
                state.launchUiLoad { state.loadSeriesInfo(series.id, series.title, seed = series, force = true) }
            },
            onVerifySeries = { series, url ->
                state.launchUiLoad {
                    state.openCloudflareVerify(url) {
                        state.loadSeriesInfo(series.id, series.title, seed = series, force = true)
                    }
                }
            },
            onOpenNextUnread = { part ->
                showQuickSheet = false
                val base = submission
                if (base != null) {
                    state.launchUiLoad {
                        state.openStoryFromSubmission(
                            base.copy(id = part.id, title = part.title, slug = part.slug),
                            cacheBeforeFetch = false,
                        )
                    }
                }
            },
        )
    }

    if (showComfortSheet) {
        ReaderComfortSheet(
            settings = settings,
            palette = palette,
            onSettingsChange = { updated -> state.applyReaderSettings(updated) },
            onDismiss = { showComfortSheet = false },
            onOpenFullSettings = {
                showComfortSheet = false
                state.openReaderSettings(from = Route.Reader)
            },
        )
    }
}

private fun jumpToReaderChapter(state: AppState, reader: ReaderState, entry: ReaderChapterEntry) {
    val ordinal = reader.manifest.chapters.firstOrNull { it.index == entry.index }?.firstOrdinal ?: return
    state.launchUiLoad {
        state.recordReaderJumpFor(reader.work.id, "contents", entry.title)
        state.openReader(reader.work, ordinal, 0L)
    }
}

internal data class ProseRestoreTarget(val ordinal: Long, val utf16Offset: Long)

/** Distinguishes a settings/reflow restore from programmatic focus restores. */
internal class ReaderRestoreTriggerTracker {
    private var initialized = false
    private var lastSettings: ReaderSettings? = null

    fun shouldFlushPendingCandidate(settings: ReaderSettings): Boolean {
        val settingsChanged = initialized && lastSettings != settings
        initialized = true
        lastSettings = settings
        return settingsChanged
    }
}

internal fun resolveProseRestoreTarget(
    passivePosition: ReaderPositionTarget?,
    focusOrdinal: Long?,
    restoredOrdinal: Long?,
    selectedOffset: Long,
    selectedOrdinal: Long? = focusOrdinal,
    hasExplicitSelection: Boolean = false,
    passiveSinceSelection: Boolean = false,
): ProseRestoreTarget? {
    val useSelection = hasExplicitSelection && !passiveSinceSelection && selectedOrdinal != null
    val ordinal = if (useSelection) {
        selectedOrdinal
    } else {
        readerResumeOrdinal(passivePosition, focusOrdinal, restoredOrdinal)
    } ?: return null
    val offset = if (useSelection) selectedOffset else readerResumeOffset(passivePosition, selectedOffset)
    return ProseRestoreTarget(ordinal, offset)
}

internal fun resolveReaderDisplayPageIndex(
    layout: PaginatedReadingLayout,
    focusOrdinal: Long?,
    selectedOrdinal: Long?,
    selectedOffset: Long,
    passivePosition: ReaderPositionTarget?,
    hasExplicitSelection: Boolean,
    passiveSinceSelection: Boolean,
): Int {
    if (layout.pages.isEmpty()) return 0
    val useSelection = hasExplicitSelection && !passiveSinceSelection && selectedOrdinal != null
    val ordinal = if (useSelection) {
        selectedOrdinal!!
    } else {
        readerResumeOrdinal(passivePosition, focusOrdinal, layout.pages.first().startAnchor.ordinal)
            ?: layout.pages.first().startAnchor.ordinal
    }
    val offset = if (useSelection) selectedOffset else readerResumeOffset(passivePosition, selectedOffset)
    return (resolveDisplayPage(layout, ordinal, offset).pageIndex ?: 0)
        .coerceIn(0, layout.pages.lastIndex)
}

internal fun requiresListenNotificationPermission(
    sdkInt: Int,
    hasActivity: Boolean,
    permissionGranted: Boolean,
): Boolean = sdkInt >= Build.VERSION_CODES.TIRAMISU && hasActivity && !permissionGranted

@Composable
private fun BlockText(
    block: Block,
    readerPalette: ReaderPalette,
    settings: ReaderSettings,
    selected: Boolean,
    markerOffset: Int?,
    listenRange: ListenActiveRange? = null,
    onTap: (Int) -> Unit,
    onLongPress: ((Int) -> Unit)? = null,
    layoutEpoch: Long = 0L,
    onLayout: (TextLayoutResult?) -> Unit = {},
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val latestOnLayout by rememberUpdatedState(onLayout)
    DisposableEffect(block.ordinal, layoutEpoch) {
        onDispose { latestOnLayout(null) }
    }
    val size = ReaderSettings.BASE_TEXT_SP * settings.fontScale
    val style = TextStyle(
        color = readerPalette.text,
        fontSize = size.sp,
        lineHeight = (size * settings.lineSpacing).sp,
        fontFamily = readerFontFamily(settings.fontFamily),
        fontWeight = FontWeight(settings.fontWeight),
        letterSpacing = settings.characterSpacing.sp,
        textAlign = readerTextAlign(settings.alignment),
    )
    // The baseline draws no box and no rule around the restored position, so the
    // mark is one highlighted character inside the paragraph. That keeps the
    // text flow intact, which splitting the paragraph into two Texts did not.
    val content = remember(
        block.text,
        selected,
        markerOffset,
        listenRange,
        readerPalette.accent,
        settings.wordSpacing,
    ) {
        val builder = AnnotatedString.Builder(block.text)
        if (settings.wordSpacing > 0f) {
            block.text.forEachIndexed { index, ch ->
                if (ch == ' ') builder.addStyle(SpanStyle(letterSpacing = settings.wordSpacing.sp), index, index + 1)
            }
        }
        if (listenRange != null) {
            val start = listenRange.startOffset.coerceIn(0, block.text.length)
            val end = listenRange.endOffset.coerceIn(start, block.text.length)
            if (end > start) {
                builder.addStyle(SpanStyle(background = readerPalette.accent.copy(alpha = 0.18f)), start, end)
            }
        }
        if (selected && markerOffset != null) {
            val (start, end) = markedRange(block.text, markerOffset)
            builder.addStyle(SpanStyle(background = readerPalette.accent.copy(alpha = 0.35f)), start, end)
        }
        builder.toAnnotatedString()
    }

    Text(
        text = content,
        style = style,
        onTextLayout = {
            layout = it
            onLayout(it)
        },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(block.ordinal, onLongPress != null) {
                detectTapGestures(
                    onTap = { position -> onTap(layout?.getOffsetForPosition(position) ?: 0) },
                    onLongPress = onLongPress?.let { callback ->
                        { position -> callback(layout?.getOffsetForPosition(position) ?: 0) }
                    },
                )
            }
            .semantics {
                onClick(label = "Select passage") {
                    onTap(markerOffset ?: 0)
                    true
                }
                val longPress = onLongPress
                if (longPress != null) {
                    onLongClick(label = "Highlight or listen") {
                        longPress(markerOffset ?: 0)
                        true
                    }
                }
            },
    )
}

private fun readerFontFamily(family: ReaderFontFamily): FontFamily = when (family) {
    ReaderFontFamily.Serif -> FontFamily.Serif
    ReaderFontFamily.Sans -> FontFamily.SansSerif
    ReaderFontFamily.Monospace -> FontFamily.Monospace
}

private fun readerTextAlign(alignment: ReaderTextAlignment) = when (alignment) {
    ReaderTextAlignment.Start -> androidx.compose.ui.text.style.TextAlign.Start
    ReaderTextAlignment.Center -> androidx.compose.ui.text.style.TextAlign.Center
    ReaderTextAlignment.End -> androidx.compose.ui.text.style.TextAlign.End
    ReaderTextAlignment.Justified -> androidx.compose.ui.text.style.TextAlign.Justify
}

@Composable
private fun PaginatedSegmentText(
    segment: DisplaySegment,
    readerPalette: ReaderPalette,
    settings: ReaderSettings,
    listenRange: ListenActiveRange? = null,
    onTap: (Int) -> Unit,
    onLongPress: ((Int) -> Unit)? = null,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val size = ReaderSettings.BASE_TEXT_SP * settings.fontScale
    val text = remember(segment.text, settings.wordSpacing, listenRange, readerPalette.accent) {
        val builder = AnnotatedString.Builder(segment.text)
        if (settings.wordSpacing > 0f) {
            segment.text.forEachIndexed { index, ch ->
                if (ch == ' ') builder.addStyle(SpanStyle(letterSpacing = settings.wordSpacing.sp), index, index + 1)
            }
        }
        if (listenRange != null) {
            val start = (listenRange.startOffset - segment.startOffset).coerceIn(0, segment.text.length)
            val end = (listenRange.endOffset - segment.startOffset).coerceIn(start, segment.text.length)
            if (end > start && listenRange.ordinal == segment.ordinal) {
                builder.addStyle(SpanStyle(background = readerPalette.accent.copy(alpha = 0.18f)), start, end)
            }
        }
        builder.toAnnotatedString()
    }
    Text(
        text = text,
        style = TextStyle(
            color = readerPalette.text,
            fontSize = size.sp,
            lineHeight = (size * settings.lineSpacing).sp,
            fontFamily = readerFontFamily(settings.fontFamily),
            fontWeight = FontWeight(settings.fontWeight),
            letterSpacing = settings.characterSpacing.sp,
            textAlign = readerTextAlign(settings.alignment),
        ),
        onTextLayout = { layout = it },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(segment, onLongPress != null) {
                detectTapGestures(
                    onTap = { position -> onTap(layout?.getOffsetForPosition(position) ?: 0) },
                    onLongPress = onLongPress?.let { callback ->
                        { position -> callback(layout?.getOffsetForPosition(position) ?: 0) }
                    },
                )
            }
            .semantics {
                onClick(label = "Select passage") {
                    onTap(0)
                    true
                }
                val longPress = onLongPress
                if (longPress != null) {
                    onLongClick(label = "Highlight or listen") {
                        longPress(0)
                        true
                    }
                }
            },
    )
}

/** The code point at a UTF-16 offset, without splitting a surrogate pair. */
fun markedRange(text: String, offset: Int): Pair<Int, Int> {
    if (text.isEmpty()) return 0 to 0
    var start = offset.coerceIn(0, text.length - 1)
    if (start > 0 && Character.isLowSurrogate(text[start]) && Character.isHighSurrogate(text[start - 1])) {
        start -= 1
    }
    val pair = start + 1 < text.length &&
        Character.isHighSurrogate(text[start]) &&
        Character.isLowSurrogate(text[start + 1])
    return start to if (pair) start + 2 else start + 1
}

internal data class AppearanceThemeChoice(
    val mode: ThemeMode,
    val label: String,
    val selected: Boolean,
)

internal fun appearanceThemeChoices(selected: ThemeMode): List<AppearanceThemeChoice> =
    ThemeMode.entries.map { mode ->
        AppearanceThemeChoice(
            mode = mode,
            label = when (mode) {
                ThemeMode.System -> "System"
                ThemeMode.Light -> "Light"
                ThemeMode.Dark -> "Dark"
            },
            selected = mode == selected,
        )
    }

internal data class AppearanceDensityChoice(
    val density: LayoutDensity,
    val title: String,
    val badge: String?,
    val description: String,
    val compactWire: Boolean,
    val selected: Boolean,
)

internal fun appearanceDensityBadgeStacks(fontScale: Float): Boolean = fontScale >= 1.3f

internal fun appearanceDensityChoices(selected: LayoutDensity): List<AppearanceDensityChoice> = listOf(
    AppearanceDensityChoice(
        density = LayoutDensity.Compact,
        title = "Compact",
        badge = "Default",
        description = "Tighter spacing, more items per screen.",
        compactWire = true,
        selected = selected == LayoutDensity.Compact,
    ),
    AppearanceDensityChoice(
        density = LayoutDensity.Spacious,
        title = "Spacious",
        badge = null,
        description = "Larger jackets and wider margins.",
        compactWire = false,
        selected = selected == LayoutDensity.Spacious,
    ),
)

@Composable
private fun AppearanceScreen(state: AppState, palette: Palette) {
    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Appearance",
                color = palette.ink,
                style = AppType.screenTitle,
                modifier = Modifier.padding(top = 4.dp).semantics { heading() },
            )
            Spacer(Modifier.height(8.dp))

            FieldLabel("Color theme", palette, modifier = Modifier.padding(bottom = 8.dp))
            ChoiceFlowRow(
                selectableGroup = true,
                modifier = Modifier.padding(bottom = 16.dp),
            ) {
                appearanceThemeChoices(state.themeMode).forEach { choice ->
                    FlowChip(
                        label = choice.label,
                        selected = choice.selected,
                        palette = palette,
                        onClick = { state.chooseTheme(choice.mode) },
                        role = Role.RadioButton,
                        a11yLabel = choice.label,
                    )
                }
            }

            FieldLabel("Layout density", palette, modifier = Modifier.padding(bottom = 8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                appearanceDensityChoices(state.layoutDensity).forEach { choice ->
                    DensityWireframeCard(
                        title = choice.title,
                        badge = choice.badge,
                        description = choice.description,
                        selected = choice.selected,
                        compactWire = choice.compactWire,
                        palette = palette,
                        dark = dark,
                        onClick = { state.chooseLayoutDensity(choice.density) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DensityWireframeCard(
    title: String,
    badge: String?,
    description: String,
    selected: Boolean,
    compactWire: Boolean,
    palette: Palette,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stackBadge = appearanceDensityBadgeStacks(LocalDensity.current.fontScale)
    val shape = RoundedCornerShape(14.dp)
    val bg = if (selected) palette.soft else ChickletPalettes.cardSurface(dark)
    val border = if (selected) palette.act else ChickletPalettes.cardBorder(dark)
    Column(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(1.5.dp, border, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title density. $description"
            }
            .padding(12.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(74.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bg, RoundedCornerShape(8.dp))
                    .border(1.dp, palette.rule, RoundedCornerShape(8.dp))
                    .padding(if (compactWire) 8.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (compactWire) 5.dp else 10.dp),
            ) {
                repeat(if (compactWire) 4 else 2) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .width(if (compactWire) 10.dp else 14.dp)
                                .height(if (compactWire) 11.dp else 17.dp)
                                .background(palette.act.copy(alpha = 0.28f), RoundedCornerShape(2.dp)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                            Box(Modifier.fillMaxWidth().height(3.dp).background(palette.ink.copy(alpha = 0.24f), RoundedCornerShape(2.dp)))
                            Box(Modifier.fillMaxWidth(0.6f).height(3.dp).background(palette.ink.copy(alpha = 0.14f), RoundedCornerShape(2.dp)))
                        }
                    }
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .background(palette.act, RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = palette.on,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        // Wrap the whole badge on narrow cards, even at standard font scale.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            maxItemsInEachRow = if (stackBadge) 1 else 2,
        ) {
            Text(
                title, color = palette.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (badge != null) DensityChoiceBadge(badge, palette)
        }
        Text(description, color = palette.mut, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun DensityChoiceBadge(badge: String, palette: Palette) {
    Text(
        badge.uppercase(),
        color = palette.on,
        fontSize = 9.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .background(palette.act, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    )
}

private fun formatWords(words: Long): String = when {
    words >= 1000 -> String.format(java.util.Locale.US, "%.1fk", words / 1000.0)
    else -> words.toString()
}
