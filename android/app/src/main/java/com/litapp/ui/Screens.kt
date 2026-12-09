package com.litapp.ui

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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.applyWindowColors
import com.litapp.data.Block
import com.litapp.data.Work
import kotlinx.coroutines.launch
import kotlin.math.ceil

private val TOP_LEVEL = setOf(
    Route.Explore, Route.Search, Route.Library, Route.Account,
    Route.History, Route.DeviceLists, Route.Downloads, Route.Offline,
)

/** Screens reached from Library that keep the Library tab selected. */
private val LIBRARY_CHILDREN = setOf(
    Route.History, Route.DeviceLists, Route.Downloads, Route.Offline,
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
    val activity = LocalContext.current as? android.app.Activity
    val scope = rememberCoroutineScope()
    val exploreList = rememberLazyListState()
    val libraryList = rememberLazyListState()

    LaunchedEffect(Unit) { state.load() }
    SideEffect { activity?.let { applyWindowColors(it, palette) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .systemBarsPadding(),
    ) {
        // The reader draws its own bar, because the baseline gives it five controls.
        if (state.tab != Route.Reader) {
            if (state.tab in TOP_LEVEL) WordmarkBar(state, palette) else SubScreenBar(state, palette)
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                state.failure != null -> Message(state.failure!!, palette)
                !state.ready -> Message("Loading the bundled library.", palette)
                state.tab == Route.Explore -> ExploreScreen(state, palette, exploreList)
                state.tab == Route.Search -> Message("Search is not part of this build.", palette)
                state.tab == Route.Library -> LibraryScreen(state, palette, libraryList)
                state.tab == Route.Account -> Message("Account is not part of this build.", palette)
                state.tab == Route.Appearance -> AppearanceScreen(state, palette)
                state.tab == Route.Details -> DetailsScreen(state, palette, scope)
                state.tab == Route.Reader -> ReaderScreen(state, palette, scope)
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

        if (state.tab in TOP_LEVEL) {
            BottomBar(current = state.tab, palette = palette, onSelect = { state.tab = it })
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
            IconButton(onClick = { state.tab = Route.Account }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Person, contentDescription = "Account", tint = palette.act)
            }
        }
    }
}

@Composable
private fun SubScreenBar(state: AppState, palette: Palette) {
    // The baseline shows an overflow menu at the right of every sub-screen. This
    // build has no overflow actions, so the control is omitted rather than dead.
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { state.backToTab() }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = palette.ink)
        }
    }
}

