package com.litapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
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
import com.litapp.account.AccountRetryAction
import com.litapp.account.AccountScreenSurface
import com.litapp.account.AccountSection
import com.litapp.account.BrowserDestination
import com.litapp.account.ChallengeCompletionAction
import com.litapp.account.MemberAuthRecovery
import com.litapp.account.MemberAuthRecoveryKind
import com.litapp.account.MemberSignInFieldError
import com.litapp.account.SIGN_IN_UNAVAILABLE_HEADLINE
import com.litapp.account.SeriesUpdateLink
import com.litapp.account.accountRetryAction
import com.litapp.account.accountScreenSurface
import com.litapp.account.accountSectionForRoute
import com.litapp.account.activitySeriesLink
import com.litapp.account.challengeCompletionAction
import com.litapp.account.collectionShortcutPresentation
import com.litapp.account.credentialPresenceLabel
import com.litapp.account.expiredSignedOutBody
import com.litapp.account.guestNoCredentialBody
import com.litapp.account.isMemberListDetail
import com.litapp.account.lockedSavedLoginBody
import com.litapp.account.lockedSavedLoginHeadline
import com.litapp.account.memberAuthRecovery
import com.litapp.account.memberListAllowedSorts
import com.litapp.account.memberSignInValidation
import com.litapp.account.memberSignInValidationMessage
import com.litapp.account.normalizeAccountSection
import com.litapp.account.resolveResumedListId
import com.litapp.account.savedLoginRemovalConfirmation
import com.litapp.account.resumedRouteListId
import com.litapp.account.shouldOfferReEntry
import com.litapp.account.shouldOfferRememberOption
import com.litapp.account.shouldOfferSavedLoginRemoval
import com.litapp.account.shouldOfferSessionRetry
import com.litapp.account.signedInSignOutNote
import com.litapp.account.signedInSourceNote
import com.litapp.account.signedInStatusLabel
import com.litapp.core.seriesWorkId
import com.litapp.account.ListPrivacy
import com.litapp.account.MemberCollectionInfo
import com.litapp.account.MemberCredentialPresence
import com.litapp.account.MemberListSort
import com.litapp.account.MemberSessionStatus
import com.litapp.account.NativeAuthMode
import com.litapp.account.shouldOfferVaultClearRetry
import com.litapp.account.MemberToolRow
import com.litapp.account.RawMemberList
import com.litapp.account.SortableMemberItem
import com.litapp.account.activityHandoffGroup
import com.litapp.account.classifyMemberList
import com.litapp.account.findFavoriteStories
import com.litapp.account.findReadLater
import com.litapp.account.isApprovedBrowserDestination
import com.litapp.account.memberListSortAvailable
import com.litapp.account.memberListSortLabel
import com.litapp.account.matchedReadingStatus
import com.litapp.account.memberRecoveryMessage
import com.litapp.account.memberStatusLabel
import com.litapp.account.memberToolGroups
import com.litapp.account.resetPageOnQueryChange
import com.litapp.account.resolveBrowserDestination
import com.litapp.account.sortMemberListPage
import com.litapp.core.LiveActivityRow
import com.litapp.core.LiveSubmission
import com.litapp.core.LiveUserList
import com.litapp.data.readingStatusLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Account destination (`NATIVE-GUEST` / `BROWSER-ENTRY`; existing app Account UI).
 * Native authorized reads: published-story activity (Current/Archive subset) and
 * read-only website lists. Only named approved website routes are offered as handoffs.
 */
