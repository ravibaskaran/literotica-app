package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LitLanguage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSheet(
    selected: LitLanguage,
    palette: Palette,
    onSelect: (LitLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensityTokens.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.bg,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = density.gutter),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        "Catalogue language",
                        color = palette.ink,
                        style = AppType.sectionTitle,
                    )
                    Text(
                        "Applies to categories, tags, search, and feeds.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            items(LitLanguage.entries, key = { it.id }) { lang ->
                LanguageRow(
                    lang = lang,
                    selected = lang == selected,
                    palette = palette,
                    onClick = { onSelect(lang) },
                )
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun LanguageRow(
    lang: LitLanguage,
    selected: Boolean,
    palette: Palette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val rowPadding = 12.dp
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // SET67: a long native or English name plus a fixed Selected row cannot share one line
        // on a narrow or large-type screen, so the marker moves under the two names instead.
        val placement = languageMarkerPlacement(
            availableWidthDp = maxWidth.value - rowPadding.value * 2,
            fontScale = LocalDensity.current.fontScale,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(if (selected) palette.soft else Color.Transparent, shape)
                .border(1.dp, if (selected) palette.act else palette.rule, shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${lang.nativeName}, ${lang.englishName}"
                }
                .padding(horizontal = rowPadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(if (selected) palette.act else palette.panel, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    lang.code,
                    color = if (selected) palette.on else palette.act,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    lang.nativeName,
                    color = palette.ink,
                    style = AppType.control,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    lang.englishName,
                    color = palette.mut,
                    style = AppType.supporting,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selected && placement == LanguageMarkerPlacement.Stacked) {
                    LanguageSelectedMarker(palette, modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (selected && placement == LanguageMarkerPlacement.Inline) {
                LanguageSelectedMarker(palette)
            }
        }
    }
}

/** One selected marker, so the row keeps a single focus stop and a single selected state. */
@Composable
private fun LanguageSelectedMarker(palette: Palette, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = palette.act, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            "Selected",
            color = palette.act,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
