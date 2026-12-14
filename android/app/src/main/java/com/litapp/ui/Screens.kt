package com.litapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.applyWindowColors
import com.litapp.account.AccountDirectoryRoute
import com.litapp.account.BrowserDestination
import com.litapp.core.FixtureDownloadPreview
import com.litapp.core.FixtureWorkLink
import com.litapp.data.Block
import com.litapp.data.CatalogueDirectoryFixtures
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import androidx.compose.runtime.snapshotFlow
import kotlin.math.ceil
import kotlin.math.roundToInt

private val TOP_LEVEL = setOf(
    Route.Browse, Route.LiveAccount, Route.Explore, Route.Search, Route.Library, Route.Account,
    Route.History, Route.DeviceLists, Route.Downloads, Route.Offline,
)

/** Screens reached from Library that keep the Library tab selected. */
private val LIBRARY_CHILDREN = setOf(
    Route.History, Route.DeviceLists, Route.Downloads, Route.Offline,
)

internal data class ProseViewportCandidate(val ordinal: Long, val utf16Offset: Long)
internal fun shouldCommitProseCandidate(
    candidate: ProseViewportCandidate?,
    lastCommitted: ProseViewportCandidate?,
): Boolean = candidate != null && candidate != lastCommitted

private enum class AccountPreview { SignIn, Access }