@Composable
internal fun LiveAccountScreen(state: AppState, palette: Palette) {
    val session = state.memberSession
    val presence = state.memberCredentialPresence
    val loginPolicy = state.memberLoginPolicy
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var browserError by remember { mutableStateOf<String?>(null) }
    var signingOut by remember { mutableStateOf(false) }
    val signOut: () -> Unit = {
        if (!signingOut && !state.memberSignOutBusy && !state.memberRemovalBusy) {
            signingOut = true
            scope.launch {
                try {
                    state.signOutActiveMember()
                } finally {
                    signingOut = false
                }
            }
        }
    }
    val reEnterSignIn: () -> Unit = {
        if (!signingOut && !state.memberSignOutBusy && !state.memberRemovalBusy) {
            signingOut = true
            scope.launch {
                try {
                    state.signOutActiveMember()
                    state.clearMemberAccountNotice()
                } finally {
                    signingOut = false
                }
            }
        }
    }
    val openBrowser: (BrowserDestination) -> Unit = { destination ->
        val resolved = resolveBrowserDestination(destination.url)
        browserError = if (resolved != null && isApprovedBrowserDestination(resolved.url) &&
            openPinnedSiteBrowser(context, resolved.url)
        ) {
            null
        } else {
            "That website destination isn't available, or no browser could open Literotica."
        }
    }
    val surface = accountScreenSurface(
        hasSession = session != null,
        status = state.memberSessionStatus,
        presence = presence,
        canShowCredentialForm = loginPolicy.canShowCredentialForm,
    )
    LaunchedEffect(surface) { browserError = null }
    if (signingOut) {
        SigningOutSurface(palette)
        return
    }
    val challengeOnVerify: (String) -> Unit = { url ->
        val generationAtLaunch = state.memberSessionGeneration
        when (challengeCompletionAction(loginPolicy.canShowCredentialForm, session != null)) {
            ChallengeCompletionAction.ReturnToCredentialEntry ->
                state.openCloudflareVerify(url) {
                    state.completeMemberChallenge(generationAtLaunch, returnToCredentialEntry = true)
                }
            ChallengeCompletionAction.RetryOriginalSession ->
                state.openCloudflareVerify(url) {
                    state.completeMemberChallenge(generationAtLaunch, returnToCredentialEntry = false)
                }
            ChallengeCompletionAction.None -> state.openCloudflareVerify(url)
        }
    }
    val verifierAvailable = loginPolicy.canShowCredentialForm

    if (surface == AccountScreenSurface.Checking) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
                Text(
                    "Checking account status",
                    color = palette.act,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
                Text(
                    "Reading and your local Library stay available while this finishes.",
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            browserError?.let { message -> item { BrowserErrorText(message, palette) } }
        }
        return
    }

    if (surface == AccountScreenSurface.SignInForm) {
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var obscure by rememberSaveable { mutableStateOf(true) }
        var persistOptIn by remember { mutableStateOf(false) }
        var validationError by remember { mutableStateOf<MemberSignInFieldError?>(null) }
        var attemptIssued by remember { mutableStateOf(false) }
        var activeAttemptId by remember { mutableStateOf(0) }
        var signInJob by remember { mutableStateOf<Job?>(null) }
        val rememberAllowed = shouldOfferRememberOption(loginPolicy.mode, loginPolicy.persistenceOptInRequired)
        val recovery = memberAuthRecovery(
            authError = state.memberAuthError,
            challengeUrl = state.memberChallengeUrl,
            sessionStatus = state.memberSessionStatus,
            hasSession = false,
            canShowCredentialForm = loginPolicy.canShowCredentialForm,
        )
        val submitSignIn: () -> Unit = {
            if (!state.memberAuthBusy && !attemptIssued) {
                val error = memberSignInValidation(username, password)
                if (error != null) {
                    validationError = error
                } else {
                    validationError = null
                    attemptIssued = true
                    val attemptId = activeAttemptId + 1
                    activeAttemptId = attemptId
                    val pw = password
                    password = ""
                    val remember = rememberAllowed && persistOptIn
                    signInJob = scope.launch {
                        try {
                            state.signInMember(username, pw, persistOptIn = remember)
                        } finally {
                            if (activeAttemptId == attemptId) {
                                attemptIssued = false
                                signInJob = null
                            }
                        }
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
                Text(
                    "Sign in to view published-story Activity and website Lists. " +
                        if (loginPolicy.mode == NativeAuthMode.SessionOnly) {
                            "This login lasts for this app session only and is not saved on this device. "
                        } else {
                            ""
                        } +
                        "Passwords are never saved to disk. Site sign-in and app sign-in are separate.",
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            memberAccountFeedback(state, palette, scope)
            item {
                TextButton(
                    onClick = { state.requestMemberRoute(AccountSection.Collections) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Open website Lists after sign-in", color = palette.act, fontSize = 14.sp)
                }
            }
            item {
                SectionKicker("Username or email", palette, modifier = Modifier.padding(bottom = 5.dp))
                TonalField(
                    value = username,
                    onValueChange = {
                        username = it
                        if (validationError == MemberSignInFieldError.UsernameRequired) validationError = null
                    },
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
                    onValueChange = {
                        password = it
                        if (validationError == MemberSignInFieldError.PasswordRequired) validationError = null
                    },
                    placeholder = "Password",
                    palette = palette,
                    visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (obscure) KeyboardType.Password else KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitSignIn() }),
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
            validationError?.let { error ->
                item {
                    Text(
                        memberSignInValidationMessage(error),
                        color = palette.acc,
                        fontSize = 13.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            if (recovery.kind != MemberAuthRecoveryKind.None) {
                item {
                    if (recovery.isChallenge && state.memberChallengeUrl != null) {
                        LiveStatusBanner(
                            error = recovery.message.takeIf { it.isNotBlank() },
                            challengeUrl = state.memberChallengeUrl,
                            palette = palette,
                            onRetry = null,
                            onVerifyInApp = challengeOnVerify,
                        )
                    } else {
                        MemberRecoveryBanner(recovery, palette)
                    }
                }
            }
            if (rememberAllowed) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = persistOptIn,
                                role = Role.Checkbox,
                                onValueChange = { persistOptIn = it },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = persistOptIn,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = palette.act,
                                uncheckedColor = palette.mut,
                                checkmarkColor = palette.on,
                            ),
                        )
                        Text(
                            "Save my login on this device",
                            color = palette.ink,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = { submitSignIn() },
                    enabled = !state.memberAuthBusy && !attemptIssued,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                ) {
                    Text(if (state.memberAuthBusy) "Signing in." else "Sign in", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (state.memberAuthBusy || attemptIssued) {
                item {
                    OutlinedButton(
                        onClick = {
                            activeAttemptId += 1
                            signInJob?.cancel()
                            signInJob = null
                            attemptIssued = false
                            validationError = null
                            password = ""
                            persistOptIn = false
                            state.cancelMemberSignIn()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Cancel sign-in", color = palette.act, fontSize = 14.sp)
                    }
                }
            }
            state.memberPendingRoute?.takeIf { accountSectionForRoute(it) == AccountSection.Collections }?.let {
                item {
                    Text(
                        "Lists will open once this account is confirmed.",
                        color = palette.mut,
                        fontSize = 12.sp,
                    )
                    TextButton(
                        onClick = state::discardPendingMemberRoute,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancel pending destination", color = palette.act, fontSize = 13.sp)
                    }
                }
            }
        }
        return
    }

    if (surface == AccountScreenSurface.GuestNoCredential || surface == AccountScreenSurface.ExpiredSignedOut) {
        val expired = surface == AccountScreenSurface.ExpiredSignedOut
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
                Text(
                    if (expired) memberStatusLabel(MemberSessionStatus.ExpiredOrRevoked) else SIGN_IN_UNAVAILABLE_HEADLINE,
                    color = palette.act,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    if (expired) {
                        expiredSignedOutBody(loginPolicy.canShowCredentialForm)
                    } else {
                        guestNoCredentialBody()
                    },
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            memberAccountFeedback(state, palette, scope)
        }
        return
    }

    if (surface == AccountScreenSurface.LockedSavedCredential) {
        val retry = accountRetryAction(
            hasSession = session != null,
            status = state.memberSessionStatus,
            presence = presence,
            canVerifySession = verifierAvailable,
            failureReason = state.memberCredentialFailureReason,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
                if (presence != MemberCredentialPresence.ReadFailed) {
                    Text(
                        credentialPresenceLabel(presence),
                        color = palette.mut,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    lockedSavedLoginHeadline(presence),
                    color = palette.act,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    lockedSavedLoginBody(presence, state.memberCredentialFailureReason),
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                state.memberAuthError?.takeIf { it.isNotBlank() }?.let { message ->
                    Text(
                        message,
                        color = palette.act,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            memberAccountFeedback(state, palette, scope)
            if (retry != AccountRetryAction.None) {
                item {
                    OutlinedButton(
                        onClick = { scope.launch { state.retryMemberSession() } },
                        enabled = !state.memberAuthBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            when (retry) {
                                AccountRetryAction.ReadSavedLogin ->
                                    if (state.memberAuthBusy) "Checking…" else "Try reading saved login again"
                                AccountRetryAction.VerifySession ->
                                    if (state.memberAuthBusy) "Confirming…" else "Confirm session"
                                AccountRetryAction.None -> ""
                            },
                            color = palette.act,
                            fontSize = 15.sp,
                        )
                    }
                }
            }
            if (shouldOfferSavedLoginRemoval(presence, state.memberVaultClearPending)) {
                item { RemoveSavedLoginButton(state, palette, scope) }
            }
            if (loginPolicy.canShowCredentialForm &&
                (presence == MemberCredentialPresence.Present || presence == MemberCredentialPresence.ReadFailed)
            ) {
                item {
                    Text(
                        "Remove the saved login from this device, then sign in again to continue.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                }
            }
        }
        return
    }

    if (surface == AccountScreenSurface.UnverifiedSession) {
        val status = state.memberSessionStatus
        val pendingRoute = state.memberPendingRoute
        val retry = accountRetryAction(
            hasSession = session != null,
            status = status,
            presence = presence,
            canVerifySession = verifierAvailable,
            failureReason = state.memberCredentialFailureReason,
        )
        val recovery = memberAuthRecovery(
            authError = state.memberAuthError,
            challengeUrl = state.memberChallengeUrl,
            sessionStatus = status,
            hasSession = session != null,
            canShowCredentialForm = loginPolicy.canShowCredentialForm,
        )
        val headerMessage = if (recovery.isChallenge) {
            ""
        } else {
            recovery.message.ifBlank {
                memberRecoveryMessage(status, sessionOnly = loginPolicy.mode == NativeAuthMode.SessionOnly).orEmpty()
            }
        }
        val offerRetry = shouldOfferSessionRetry(recovery, retry, hasSession = session != null)
        val offerReEntry = shouldOfferReEntry(
            recovery = recovery,
            hasSession = session != null,
            canShowCredentialForm = loginPolicy.canShowCredentialForm,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
                Text(
                    recovery.title.ifBlank { memberStatusLabel(status) },
                    color = palette.act,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (headerMessage.isNotBlank()) {
                    Text(headerMessage, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            memberAccountFeedback(state, palette, scope)
            if (recovery.kind != MemberAuthRecoveryKind.None) {
                item {
                    if (recovery.isChallenge && state.memberChallengeUrl != null) {
                        LiveStatusBanner(
                            error = recovery.message.takeIf { it.isNotBlank() },
                            challengeUrl = state.memberChallengeUrl,
                            palette = palette,
                            onRetry = null,
                            onVerifyInApp = challengeOnVerify,
                        )
                    } else {
                        MemberRecoveryBanner(recovery, palette)
                    }
                }
            }
            if (offerRetry) {
                item {
                    OutlinedButton(
                        onClick = { scope.launch { state.retryMemberSession() } },
                        enabled = !state.memberAuthBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            if (state.memberAuthBusy) "Confirming…" else "Retry",
                            color = palette.act,
                            fontSize = 15.sp,
                        )
                    }
                }
            }
            if (offerReEntry) {
                item {
                    OutlinedButton(
                        onClick = reEnterSignIn,
                        enabled = !state.memberSignOutBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            if (state.memberSignOutBusy) "Signing out…" else "Sign in again",
                            color = palette.act,
                            fontSize = 15.sp,
                        )
                    }
                }
            }
            if (session != null && !offerReEntry) {
                item {
                    TextButton(
                        onClick = signOut,
                        enabled = !state.memberSignOutBusy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            if (state.memberSignOutBusy) "Signing out…" else "Sign out",
                            color = if (state.memberSignOutBusy) palette.mut else palette.acc,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            if (pendingRoute != null) {
                item {
                    val pendingLabel = when (pendingRoute.section) {
                        AccountSection.Home -> "Home"
                        AccountSection.Activity -> "Activity"
                        AccountSection.Collections, AccountSection.Lists -> "Lists"
                        AccountSection.Following -> "Following"
                        AccountSection.Tools -> "Tools"
                    }
                    Text(
                        "Requested destination: $pendingLabel. It resumes only after the member session is confirmed by a member read.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                    TextButton(
                        onClick = state::discardPendingMemberRoute,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancel pending destination", color = palette.act, fontSize = 13.sp)
                    }
                }
            }
            if (shouldOfferSavedLoginRemoval(presence, state.memberVaultClearPending)) {
                item { RemoveSavedLoginButton(state, palette, scope) }
            }
        }
        return
    }

    val verifiedSession = session ?: return
    var savedSectionName by rememberSaveable(verifiedSession.userId) {
        mutableStateOf(normalizeAccountSection(state.memberSection).name)
    }
    val section = normalizeAccountSection(
        runCatching { AccountSection.valueOf(savedSectionName) }.getOrDefault(AccountSection.Home),
    )
    LaunchedEffect(savedSectionName) {
        val target = normalizeAccountSection(
            runCatching { AccountSection.valueOf(savedSectionName) }.getOrDefault(AccountSection.Home),
        )
        if (state.memberSection != target) state.selectMemberSection(target)
    }
    LaunchedEffect(
        verifiedSession.userId,
        state.memberSessionStatus,
        section,
    ) {
        if (state.memberSessionStatus != MemberSessionStatus.Verified) return@LaunchedEffect
        if (section in setOf(AccountSection.Home, AccountSection.Collections, AccountSection.Lists) &&
            state.memberLists.isEmpty() && !state.memberListsLoading && !state.memberListsAreLoaded() &&
            state.memberListsError == null && state.memberListsChallengeUrl == null
        ) {
            state.loadMemberLists()
        }
        if (section in setOf(AccountSection.Home, AccountSection.Activity) &&
            state.memberActivity.isEmpty() && !state.memberActivityLoading && !state.memberActivityLoaded &&
            state.memberActivityError == null && state.memberActivityChallengeUrl == null
        ) {
            state.loadMemberActivity(state.memberActivityArchived, loadMore = false)
        }
    }
    var pendingListId by remember(verifiedSession.userId) { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.memberResumedRoute, verifiedSession.userId) {
        val route = state.memberResumedRoute ?: return@LaunchedEffect
        val target = accountSectionForRoute(route)
        savedSectionName = target.name
        state.selectMemberSection(target)
        pendingListId = resumedRouteListId(route)
        state.clearResumedMemberRoute()
    }
    LaunchedEffect(
        pendingListId,
        state.memberLists,
        state.memberListsLoading,
        state.memberListsAreLoaded(),
    ) {
        val pendingId = pendingListId ?: return@LaunchedEffect
        val availableIds = state.memberLists.map { it.id }.toSet()
        val resolvedId = resolveResumedListId(pendingId, availableIds, state.memberListsAreLoaded())
        if (resolvedId == null) {
            pendingListId = null
            return@LaunchedEffect
        }
        val list = state.memberLists.firstOrNull { it.id == resolvedId }
        if (list != null) {
            pendingListId = null
            scope.launch { state.openMemberList(list) }
        }
    }
    val selectSection: (AccountSection) -> Unit = { target ->
        val normalized = normalizeAccountSection(target)
        savedSectionName = normalized.name
        state.selectMemberSection(normalized)
    }
    val selectedList = state.memberSelectedList
    BackHandler(enabled = selectedList != null || section != AccountSection.Home) {
        if (selectedList != null) {
            state.closeMemberList()
        } else {
            selectSection(AccountSection.Home)
        }
    }
    if (selectedList != null && isMemberListDetail(section, hasSelectedList = true)) {
        MemberListContentsView(state, selectedList, palette, openBrowser, browserError, signOut)
        return
    }

    val rawLists = remember(state.memberLists) { state.memberLists.map { it.toRawMemberList() } }
    val collectionInfos = remember(rawLists) { rawLists.associate { it.id to classifyMemberList(it) } }
    val favoriteList = remember(rawLists) { findFavoriteStories(rawLists) }
    val readLaterList = remember(rawLists) { findReadLater(rawLists) }
    val savedActivityIndex = state.memberActivityScrollIndex
    val savedActivityOffset = state.memberActivityScrollOffset
    val currentActivityScroll = rememberLazyListState(
        initialFirstVisibleItemIndex = if (state.memberActivityArchived) 0 else savedActivityIndex,
        initialFirstVisibleItemScrollOffset = if (state.memberActivityArchived) 0 else savedActivityOffset,
    )
    val archiveActivityScroll = rememberLazyListState(
        initialFirstVisibleItemIndex = if (state.memberActivityArchived) savedActivityIndex else 0,
        initialFirstVisibleItemScrollOffset = if (state.memberActivityArchived) savedActivityOffset else 0,
    )
    val activityScroll = if (state.memberActivityArchived) archiveActivityScroll else currentActivityScroll
    val homeScroll = rememberLazyListState()
    val collectionsScroll = rememberLazyListState()
    val followingScroll = rememberLazyListState()
    val toolsScroll = rememberLazyListState()
    val sectionScroll = when (section) {
        AccountSection.Home -> homeScroll
        AccountSection.Collections, AccountSection.Lists -> collectionsScroll
        AccountSection.Following -> followingScroll
        AccountSection.Tools -> toolsScroll
        AccountSection.Activity -> activityScroll
    }
    DisposableEffect(section, state.memberActivityArchived) {
        onDispose {
            if (section == AccountSection.Activity) {
                state.saveMemberActivityScroll(
                    activityScroll.firstVisibleItemIndex,
                    activityScroll.firstVisibleItemScrollOffset,
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        browserError?.let { message ->
            BrowserErrorText(message, palette, modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp))
        }
        LazyColumn(
            state = sectionScroll,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        if (state.liveReaderLoading || state.liveReaderError != null || state.liveReaderChallengeUrl != null) {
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
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
            Text(
                signedInStatusLabel(),
                color = palette.act,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                signedInSourceNote(loginPolicy.mode, state.memberSessionSavedForCurrentAccount),
                color = palette.mut,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedButton(
                    onClick = signOut,
                    enabled = !state.memberSignOutBusy && !state.memberRemovalBusy,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        if (state.memberSignOutBusy) "Signing out…" else "Sign out",
                        color = if (state.memberSignOutBusy) palette.mut else palette.acc,
                        fontSize = 14.sp,
                    )
                }
            }
            Text(
                signedInSignOutNote(),
                color = palette.mut,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        memberAccountFeedback(state, palette, scope)
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AccountTabChip("Home", section == AccountSection.Home, palette) { selectSection(AccountSection.Home) }
                AccountTabChip("Activity", section == AccountSection.Activity, palette) { selectSection(AccountSection.Activity) }
                AccountTabChip("Lists", section == AccountSection.Collections, palette) { selectSection(AccountSection.Collections) }
                AccountTabChip("Following", section == AccountSection.Following, palette) { selectSection(AccountSection.Following) }
                AccountTabChip("Tools", section == AccountSection.Tools, palette) { selectSection(AccountSection.Tools) }
            }
        }

        when (section) {
            AccountSection.Home -> {
                item {
                    SectionKicker("Website collections", palette)
                    Text(
                        "Favorite Stories and Read Later are website collections, separate from local saves, the local reading queue and downloads. Nothing is copied automatically.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                }
                item {
                    CollectionShortcut(
                        title = "Favorite Stories",
                        info = favoriteList?.let { classifyMemberList(it) },
                        listsLoading = state.memberListsLoading,
                        listsLoaded = state.memberListsAreLoaded(),
                        listsFailed = state.memberListsError != null || state.memberListsChallengeUrl != null,
                        palette = palette,
                        onOpenNative = {
                            favoriteList?.let { raw ->
                                state.memberLists.firstOrNull { it.id == raw.id }?.let { list ->
                                    selectSection(AccountSection.Collections)
                                    scope.launch { state.openMemberList(list) }
                                }
                            }
                        },
                        onOpenBrowser = { openBrowser(BrowserDestination.FavoriteStories) },
                    )
                }
                item {
                    CollectionShortcut(
                        title = "Read Later",
                        info = readLaterList?.let { classifyMemberList(it) },
                        listsLoading = state.memberListsLoading,
                        listsLoaded = state.memberListsAreLoaded(),
                        listsFailed = state.memberListsError != null || state.memberListsChallengeUrl != null,
                        palette = palette,
                        onOpenNative = {
                            readLaterList?.let { raw ->
                                state.memberLists.firstOrNull { it.id == raw.id }?.let { list ->
                                    selectSection(AccountSection.Collections)
                                    scope.launch { state.openMemberList(list) }
                                }
                            }
                        },
                        onOpenBrowser = { openBrowser(BrowserDestination.Lists) },
                    )
                }
                item {
                    WebsiteRow(
                        title = "Reading lists & custom story lists",
                        subtitle = "View supported story collections read-only; creation, privacy and membership changes stay on the website.",
                        sourceLabel = "Native read-only + website",
                        palette = palette,
                        onClick = { selectSection(AccountSection.Collections) },
                    )
                }
                item {
                    SectionKicker("Published stories · Native subset", palette, modifier = Modifier.padding(top = 6.dp))
                    Text(
                        "Shows published-story events (Current/Archive) only, not the website's All Activity.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                    WebsiteRow(
                        title = "Published stories",
                        subtitle = "Current and Archive publication events from your website account, read-only.",
                        sourceLabel = "Native · published-story subset",
                        palette = palette,
                        onClick = { selectSection(AccountSection.Activity) },
                    )
                }
                if (state.memberActivityError != null || state.memberActivityChallengeUrl != null) {
                    item {
                        LiveStatusBanner(
                            error = state.memberActivityError,
                            challengeUrl = state.memberActivityChallengeUrl,
                            palette = palette,
                            onRetry = { scope.launch { state.retryMemberActivity() } },
                            onVerifyInApp = { url ->
                                val generation = state.memberSessionGeneration
                                state.openCloudflareVerify(url) {
                                    state.ifMemberGenerationCurrent(generation) { state.retryMemberActivity() }
                                }
                            },
                        )
                    }
                } else if (state.memberActivityLoading && state.memberActivity.isEmpty()) {
                    item { Text("Loading published stories.", color = palette.mut, modifier = Modifier.padding(vertical = 8.dp)) }
                } else if (state.memberActivity.isEmpty()) {
                    item {
                        Text(
                            if (!state.memberActivityLoaded) {
                                "Published stories have not loaded yet."
                            } else {
                                state.memberActivityEmptyMessage ?: "No published-story activity."
                            },
                            color = palette.mut,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                } else {
                    items(state.memberActivity.take(2), key = { "home-activity:${it.id}" }) { row ->
                        MemberActivityItem(state, row, palette, scope)
                    }
                    item {
                        TextButton(
                            onClick = { selectSection(AccountSection.Activity) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("View published activity", color = palette.act, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item {
                    SectionKicker("Website tools", palette, modifier = Modifier.padding(top = 6.dp))
                    WebsiteRow(
                        title = "Creator, settings and support",
                        subtitle = "Published works, series management, profile, Editors Program, Help and FAQ open on the website.",
                        sourceLabel = "Website",
                        palette = palette,
                        onClick = { selectSection(AccountSection.Tools) },
                    )
                    Text(
                        "Local Library, history, notes, queue and downloads stay on this device and are never erased by sign-out or member errors.",
                        color = palette.mut,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            AccountSection.Activity -> {
                item {
                    SectionKicker("Published stories · Native", palette)
                    Text(
                        "Current and Archive publication events only. This is not the website's All Activity.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AccountTabChip("Current", !state.memberActivityArchived, palette) {
                                scope.launch { state.loadMemberActivity(archived = false, loadMore = false) }
                            }
                            AccountTabChip("Archive", state.memberActivityArchived, palette) {
                                scope.launch { state.loadMemberActivity(archived = true, loadMore = false) }
                            }
                        }
                        TextButton(
                            onClick = { scope.launch { state.loadMemberActivity(state.memberActivityArchived, false) } },
                            enabled = !state.memberActivityLoading,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Refresh", color = palette.act)
                        }
                    }
                }
                if (state.memberActivityError != null || state.memberActivityChallengeUrl != null) {
                    item {
                        LiveStatusBanner(
                            error = state.memberActivityError,
                            challengeUrl = state.memberActivityChallengeUrl,
                            palette = palette,
                            onRetry = { scope.launch { state.retryMemberActivity() } },
                            onVerifyInApp = { url ->
                                val generation = state.memberSessionGeneration
                                state.openCloudflareVerify(url) {
                                    state.ifMemberGenerationCurrent(generation) { state.retryMemberActivity() }
                                }
                            },
                        )
                    }
                }
                if (state.memberActivityLoading && state.memberActivity.isEmpty()) {
                    item { Text("Loading published stories.", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
                } else if (state.memberActivity.isEmpty() && state.memberActivityError == null && state.memberActivityChallengeUrl == null) {
                    item {
                        Text(
                            if (!state.memberActivityLoaded) {
                                "Published stories have not loaded yet."
                            } else {
                                state.memberActivityEmptyMessage ?: "No published-story activity."
                            },
                            color = palette.mut,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
                items(state.memberActivity, key = { it.id }) { row ->
                    MemberActivityItem(state, row, palette, scope)
                }
                if (state.memberActivityNewIds.isNotEmpty()) {
                    item {
                        Text(
                            "New indicators are device-only and cleared on sign-out. They are not synced to Literotica or included in backups.",
                            color = palette.mut,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                if (state.memberActivityHasMore) {
                    item {
                        OutlinedButton(
                            onClick = { scope.launch { state.loadMemberActivity(state.memberActivityArchived, loadMore = true) } },
                            enabled = !state.memberActivityLoading,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(if (state.memberActivityLoading) "Loading." else "Load more", color = palette.act)
                        }
                    }
                }
                item {
                    SectionKicker("More activity on the website", palette, modifier = Modifier.padding(top = 10.dp))
                    Text(
                        "All Activity and Authors Activity latest works open on the website in your browser. Works Activity, My Activity, My Comments and News Updates have no confirmed route and are hidden.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                }
                items(
                    activityHandoffGroup().rows.filter { row ->
                        row.id in setOf("activity_all", "authors_activity_latest_works")
                    },
                    key = { "activity-tool:${it.id}" },
                ) { row ->
                    MemberToolRowItem(row, palette, onClick = { openBrowser(row.browserDestination) })
                }
            }

            AccountSection.Collections, AccountSection.Lists -> {
                item {
                    SectionKicker("Website lists · Native read-only", palette)
                    Text(
                        "Favorite Stories, Read Later and supported custom story lists are read from your website account. Local queue, downloads and saves are separate.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text("Read-only view. Edit lists in the browser.", color = palette.mut, fontSize = 12.5.sp)
                        TextButton(
                            onClick = { scope.launch { state.loadMemberLists(force = true) } },
                            enabled = !state.memberListsLoading,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Refresh", color = palette.act)
                        }
                    }
                }
                if (state.memberListsError != null || state.memberListsChallengeUrl != null) {
                    item {
                        LiveStatusBanner(
                            error = state.memberListsError,
                            challengeUrl = state.memberListsChallengeUrl,
                            palette = palette,
                            onRetry = { scope.launch { state.retryMemberLists() } },
                            onVerifyInApp = { url ->
                                val generation = state.memberSessionGeneration
                                state.openCloudflareVerify(url) {
                                    state.ifMemberGenerationCurrent(generation) { state.retryMemberLists() }
                                }
                            },
                        )
                    }
                }
                item {
                    CollectionShortcut(
                        title = "Favorite Stories",
                        info = favoriteList?.let { classifyMemberList(it) },
                        listsLoading = state.memberListsLoading,
                        listsLoaded = state.memberListsAreLoaded(),
                        listsFailed = state.memberListsError != null || state.memberListsChallengeUrl != null,
                        palette = palette,
                        onOpenNative = {
                            favoriteList?.let { raw ->
                                state.memberLists.firstOrNull { it.id == raw.id }?.let { list ->
                                    selectSection(AccountSection.Collections)
                                    scope.launch { state.openMemberList(list) }
                                }
                            }
                        },
                        onOpenBrowser = { openBrowser(BrowserDestination.FavoriteStories) },
                    )
                }
                item {
                    CollectionShortcut(
                        title = "Read Later",
                        info = readLaterList?.let { classifyMemberList(it) },
                        listsLoading = state.memberListsLoading,
                        listsLoaded = state.memberListsAreLoaded(),
                        listsFailed = state.memberListsError != null || state.memberListsChallengeUrl != null,
                        palette = palette,
                        onOpenNative = {
                            readLaterList?.let { raw ->
                                state.memberLists.firstOrNull { it.id == raw.id }?.let { list ->
                                    selectSection(AccountSection.Collections)
                                    scope.launch { state.openMemberList(list) }
                                }
                            }
                        },
                        onOpenBrowser = { openBrowser(BrowserDestination.Lists) },
                    )
                }
                if (state.memberListsLoading && state.memberLists.isEmpty()) {
                    item { Text("Loading website lists.", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
                } else if (state.memberLists.isEmpty() && state.memberListsError == null && state.memberListsChallengeUrl == null) {
                    item {
                        Text(
                            if (!state.memberListsAreLoaded()) {
                                "Website lists have not loaded yet."
                            } else {
                                "No website lists returned. You can open Reading Lists on the website."
                            },
                            color = palette.mut,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
                items(state.memberLists, key = { "list:${it.id}" }) { list ->
                    val info = collectionInfos[list.id] ?: classifyMemberList(list.toRawMemberList())
                    if (info.supportedForNativeRead) {
                        MemberListRow(list, info, palette) {
                            scope.launch { state.openMemberList(list) }
                        }
                    } else {
                        val fallback = info.browserFallback.takeIf { it != BrowserDestination.Account }
                            ?: BrowserDestination.Lists
                        MemberToolRowItem(
                            row = MemberToolRow(
                                id = "collection-${list.id}",
                                title = list.title.ifBlank { info.displayLabel },
                                subtitle = info.explanation,
                                sourceLabel = "Website · read-only handoff",
                                browserDestination = fallback,
                                requiresSiteSignIn = true,
                                actionLabel = fallback.action,
                            ),
                            palette = palette,
                            onClick = { openBrowser(fallback) },
                        )
                    }
                }
                item {
                    SectionKicker("Manage collections on the website", palette, modifier = Modifier.padding(top = 8.dp))
                    WebsiteRow(
                        title = "Reading Lists",
                        subtitle = "Create, edit, privacy and membership changes stay on the website. Read-only in the app.",
                        sourceLabel = "Website",
                        palette = palette,
                        onClick = { openBrowser(BrowserDestination.Lists) },
                    )
                }
            }

            AccountSection.Following -> {
                item {
                    SectionKicker("Following & authors", palette)
                    Text(
                        "Following and Authors Activity latest works open on the website. Follow and unfollow stay on the website, and a native followed-author feed is not enabled without verified scope and responses. Followers and News Updates are hidden until a route is confirmed.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                }
                items(
                    activityHandoffGroup().rows.filter { row ->
                        row.id in setOf("following", "authors_activity_latest_works")
                    },
                    key = { "following-tool:${it.id}" },
                ) { row ->
                    MemberToolRowItem(row, palette, onClick = { openBrowser(row.browserDestination) })
                }
            }

            AccountSection.Tools -> {
                item {
                    SectionKicker("Website tools", palette)
                    Text(
                        "Only named website routes confirmed in the account coverage are listed. The app never opens or stores drafts, downloads stats automatically, changes credentials or inspects feedback.",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                }
                val groups = memberToolGroups().filter { it.id in setOf("creator", "settings", "support") }
                groups.forEach { group ->
                    item(key = "tools-head:${group.id}") {
                        SectionKicker(group.title, palette, modifier = Modifier.padding(top = 8.dp))
                    }
                    items(group.rows, key = { "tool:${it.id}" }) { row ->
                        MemberToolRowItem(row, palette, onClick = { openBrowser(row.browserDestination) })
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun BrowserErrorText(message: String, palette: Palette, modifier: Modifier = Modifier) {
    Text(
        message,
        color = palette.acc,
        fontSize = 13.sp,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun CollectionShortcut(
    title: String,
    info: MemberCollectionInfo?,
    listsLoaded: Boolean,
    listsLoading: Boolean,
    listsFailed: Boolean,
    palette: Palette,
    onOpenNative: () -> Unit,
    onOpenBrowser: () -> Unit,
) {
    val presentation = collectionShortcutPresentation(
        title = title,
        info = info,
        listsLoaded = listsLoaded,
        listsLoading = listsLoading,
        listsFailed = listsFailed,
    )
    WebsiteRow(
        title = title,
        subtitle = presentation.subtitle,
        sourceLabel = presentation.sourceLabel,
        palette = palette,
        onClick = if (presentation.useNativeRead) onOpenNative else onOpenBrowser,
    )
}

@Composable
private fun MemberAccountNoticeRow(state: AppState, palette: Palette) {
    val notice = state.memberAccountNotice ?: return
    Row(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            notice,
            color = palette.act,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = state::clearMemberAccountNotice,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text("Dismiss", color = palette.mut, fontSize = 13.sp)
        }
    }
}

private fun LazyListScope.memberAccountFeedback(
    state: AppState,
    palette: Palette,
    scope: CoroutineScope,
) {
    val notice = state.memberAccountNotice
    val warning = state.memberPersistenceWarning?.takeIf { it != notice }
    val pendingClear = state.memberVaultClearPending
    if (notice == null && warning == null && !pendingClear) return
    item {
        MemberAccountNoticeRow(state, palette)
        warning?.let {
            Text(
                it,
                color = palette.acc,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (shouldOfferVaultClearRetry(pendingClear)) {
            OutlinedButton(
                onClick = { scope.launch { state.retryMemberVaultClear() } },
                enabled = !state.memberRemovalBusy && !state.memberSignOutBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    if (state.memberRemovalBusy) "Cleaning saved login…" else "Retry saved-login cleanup",
                    color = palette.acc,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun RemoveSavedLoginButton(
    state: AppState,
    palette: Palette,
    scope: CoroutineScope,
) {
    val confirmation = savedLoginRemovalConfirmation(state.memberCredentialPresence) ?: return
    var confirming by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { confirming = true },
        enabled = !state.memberRemovalBusy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            if (state.memberRemovalBusy) "Removing saved login." else confirmation.buttonLabel,
            color = if (state.memberRemovalBusy) palette.mut else palette.acc,
            fontSize = 14.sp,
        )
    }
    Text(
        confirmation.helperText,
        color = palette.mut,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 6.dp),
    )
    if (confirming) {
        AlertDialog(
            onDismissRequest = { if (!state.memberRemovalBusy) confirming = false },
            title = {
                Text(
                    confirmation.dialogTitle,
                    color = palette.ink,
                    fontSize = 20.sp,
                    fontFamily = FontFamily.Serif,
                )
            },
            text = {
                Text(
                    confirmation.dialogMessage,
                    color = palette.mut,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        scope.launch { state.removeSavedMemberLogin() }
                    },
                    enabled = !state.memberRemovalBusy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(confirmation.confirmLabel, color = palette.acc, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirming = false },
                    enabled = !state.memberRemovalBusy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(confirmation.dismissLabel, color = palette.act, fontSize = 14.sp)
                }
            },
            containerColor = palette.panel,
            titleContentColor = palette.ink,
            textContentColor = palette.mut,
        )
    }
}

@Composable
private fun WebsiteRow(
    title: String,
    subtitle: String,
    sourceLabel: String,
    palette: Palette,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$title. $sourceLabel. $subtitle" }
            .padding(vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(sourceLabel, color = palette.acc, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = palette.mut, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(1.dp).background(palette.rule))
    }
}

@Composable
private fun MemberToolRowItem(row: MemberToolRow, palette: Palette, onClick: () -> Unit) {
    WebsiteRow(
        title = row.title,
        subtitle = row.subtitle,
        sourceLabel = row.sourceLabel,
        palette = palette,
        onClick = onClick,
    )
}

@Composable
private fun MemberListContentsView(
    state: AppState,
    list: LiveUserList,
    palette: Palette,
    openBrowser: (BrowserDestination) -> Unit,
    browserError: String?,
    signOut: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val info = remember(list) { classifyMemberList(list.toRawMemberList()) }
    val allowedSorts = remember(info.kind) { memberListAllowedSorts(info.kind) }
    val effectiveSort = state.memberListSort.takeIf { it in allowedSorts } ?: MemberListSort.DateAdded
    LaunchedEffect(list.id, info.kind) {
        if (state.memberListSort !in allowedSorts) state.selectMemberListSort(MemberListSort.DateAdded)
    }
    var queryDraft by remember(list.id) { mutableStateOf(state.memberListQuery) }
    val contextKey = Triple(list.id, state.memberListQuery, state.memberListPage)
    val listState = remember(contextKey) {
        LazyListState(state.memberListScrollIndex, state.memberListScrollOffset)
    }
    DisposableEffect(contextKey) {
        val contextId = list.id
        val contextQuery = state.memberListQuery
        val contextPage = state.memberListPage
        onDispose {
            if (state.memberSelectedList?.id == contextId &&
                state.memberListQuery == contextQuery &&
                state.memberListPage == contextPage
            ) {
                state.saveMemberListScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            }
        }
    }
    LaunchedEffect(contextKey) {
        if (state.memberListScrollIndex == 0 && state.memberListScrollOffset == 0 &&
            listState.firstVisibleItemIndex != 0
        ) {
            listState.scrollToItem(0)
        }
    }
    val sortable = remember(state.memberListItems) {
        state.memberListItems.map { SortableMemberItem(workId = it.workId, title = it.title) }
    }
    val sortedItems = remember(state.memberListItems, effectiveSort) {
        when (effectiveSort) {
            MemberListSort.DateAdded -> state.memberListItems
            else -> {
                val byId = state.memberListItems.associateBy { it.workId }
                sortMemberListPage(sortable, effectiveSort).mapNotNull { byId[it.workId] }
            }
        }
    }
    val privacyText = when (info.privacy) {
        ListPrivacy.Public -> "public"
        ListPrivacy.Private -> "private"
        ListPrivacy.Unknown -> "visibility unknown"
    }
    Column(modifier = Modifier.fillMaxSize()) {
        browserError?.let { message ->
            BrowserErrorText(message, palette, modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp))
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                IconButton(onClick = state::closeMemberList, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to lists", tint = palette.ink)
                }
                Column {
                    Text(list.title, color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 26.sp)
                    Text(
                        "${info.displayLabel} · $privacyText · ${list.storiesCount} stories · website list, read-only",
                        color = palette.mut,
                        fontSize = 12.5.sp,
                    )
                }
            }
            Text(info.explanation, color = palette.mut, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 4.dp))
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
                        onSubmit = {
                            val targetPage = resetPageOnQueryChange(state.memberListQuery, queryDraft, state.memberListPage)
                            scope.launch { state.openMemberList(list, queryDraft, targetPage) }
                        },
                    )
                }
                Button(
                    onClick = {
                        val targetPage = resetPageOnQueryChange(state.memberListQuery, queryDraft, state.memberListPage)
                        scope.launch { state.openMemberList(list, queryDraft, targetPage) }
                    },
                    enabled = !state.memberListItemsLoading,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                    shape = RoundedCornerShape(10.dp),
                ) { Text("Search") }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                allowedSorts.forEach { sort ->
                    if (sort == MemberListSort.DateAdded || memberListSortAvailable(sortable, sort)) {
                        AccountTabChip(
                            memberListSortLabel(sort),
                            effectiveSort == sort,
                            palette,
                        ) { state.selectMemberListSort(sort) }
                    }
                }
            }
            Text(
                "Sorting is page-local: ${memberListSortLabel(effectiveSort)}. Search and paging use the website server order.",
                color = palette.mut,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        memberAccountFeedback(state, palette, scope)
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
        if (state.memberListItemsError != null || state.memberListItemsChallengeUrl != null) {
            item {
                LiveStatusBanner(
                    error = state.memberListItemsError,
                    challengeUrl = state.memberListItemsChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.retryMemberListItems() } },
                    onVerifyInApp = { url ->
                        val generation = state.memberSessionGeneration
                        state.openCloudflareVerify(url) {
                            state.ifMemberGenerationCurrent(generation) { state.retryMemberListItems() }
                        }
                    },
                )
            }
        }
        if (state.memberListItemsLoading) {
            item { Text("Loading list entries.", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
        } else if (sortedItems.isEmpty() && state.memberListItemsError == null) {
            item {
                Text(
                    if (state.memberListQuery.isNotBlank()) {
                        "No matching stories in this list. Try a different filter."
                    } else {
                        "This list has no stories on this page."
                    },
                    color = palette.mut,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else {
            items(sortedItems, key = { it.workId }) { item ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    LiveSubmissionRow(
                        item,
                        palette,
                        isSaved = item.workId in state.downloadedIds,
                        onOpen = { scope.launch { state.openStoryFromSubmission(item) } },
                    )
                    MemberStoryActionRow(state, item, palette, scope)
                }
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
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Previous", color = palette.act) }
                    Text("Page ${state.memberListPage} of ${state.memberListLastPage}", color = palette.mut, fontSize = 13.sp)
                    OutlinedButton(
                        onClick = { scope.launch { state.openMemberList(list, state.memberListQuery, state.memberListPage + 1) } },
                        enabled = state.memberListPage < state.memberListLastPage && !state.memberListItemsLoading,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Next", color = palette.act) }
                }
            }
        }
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = { scope.launch { state.openMemberList(list, state.memberListQuery, state.memberListPage) } },
                    enabled = !state.memberListItemsLoading,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Refresh list", color = palette.act) }
                TextButton(
                    onClick = { openBrowser(BrowserDestination.Lists) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Edit lists on website", color = palette.act) }
                TextButton(
                    onClick = signOut,
                    enabled = !state.memberSignOutBusy && !state.memberRemovalBusy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        if (state.memberSignOutBusy) "Signing out…" else "Sign out",
                        color = if (state.memberSignOutBusy) palette.mut else palette.acc,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun MemberActivityItem(
    state: AppState,
    row: LiveActivityRow,
    palette: Palette,
    scope: CoroutineScope,
) {
    val seriesInfo = row.submission.series?.id?.let { state.seriesInfoFor(it) }
    val link = activitySeriesLink(row.submission, state::readingStatusFor, seriesInfo)
    val nextItem = link?.nextUnreadWorkId?.let { workId ->
        (seriesInfo ?: row.submission.series)?.items?.firstOrNull { seriesWorkId(it) == workId }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        ActivityRowItem(
            row = row,
            palette = palette,
            isNew = row.id in state.memberActivityNewIds,
            seriesLink = link,
            onOpen = { scope.launch { state.openMemberActivityRow(row) } },
            onOpenSeries = link?.let { seriesLink ->
                {
                    scope.launch {
                        state.openLiveSeries(
                            seriesId = seriesLink.seriesId,
                            seriesTitle = row.submission.series?.title.orEmpty(),
                            from = Route.LiveAccount,
                            fallbackOrder = row.submission.series?.order.orEmpty(),
                        )
                    }
                }
            },
            onOpenNextUnread = nextItem?.let { item ->
                { scope.launch { state.openSeriesItem(item) } }
            },
        )
        MemberStoryActionRow(state, row.submission, palette, scope)
    }
}

/** Explicit local actions on member stories; never performs a website write or implicit download. */
@Composable
private fun MemberStoryActionRow(
    state: AppState,
    submission: LiveSubmission,
    palette: Palette,
    scope: CoroutineScope,
) {
    val states = state.storyActionStatesFor(submission)
    val work = state.works.firstOrNull { it.id == submission.workId } ?: submission.toWork()
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            "On this device: ${readingStatusLabel(matchedReadingStatus(submission.workId, state::readingStatusFor))}",
            color = palette.mut,
            fontSize = 11.5.sp,
            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
            modifier = Modifier.heightIn(min = 48.dp).padding(end = 4.dp, top = 16.dp),
        )
        if (states.details.visible) {
            TextButton(
                onClick = { state.openLiveDetails(submission) },
                enabled = states.details.enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Details", color = palette.act, fontSize = 13.sp) }
        }
        if (states.removeFromQueue.visible) {
            TextButton(
                onClick = { scope.launch { state.removeFromReadingQueue(work.id) } },
                enabled = states.removeFromQueue.enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Remove from queue", color = palette.mut, fontSize = 13.sp) }
        } else if (states.addToQueue.visible) {
            TextButton(
                onClick = { scope.launch { state.addToReadingQueue(work) } },
                enabled = states.addToQueue.enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Add to queue", color = palette.act, fontSize = 13.sp) }
        }
        if (states.addToDeviceList.visible) {
            TextButton(
                onClick = { state.openSaveDestination(work) },
                enabled = states.addToDeviceList.enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Save to device list", color = palette.act, fontSize = 13.sp) }
        } else if (states.removeFromDeviceList.visible) {
            TextButton(
                onClick = { state.openSaveDestination(work) },
                enabled = states.removeFromDeviceList.enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Manage device lists", color = palette.act, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun ActivityRowItem(
    row: LiveActivityRow,
    palette: Palette,
    isNew: Boolean = false,
    seriesLink: SeriesUpdateLink? = null,
    onOpen: () -> Unit,
    onOpenSeries: (() -> Unit)? = null,
    onOpenNextUnread: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "${row.actorName} published",
                color = palette.acc,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (isNew) {
                Text(
                    "New",
                    color = palette.act,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(palette.soft, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        Text(row.submission.title, color = palette.ink, fontSize = 19.sp, fontFamily = FontFamily.Serif)
        Text(
            "${row.submission.categoryName.ifBlank { "Story" }} · ${row.submission.wordsCount} words",
            color = palette.mut,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (seriesLink != null) {
            Text(
                seriesLink.label,
                color = palette.mut,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                modifier = Modifier.padding(top = 2.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onOpenSeries != null) {
                    TextButton(
                        onClick = onOpenSeries,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Series", color = palette.act, fontSize = 13.sp) }
                }
                if (onOpenNextUnread != null && seriesLink.nextUnreadPartNumber != null) {
                    TextButton(
                        onClick = onOpenNextUnread,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            "Next unread: Part ${seriesLink.nextUnreadPartNumber}",
                            color = palette.act,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.fillMaxWidth().padding(top = 10.dp).height(1.dp).background(palette.rule))
    }
}

@Composable
private fun MemberListRow(
    list: LiveUserList,
    info: MemberCollectionInfo,
    palette: Palette,
    onOpen: () -> Unit,
) {
    val privacy = when (info.privacy) {
        ListPrivacy.Public -> "Public"
        ListPrivacy.Private -> "Private"
        ListPrivacy.Unknown -> "Visibility unknown"
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onOpen)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${list.title}. ${info.displayLabel}, $privacy, ${list.storiesCount} stories. Open read-only list."
                }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(list.title, color = palette.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(
                    "${info.displayLabel} · $privacy · ${list.storiesCount} stories",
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
                    val description = buildString {
                        append("${submission.title} by ${submission.authorName}")
                        if (!extraMetric.isNullOrBlank()) append(", $extraMetric")
                        if (isSaved) append(", saved on this device")
                        if (submission.contestWinner) append(", contest winner")
                        append(". Open story.")
                    }
                    contentDescription = description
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
                                "Saved on this device",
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
                                "Winner",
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
private fun MemberRecoveryBanner(recovery: MemberAuthRecovery, palette: Palette) {
    if (recovery.kind == MemberAuthRecoveryKind.None) return
    AccentStatusBanner(
        isChallenge = recovery.isChallenge,
        title = recovery.title.ifBlank { "Account notice" },
        body = recovery.message,
        palette = palette,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun SigningOutSurface(palette: Palette) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Account", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
            Text(
                "Signing out",
                color = palette.act,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                "Hiding member data now. Local Library, history and downloads stay on this device.",
                color = palette.mut,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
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
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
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
            .heightIn(min = 48.dp)
            .background(palette.panel, RoundedCornerShape(12.dp))
            .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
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

private fun LiveUserList.toRawMemberList(): RawMemberList = RawMemberList(
    id = id,
    urlName = urlName,
    submissionType = submissionType,
    privacyRaw = privacyRaw ?: if (isPrivate) "1" else null,
    title = title,
)
