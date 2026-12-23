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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.account.BrowserDestination
import com.litapp.account.MemberSessionStatus
import com.litapp.account.memberRecoveryMessage
import com.litapp.account.memberStatusLabel
import com.litapp.core.LiveActivityRow
import com.litapp.core.LiveSubmission
import com.litapp.core.LiveUserList
import kotlinx.coroutines.launch

/**
 * Account destination (`NATIVE-ACCOUNT` / `BROWSER-ENTRY`).
 * Supports native `auth.literotica.com` sign-in (encrypted JWT only, never storing
 * passwords), read-only published-story Activity, read-only website Lists, and
 * explicit browser handoff for account management and site writes.
 */
@Composable
internal fun LiveAccountScreen(state: AppState, palette: Palette) {
    val session = state.memberSession
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    if (session == null) {
        var username by rememberSaveable { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var obscure by rememberSaveable { mutableStateOf(true) }
        var browserError by remember { mutableStateOf(false) }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
                Text(
                    "Sign in to view published-story Activity and website Lists. Passwords are never saved to disk.",
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            item {
                SectionKicker("Username or email", palette, modifier = Modifier.padding(bottom = 5.dp))
                TonalField(
                    value = username,
                    onValueChange = { username = it },
                    placeholder = "Literotica username",
                    palette = palette,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    a11yLabel = "Literotica username",
                    minHeight = 48.dp,
                )
            }
            item {
                SectionKicker("Password", palette, modifier = Modifier.padding(bottom = 5.dp))
                TonalField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Password",
                    palette = palette,
                    visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (obscure) KeyboardType.Password else KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        if (!state.memberAuthBusy && username.isNotBlank() && password.isNotBlank()) {
                            val pw = password
                            password = ""
                            scope.launch { state.signInMember(username, pw) }
                        }
                    }),
                    trailing = {
                        IconButton(onClick = { obscure = !obscure }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                if (obscure) LitIcons.Visibility else LitIcons.VisibilityOff,
                                contentDescription = if (obscure) "Show password" else "Hide password",
                                tint = palette.act,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    },
                    a11yLabel = "Password",
                    minHeight = 48.dp,
                )
            }
            item {
                LiveStatusBanner(
                    error = state.memberAuthError,
                    challengeUrl = state.memberChallengeUrl,
                    palette = palette,
                    onRetry = if (state.memberSessionStatus == MemberSessionStatus.Unavailable) {
                        { scope.launch { state.retryMemberSession() } }
                    } else null,
                    onVerifyInApp = { url ->
                        state.openCloudflareVerify(url) { state.retryMemberSession() }
                    },
                )
            }
            item {
                Button(
                    onClick = {
                        val pw = password
                        password = ""
                        scope.launch { state.signInMember(username, pw) }
                    },
                    enabled = !state.memberAuthBusy && username.isNotBlank() && password.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                ) {
                    Text(if (state.memberAuthBusy) "Signing in…" else "Sign in", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            item {
                OutlinedButton(
                    onClick = {
                        browserError = !openPinnedSiteBrowser(context, BrowserDestination.Account.url)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(BrowserDestination.Account.action, color = palette.act, fontSize = 15.sp)
                }
                if (browserError) {
                    Text(
                        "No browser could open Literotica. Check your default browser and retry.",
                        color = palette.acc,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        return
    }

    var selectedTab by rememberSaveable(session.userId) { mutableIntStateOf(0) }
    LaunchedEffect(session.userId, state.memberSessionStatus) {
        if (state.memberSessionStatus == MemberSessionStatus.Verified &&
            state.memberActivity.isEmpty() && !state.memberActivityLoading
        ) {
            state.loadMemberActivity(archived = false, loadMore = false)
        }
    }
    if (state.memberSessionStatus != MemberSessionStatus.Verified) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
                Text(
                    memberStatusLabel(state.memberSessionStatus),
                    color = palette.act,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                memberRecoveryMessage(state.memberSessionStatus)?.let { message ->
                    Text(message, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                }
                state.memberPersistenceWarning?.let { warning ->
                    Text(warning, color = palette.acc, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            item {
                LiveStatusBanner(
                    error = state.memberAuthError,
                    challengeUrl = state.memberChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.retryMemberSession() } },
                    onVerifyInApp = { url ->
                        state.openCloudflareVerify(url) { state.retryMemberSession() }
                    },
                )
            }
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.retryMemberSession() } },
                    enabled = !state.memberAuthBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Confirm session", color = palette.act, fontSize = 15.sp)
                }
            }
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.signOutMember() } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Sign out", color = palette.acc, fontSize = 15.sp)
                }
            }
            item {
                OutlinedButton(
                    onClick = { openPinnedSiteBrowser(context, BrowserDestination.Account.url) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(BrowserDestination.Account.action, color = palette.act, fontSize = 14.sp)
                }
            }
        }
        return
    }
    val selectedList = state.memberSelectedList
    if (selectedList != null && selectedTab == 1) {
        MemberListContentsView(state, selectedList, palette)
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
            Text(
                "Signed in as ${session.username.ifBlank { "Member #${session.userId}" }}",
                color = palette.act,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            state.memberPersistenceWarning?.let { warning ->
                Text(warning, color = palette.acc, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { openPinnedSiteBrowser(context, BrowserDestination.Account.url) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Control panel", color = palette.act, fontSize = 14.sp)
                }
                OutlinedButton(
                    onClick = { scope.launch { state.signOutMember() } },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Sign out", color = palette.acc, fontSize = 14.sp)
                }
            }
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AccountTabChip("Activity", selectedTab == 0, palette) { selectedTab = 0 }
                AccountTabChip("Website lists", selectedTab == 1, palette) { selectedTab = 1 }
            }
        }

        item {
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
                onRetry = { scope.launch { state.retryLastLiveSubmission() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
            )
        }

        if (selectedTab == 0) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccountTabChip("Current", !state.memberActivityArchived, palette) {
                            scope.launch { state.loadMemberActivity(archived = false, loadMore = false) }
                        }
                        AccountTabChip("Archived", state.memberActivityArchived, palette) {
                            scope.launch { state.loadMemberActivity(archived = true, loadMore = false) }
                        }
                    }
                    TextButton(onClick = { scope.launch { state.loadMemberActivity(state.memberActivityArchived, false) } }) {
                        Text("Refresh", color = palette.act)
                    }
                }
            }
            if (state.memberActivityError != null) {
                item {
                    LiveStatusBanner(
                        error = state.memberActivityError,
                        challengeUrl = state.memberChallengeUrl,
                        palette = palette,
                        onRetry = { scope.launch { state.loadMemberActivity(state.memberActivityArchived, false) } },
                        onVerifyInApp = { url ->
                            state.openCloudflareVerify(url) { state.loadMemberActivity(state.memberActivityArchived, false) }
                        },
                    )
                }
            }
            if (state.memberActivityLoading && state.memberActivity.isEmpty()) {
                item { Text("Loading published stories…", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
            } else if (state.memberActivity.isEmpty() && state.memberActivityError == null) {
                item { Text("No published-story activity.", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
            }
            items(state.memberActivity, key = { it.id }) { row ->
                ActivityRowItem(row, palette) {
                    scope.launch { state.openLiveSubmission(row.submission) }
                }
            }
            if (state.memberActivityHasMore) {
                item {
                    OutlinedButton(
                        onClick = { scope.launch { state.loadMemberActivity(state.memberActivityArchived, loadMore = true) } },
                        enabled = !state.memberActivityLoading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(if (state.memberActivityLoading) "Loading…" else "Load more", color = palette.act)
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Read-only view. Edit lists in the browser.",
                        color = palette.mut,
                        fontSize = 13.sp,
                    )
                    TextButton(onClick = { scope.launch { state.loadMemberLists(force = true) } }) {
                        Text("Refresh", color = palette.act)
                    }
                }
            }
            if (state.memberListsError != null) {
                item {
                    LiveStatusBanner(
                        error = state.memberListsError,
                        challengeUrl = state.memberChallengeUrl,
                        palette = palette,
                        onRetry = { scope.launch { state.loadMemberLists() } },
                        onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.loadMemberLists() } },
                    )
                }
            }
            if (state.memberListsLoading && state.memberLists.isEmpty()) {
                item { Text("Loading website lists…", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
            } else if (state.memberLists.isEmpty() && state.memberListsError == null) {
                item { Text("No website lists found.", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
            }
            items(state.memberLists, key = { it.id }) { list ->
                MemberListRow(list, palette) {
                    scope.launch { state.openMemberList(list) }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MemberListContentsView(state: AppState, list: LiveUserList, palette: Palette) {
    val scope = rememberCoroutineScope()
    var queryDraft by rememberSaveable(list.id) { mutableStateOf(state.memberListQuery) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                IconButton(onClick = state::closeMemberList) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to lists", tint = palette.ink)
                }
                Column {
                    Text(list.title, color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 26.sp)
                    Text(
                        "${list.storiesCount} stories · read-only${if (list.isPrivate) " · private" else " · public"}",
                        color = palette.mut,
                        fontSize = 13.sp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    AccountTextField(
                        value = queryDraft,
                        onValueChange = { queryDraft = it },
                        placeholder = "Filter this list",
                        palette = palette,
                        obscure = false,
                        imeAction = ImeAction.Search,
                        onSubmit = { scope.launch { state.openMemberList(list, queryDraft, 1) } },
                    )
                }
                Button(
                    onClick = { scope.launch { state.openMemberList(list, queryDraft, 1) } },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                    shape = RoundedCornerShape(10.dp),
                ) { Text("Search") }
            }
        }
        item {
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
                onRetry = { scope.launch { state.retryLastLiveSubmission() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
            )
        }
        if (state.memberListItemsError != null) {
            item {
                LiveStatusBanner(
                    error = state.memberListItemsError,
                    challengeUrl = state.memberChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.openMemberList(list, state.memberListQuery, state.memberListPage) } },
                    onVerifyInApp = { url ->
                        state.openCloudflareVerify(url) { state.openMemberList(list, state.memberListQuery, state.memberListPage) }
                    },
                )
            }
        }
        if (state.memberListItemsLoading) {
            item { Text("Loading list entries…", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
        } else if (state.memberListItems.isEmpty() && state.memberListItemsError == null) {
            item { Text("No matching stories in this list.", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
        } else {
            items(state.memberListItems, key = { it.workId }) { item ->
                LiveSubmissionRow(
                    item,
                    palette,
                    isSaved = item.workId in state.downloadedIds,
                    onOpen = { scope.launch { state.openLiveSubmission(item) } },
                )
            }
        }
        if (state.memberListLastPage > 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { scope.launch { state.openMemberList(list, state.memberListQuery, state.memberListPage - 1) } },
                        enabled = state.memberListPage > 1 && !state.memberListItemsLoading,
                    ) { Text("Previous", color = palette.act) }
                    Text("Page ${state.memberListPage} of ${state.memberListLastPage}", color = palette.mut, fontSize = 13.sp)
                    OutlinedButton(
                        onClick = { scope.launch { state.openMemberList(list, state.memberListQuery, state.memberListPage + 1) } },
                        enabled = state.memberListPage < state.memberListLastPage && !state.memberListItemsLoading,
                    ) { Text("Next", color = palette.act) }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ActivityRowItem(row: LiveActivityRow, palette: Palette, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp),
    ) {
        Text(
            "${row.actorName} published",
            color = palette.acc,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(row.submission.title, color = palette.ink, fontSize = 19.sp, fontFamily = FontFamily.Serif)
        Text(
            "${row.submission.categoryName.ifBlank { "Story" }} · ${row.submission.wordsCount} words",
            color = palette.mut,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.fillMaxWidth().padding(top = 10.dp).height(1.dp).background(palette.rule))
    }
}

@Composable
private fun MemberListRow(list: LiveUserList, palette: Palette, onOpen: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onOpen)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(list.title, color = palette.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(
                    "${list.storiesCount} stories${if (list.isPrivate) " · Private" else ""}",
                    color = palette.mut,
                    fontSize = 13.sp,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
internal fun LiveSubmissionRow(
    submission: LiveSubmission,
    palette: Palette,
    extraMetric: String? = null,
    isSaved: Boolean = false,
    onOpen: () -> Unit,
) {
    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = density.jacketHeight + density.rowVerticalPad * 2)
                .clickable(onClick = onOpen)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${submission.title} by ${submission.authorName}. Open story."
                }
                .padding(vertical = density.rowVerticalPad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Jacket(
                coverKey = submission.workId,
                title = submission.title,
                category = submission.categoryName.ifBlank { "STORY" },
                surface = palette.bg,
                modifier = Modifier.width(density.jacketWidth).height(density.jacketHeight),
                cornerRadius = 3.dp,
            )
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                Text(
                    submission.title,
                    color = palette.ink,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                )
                val metaParts = buildList {
                    add(submission.authorName)
                    if (submission.wordsCount > 0) add("${submission.wordsCount} words")
                }
                Text(
                    metaParts.joinToString(" · "),
                    color = palette.mut,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (!extraMetric.isNullOrBlank() || submission.contestWinner || isSaved) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        if (!extraMetric.isNullOrBlank()) {
                            Text(
                                extraMetric,
                                color = palette.ink,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                                modifier = Modifier
                                    .background(palette.panel, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        if (isSaved) {
                            Text(
                                "Saved",
                                color = palette.act,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(palette.soft, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        if (submission.contestWinner) {
                            Text(
                                "★ Winner",
                                color = ChickletPalettes.goldText(dark),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(ChickletPalettes.goldSoft(dark), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act, modifier = Modifier.size(18.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
private fun AccountTabChip(label: String, selected: Boolean, palette: Palette, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) palette.act else palette.ink,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .border(1.dp, if (selected) palette.act else palette.rule, RoundedCornerShape(24.dp))
            .background(if (selected) palette.soft else Color.Transparent, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    )
}

@Composable
private fun AccountTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    palette: Palette,
    obscure: Boolean,
    imeAction: ImeAction,
    onSubmit: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panel, RoundedCornerShape(12.dp))
            .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        if (value.isEmpty()) Text(placeholder, color = palette.mut, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = TextStyle(color = palette.ink, fontSize = 16.sp),
            cursorBrush = SolidColor(palette.act),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (obscure) KeyboardType.Password else KeyboardType.Text,
                imeAction = imeAction,
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }, onSearch = { onSubmit() }),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        )
    }
}
