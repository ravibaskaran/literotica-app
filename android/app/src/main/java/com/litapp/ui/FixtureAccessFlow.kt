package com.litapp.ui

import androidx.activity.compose.BackHandler
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.account.AccountRouteSnapshot
import com.litapp.account.BrowserAvailability
import com.litapp.account.BrowserHandoffCore
import com.litapp.account.BrowserLaunchPlan
import com.litapp.account.BrowserReturn
import com.litapp.account.HandoffPersistedState
import com.litapp.account.HandoffStorage
import com.litapp.account.RetryDecision
import com.litapp.account.RetryTrigger
import com.litapp.account.SyntheticAccessOutcome
import java.util.Base64

private const val FIXTURE_URL = "https://challenge.fixture.invalid/story"
private enum class PreviewPage { Verification, SimulatedBrowser, Returned, Restricted }

/** Separate from the reading database and user preferences; contains only synthetic navigation facts. */
private class FixtureHandoffPreferences(private val prefs: SharedPreferences) : HandoffStorage {
    override fun read() = HandoffPersistedState(
        returnSnapshot = prefs.getString("fixture_return", null)?.let(Base64.getDecoder()::decode),
        challengedTargets = prefs.getStringSet("fixture_challenge", emptySet()).orEmpty().toSet(),
        retriedTargets = prefs.getStringSet("fixture_retry", emptySet()).orEmpty().toSet(),
    )

    override fun write(state: HandoffPersistedState) {
        check(prefs.edit().putString("fixture_return", state.returnSnapshot?.let(Base64.getEncoder()::encodeToString))
            .putStringSet("fixture_challenge", state.challengedTargets)
            .putStringSet("fixture_retry", state.retriedTargets).commit())
    }
}

/** Local preview of references 36, 37, and 38. No browser or request is launched. */
@Composable
internal fun FixtureAccessFlow(
    palette: Palette,
    onBack: () -> Unit,
    onLibrary: () -> Unit,
    onSavedCopy: (() -> Unit)?,
) {
    val context = LocalContext.current.applicationContext
    val storage = remember(context) {
        FixtureHandoffPreferences(context.getSharedPreferences("litapp_fixture_handoff", 0))
    }
    val core = remember(storage) { BrowserHandoffCore(storage) }
    var page by rememberSaveable {
        val state = runCatching(storage::read).getOrDefault(HandoffPersistedState())
        mutableStateOf(when {
            FIXTURE_URL in state.retriedTargets -> PreviewPage.Restricted
            state.returnSnapshot != null -> PreviewPage.Returned
            else -> PreviewPage.Verification
        })
    }
    var storageFailed by rememberSaveable { mutableStateOf(false) }

    fun transition(action: () -> Unit) {
        storageFailed = runCatching(action).isFailure
    }

    LaunchedEffect(core) {
        transition { core.recordSyntheticOutcome(FIXTURE_URL, SyntheticAccessOutcome.CONFIRMED_CHALLENGE) }
    }

    fun openPreview() = transition {
        val snapshot = AccountRouteSnapshot(page.name, query = null, scrollPosition = 0, anchor = null)
        val result = core.planLaunch(FIXTURE_URL, snapshot, BrowserAvailability(true, false, true))
        if (result is BrowserLaunchPlan.Open) page = PreviewPage.SimulatedBrowser
    }

    fun cancelPreview() = transition {
        val saved = (core.cancel() as? BrowserReturn.Restore)?.snapshot?.route
        page = PreviewPage.entries.firstOrNull { it.name == saved } ?: PreviewPage.Verification
    }

    fun leave(action: () -> Unit) {
        transition { core.cancel() }
        action()
    }

    fun exitPreview() {
        if (page == PreviewPage.SimulatedBrowser) cancelPreview() else leave(onBack)
    }

    BackHandler(onBack = ::exitPreview)

    val (title, explanation) = when (page) {
        PreviewPage.Verification -> "Open this page in your browser" to
            "This synthetic page requires a browser check. In this build, the handoff is a preview and no site opens."
        PreviewPage.SimulatedBrowser -> "Browser preview" to
            "No page was opened. Return or cancel without changing your account or reading data."
        PreviewPage.Returned -> "Back in litapp" to
            "Returning does not tell litapp whether the browser check passed. You can try the fixture once or read a saved copy."
        PreviewPage.Restricted -> "Continue on the website" to
            "The synthetic page remains restricted after one retry. This build cannot open the live website."
    }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(palette, ::exitPreview)
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(title, color = palette.ink, fontSize = 34.sp, fontFamily = FontFamily.Serif)
                Text(explanation, color = palette.mut, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
                if (storageFailed) Text("The preview could not save its place. Return to the library.",
                    color = palette.acc, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            }
            when (page) {
                PreviewPage.Verification -> item {
                    Text("Fixture destination: challenge.fixture.invalid", color = palette.ink, fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth().background(palette.soft, RoundedCornerShape(8.dp)).padding(12.dp))
                    PreviewAction("Preview browser check", palette, true, ::openPreview)
                }
                PreviewPage.SimulatedBrowser -> item {
                    PreviewAction("Return to litapp", palette, true) {
                        transition {
                            if (core.restoreAfterReturn() is BrowserReturn.Restore) {
                                page = if (FIXTURE_URL in storage.read().retriedTargets) PreviewPage.Restricted
                                else PreviewPage.Returned
                            }
                        }
                    }
                    PreviewAction("Cancel preview", palette, action = ::cancelPreview)
                }
                PreviewPage.Returned -> item {
                    PreviewAction("Retry fixture once", palette, true) {
                        transition {
                            when (core.retry(FIXTURE_URL, RetryTrigger.EXPLICIT_USER_ACTION)) {
                                RetryDecision.ALLOW_ONE_REQUEST, RetryDecision.ALREADY_USED -> page = PreviewPage.Restricted
                                else -> Unit
                            }
                        }
                    }
                    PreviewAction("Reopen browser preview", palette, action = ::openPreview)
                }
                PreviewPage.Restricted -> if (onSavedCopy != null) item {
                    PreviewAction("Preview website handoff", palette, true, ::openPreview)
                }
            }
            if (page != PreviewPage.SimulatedBrowser) {
                if (onSavedCopy != null) item { PreviewAction("Read the saved copy", palette) { leave(onSavedCopy) } }
                item { PreviewAction("Back to library", palette) { leave(onLibrary) } }
            }
        }
    }
}

@Composable
private fun PreviewAction(label: String, palette: Palette, primary: Boolean = false, action: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp).clip(shape)
        .then(if (primary) Modifier.background(palette.act) else Modifier.border(1.dp, palette.act, shape))
        .clickable(role = Role.Button, onClick = action).padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = if (primary) palette.on else palette.act, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}
