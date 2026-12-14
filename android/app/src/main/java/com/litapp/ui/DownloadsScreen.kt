package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.Work
import com.litapp.core.CoreError
import com.litapp.core.DownloadCheckpoint
import com.litapp.core.DownloadJobState
import com.litapp.core.DownloadNetworkPolicy
import com.litapp.core.DownloadNetworkPolicyCore
import com.litapp.core.DownloadNetworkState
import com.litapp.core.FixtureDownloadPreview
import com.litapp.core.NativeDownloadPolicyJob
import com.litapp.core.Repo
import com.litapp.core.SharedPreferencesDownloadNetworkPolicyStorage
import com.litapp.core.value
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Route 21, with a real local checkpoint and explicitly injected fixture conditions. */
@Composable
fun DownloadsScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current.applicationContext
    val db = remember(context) { File(context.filesDir, "litapp.db") }
    val fixture = remember(db) { FixtureDownloadPreview(db) }
    val policyCore = remember(context) {
        DownloadNetworkPolicyCore(SharedPreferencesDownloadNetworkPolicyStorage(
            context.getSharedPreferences("litapp_fixture_download_policy", 0),
        ))
    }
    var stored by remember { mutableStateOf(state.offline) }
    var checkpoint by remember { mutableStateOf<DownloadCheckpoint?>(null) }
    var policy by remember { mutableStateOf(DownloadNetworkPolicy()) }
    var policyPaused by remember { mutableStateOf(false) }
    var simulatedWifi by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }

    fun network() = DownloadNetworkState(connected = true, wifi = simulatedWifi, metered = !simulatedWifi)

    suspend fun refresh() {
        val snapshot = withContext(Dispatchers.IO) {
            val job = fixture.checkpoint()
            val jobs = job?.let { listOf(NativeDownloadPolicyJob(fixture.native(it.generation))) }.orEmpty()
            policyCore.reconcile(network(), jobs)
            DownloadScreenSnapshot(
                fixture.checkpoint(),
                policyCore.policy(),
                jobs.any(policyCore::isPolicyPaused),
                Repo(db.absolutePath).listWorks("offline"),
            )
        }
        checkpoint = snapshot.checkpoint
        policy = snapshot.policy
        policyPaused = snapshot.policyPaused
        stored = snapshot.works
        state.refreshDownloads()
    }

    suspend fun perform(action: () -> Unit) {
        try {
            message = null
            withContext(Dispatchers.IO) { action() }
            refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            message = "Could not update the fixture download. Try again."
            try { refresh() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
        } finally {
            busy = false
        }
    }

    fun runAction(action: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { perform(action) }
    }

    fun setPolicy(newPolicy: DownloadNetworkPolicy) = runAction {
        val jobs = checkpoint?.let { listOf(NativeDownloadPolicyJob(fixture.native(it.generation))) }.orEmpty()
        policyCore.setPolicy(newPolicy, network(), jobs)
    }

    LaunchedEffect(fixture) { perform {} }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Downloads",
                color = palette.ink,
                fontSize = 36.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        item {
            Text(
                if (policy.wifiOnly) "Wi-Fi only is enabled for the fixture."
                else "Fixture downloads use bundled text and never contact the site.",
                color = palette.acc,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        item {
            Text(
                "In progress",
                color = palette.ink,
                fontSize = 26.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Simulated connection: ${if (simulatedWifi) "Wi-Fi" else "metered"}", color = palette.mut)
                DownloadAction(if (simulatedWifi) "Simulate metered connection" else "Simulate Wi-Fi", !busy, palette) {
                    simulatedWifi = !simulatedWifi
                    runAction {}
                }
                DownloadAction(if (policy.wifiOnly) "Turn Wi-Fi only off" else "Use Wi-Fi only", !busy, palette) {
                    setPolicy(policy.copy(wifiOnly = !policy.wifiOnly))
                }
                DownloadAction(if (policy.allowMetered) "Block metered connections" else "Allow metered connections", !busy, palette) {
                    setPolicy(policy.copy(allowMetered = !policy.allowMetered))
                }
                message?.let { Text(it, color = palette.acc) }
            }
        }

        item {
            val job = checkpoint
            if (job == null || job.state == DownloadJobState.Cancelled || job.state == DownloadJobState.Completed) {
                DownloadAction(if (job?.state == DownloadJobState.Completed) "Refresh fixture copy" else "Start fixture download", !busy, palette) {
                    runAction { fixture.start(job) }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(FixtureDownloadPreview.TITLE, color = palette.ink, fontSize = 21.sp, fontFamily = FontFamily.Serif)
                    val done = job.completedPartIndices.size
                    Text(
                        when (job.state) {
                            DownloadJobState.Running -> "Downloading · $done of ${job.partCount} parts saved"
                            DownloadJobState.Paused -> if (policyPaused) "Paused · waiting for an allowed connection" else "Paused by you"
                            DownloadJobState.Failed -> "Download error · ${job.lastError?.name ?: "Unknown"}"
                            else -> ""
                        },
                        color = palette.mut,
                    )
                    val fraction = done.toFloat() / job.partCount
                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(),
                        color = palette.act, trackColor = palette.rule)
                    if (job.state == DownloadJobState.Running) {
                        DownloadAction(if (job.pendingPartIndices.isEmpty()) "Publish fixture copy" else "Save next fixture part", !busy, palette) {
                            runAction { fixture.step(job) }
                        }
                        DownloadAction("Pause", !busy, palette) { runAction { fixture.native(job.generation).pause().value() } }
                        DownloadAction("Simulate a fixture error", !busy, palette) {
                            runAction { fixture.native(job.generation).fail(CoreError.UnsupportedMarkup).value() }
                        }
                    } else if (!policyPaused) {
                        DownloadAction("Resume", !busy && policy.allows(network()), palette) {
                            runAction { fixture.native(job.generation).resume().value() }
                        }
                    }
                    DownloadAction("Cancel fixture download", !busy, palette) { runAction { fixture.native(job.generation).cancel().value() } }
                }
            }
        }

        item {
            Text(
                "Ready offline",
                color = palette.ink,
                fontSize = 26.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        if (stored.isEmpty()) {
            item {
                Text("No work has stored text yet.", color = palette.mut, fontSize = 15.sp)
            }
        } else {
            items(stored, key = { it.id }) { work ->
                Column {
                    StoredRow(
                        work = work,
                        palette = palette,
                        onOpen = {
                            if (work.id == FixtureDownloadPreview.workId) state.openDetails(work)
                            else scope.launch { state.openReader(work) }
                        },
                    )
                    if (state.hasSiteIdentity(work)) {
                        OutlinedButton(
                            onClick = {
                                runAction { Repo(db.absolutePath).removeDownload(work.id) }
                            },
                            enabled = !busy,
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            Text("Remove offline copy", color = palette.acc)
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
                }
            }
        }
    }
}

private data class DownloadScreenSnapshot(
    val checkpoint: DownloadCheckpoint?,
    val policy: DownloadNetworkPolicy,
    val policyPaused: Boolean,
    val works: List<Work>,
)

@Composable
private fun DownloadAction(label: String, enabled: Boolean, palette: Palette, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(label, color = if (enabled) palette.act else palette.mut)
    }
}

@Composable
internal fun StoredRow(work: Work, palette: Palette, onOpen: () -> Unit) {
    val detail = storedDetail(work)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "${work.title}. ${work.author}. $detail. Open."
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(
            coverKey = work.coverKey,
            title = work.title,
            category = work.category,
            surface = palette.bg,
            modifier = Modifier.width(48.dp).height(64.dp),
        )
        Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
            Text(
                work.title,
                color = palette.ink,
                fontSize = 19.sp,
                fontFamily = FontFamily.Serif,
            )
            Text(work.author, color = palette.mut, fontSize = 14.sp)
            Text(
                detail,
                color = palette.mut,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
    }
}

/** The size of what is stored, plus the reading position when there is one. */
private fun storedDetail(work: Work): String {
    val chapters = if (work.chapterCount == 1L) "1 chapter" else "${work.chapterCount} chapters"
    val words = String.format(java.util.Locale.US, "%,d", work.wordCount)
    val size = "$chapters · $words words"
    return work.progressPercent?.let { "$size · $it% read" } ?: size
}
