package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.applyWindowColors
import com.litapp.data.Block
import com.litapp.data.Work
import kotlinx.coroutines.launch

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
        val showBottomBar = state.tab in listOf(Route.Explore, Route.Search, Route.Library, Route.Account)
        Header(state = state, palette = palette)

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
            }
        }

        if (showBottomBar) {
            BottomBar(
                current = state.tab,
                palette = palette,
                onSelect = { state.tab = it },
            )
        }
    }
}

@Composable
private fun Header(state: AppState, palette: Palette) {
    val title = when (state.tab) {
        Route.Explore -> "litapp"
        Route.Search -> "Search"
        Route.Library -> "Your library"
        Route.Account -> "Account"
        Route.Details -> state.selected?.title ?: "Work"
        Route.Reader -> state.reader?.work?.title ?: "Reader"
        Route.Appearance -> "App appearance"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        when (state.tab) {
            Route.Explore -> TextButton(onClick = { state.tab = Route.Appearance }) {
                Text("Appearance", color = palette.act, fontSize = 14.sp)
            }
            Route.Details, Route.Reader, Route.Appearance -> TextButton(onClick = {
                if (state.tab == Route.Reader) state.closeReader() else state.backToTab()
            }) {
                Text("Back", color = palette.act, fontSize = 14.sp)
            }
            else -> Unit
        }
    }
}