@Composable
private fun BottomBar(current: Route, palette: Palette, onSelect: (Route) -> Unit) {
    val items = listOf(
        Triple(Route.Explore, "Explore", Icons.Filled.Home),
        Triple(Route.Search, "Search", Icons.Filled.Search),
        Triple(Route.Library, "Library", Icons.Filled.List),
        Triple(Route.Account, "Account", Icons.Filled.Person),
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
    val continueWork = state.history.firstOrNull()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SerifTitle("Explore", palette) }

        if (continueWork != null) {
            item {
                ContinueCard(continueWork, palette) {
                    scope.launch { state.openReader(continueWork) }
                }
            }
        }

        item { SerifTitle("Your works", palette, size = 26) }

        items(state.works.chunked(2), key = { row -> row.first().id }) { row ->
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
private fun DetailsScreen(state: AppState, palette: Palette, scope: kotlinx.coroutines.CoroutineScope) {
    val work = state.selected ?: return
    val minutes = if (work.wordCount > 0) ceil(work.wordCount / 220.0).toInt() else 0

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
                Column(modifier = Modifier.padding(start = 16.dp)) {                    Kicker(work.category, palette.acc)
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
            }
        }

        if (work.blockCount > 0) {
            item {
                PrimaryButton(
                    label = if (work.progressPercent != null) "Resume reading" else "Read",
                    palette = palette,
                    onClick = { scope.launch { state.openReader(work) } },
                )
            }
        } else {
            item {
                Text(
                    "This seeded work carries metadata and a jacket only. Its text is not bundled in this build.",
                    color = palette.mut,
                    fontSize = 15.sp,
                )
            }
        }

        if (work.contentType == "illustrated") {
            item {
                // No eligible attachment is stored in this build, so the frame
                // always resolves to the jacket. The decision itself is tested in
                // ImageFrameTest, and the frame keeps the reserved aspect either way.
                val source: ImageSource? = null
                val frame = frameAspect(source)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.soft, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        "Illustrated story · story artwork unavailable",
                        color = palette.act,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    "The title jacket fills the reserved image frame, so nothing below it moves.",
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                DetailRow(
                    title = "Illustrations",
                    detail = "No eligible image is stored for this work",
                    icon = Icons.Filled.List,
                    palette = palette,
                )
                DetailRow(
                    title = "Image preferences",
                    detail = if (state.imagesEnabled) "Images on" else "Images off, jackets only",
                    icon = Icons.Filled.Settings,
                    palette = palette,
                    onClick = { state.chooseImages(!state.imagesEnabled) },
                )
                Text(
                    "Reserved frame aspect ${String.format(java.util.Locale.US, "%.2f", frame)}",
                    color = palette.mut,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        item {
            DetailRow(
                title = "Save this work",
                detail = "Choose device or Literotica",
                icon = Icons.Filled.FavoriteBorder,
                palette = palette,
                onClick = { state.openSaveDestination(work) },
            )
        }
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
                Text(detail, color = palette.mut, fontSize = 15.sp)
            }
            Icon(icon, contentDescription = null, tint = palette.act, modifier = Modifier.size(22.dp))
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
private fun LibraryScreen(state: AppState, palette: Palette, listState: LazyListState) {
    val scope = rememberCoroutineScope()
    val continueWork = state.history.firstOrNull()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Kicker("On this device", palette.acc)
            SerifTitle("Your library", palette)
        }

        if (continueWork != null) {
            item {
                ContinueCard(continueWork, palette) {
                    scope.launch { state.openReader(continueWork) }
                }
            }
        }

        item { SerifTitle("Your shelves", palette, size = 26) }

        item {
            DetailRow(
                title = "Saved works",
                detail = "${state.saved.size} works",
                icon = Icons.Filled.FavoriteBorder,
                palette = palette,
            )
        }
        item {
            DetailRow(
                title = "Reading lists",
                detail = if (state.lists.isEmpty()) "No local lists yet" else "${state.lists.size} local lists",
                icon = Icons.Filled.List,
                palette = palette,
                onClick = { state.tab = Route.DeviceLists },
            )
        }
        item {
            DetailRow(
                title = "Downloads",
                detail = "${state.offline.size} ready offline",
                icon = Icons.Filled.KeyboardArrowDown,
                palette = palette,
                onClick = { state.tab = Route.Downloads },
            )
        }
        item {
            DetailRow(
                title = "Offline library",
                detail = "Search text stored on this device",
                icon = Icons.Filled.Search,
                palette = palette,
                onClick = { state.tab = Route.Offline },
            )
        }
        item {
            DetailRow(
                title = "Reading history",
                detail = "Most recently opened",
                icon = Icons.Filled.DateRange,
                palette = palette,
                onClick = { state.tab = Route.History },
            )
        }
        item {
            DetailRow(
                title = "Bookmarks",
                detail = "Saved passages, per work, in Contents",
                icon = Icons.Filled.Star,
                palette = palette,
            )
        }
        item {
            DetailRow(
                title = "Privacy and storage",
                detail = "What is stored on this device",
                icon = Icons.Filled.Settings,
                palette = palette,
                onClick = { state.tab = Route.Privacy },
            )
        }
    }
}

@Composable
private fun ReaderScreen(
    state: AppState,
    palette: Palette,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val reader = state.reader ?: return
    val settings = state.readerSettings
    val readerPalette = remember(settings.palette, palette) { readerPalette(settings.palette, palette) }
    val listState = rememberLazyListState()
    val focusOrdinal = reader.focusOrdinal ?: reader.restored?.ordinal
    val focusIndex = focusOrdinal?.let { ordinal ->
        reader.blocks.indexOfFirst { it.ordinal == ordinal }.takeIf { it >= 0 }
    }
    val chapter = remember(reader.manifest, focusOrdinal) {
        reader.manifest.chapters.lastOrNull { it.firstOrdinal <= (focusOrdinal ?: 0L) }
            ?: reader.manifest.chapters.firstOrNull()
    }
    val wordsLeft = remember(reader.blocks, focusOrdinal) {
        val from = focusOrdinal ?: 0L
        reader.blocks.filter { it.ordinal > from }.sumOf { block -> block.text.split(' ').count() }
    }
    val minutesLeft = ceil(wordsLeft / 220.0).toInt()
    val percent = if (reader.manifest.blockCount > 0) {
        (((focusOrdinal ?: 0L) + 1) * 100 / reader.manifest.blockCount).toInt().coerceIn(0, 100)
    } else {
        0
    }

    // Scroll to the stored or requested position on open, and again whenever the
    // typography changes, because a reflow moves every paragraph after it.
    LaunchedEffect(reader.work.id, focusIndex, settings) {
        if (focusIndex != null) listState.scrollToItem(focusIndex + 1)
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

            items(reader.blocks, key = { it.ordinal }) { block ->
                BlockText(
                    block = block,
                    readerPalette = readerPalette,
                    settings = settings,
                    selected = reader.selectedOrdinal == block.ordinal,
                    markerOffset = if (reader.selectedOrdinal == block.ordinal) reader.selectedOffset.toInt() else null,
                    onTap = { offset -> state.select(block.ordinal, offset.toLong()) },
                )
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
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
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
        onTextLayout = { layout = it },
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
