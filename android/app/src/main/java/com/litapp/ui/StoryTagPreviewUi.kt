package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.STORY_TAG_PREVIEW_LIMIT
import com.litapp.core.storyTagPreview

/**
 * TAG67 shared same-story tag preview. Informational chips are static text, never fake buttons;
 * the only action is expanding the remaining known tags or opening the existing Tags tab.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StoryTagPreviewSection(
    tags: List<String>,
    palette: Palette,
    expanded: Boolean = false,
    onExpand: (() -> Unit)? = null,
    onCollapse: (() -> Unit)? = null,
    onOpenAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    limit: Int = STORY_TAG_PREVIEW_LIMIT,
) {
    val preview = remember(tags, limit, expanded) {
        if (expanded) storyTagPreview(tags, Int.MAX_VALUE) else storyTagPreview(tags, limit)
    } ?: return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Tags",
            color = palette.mut,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            preview.visible.forEach { tag ->
                TagChip(tag, TagChipVariant.Static, palette)
            }
        }
        when {
            expanded && onCollapse != null -> TextButton(
                onClick = onCollapse,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Show fewer", color = palette.act, fontWeight = FontWeight.SemiBold) }
            preview.remainingCount > 0 && onOpenAll != null -> TextButton(
                onClick = onOpenAll,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("+${preview.remainingCount} more", color = palette.act, fontWeight = FontWeight.SemiBold) }
            preview.remainingCount > 0 && onExpand != null -> TextButton(
                onClick = onExpand,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("+${preview.remainingCount} more", color = palette.act, fontWeight = FontWeight.SemiBold) }
        }
    }
}