private val memberDirectories = mapOf(
    Route.MemberActivity to AccountDirectoryRoute.MEMBER_ACTIVITY,
    Route.MemberLists to AccountDirectoryRoute.MEMBER_LISTS,
    Route.AuthorWorkspace to AccountDirectoryRoute.AUTHOR_WORKSPACE,
    Route.ManageWorks to AccountDirectoryRoute.MANAGE_WORKS,
    Route.MemberSettings to AccountDirectoryRoute.MEMBER_SETTINGS,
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
    val exploreList = rememberLazyListState()
    val libraryList = rememberLazyListState()
    val context = LocalContext.current.applicationContext
    val catalogue = remember(context) {
        FixtureCatalogueNavigation(context.getSharedPreferences("litapp_fixture_catalogue", 0))
    }
    val back = {
        when (state.tab) {
            in fixtureCatalogueRoutes -> catalogue.back(state)
            Route.Reader -> state.closeReader()
            else -> state.backToTab()
        }
    }
    val openMemberDirectory: (AccountDirectoryRoute) -> Unit = { destination ->
        state.tab = memberDirectories.entries.firstOrNull { it.value == destination }?.key ?: Route.Account
    }
    var accountPreview by rememberSaveable { mutableStateOf<AccountPreview?>(null) }
    var accountHelp by rememberSaveable { mutableStateOf<String?>(null) }
    val inAccountPreview = state.tab == Route.Account && accountPreview != null
    val closeAccountPreview = { accountPreview = null; accountHelp = null }
    val openLocalLibrary = { closeAccountPreview(); state.tab = Route.Library }
    BackHandler(enabled = inAccountPreview, onBack = closeAccountPreview)
    BackHandler(enabled = state.tab == Route.LiveAccount && state.memberSelectedList != null) {
        state.closeMemberList()
    }
    BackHandler(
        enabled = state.tab in fixtureCatalogueRoutes || state.tab in memberDirectories ||
            (state.tab == Route.Search && state.searchFromBrowse) ||
            state.tab in setOf(Route.Details, Route.AdvancedFilters, Route.Audio, Route.Reader, Route.ReaderSettings,
                Route.Contents, Route.Find, Route.Privacy, Route.Appearance) || state.tab in LIBRARY_CHILDREN,
        onBack = back,
    )

    LaunchedEffect(Unit) { state.load() }
    SideEffect { activity?.let { applyWindowColors(it, palette) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .systemBarsPadding(),
    ) {
        // The reader draws its own bar, because the baseline gives it five controls.
        if (state.tab != Route.Reader && state.tab != Route.Audio) {
            when {
                inAccountPreview && accountPreview == AccountPreview.Access -> Unit
                inAccountPreview -> SubScreenBar(palette, closeAccountPreview)
                state.tab == Route.Search && state.searchFromBrowse -> SubScreenBar(palette, back)
                state.tab in TOP_LEVEL -> WordmarkBar(state, palette)
                else -> SubScreenBar(palette, back)
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                state.tab == Route.LiveAccount -> LiveAccountScreen(state, palette)
                state.failure != null -> Column(Modifier.padding(22.dp)) {
                    Text("Couldn’t load stories.", color = palette.ink)
                    TextButton(onClick = { scope.launch { state.load() } }) { Text("Retry", color = palette.act) }
                }
                !state.ready -> Message("Loading…", palette)
                state.tab == Route.Browse -> FixtureCatalogueScreen(state, catalogue, palette)
                state.tab == Route.Explore -> ExploreScreen(state, palette, exploreList)
                state.tab == Route.Search -> SearchScreen(state, palette)
                state.tab == Route.AdvancedFilters -> SearchFiltersScreen(state, palette)
                state.tab == Route.Library -> LibraryScreen(state, palette, libraryList)
                state.tab == Route.Account -> when (accountPreview) {
                    AccountPreview.SignIn -> FixtureSignInScreen(
                        palette,
                        notice = accountHelp,
                        onContinueToSite = { accountHelp = "Fixture only. The member control-panel entry stays on the website in real use." },
                        onForgotPassword = { accountHelp = "Password recovery belongs on the website. This preview does not collect credentials." },
                        onResendActivationCode = { accountHelp = "Activation is handled on the website. No code was requested." },
                        onCreateAccount = { accountHelp = "Account creation belongs on the website. No account was created." },
                        onContinueReadingLocally = openLocalLibrary,
                    )
                    AccountPreview.Access -> {
                        val copy = state.offline.firstOrNull { it.id == "work:21" }
                        FixtureAccessFlow(palette, closeAccountPreview, openLocalLibrary, copy?.let { work ->
                            { closeAccountPreview(); scope.launch { state.openReader(work) }; Unit }
                        })
                    }
                    null -> AccountDirectoryScreen(palette,
                        onSignInPreview = { accountPreview = AccountPreview.SignIn },
                        onAccessPreview = { accountPreview = AccountPreview.Access },
                        onOpenDirectory = openMemberDirectory,
                    )
                }
                state.tab in memberDirectories -> AccountDirectoryScreen(
                    palette,
                    route = memberDirectories.getValue(state.tab),
                    onOpenDirectory = openMemberDirectory,
                )
                state.tab == Route.Appearance -> AppearanceScreen(state, palette)
                state.tab in fixtureCatalogueRoutes -> FixtureCatalogueScreen(state, catalogue, palette)
                state.tab == Route.Details -> DetailsScreen(state, palette, scope, catalogue)
                state.tab == Route.Reader -> {
                    if (state.reader?.work?.contentType == "poetry") FixturePoetryReader(state, palette, scope)
                    else ReaderScreen(state, palette, scope)
                }
                state.tab == Route.Audio -> AudioScreen(
                    context, palette, onBack = back, supported = state.audioWork?.id == "work:73",
                )
                state.tab == Route.Contents -> ContentsScreen(state, palette)
                state.tab == Route.Find -> FindScreen(state, palette)
                state.tab == Route.History -> HistoryScreen(state, palette)
                state.tab == Route.Privacy -> PrivacyScreen(state, palette)
                state.tab == Route.ReaderSettings -> ReaderSettingsScreen(state, palette)
                state.tab == Route.SaveDestination -> SaveDestinationScreen(state, palette)
                state.tab == Route.DeviceLists -> DeviceListsScreen(state, palette)
                state.tab == Route.Downloads -> DownloadsScreen(state, palette)
                state.tab == Route.Offline -> OfflineScreen(state, palette)
            }
        }

        if (state.tab in TOP_LEVEL && !inAccountPreview) {
            BottomBar(current = state.tab, palette = palette, onSelect = {
                if (it == Route.Search) {
                    if (state.tab != Route.Search) state.openSearch(fromBrowse = false)
                } else {
                    state.tab = it
                }
            })
        }
    }
}

@Composable
private fun WordmarkBar(state: AppState, palette: Palette) {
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
        )
        Row {
            IconButton(onClick = { state.tab = Route.Appearance }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Settings, contentDescription = "App appearance", tint = palette.act)
            }
            IconButton(onClick = { state.tab = Route.LiveAccount }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Person, contentDescription = "Account", tint = palette.act)
            }
        }
    }
}

