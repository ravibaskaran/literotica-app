package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.litapp.core.FixtureLinkAction
import com.litapp.core.FixtureWorkLink

@Composable
internal fun FixtureLinkActions(link: FixtureWorkLink, palette: Palette) {
    var action by rememberSaveable(link.url) { mutableStateOf<FixtureLinkAction?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Canonical fixture link. No share sheet or browser opens.", color = palette.mut)
        OutlinedButton(
            onClick = { action = FixtureLinkAction.Share },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Preview Share link", color = palette.act) }
        OutlinedButton(
            onClick = { action = FixtureLinkAction.Browser },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Preview Open in browser", color = palette.act) }
        action?.let {
            val preview = link.preview(it)
            val label = if (preview.action == FixtureLinkAction.Share) "Share preview" else "Browser preview"
            Text("$label: ${preview.url}", color = palette.ink, modifier = Modifier.padding(vertical = 4.dp))
        }
    }
}