@Composable
private fun BottomBar(current: Route, palette: Palette, onSelect: (Route) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panel)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        listOf(
            Route.Explore to "Explore",
            Route.Search to "Search",
            Route.Library to "Library",
            Route.Account to "Account",
        ).forEach { (route, label) ->
            TextButton(onClick = { onSelect(route) }) {
                Text(
                    label,
                    color = if (route == current) palette.act else palette.mut,
                    fontSize = 14.sp,
                    fontWeight = if (route == current) FontWeight.SemiBold else FontWeight.Normal,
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
private fun ExploreScreen(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val continueWork = state.history.firstOrNull()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (continueWork != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panel, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text("CONTINUE READING", color = palette.mut, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Jacket(
                            coverKey = continueWork.coverKey,
                            title = continueWork.title,
                            category = continueWork.category,
                            surface = palette.panel,
                            modifier = Modifier.width(56.dp).height(74.dp),
                        )
                        Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                            Text(continueWork.title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(continueWork.author, color = palette.mut, fontSize = 14.sp)
                        }
                        TextButton(onClick = { scope.launch { state.openReader(continueWork) } }) {
                            Text("Resume", color = palette.act, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        item {
            Text("Your works", color = palette.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }

        items(state.works, key = { it.id }) { work ->
            WorkRow(work = work, palette = palette, onOpen = { state.openDetails(work) })
        }
    }
}

@Composable
private fun WorkRow(work: Work, palette: Palette, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panel, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(
            coverKey = work.coverKey,
            title = work.title,
            category = work.category,
            surface = palette.panel,
            modifier = Modifier.width(56.dp).height(74.dp),
        )
        Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
            Text(work.title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(work.author, color = palette.mut, fontSize = 14.sp)
            Text(
                "${work.chapterCount} chapters, ${work.blockCount} paragraphs",
                color = palette.mut,
                fontSize = 12.sp,
            )
        }
        TextButton(onClick = onOpen) { Text("Open", color = palette.act, fontSize = 14.sp) }
    }
}

@Composable
private fun DetailsScreen(state: AppState, palette: Palette, scope: kotlinx.coroutines.CoroutineScope) {
    val work = state.selected ?: return
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Jacket(
                coverKey = work.coverKey,
                title = work.title,
                category = work.category,
                surface = palette.bg,
                modifier = Modifier.width(96.dp).height(128.dp),
            )
            Column(modifier = Modifier.padding(start = 16.dp)) {
                Text(work.title, color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(work.author, color = palette.mut, fontSize = 15.sp)
                Text(work.category, color = palette.mut, fontSize = 13.sp)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = { scope.launch { state.openReader(work) } }) {
                Text(if (work.blockCount > 0) "Read" else "No text bundled", color = palette.act, fontSize = 15.sp)
            }
            TextButton(onClick = { scope.launch { state.toggleSaved(work) } }) {
                Text(if (state.isSaved(work)) "Saved on device" else "Save on device", color = palette.act, fontSize = 15.sp)
            }
        }

        Text(
            "Saving on this device is private and never writes to the website.",
            color = palette.mut,
            fontSize = 13.sp,
        )

        if (work.blockCount == 0L) {
            Text(
                "This seeded work carries metadata and a jacket only. Its text is not bundled in this build.",
                color = palette.mut,
                fontSize = 14.sp,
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
    val listState = rememberLazyListState()
    val restoredIndex = reader.restored?.ordinal?.let { ordinal ->
        reader.blocks.indexOfFirst { it.ordinal == ordinal }.takeIf { it >= 0 }
    }

    LaunchedEffect(reader.work.id, restoredIndex) {
        if (restoredIndex != null) listState.scrollToItem(restoredIndex)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                reader.message ?: "Tap a paragraph to choose a position.",
                color = palette.mut,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { scope.launch { state.bookmark("Reader bookmark") } }) {
                Text("Bookmark", color = palette.act, fontSize = 14.sp)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(reader.blocks, key = { it.ordinal }) { block ->
                BlockText(
                    block = block,
                    palette = palette,
                    selected = reader.selectedOrdinal == block.ordinal,
                    markerOffset = if (reader.selectedOrdinal == block.ordinal) reader.selectedOffset.toInt() else null,
                    onTap = { offset -> state.select(block.ordinal, offset.toLong()) },
                )
            }
        }
    }
}

@Composable
private fun BlockText(
    block: Block,
    palette: Palette,
    selected: Boolean,
    markerOffset: Int?,
    onTap: (Int) -> Unit,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val style = TextStyle(
        color = palette.ink,
        fontSize = 17.sp,
        lineHeight = 26.sp,
        fontFamily = FontFamily.Serif,
    )
    val (before, after) = remember(block.text, markerOffset) {
        if (markerOffset == null) block.text to ""
        else safeSplit(block.text, markerOffset)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) palette.soft else Color.Transparent, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .pointerInput(block.ordinal) {
                detectTapGestures { position ->
                    onTap(layout?.getOffsetForPosition(position) ?: 0)
                }
            },
    ) {
        Text(text = before, style = style, onTextLayout = { layout = it })
        if (markerOffset != null && after.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(palette.acc),
            )
            Text(text = after, style = style, onTextLayout = { layout = it })
        }
    }
}

/** Splits at a UTF-16 offset without breaking a surrogate pair. */
fun safeSplit(text: String, offset: Int): Pair<String, String> {
    var index = offset.coerceIn(0, text.length)
    if (index > 0 && index < text.length &&
        Character.isHighSurrogate(text[index - 1]) &&
        Character.isLowSurrogate(text[index])
    ) {
        index -= 1
    }
    return text.substring(0, index) to text.substring(index)
}

@Composable
private fun LibraryScreen(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("ON THIS DEVICE", color = palette.mut, fontSize = 12.sp)
            Text(
                "Account favourites and site lists have their own destination.",
                color = palette.mut,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        item { Shelf("Saved works", "${state.saved.size} works", palette) }
        item { Shelf("Downloads", "${state.works.size} ready offline", palette) }
        item { Shelf("Reading history", "${state.history.size} opened", palette) }
        item { Shelf("Bookmarks and local lists", "not part of this build", palette) }
    }
}

@Composable
private fun Shelf(title: String, detail: String, palette: Palette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panel, RoundedCornerShape(12.dp))
            .padding(16.dp),
    ) {
        Text(title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(detail, color = palette.mut, fontSize = 14.sp)
    }
}

@Composable
private fun AppearanceScreen(state: AppState, palette: Palette) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("One setting supplies every native colour role.", color = palette.mut, fontSize = 14.sp)
        ThemeMode.entries.forEach { mode ->
            val label = when (mode) {
                ThemeMode.System -> "System, follow the device"
                ThemeMode.Light -> "Light"
                ThemeMode.Dark -> "Dark"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (state.themeMode == mode) palette.soft else palette.panel,
                        RoundedCornerShape(12.dp),
                    )
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = palette.ink, fontSize = 16.sp)
                TextButton(onClick = { state.chooseTheme(mode) }) {
                    Text(if (state.themeMode == mode) "Selected" else "Select", color = palette.act, fontSize = 14.sp)
                }
            }
        }
    }
}