@Composable
internal fun SubScreenBar(palette: Palette, onBack: () -> Unit) {
    // The baseline shows an overflow menu at the right of every sub-screen. This
    // build has no overflow actions, so the control is omitted rather than dead.
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = palette.ink)
        }
    }
}

@Composable
private fun BottomBar(current: Route, palette: Palette, onSelect: (Route) -> Unit) {
    val items = listOf(
        Triple(Route.Browse, "Browse", Icons.Filled.Home),
        Triple(Route.Search, "Search", Icons.Filled.Search),
        Triple(Route.Library, "Library", Icons.Filled.List),
        Triple(Route.LiveAccount, "Account", Icons.Filled.Person),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panel)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { (route, label, icon) ->
            val selected = route == current ||
                (route == Route.Library && current in LIBRARY_CHILDREN)
            Column(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onSelect(route) }
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            if (selected) palette.soft else Color.Transparent,
                            RoundedCornerShape(16.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 4.dp),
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
                    // A dp-derived size keeps the bar labels from breaking
                    // mid-word at a 200 percent system font scale; content
                    // below still scales with the user's setting.
                    fontSize = with(LocalDensity.current) { 12.dp.toSp() },
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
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
private fun ContinueCard(work: Work, palette: Palette, onResume: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.soft, RoundedCornerShape(16.dp))
            .padding(16.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(
            coverKey = work.coverKey,
            title = work.title,
            category = work.category,
            surface = palette.soft,
            modifier = Modifier.width(100.dp).height(100.dp / JACKET_ASPECT),
        )
        Column(modifier = Modifier.padding(start = 16.dp).weight(1f)) {
            Kicker("Continue reading", palette.acc)
            Text(
                work.title,
                color = palette.ink,
                fontSize = 22.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                progressLine(work),
                color = palette.mut,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .heightIn(min = 48.dp)
                    .clickable { onResume() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Resume reading",
                    color = palette.act,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.act,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

/** "Chapter 2 · 38% read", or a plain count when there is no stored position. */
private fun progressLine(work: Work): String {
    val chapter = work.chapterIndex?.plus(1)
    val percent = work.progressPercent
    return when {
        chapter != null && percent != null -> "Chapter $chapter · $percent% read"
        work.blockCount > 0 -> "${work.chapterCount} chapters · ${work.blockCount} paragraphs"
        else -> "${work.contentType} · metadata only"
    }
}

@Composable
private fun ExploreScreen(state: AppState, palette: Palette, listState: LazyListState) {
    val scope = rememberCoroutineScope()
    val continueWork = state.history.firstOrNull { !it.isDeferredMedia() }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SerifTitle("Explore", palette) }

        item {
            DetailRow("Categories", "Browse fixture categories", Icons.Filled.List, palette,
                onClick = { state.tab = Route.Categories })
            DetailRow("Tags", "Combine fixture tags", Icons.Filled.Search, palette,
                onClick = { state.tab = Route.Tags })
            DetailRow("Awards & top lists", "Synthetic rankings and contests", Icons.Filled.Star, palette,
                onClick = { state.tab = Route.Awards })
        }

        if (continueWork != null) {
            item {
                ContinueCard(continueWork, palette) {
                    scope.launch { state.openReader(continueWork) }
                }
            }
        }

        item { SerifTitle("Your works", palette, size = 26) }

        items(state.works.filterNot(Work::isDeferredMedia).chunked(2), key = { row -> row.first().id }) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                row.forEach { work ->
                    Column(modifier = Modifier.weight(1f)) {
                        Jacket(
                            coverKey = work.coverKey,
                            title = work.title,
                            category = work.category,
                            surface = palette.bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clickable { state.openDetails(work) },
                        )
                        Text(
                            work.title,
                            color = palette.ink,
                            fontSize = 19.sp,
                            fontFamily = FontFamily.Serif,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(work.author, color = palette.mut, fontSize = 14.sp)
                    }
                }
                if (row.size == 1) Box(modifier = Modifier.weight(1f)) {}
            }
        }
    }
}

@Composable
private fun DetailsScreen(
    state: AppState,
    palette: Palette,
    scope: kotlinx.coroutines.CoroutineScope,
    catalogue: FixtureCatalogueNavigation,
) {
    val work = state.selected ?: return
    val minutes = if (work.wordCount > 0) ceil(work.wordCount / 220.0).toInt() else 0
    val liveSub = state.liveSubmissions[work.id]
    val isLiveWork = state.hasSiteIdentity(work)
    LaunchedEffect(work.id) {
        state.loadDetailsSimilarIfNeeded()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SerifTitle("Story details", palette) }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Jacket(
                    coverKey = work.coverKey,
                    title = work.title,
                    category = work.category,
                    surface = palette.soft,
                    modifier = Modifier.width(88.dp).height(88.dp / JACKET_ASPECT),
                )
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    Kicker(work.category, palette.acc)
                    Text(
                        work.title,
                        color = palette.ink,
                        fontSize = 24.sp,
                        fontFamily = FontFamily.Serif,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        work.author,
                        color = palette.mut,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("${formatWords(work.wordCount)} words", palette)
                if (minutes > 0) Chip("$minutes min", palette)
                if (liveSub != null && liveSub.rateAll > 0.0) {
                    Chip(String.format(java.util.Locale.US, "%.1f ★", liveSub.rateAll), palette)
                }
            }
            if (liveSub != null && liveSub.description.isNotBlank()) {
                Text(
                    liveSub.description,
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 8.dp),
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
            )
        }

        if (work.blockCount > 0 && !work.isDeferredMedia()) {
            item {
                PrimaryButton(
                    label = if (work.progressPercent != null) "Resume reading" else "Read",
                    palette = palette,
                    onClick = { scope.launch { state.openReader(work) } },
                )
            }
        } else if (isLiveWork && !work.isDeferredMedia() && liveSub != null) {
            item {
                PrimaryButton(
                    label = "Read",
                    palette = palette,
                    enabled = !state.liveReaderLoading,
                    onClick = { scope.launch { state.openLiveSubmission(liveSub) } },
                )
            }
        } else if (!work.isDeferredMedia()) {
            item {
                Text(
                    "This seeded work carries metadata and a jacket only. Its text is not bundled in this build.",
                    color = palette.mut,
                    fontSize = 15.sp,
                )
            }
        }

        if (isLiveWork && !work.isDeferredMedia()) {
            item {
                if (state.selectedIsDownloaded) {
                    DetailRow(
                        title = if (state.detailsDownloadBusy) "Updating offline copy…" else "Remove offline copy",
                        detail = "Keeps reading position, history, bookmarks, and local lists",
                        icon = Icons.Filled.Star,
                        palette = palette,
                        onClick = if (!state.detailsDownloadBusy) {
                            { scope.launch { state.removeSelectedDownload() } }
                        } else null,
                    )
                } else {
                    val downloadAllowed = liveSub?.allowDownload ?: true
                    DetailRow(
                        title = if (state.detailsDownloadBusy) "Downloading…" else "Download for offline reading",
                        detail = if (downloadAllowed) "Saves complete story text on this device"
                        else "Author disabled offline download for this story",
                        icon = Icons.Filled.DateRange,
                        palette = palette,
                        onClick = if (downloadAllowed && !state.detailsDownloadBusy) {
                            { scope.launch { state.downloadSelectedWork() } }
                        } else null,
                    )
                }
                state.detailsDownloadMessage?.let { msg ->
                    Text(msg, color = palette.act, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                }
                LiveStatusBanner(
                    error = state.detailsDownloadError,
                    challengeUrl = state.detailsDownloadChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.downloadSelectedWork() } },
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        if (work.category == "ILLUSTRATED") {
            item {
                FixtureArtworkSlot(work, palette, state.imagesEnabled, allowSaving = true)
                DetailRow(
                    title = "Image preferences",
                    detail = if (state.imagesEnabled) "Images on" else "Images off, jackets only",
                    icon = Icons.Filled.Settings,
                    palette = palette,
                    onClick = { state.chooseImages(!state.imagesEnabled) },
                )
            }
        }

        item {
            DetailRow(
                title = "Save to reading list",
                detail = "Device reading lists",
                icon = Icons.Filled.FavoriteBorder,
                palette = palette,
                onClick = { state.openSaveDestination(work) },
            )
            if (isLiveWork && liveSub != null) {
                if (liveSub.authorId > 0 || liveSub.authorName.isNotBlank()) {
                    DetailRow(
                        title = "Author",
                        detail = liveSub.authorName.ifBlank { work.author },
                        icon = Icons.Filled.Person,
                        palette = palette,
                        onClick = { scope.launch { state.openLiveAuthor(liveSub.authorId, liveSub.authorName.ifBlank { work.author }) } },
                    )
                }
                liveSub.series?.let { series ->
                    DetailRow(
                        title = series.title.ifBlank { "Series" },
                        detail = "View series works",
                        icon = Icons.Filled.List,
                        palette = palette,
                        onClick = { scope.launch { state.openLiveSeries(series.id, series.title) } },
                    )
                }
            } else {
                if (state.searchCorpus.any { it.id == work.id }) {
                    DetailRow("Author", work.author, Icons.Filled.Person, palette,
                        onClick = { catalogue.openAuthor(state, work) })
                }
                val relatedSeries = CatalogueDirectoryFixtures.seriesForWork(state.searchCorpus, work.id)
                if (relatedSeries != null) {
                    DetailRow(relatedSeries.title, "Fixture series", Icons.Filled.List, palette,
                        onClick = { catalogue.openSeries(state, relatedSeries) })
                    DetailRow("Reader feedback", "Read-only fixture preview", Icons.Filled.Star, palette,
                        onClick = { state.tab = Route.FixtureFeedback })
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
                        onRetry = { scope.launch { state.loadDetailsSimilarIfNeeded() } },
                    )
                }
            } else if (state.similarStories.isNotEmpty()) {
                item {
                    SerifTitle("Similar stories", palette, size = 24)
                }
                items(state.similarStories.take(10), key = { it.workId }) { sim ->
                    LiveSubmissionRow(sim, palette) { state.openLiveDetails(sim) }
                }
            }
        }

        if (work.id == FixtureDownloadPreview.workId) {
            item {
                FixtureWorkLink.fromCanonicalUrl(FixtureDownloadPreview.URL)?.let { FixtureLinkActions(it, palette) }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun Chip(text: String, palette: Palette) {
    Box(
        modifier = Modifier
            .background(palette.panel, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text, color = palette.act, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PrimaryButton(label: String, palette: Palette, onClick: () -> Unit, enabled: Boolean = true) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(if (enabled) palette.act else palette.rule, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (enabled) palette.on else palette.mut, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DetailRow(
    title: String,
    detail: String,
    icon: ImageVector,
    palette: Palette,
    onClick: (() -> Unit)? = null,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
                .padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = palette.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                if (detail.isNotBlank()) Text(detail, color = palette.mut, fontSize = 15.sp)
            }
            Icon(icon, contentDescription = null, tint = palette.act, modifier = Modifier.size(22.dp))
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
private fun LibraryScreen(state: AppState, palette: Palette, listState: LazyListState) {
    val scope = rememberCoroutineScope()
    val stories = state.offline.filterNot(Work::isDeferredMedia)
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
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SerifTitle("Downloads", palette) }
        if (failed) item {
            Text("Couldn’t load downloads.", color = palette.mut)
            TextButton(onClick = { retry++ }) { Text("Retry", color = palette.act) }
        }
        if (!failed && stories.isEmpty()) item {
            Text("No downloads yet.", color = palette.mut)
        }
        items(stories, key = { it.id }) { work ->
            StoredRow(work, palette) { scope.launch { state.openReader(work) } }
        }
        item {
            DetailRow("Reading lists", "", Icons.Filled.List, palette,
                onClick = { state.tab = Route.DeviceLists })
            DetailRow("Reading history", "", Icons.Filled.DateRange, palette,
                onClick = { state.tab = Route.History })
            DetailRow("Search downloaded text", "", Icons.Filled.Search, palette,
                onClick = { state.tab = Route.Offline })
            DetailRow("Privacy and storage", "", Icons.Filled.Settings, palette,
                onClick = { state.tab = Route.Privacy })
        }
    }
}

@Composable
private fun FixturePoetryReader(state: AppState, palette: Palette, scope: kotlinx.coroutines.CoroutineScope) {
    val reader = state.reader ?: return
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences("litapp_poetry", 0) }
    var wrapLines by remember(prefs) { mutableStateOf(prefs.getBoolean("wrap_lines", true)) }
    var showSharePreview by rememberSaveable { mutableStateOf(false) }
    PoetryScreen(
        work = reader.work,
        blocks = reader.blocks,
        focusOrdinal = reader.focusOrdinal,
        focusOffset = reader.selectedOffset,
        settings = state.readerSettings,
        appPalette = palette,
        wrapLines = wrapLines,
        onAnchor = { ordinal, offset -> scope.launch { state.savePoetryPosition(ordinal, offset) } },
        onBack = state::closeReader,
        onSettings = { state.tab = Route.ReaderSettings },
        onWrapLinesChange = {
            wrapLines = it
            prefs.edit().putBoolean("wrap_lines", it).apply()
        },
        onSavePoem = { state.openSaveDestination(reader.work) },
        onSharePoem = { showSharePreview = true },
    )
    if (showSharePreview) AlertDialog(
        onDismissRequest = { showSharePreview = false },
        title = { Text("Share preview") },
        text = { Text("This bundled poem has no site link. Nothing was shared.") },
        confirmButton = { TextButton(onClick = { showSharePreview = false }) { Text("Close") } },
    )
}

@Composable
@OptIn(FlowPreview::class)
private fun ReaderScreen(
    state: AppState,
    palette: Palette,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val reader = state.reader ?: return
    val settings = state.readerSettings
    val activity = LocalActivity.current
    val readerPalette = remember(settings.palette, palette) { readerPalette(settings.palette, palette) }
    val listState = rememberLazyListState()
    val layoutByOrdinal = remember(reader.epoch) { mutableStateMapOf<Long, TextLayoutResult>() }
    val restoreOrdinal = reader.focusOrdinal ?: reader.restored?.ordinal
    val focusOrdinal = readerResumeOrdinal(reader.passivePosition, reader.focusOrdinal, reader.restored?.ordinal)
    val focusIndex = focusOrdinal?.let { ordinal ->
        if (reader.window != null) ordinal.takeIf { it in 0 until reader.manifest.blockCount }?.toInt()
        else reader.blocks.indexOfFirst { it.ordinal == ordinal }.takeIf { it >= 0 }
    }
    val restoreIndex = restoreOrdinal?.let { ordinal ->
        if (reader.window != null) ordinal.takeIf { it in 0 until reader.manifest.blockCount }?.toInt()
        else reader.blocks.indexOfFirst { it.ordinal == ordinal }.takeIf { it >= 0 }
    }
    val chapter = remember(reader.manifest, focusOrdinal) {
        reader.manifest.chapters.lastOrNull { it.firstOrdinal <= (focusOrdinal ?: 0L) }
            ?: reader.manifest.chapters.firstOrNull()
    }
    val wordsLeft = remember(reader.blocks, reader.manifest, reader.window, focusOrdinal) {
        val from = focusOrdinal ?: 0L
        if (reader.window != null) {
            val fractionLeft = (1.0 - (from + 1).toDouble() / reader.manifest.blockCount).coerceIn(0.0, 1.0)
            (reader.work.wordCount * fractionLeft).toLong()
        } else {
            reader.blocks.filter { it.ordinal > from }.sumOf { block -> block.text.split(' ').count() }.toLong()
        }
    }
    val minutesLeft = ceil(wordsLeft / 220.0).toInt()
    val percent = if (reader.manifest.blockCount > 0) {
        (((focusOrdinal ?: 0L) + 1) * 100 / reader.manifest.blockCount).toInt().coerceIn(0, 100)
    } else {
        0
    }

    // Scroll to the stored or requested position on open, and again whenever the
    // typography changes, because a reflow moves every paragraph after it.
    var resumeReady by remember(reader.epoch, restoreIndex, settings) {
        mutableStateOf(false)
    }
    var latestCandidate by remember(reader.epoch) {
        mutableStateOf<ProseViewportCandidate?>(null)
    }
    var lastCommittedCandidate by remember(reader.epoch) {
        mutableStateOf<ProseViewportCandidate?>(null)
    }
    fun flushCandidate(workId: String, revisionId: Long, epoch: Long, candidate: ProseViewportCandidate?) {
        if (shouldCommitProseCandidate(candidate, lastCommittedCandidate) && candidate != null &&
            state.saveProsePosition(workId, revisionId, epoch, candidate.ordinal, candidate.utf16Offset)
        ) lastCommittedCandidate = candidate
    }
    LaunchedEffect(reader.epoch, restoreIndex, settings) {
        if (focusIndex != null) {
            listState.scrollToItem(focusIndex + 1)
            val ordinal = focusOrdinal
            val layout = ordinal?.let { target ->
                snapshotFlow { layoutByOrdinal[target] }.filterNotNull().first()
            }
            if (layout != null) {
                val requestedOffset = readerResumeOffset(reader.passivePosition, reader.selectedOffset)
                val offset = requestedOffset.coerceIn(0L, layout.layoutInput.text.text.length.toLong()).toInt()
                val y = layout.getCursorRect(offset).top.roundToInt().coerceAtLeast(0)
                if (y > 0) listState.scrollToItem(focusIndex + 1, y)
            }
        }
        resumeReady = true
    }

    // Persist the paragraph and UTF-16 character nearest the top of the visible
    // prose. Ignore the initial/programmatic restoration viewport until its
    // scroll has completed, and only accept rows whose text has actually laid out.
    if (reader.work.contentType != "poetry") {
        LaunchedEffect(reader.epoch) {
            val workId = reader.work.id
            val revisionId = reader.manifest.revisionId
            val epoch = reader.epoch
            try {
                snapshotFlow {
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
                }.onEach { candidate ->
                    if (candidate != null) latestCandidate = candidate
                }.debounce(300).collect { candidate ->
                    flushCandidate(workId, revisionId, epoch, candidate)
                }
            } finally {
                // A route change cancels this effect; synchronously commit its
                // last valid sample rather than losing the final pause/Back.
                withContext(NonCancellable) {
                    flushCandidate(workId, revisionId, epoch, latestCandidate)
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
                        flushCandidate(workId, revisionId, epoch, latestCandidate)
                    }
                }
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                override fun onActivityStarted(activity: Activity) = Unit
                override fun onActivityResumed(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                override fun onActivityStopped(activity: Activity) = Unit
                override fun onActivityDestroyed(activity: Activity) = Unit
            }
            activity?.application?.registerActivityLifecycleCallbacks(callbacks)
            onDispose { activity?.application?.unregisterActivityLifecycleCallbacks(callbacks) }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(readerPalette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = { state.closeReader() }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = readerPalette.text)
            }
            Row {
                IconButton(
                    onClick = { scope.launch { state.openContents(reader.work) } },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.List, contentDescription = "Contents", tint = readerPalette.text)
                }
                IconButton(
                    onClick = { state.tab = Route.ReaderSettings },
                    modifier = Modifier
                        .size(48.dp)
                        .clearAndSetSemantics { contentDescription = "Reading appearance" },
                ) {
                    // The baseline uses an "Aa" glyph for reading appearance.
                    Text(
                        "Aa",
                        color = readerPalette.text,
                        fontSize = 19.sp,
                        fontFamily = FontFamily.Serif,
                    )
                }
                IconButton(
                    onClick = { scope.launch { state.bookmark("Reader bookmark") } },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.FavoriteBorder, contentDescription = "Bookmark", tint = readerPalette.text)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = settings.margin.dp),
            verticalArrangement = Arrangement.spacedBy((12 * settings.lineSpacing).dp),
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
                    reader.message?.let { message ->
                        Text(message, color = readerPalette.muted, fontSize = 13.sp)
                    }
                }
            }

            val count = if (reader.window != null) reader.manifest.blockCount.toInt() else reader.blocks.size
            items(count, key = { index -> reader.blocks.getOrNull(index)?.ordinal ?: index.toLong() }) { index ->
                val window = reader.window
                var loaded by remember(window, index) { mutableStateOf<Block?>(null) }
                var loadFailed by remember(window, index) { mutableStateOf(false) }
                LaunchedEffect(window, index) {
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
                    if (loadFailed) Text("This passage could not be loaded.", color = readerPalette.muted)
                    else Spacer(Modifier.height(64.dp))
                    return@items
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BlockText(
                        block = block,
                        readerPalette = readerPalette,
                        settings = settings,
                        selected = reader.selectedOrdinal == block.ordinal,
                        markerOffset = if (reader.selectedOrdinal == block.ordinal) reader.selectedOffset.toInt() else null,
                        onTap = { offset -> state.select(block.ordinal, offset.toLong()) },
                        layoutEpoch = reader.epoch,
                        onLayout = { layout ->
                            if (layout == null) layoutByOrdinal.remove(block.ordinal)
                            else layoutByOrdinal[block.ordinal] = layout
                        },
                    )
                    if (reader.work.category == "ILLUSTRATED" && index == 0) {
                        FixtureArtworkSlot(reader.work, palette, state.imagesEnabled, allowSaving = false)
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(readerPalette.rule, RoundedCornerShape(2.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(percent / 100f)
                        .height(4.dp)
                        .background(readerPalette.accent, RoundedCornerShape(2.dp)),
                )
            }
            Text(
                "Chapter ${(chapter?.index ?: 0) + 1} of ${reader.manifest.chapters.size} · $percent% · $minutesLeft min left",
                color = readerPalette.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun BlockText(
    block: Block,
    readerPalette: ReaderPalette,
    settings: ReaderSettings,
    selected: Boolean,
    markerOffset: Int?,
    onTap: (Int) -> Unit,
    layoutEpoch: Long = 0L,
    onLayout: (TextLayoutResult?) -> Unit = {},
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    DisposableEffect(block.ordinal, layoutEpoch) {
        onDispose { onLayout(null) }
    }
    val size = ReaderSettings.BASE_TEXT_SP * settings.fontScale
    val style = TextStyle(
        color = readerPalette.text,
        fontSize = size.sp,
        lineHeight = (size * settings.lineSpacing).sp,
        fontFamily = FontFamily.Serif,
    )
    // The baseline draws no box and no rule around the restored position, so the
    // mark is one highlighted character inside the paragraph. That keeps the
    // text flow intact, which splitting the paragraph into two Texts did not.
    val content = remember(block.text, selected, markerOffset, readerPalette.accent) {
        if (!selected || markerOffset == null) {
            AnnotatedString(block.text)
        } else {
            val (start, end) = markedRange(block.text, markerOffset)
            AnnotatedString.Builder(block.text).apply {
                addStyle(SpanStyle(background = readerPalette.accent.copy(alpha = 0.35f)), start, end)
            }.toAnnotatedString()
        }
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
            .pointerInput(block.ordinal) {
                detectTapGestures { position ->
                    onTap(layout?.getOffsetForPosition(position) ?: 0)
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

@Composable
private fun AppearanceScreen(state: AppState, palette: Palette) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SerifTitle("App appearance", palette)
            Text(
                "One setting supplies every native colour role.",
                color = palette.mut,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        items(ThemeMode.entries.toList(), key = { it.name }) { mode ->
            val label = when (mode) {
                ThemeMode.System -> "System"
                ThemeMode.Light -> "Light"
                ThemeMode.Dark -> "Dark"
            }
            DetailRow(
                title = label,
                detail = if (state.themeMode == mode) "Selected" else "Follow the device theme when set to System",
                icon = if (state.themeMode == mode) Icons.Filled.Star else Icons.Filled.KeyboardArrowRight,
                palette = palette,
                onClick = { state.chooseTheme(mode) },
            )
        }
    }
}

private fun formatWords(words: Long): String = when {
    words >= 1000 -> String.format(java.util.Locale.US, "%.1fk", words / 1000.0)
    else -> words.toString()
}
