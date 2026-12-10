package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.ReaderFailure
import com.litapp.data.FixtureSearchOutcome

@Composable
internal fun FixtureEmptySearch(palette: Palette, onEdit: () -> Unit, onClear: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("No matching stories", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 25.sp)
        Text("Try another term or remove a filter.", color = palette.mut)
        Button(
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
        ) { Text("Edit filters") }
        OutlinedButton(
            onClick = onClear,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = shape,
        ) { Text("Clear filters", color = palette.act) }
    }
}

/** Explicit local scenario picker; never changes a real request or opens a browser. */
@Composable
internal fun FixtureSearchAccessPreview(palette: Palette) {
    var failure by rememberSaveable { mutableStateOf<ReaderFailure?>(null) }
    var open by rememberSaveable { mutableStateOf(false) }
    fun close() {
        open = false
        failure = null
    }
    OutlinedButton(onClick = { open = true }) {
        Text("Preview fixture access states", color = palette.act)
    }
    if (!open) return
    val (heading, detail) = when (failure?.let { FixtureSearchOutcome.classify(0, it) }) {
        FixtureSearchOutcome.VerificationRequired ->
            "Verification required" to "This fixture represents a browser check. No browser was opened."
        FixtureSearchOutcome.Restricted ->
            "Continue on the website" to "This fixture represents restricted access, not an empty catalogue."
        FixtureSearchOutcome.Unsupported ->
            "Response unavailable" to "This fixture response is not in a supported format."
        else -> "Fixture access examples" to "Synthetic examples only. No request or browser action runs."
    }
    AlertDialog(
        onDismissRequest = ::close,
        title = { Text(heading, color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 25.sp) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(detail, color = palette.mut)
                if (failure == null) listOf(
                    "Verification example" to ReaderFailure.VerificationRequired,
                    "Restricted example" to ReaderFailure.Restricted,
                    "Unsupported response example" to ReaderFailure.UnsupportedMarkup,
                ).forEach { (label, type) ->
                    OutlinedButton(onClick = { failure = type }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(label, color = palette.act)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = ::close) { Text("Close", color = palette.act) } },
        dismissButton = if (failure != null) {
            { TextButton(onClick = { failure = null }) { Text("Examples", color = palette.act) } }
        } else null,
        containerColor = palette.panel,
    )
}
