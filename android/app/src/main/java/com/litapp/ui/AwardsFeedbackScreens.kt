package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.FixtureAwardsFeedback
import com.litapp.data.Work

private enum class AwardsView(val label: String) { Winners("Winners"), TopRated("Top rated"), MostRead("Most read") }

@Composable
fun AwardsScreen(
    works: List<Work>,
    palette: Palette,
    onOpenWork: (String) -> Unit,
    onOpenContest: () -> Unit,
) {
    var view by rememberSaveable { mutableStateOf(AwardsView.Winners) }
    val awarded = remember(works, view) {
        if (view == AwardsView.Winners) FixtureAwardsFeedback.awardedWorks(works) else emptyList()
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("Awards & top lists", color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif)
            Text("SYNTHETIC FIXTURE RANKINGS", color = palette.acc, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 12.dp)) {
                AwardsView.entries.forEach { option ->
                    val selected = view == option
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .border(1.dp, if (selected) palette.act else palette.rule, RoundedCornerShape(24.dp))
                            .background(if (selected) palette.soft else palette.bg, RoundedCornerShape(24.dp))
                            .clickable { view = option }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) { Text(option.label, color = palette.act, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
                }
            }
            if (view == AwardsView.Winners) Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Autumn short fiction", color = palette.ink, fontSize = 22.sp, fontFamily = FontFamily.Serif)
                Text(awarded.firstOrNull()?.first?.period.orEmpty(), color = palette.act, fontSize = 14.sp)
            } else {
                Text("No ${view.label.lowercase()} data in this fixture.", color = palette.mut,
                    modifier = Modifier.padding(vertical = 14.dp))
            }
        }
        items(awarded.size) { index ->
            val (award, work) = awarded[index]
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
                    .clickable { onOpenWork(work.id) }
                    .semantics(mergeDescendants = true) { contentDescription = "${work.title}, ${award.placement}, ${award.period}" }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Jacket(work.coverKey, work.title, work.category, palette.bg, Modifier.size(width = 44.dp, height = 60.dp), cornerRadius = 2.dp)
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(work.title, color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif)
                    Text(award.placement, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 3.dp))
                    Text("${award.period} · ${award.source}", color = palette.mut, fontSize = 12.sp)
                }
                androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
            }
            Box(Modifier.fillMaxWidth().padding(start = 56.dp).height(1.dp).background(palette.rule))
        }
        item {
            ActionRow("Contest rules and entries", "Open official contest page", palette, onOpenContest)
            Text("Source: synthetic fixture projection. Participation and voting remain on the official site.", color = palette.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
        }
    }
}

@Composable
fun FeedbackScreen(
    work: Work,
    palette: Palette,
    onRate: () -> Unit,
    onComment: () -> Unit,
    onReport: () -> Unit,
) {
    val feedback = FixtureAwardsFeedback.feedbackFor(work)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(work.title.uppercase(), color = palette.acc, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Reader feedback", color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 8.dp))
        }
        if (feedback == null) {
            item {
                Text("No synthetic feedback fixture is available for this work.", color = palette.mut, fontSize = 15.sp)
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FeedbackPill(feedback.averageRating, palette)
                    FeedbackPill("${feedback.ratingCount} ratings", palette)
                    FeedbackPill("${feedback.commentCount} comments", palette)
                }
            }
            item { FeedbackAction("Rate on Literotica", palette, outlined = true, onClick = onRate) }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Comments", color = palette.ink, fontSize = 24.sp, fontFamily = FontFamily.Serif)
                    Text("Newest first", color = palette.act, fontSize = 14.sp)
                }
            }
            items(feedback.comments.size) { index ->
                val comment = feedback.comments[index]
                Column {
                    Text(comment.text, color = palette.ink, fontSize = 19.sp, fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth().background(palette.panel, RoundedCornerShape(topStart = 4.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 4.dp)).padding(16.dp))
                    Text("${comment.byline} · ${comment.age}", color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
            item { FeedbackAction("Comment on Literotica", palette, outlined = false, onClick = onComment) }
            item { ActionRow("Report a concern", "On Literotica", palette, onReport) }
            item { Text("SYNTHETIC FIXTURE FEEDBACK · Read-only preview; no vote, comment, or report is sent by the app.", color = palette.mut, fontSize = 12.sp, modifier = Modifier.padding(bottom = 16.dp)) }
        }
    }
}

@Composable
private fun FeedbackPill(text: String, palette: Palette) {
    Text(text, color = palette.act, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.border(1.dp, palette.rule, RoundedCornerShape(24.dp)).padding(horizontal = 10.dp, vertical = 8.dp))
}

@Composable
private fun FeedbackAction(label: String, palette: Palette, outlined: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .then(if (outlined) Modifier.border(2.dp, palette.act, shape) else Modifier.background(palette.act, shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = if (outlined) palette.act else palette.on, modifier = Modifier.size(20.dp))
        Text(label, color = if (outlined) palette.act else palette.on, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
        }
        androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
    }
}
