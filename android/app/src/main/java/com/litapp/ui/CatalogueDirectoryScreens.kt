package com.litapp.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.litapp.data.CatalogueDirectoryFixtures
import com.litapp.data.Work

/** Route 10. The series sequence remains separate from each Work's chapter list. */
@Composable
fun SeriesScreen(
    series: CatalogueDirectoryFixtures.Series,
    palette: Palette,
    isSaved: Boolean,
    onOpenWork: (Work) -> Unit,
    onSaveSeries: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCover by rememberSaveable(series.id) { mutableStateOf(false) }
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text("SERIES · ${series.author.uppercase()}", color = palette.acc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Text(series.title, color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 8.dp))
            Text(series.description, color = palette.mut, fontSize = 17.sp, modifier = Modifier.padding(top = 5.dp))
            Text(CatalogueDirectoryFixtures.FIXTURE_LABEL, color = palette.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Button(
                onClick = { series.entries.firstOrNull { it.bundledWork?.id == series.currentWorkId }?.bundledWork?.let(onOpenWork) },
                enabled = series.entries.any { it.bundledWork?.id == series.currentWorkId },
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 12.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
            ) {
                Icon(Icons.Filled.List, contentDescription = null)
                Text("Continue part 2", fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp))
            }
            Text("In series order", color = palette.ink, fontSize = 25.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 16.dp, bottom = 7.dp))
        }
        items(series.entries.sortedBy { it.order }, key = { it.order }) { entry ->
            val work = entry.bundledWork
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)
                    .then(if (work != null) Modifier.clickable { onOpenWork(work) } else Modifier)
                    .semantics { contentDescription = "Part ${entry.order}, ${entry.title}, ${entry.progress}${if (work == null) ", not included in bundled works" else ", open bundled work"}" }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(entry.order.toString().padStart(2, '0'), color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(entry.title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(if (work == null) "${entry.progress} · not in this fixture" else entry.progress, color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                when {
                    work == null && entry.progress == "Finished" -> Icon(Icons.Filled.Check, contentDescription = null, tint = palette.act, modifier = Modifier.size(20.dp))
                    work != null -> Icon(Icons.Filled.List, contentDescription = null, tint = palette.act, modifier = Modifier.size(22.dp))
                    else -> Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act, modifier = Modifier.size(22.dp))
                }
            }
            DirectoryDivider(palette)
        }
        item {
            DirectoryActionRow(
                title = if (isSaved) "Saved series" else "Save series",
                subtitle = "On this device",
                palette = palette,
                icon = if (isSaved) Icons.Filled.Check else Icons.Filled.FavoriteBorder,
                onClick = onSaveSeries,
            )
            DirectoryActionRow(
                title = if (showCover) "Hide fixture series cover" else "Preview fixture series cover",
                subtitle = "Series artwork is separate from individual works",
                palette = palette,
                icon = Icons.Filled.KeyboardArrowRight,
                onClick = { showCover = !showCover },
            )
            if (showCover) SeriesCoverPreview(series, palette)
        }
    }
}

/** A usable series cover is rendered only from series-owned media; otherwise the series jacket is stable. */
@Composable
private fun SeriesCoverPreview(series: CatalogueDirectoryFixtures.Series, palette: Palette) {
    val context = LocalContext.current.applicationContext
    val cover = CatalogueDirectoryFixtures.usableSeriesCover(series)
    var bitmap by remember(cover?.mediaId) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(cover?.mediaId) {
        bitmap = cover?.let { selected ->
            withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open(selected.assetPath).use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    Column(modifier = Modifier.padding(top = 12.dp)) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1.5f),
        ) {
            Jacket(
                coverKey = series.id,
                title = series.title,
                category = "SERIES",
                surface = palette.panel,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 12.dp,
            )
            bitmap?.let { Image(it, contentDescription = "Series cover for ${series.title}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        Text(
            if (bitmap != null) cover?.attribution.orEmpty() else "Title jacket · series cover unavailable",
            color = palette.mut,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Route 11. Site-follow and device-save are separate explicit callbacks. */
@Composable
fun AuthorScreen(
    author: CatalogueDirectoryFixtures.Author,
    series: List<CatalogueDirectoryFixtures.Series>,
    palette: Palette,
    isSaved: Boolean,
    onFollowOnSite: () -> Unit,
    onToggleDeviceSave: () -> Unit,
    onOpenWork: (Work) -> Unit,
    onOpenSeries: (CatalogueDirectoryFixtures.Series) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable(author.id) { mutableIntStateOf(0) }
    val authorSeries = series.filter { it.author == author.name }
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text("AUTHOR", color = palette.acc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Text(author.name, color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 8.dp))
            Text(author.description, color = palette.mut, fontSize = 17.sp, modifier = Modifier.padding(top = 5.dp))
            Text(CatalogueDirectoryFixtures.FIXTURE_LABEL, color = palette.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Button(
                onClick = onFollowOnSite,
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 12.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Text("Follow on Literotica", fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 7.dp, bottom = 8.dp)) {
                listOf("Works", "Series", "About").forEachIndexed { index, label ->
                    val selected = selectedTab == index
                    Text(
                        label,
                        color = if (selected) palette.act else palette.mut,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.border(1.dp, if (selected) palette.act else palette.rule, RoundedCornerShape(24.dp))
                            .clickable { selectedTab = index }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .semantics { contentDescription = "$label${if (selected) ", selected" else ""}" },
                    )
                }
            }
        }
        when (selectedTab) {
            0 -> {
                items(author.works, key = { it.id }) { work ->
                    WorkDirectoryRow(work, palette, onClick = { onOpenWork(work) })
                    DirectoryDivider(palette)
                }
            }
            1 -> {
                if (authorSeries.isEmpty()) item { EmptyDirectoryMessage("No series in the bundled fixture.", palette) }
                items(authorSeries, key = { it.id }) { item ->
                    DirectoryActionRow(item.title, "${item.entries.size} entries · synthetic fixture", palette, Icons.Filled.KeyboardArrowRight) { onOpenSeries(item) }
                    DirectoryDivider(palette)
                }
            }
            else -> item {
                Text(author.description, color = palette.ink, fontSize = 16.sp, modifier = Modifier.padding(vertical = 12.dp))
                Text("Fictional profile text for the offline demo. No member or account details are shown.", color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        item {
            DirectoryActionRow("View public profile", "Opens Literotica in the site browser", palette, Icons.AutoMirrored.Filled.ExitToApp, onFollowOnSite)
            DirectoryDivider(palette)
            DirectoryActionRow(if (isSaved) "Saved author" else "Save author", "On this device · separate from site follow", palette,
                if (isSaved) Icons.Filled.Check else Icons.Filled.FavoriteBorder, onToggleDeviceSave)
            DirectoryDivider(palette)
        }
    }
}

@Composable
private fun WorkDirectoryRow(work: Work, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).clickable(onClick = onClick)
            .semantics { contentDescription = "${work.title}, fictional fixture work by ${work.author}, open details" }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(coverKey = work.coverKey, title = work.title, category = work.category, surface = palette.bg,
            modifier = Modifier.width(44.dp).height(60.dp), cornerRadius = 2.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(work.title, color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif)
            Text("${work.author} · bundled demo work", color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
    }
}

@Composable
private fun DirectoryActionRow(
    title: String,
    subtitle: String,
    palette: Palette,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick)
            .semantics { contentDescription = "$title. $subtitle" }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(icon, contentDescription = null, tint = palette.act, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun EmptyDirectoryMessage(text: String, palette: Palette) {
    Text(text, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(vertical = 14.dp))
}

@Composable
private fun DirectoryDivider(palette: Palette) {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
}
