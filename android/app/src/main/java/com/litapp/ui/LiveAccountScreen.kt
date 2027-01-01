package com.litapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.account.AccountRetryAction
import com.litapp.account.AccountScreenSurface
import com.litapp.account.AccountSection
import com.litapp.account.BrowserDestination
import com.litapp.account.ChallengeCompletionAction
import com.litapp.account.CredentialFormState
import com.litapp.account.MemberAuthRecovery
import com.litapp.account.MemberAuthRecoveryKind
import com.litapp.account.MemberSignInFieldError
import com.litapp.account.HOME_CONTINUE_HEADING
import com.litapp.account.HOME_PREVIEW_HEADING
import com.litapp.account.LOCAL_DEVICE_SOURCE_LABEL
import com.litapp.account.REMEMBER_SIGN_IN_LABEL
import com.litapp.account.SIGN_IN_UNAVAILABLE_HEADLINE
import com.litapp.account.SeriesUpdateLink
import com.litapp.account.WEBSITE_TOOLS_ENTRY_SUBTITLE
import com.litapp.account.WEBSITE_TOOLS_SECTION_TITLE
import com.litapp.account.accountRetryAction
import com.litapp.account.accountScreenSurface
import com.litapp.account.accountSectionForRoute
import com.litapp.account.accountSectionLabel
import com.litapp.account.activitySeriesLink
import com.litapp.account.browserDestinationRequiresSiteSignIn
import com.litapp.account.challengeCompletionAction
import com.litapp.account.collectionShortcutMatchesQuery
import com.litapp.account.collectionShortcutOpenMode
import com.litapp.account.collectionShortcutPresentation
import com.litapp.account.CollectionShortcutOpenMode
import com.litapp.account.credentialPresenceLabel
import com.litapp.account.dedupeMemberListsById
import com.litapp.account.filterMemberListIndex
import com.litapp.account.memberListIndexState
import com.litapp.account.MemberListIndexState
import com.litapp.account.memberActivityAnchorToRestore
import com.litapp.account.primaryAccountTabs
import com.litapp.account.toRawMemberList
import com.litapp.account.memberToolHandoffLabel
import com.litapp.account.websiteHandoffLabel
import com.litapp.account.expiredSignedOutBody
import com.litapp.account.guestNoCredentialBody
import com.litapp.account.isMemberListDetail
import com.litapp.account.lockedSavedLoginBody
import com.litapp.account.lockedSavedLoginHeadline
import com.litapp.account.memberAuthRecovery
import com.litapp.account.memberListAllowedSorts
import com.litapp.account.memberListEmptyMessage
import com.litapp.account.memberListEmptyNeedsRetry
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
import com.litapp.account.signedInStatusLabel
import com.litapp.core.seriesWorkId
import com.litapp.account.ListPrivacy
import com.litapp.account.MemberCollectionInfo
import com.litapp.account.MemberCollectionKind
import com.litapp.account.MemberCollectionLoadState
import com.litapp.account.MemberCredentialPresence
import com.litapp.account.afterCancel
import com.litapp.account.afterPasswordSubmit
import com.litapp.account.afterSubmitFailure
import com.litapp.account.togglePasswordVisibility
import com.litapp.account.MemberListSort
import com.litapp.account.MemberSessionStatus
import com.litapp.account.NativeAuthMode
import com.litapp.account.shouldOfferVaultClearRetry
import com.litapp.account.MemberScrollAnchor
import com.litapp.account.MemberToolRow
import com.litapp.account.SortableMemberItem
import com.litapp.account.classifyMemberList
import com.litapp.account.findFavoriteStories
import com.litapp.account.findReadLater
import com.litapp.account.isApprovedBrowserDestination
import com.litapp.account.memberListSortAvailable
import com.litapp.account.memberListSortLabel
import com.litapp.account.matchedReadingStatus
import com.litapp.data.ReadingStatus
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
    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current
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
            BROWSER_UNAVAILABLE_MESSAGE
        }
    }
    val surface = accountScreenSurface(
        hasSession = session != null,
        status = state.memberSessionStatus,
        presence = presence,
        canShowCredentialForm = loginPolicy.canShowCredentialForm,
    )
    LaunchedEffect(surface, state.memberSection, state.memberSelectedList?.id) { browserError = null }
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
            modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Account",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "Checking account status",
                    color = palette.act,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            browserError?.let { message -> item { BrowserErrorText(message, palette) } }
        }
        return
    }

    if (surface == AccountScreenSurface.SignInForm) {
        var form by remember { mutableStateOf(CredentialFormState()) }
        var persistOptIn by remember { mutableStateOf(false) }
        var validationError by remember { mutableStateOf<MemberSignInFieldError?>(null) }
        var attemptIssued by remember { mutableStateOf(false) }
        var activeAttemptId by remember { mutableStateOf(0) }
        var signInJob by remember { mutableStateOf<Job?>(null) }
        LaunchedEffect(state.memberAuthError) {
            if (state.memberAuthError != null) form = form.afterSubmitFailure()
        }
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
                val error = memberSignInValidation(form.username, form.password)
                if (error != null) {
                    validationError = error
                } else {
                    validationError = null
                    attemptIssued = true
                    val attemptId = activeAttemptId + 1
                    activeAttemptId = attemptId
                    val username = form.username
                    val pw = form.password
                    form = form.afterPasswordSubmit()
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
            modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Account",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.semantics { heading() },
                )
            }
            memberAccountFeedback(state, palette, scope)
            item {
                FieldLabel("Username or email", palette, modifier = Modifier.padding(bottom = 5.dp))
                TonalField(
                    value = form.username,
                    onValueChange = { value ->
                        form = form.copy(username = value)
                        if (validationError == MemberSignInFieldError.UsernameRequired) validationError = null
                    },
                    placeholder = "Username or email",
                    palette = palette,
                    // Platform Autofill only: the on-device manager decides whether it has
                    // credentials for this app, and a fill never submits this form.
                    inputModifier = Modifier.semantics { contentType = ContentType.Username },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    a11yLabel = "Username or email",
                    minHeight = 48.dp,
                )
            }
            item {
                FieldLabel("Password", palette, modifier = Modifier.padding(bottom = 5.dp))
                TonalField(
                    value = form.password,
                    onValueChange = { value ->
                        form = form.copy(password = value)
                        if (validationError == MemberSignInFieldError.PasswordRequired) validationError = null
                    },
                    placeholder = "Password",
                    palette = palette,
                    inputModifier = Modifier.semantics { contentType = ContentType.Password },
                    visualTransformation = if (form.obscurePassword) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                    keyboardOptions = KeyboardOptions(
                        // Keep the sensitive keyboard even while the password is temporarily revealed.
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitSignIn() }),
                    trailing = {
                        IconButton(
                            onClick = { form = form.togglePasswordVisibility() },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                if (form.obscurePassword) LitIcons.Visibility else LitIcons.VisibilityOff,
                                contentDescription = if (form.obscurePassword) "Show password" else "Hide password",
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
                                enabled = !state.memberAuthBusy && !attemptIssued,
                                onValueChange = { persistOptIn = it },
                            )
                            .semantics(mergeDescendants = true) {
                                contentDescription = REMEMBER_SIGN_IN_LABEL
                            },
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
                            REMEMBER_SIGN_IN_LABEL,
                            color = palette.ink,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
            item {
                AppButton(
                    label = if (state.memberAuthBusy) "Signing in…" else "Sign in",
                    onClick = { submitSignIn() },
                    palette = palette,
                    enabled = !state.memberAuthBusy && !attemptIssued,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.memberAuthBusy || attemptIssued) {
                item {
                    AppButton(
                        label = "Cancel sign-in",
                        onClick = {
                            activeAttemptId += 1
                            signInJob?.cancel()
                            signInJob = null
                            attemptIssued = false
                            validationError = null
                            form = form.afterCancel()
                            persistOptIn = false
                            state.cancelMemberSignIn()
                        },
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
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
            modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Account",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.semantics { heading() },
                )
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
            modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Account",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.semantics { heading() },
                )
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
                val lockedBody = lockedSavedLoginBody(presence, state.memberCredentialFailureReason)
                Text(
                    lockedBody,
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                // One explanation only: the locked body already states the read failure verbatim.
                state.memberAuthError?.takeIf { it.isNotBlank() && it != lockedBody }?.let { message ->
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
                        "Remove it, then sign in again.",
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
                memberRecoveryMessage(
                    status,
                    sessionOnly = loginPolicy.mode == NativeAuthMode.SessionOnly ||
                        state.memberCredentialPresence != MemberCredentialPresence.Present,
                ).orEmpty()
            }
        }
        val offerRetry = shouldOfferSessionRetry(recovery, retry, hasSession = session != null)
        val offerReEntry = shouldOfferReEntry(
            recovery = recovery,
            hasSession = session != null,
            canShowCredentialForm = loginPolicy.canShowCredentialForm,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Account",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.semantics { heading() },
                )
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
                    val pendingLabel = accountSectionLabel(pendingRoute.section)
                    Text(
                        "$pendingLabel will open after sign-in.",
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
    val section = normalizeAccountSection(state.memberSection)
    // Independent section loaders start concurrently and never block each other.
    LaunchedEffect(verifiedSession.userId, state.memberSessionStatus, section) {
        if (state.memberSessionStatus != MemberSessionStatus.Verified) return@LaunchedEffect
        if (section in setOf(AccountSection.Home, AccountSection.Collections, AccountSection.Lists) &&
            state.memberLists.isEmpty() && !state.memberListsLoading && !state.memberListsAreLoaded() &&
            state.memberListsError == null && state.memberListsChallengeUrl == null
        ) {
            state.launchUiLoad { state.loadMemberLists() }
        }
    }
    LaunchedEffect(verifiedSession.userId, state.memberSessionStatus, section) {
        if (state.memberSessionStatus != MemberSessionStatus.Verified) return@LaunchedEffect
        if (section == AccountSection.Home &&
            state.memberHomeActivity.isEmpty() && !state.memberHomeActivityLoading && !state.memberHomeActivityLoaded &&
            state.memberHomeActivityError == null && state.memberHomeActivityChallengeUrl == null
        ) {
            state.launchUiLoad { state.loadMemberHomeActivity() }
        }
    }
    LaunchedEffect(verifiedSession.userId, state.memberSessionStatus, section, state.memberActivityArchived) {
        if (state.memberSessionStatus != MemberSessionStatus.Verified) return@LaunchedEffect
        if (section == AccountSection.Activity &&
            state.memberActivity.isEmpty() && !state.memberActivityLoading && !state.memberActivityLoaded &&
            state.memberActivityError == null && state.memberActivityChallengeUrl == null
        ) {
            state.launchUiLoad { state.loadMemberActivity(state.memberActivityArchived, loadMore = false) }
        }
    }
    LaunchedEffect(
        verifiedSession.userId,
        state.memberPendingCollectionKind,
        state.memberLists,
        state.memberListsLoading,
        state.memberListsError,
        state.memberListsChallengeUrl,
        state.memberListsAreLoaded(),
    ) {
        if (state.memberPendingCollectionKind != null) {
            // Resolve and open in the AppState UI load scope so clearing the pending intent
            // does not cancel the in-flight list-detail load (AC-03).
            state.launchUiLoad { state.resolvePendingMemberCollectionShortcut() }
        }
    }
    var pendingListId by remember(verifiedSession.userId, state.memberSessionGeneration) { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.memberResumedRoute, verifiedSession.userId, state.memberSessionGeneration) {
        val route = state.memberResumedRoute ?: return@LaunchedEffect
        state.selectMemberSection(accountSectionForRoute(route))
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
            state.launchUiLoad { state.openMemberList(list) }
        }
    }
    val selectSection: (AccountSection) -> Unit = { target ->
        state.selectMemberSection(normalizeAccountSection(target))
    }
    val selectedList = state.memberSelectedList
    val accountStoryPanelOpen = state.storyInfoPanelOnTab(Route.LiveAccount)
    BackHandler(enabled = accountStoryPanelOpen || selectedList != null || section != AccountSection.Home) {
        when {
            accountStoryPanelOpen && state.collapseStoryInfo() -> Unit
            selectedList != null -> state.closeMemberList()
            else -> selectSection(AccountSection.Home)
        }
    }

    // MX-02: session-scoped, in-memory anchors. Plain remember (never saveable disk state)
    // keeps parent list/activity scroll while a detail, Reader or Details screen is open.
    val sessionScrollKey = verifiedSession.userId to state.memberSessionGeneration
    val activityAnchors = state.memberActivityScrollAnchors
    val currentActivityScroll = remember(sessionScrollKey) {
        LazyListState(activityAnchors.current.index, activityAnchors.current.offset)
    }
    val archiveActivityScroll = remember(sessionScrollKey) {
        LazyListState(activityAnchors.archive.index, activityAnchors.archive.offset)
    }
    val activityArchived = state.memberActivityArchived
    val activityScroll = if (activityArchived) archiveActivityScroll else currentActivityScroll
    val homeScroll = remember(sessionScrollKey) { LazyListState() }
    val collectionsAnchor = state.memberCollectionsScrollAnchor
    val collectionsScroll = remember(sessionScrollKey) {
        LazyListState(collectionsAnchor.index, collectionsAnchor.offset)
    }
    val toolsScroll = remember(sessionScrollKey) { LazyListState() }
    val sectionScroll = when (section) {
        AccountSection.Home -> homeScroll
        AccountSection.Collections, AccountSection.Lists -> collectionsScroll
        AccountSection.Following, AccountSection.Tools -> toolsScroll
        AccountSection.Activity -> activityScroll
    }
    DisposableEffect(section, activityArchived, sessionScrollKey.second) {
        val archivedKey = activityArchived
        val scroll = activityScroll
        val generation = state.memberSessionGeneration
        onDispose {
            if (section == AccountSection.Activity && state.memberSessionGeneration == generation) {
                state.saveMemberActivityScroll(
                    archived = archivedKey,
                    index = scroll.firstVisibleItemIndex,
                    offset = scroll.firstVisibleItemScrollOffset,
                )
            }
        }
    }
    DisposableEffect(section, sessionScrollKey.second) {
        val scroll = collectionsScroll
        val generation = state.memberSessionGeneration
        onDispose {
            if (section == AccountSection.Collections && state.memberSessionGeneration == generation) {
                state.saveMemberCollectionsScroll(scroll.firstVisibleItemIndex, scroll.firstVisibleItemScrollOffset)
            }
        }
    }
    var activityRestoreTarget by remember(sessionScrollKey) { mutableStateOf<MemberScrollAnchor?>(null) }
    LaunchedEffect(section, activityArchived, state.memberSessionGeneration) {
        if (section != AccountSection.Activity) {
            activityRestoreTarget = null
            return@LaunchedEffect
        }
        val anchor = state.memberActivityScrollAnchors.forArchive(activityArchived)
        activityRestoreTarget = anchor.takeIf { it.index > 0 || it.offset > 0 }
    }
    LaunchedEffect(
        section,
        activityArchived,
        state.memberActivityLoading,
        state.memberActivityLoaded,
        state.memberActivity.size,
        state.memberSessionGeneration,
    ) {
        if (section != AccountSection.Activity) return@LaunchedEffect
        val target = activityRestoreTarget ?: return@LaunchedEffect
        if (state.memberActivityLoading || !state.memberActivityLoaded || state.memberActivity.isEmpty()) {
            return@LaunchedEffect
        }
        val restored = memberActivityAnchorToRestore(
            anchor = target,
            rowCount = state.memberActivity.size,
            loaded = state.memberActivityLoaded,
            loading = state.memberActivityLoading,
        ) ?: MemberScrollAnchor()
        activityScroll.scrollToItem(restored.index, restored.offset)
        activityRestoreTarget = null
    }

    var listIndexFilter by remember(sessionScrollKey) { mutableStateOf("") }
    val rawLists = remember(state.memberLists) {
        dedupeMemberListsById(state.memberLists.map { it.toRawMemberList() })
    }
    val collectionInfos = remember(rawLists) { rawLists.associate { it.id to classifyMemberList(it) } }
    val favoriteList = remember(rawLists) { findFavoriteStories(rawLists) }
    val readLaterList = remember(rawLists) { findReadLater(rawLists) }

    if (selectedList != null && isMemberListDetail(section, hasSelectedList = true)) {
        MemberListContentsView(state, selectedList, palette, openBrowser, browserError, signOut)
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        browserError?.let { message ->
            BrowserErrorText(message, palette, modifier = Modifier.padding(horizontal = density.gutter, vertical = 6.dp))
        }
        LazyColumn(
            state = sectionScroll,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = density.gutter),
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
                    onRetry = { state.launchUiLoad { state.retryLastLiveSubmission() } },
                    onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
                )
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Account",
                        color = palette.ink,
                        style = AppType.screenTitle,
                        modifier = Modifier.semantics { heading() },
                    )
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(8.dp).background(palette.act, RoundedCornerShape(4.dp)))
                        Text(signedInStatusLabel(), color = palette.act, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (state.memberSignOutBusy) {
                    Text("Signing out…", color = palette.mut, fontSize = 13.sp)
                } else {
                    TextButton(
                        onClick = signOut,
                        enabled = !state.memberSignOutBusy && !state.memberRemovalBusy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Sign out", color = palette.acc, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        memberAccountFeedback(state, palette, scope)
        item {
            val tabs = primaryAccountTabs()
            EditorialTabRow(
                labels = tabs.map { it.label },
                selectedIndex = tabs.indexOfFirst { it.section == section },
                palette = palette,
                onSelect = { idx -> selectSection(tabs[idx].section) },
            )
        }

        when (section) {
            AccountSection.Home -> {
                val favoriteCount = state.memberLists.firstOrNull { it.id == favoriteList?.id }?.storiesCount
                val readLaterCount = state.memberLists.firstOrNull { it.id == readLaterList?.id }?.storiesCount
                val openCollection: (MemberCollectionKind) -> Unit = { kind ->
                    state.openMemberCollectionShortcut(kind)
                }
                val listsFailed = state.memberListsError != null || state.memberListsChallengeUrl != null
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(density.gridGap)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(density.gridGap)) {
                            HubChickletCard(
                                title = "Favorites",
                                subtitle = collectionCardSubtitle(favoriteCount, state.memberListsLoading, state.memberListsAreLoaded(), listsFailed),
                                icon = Icons.Filled.FavoriteBorder,
                                tone = ChickletPalettes.favorites(dark),
                                compact = true,
                                count = favoriteCount?.takeIf { state.memberListsAreLoaded() && it > 0 },
                                modifier = Modifier.weight(1f),
                                onClick = { openCollection(MemberCollectionKind.FavoriteStories) },
                            )
                            HubChickletCard(
                                title = "Read Later",
                                subtitle = collectionCardSubtitle(readLaterCount, state.memberListsLoading, state.memberListsAreLoaded(), listsFailed),
                                icon = LitIcons.Clock,
                                tone = ChickletPalettes.readLater(dark),
                                compact = true,
                                count = readLaterCount?.takeIf { state.memberListsAreLoaded() && it > 0 },
                                modifier = Modifier.weight(1f),
                                onClick = { openCollection(MemberCollectionKind.ReadLater) },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(density.gridGap)) {
                            HubChickletCard(
                                title = "Activity",
                                subtitle = "Published stories",
                                icon = LitIcons.BookOpen,
                                tone = ChickletPalettes.activity(dark),
                                compact = true,
                                modifier = Modifier.weight(1f),
                                onClick = { selectSection(AccountSection.Activity) },
                            )
                            HubChickletCard(
                                title = "My Lists",
                                subtitle = "Custom lists",
                                icon = Icons.AutoMirrored.Filled.List,
                                tone = ChickletPalettes.lists(dark),
                                compact = true,
                                modifier = Modifier.weight(1f),
                                onClick = { selectSection(AccountSection.Collections) },
                            )
                        }
                    }
                }
                val continueEntry = state.continueReadingEntries.firstOrNull()
                if (continueEntry != null) {
                    item {
                        SectionHeading(HOME_CONTINUE_HEADING, palette)
                        GroupedCard(palette, Modifier.padding(top = 6.dp)) {
                            GroupedRow(
                                title = continueEntry.title.ifBlank { "Continue your story" },
                                subtitle = listOfNotNull(
                                    continueEntry.author.takeIf { it.isNotBlank() },
                                    readingStatusLabel(continueEntry.status),
                                ).joinToString(" · "),
                                icon = LitIcons.BookOpen,
                                palette = palette,
                                showDivider = false,
                                onClick = { state.launchUiLoad { state.openContinueEntry(continueEntry) } },
                            )
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeading(HOME_PREVIEW_HEADING, palette)
                        }
                        TextButton(
                            onClick = { selectSection(AccountSection.Activity) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("See all", color = palette.act, fontWeight = FontWeight.SemiBold) }
                    }
                }
                if (state.memberHomeActivityError != null || state.memberHomeActivityChallengeUrl != null) {
                    item {
                        LiveStatusBanner(
                            error = state.memberHomeActivityError,
                            challengeUrl = state.memberHomeActivityChallengeUrl,
                            palette = palette,
                            onRetry = { scope.launch { state.retryMemberHomeActivity() } },
                            onVerifyInApp = { url ->
                                val generation = state.memberSessionGeneration
                                state.openCloudflareVerify(url) {
                                    state.ifMemberGenerationCurrent(generation) { state.retryMemberHomeActivity() }
                                }
                            },
                        )
                    }
                } else if (state.memberHomeActivityLoading && state.memberHomeActivity.isEmpty()) {
                    item {
                        Text(
                            "Loading published stories…",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                } else if (state.memberHomeActivity.isEmpty()) {
                    item {
                        if (state.memberHomeActivityLoaded) {
                            Text(
                                "No current published stories yet.",
                                color = palette.mut,
                                style = AppType.supporting,
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Published stories have not loaded yet.", color = palette.mut, style = AppType.supporting)
                                TextButton(onClick = { scope.launch { state.retryMemberHomeActivity() } }) {
                                    Text("Retry", color = palette.act)
                                }
                            }
                        }
                    }
                } else {
                    val homeActivityInfoKey = StoryDisclosureState.listKey(
                        "AccountActivity",
                        "home",
                        sessionGeneration = state.memberSessionGeneration,
                    )
                    item(key = "home-activity-info-sync") {
                        LaunchedEffect(homeActivityInfoKey, state.memberHomeActivity.take(2).map { it.submission.workId }) {
                            state.syncStoryInfo(homeActivityInfoKey, state.memberHomeActivity.take(2).map { it.submission.workId })
                        }
                    }
                    items(state.memberHomeActivity.take(2), key = { "home-activity:${it.id}" }) { row ->
                        MemberActivityItem(state, row, palette, scope, showActions = false, infoListKey = homeActivityInfoKey)
                    }
                }
                item {
                    GroupedCard(palette) {
                        GroupedRow(
                            title = WEBSITE_TOOLS_SECTION_TITLE,
                            subtitle = WEBSITE_TOOLS_ENTRY_SUBTITLE,
                            icon = LitIcons.Globe,
                            palette = palette,
                            showDivider = false,
                            onClick = { selectSection(AccountSection.Tools) },
                        )
                    }
                }
            }

            AccountSection.Activity -> {
                item {
                    SectionHeading("Published stories", palette)
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TagChip(
                                label = "Current",
                                variant = TagChipVariant.Selectable,
                                palette = palette,
                                selected = !state.memberActivityArchived,
                                role = Role.Tab,
                                onClick = { scope.launch { state.loadMemberActivity(archived = false, loadMore = false) } },
                            )
                            TagChip(
                                label = "Archive",
                                variant = TagChipVariant.Selectable,
                                palette = palette,
                                selected = state.memberActivityArchived,
                                role = Role.Tab,
                                onClick = { scope.launch { state.loadMemberActivity(archived = true, loadMore = false) } },
                            )
                            AppButton(
                                label = "Refresh",
                                onClick = { scope.launch { state.loadMemberActivity(state.memberActivityArchived, false) } },
                                palette = palette,
                                enabled = !state.memberActivityLoading,
                                style = AppButtonStyle.Text,
                            )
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
                val activityInfoKey = StoryDisclosureState.listKey(
                    "AccountActivity",
                    if (state.memberActivityArchived) "archive" else "current",
                    sessionGeneration = state.memberSessionGeneration,
                )
                item(key = "activity-info-sync") {
                    LaunchedEffect(activityInfoKey, state.memberActivity.map { it.submission.workId }) {
                        state.syncStoryInfo(activityInfoKey, state.memberActivity.map { it.submission.workId })
                    }
                }
                items(state.memberActivity, key = { it.id }) { row ->
                    MemberActivityItem(state, row, palette, scope, infoListKey = activityInfoKey)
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
            }

            AccountSection.Collections, AccountSection.Lists -> {
                val favoriteInfo = favoriteList?.let { classifyMemberList(it) }
                val readLaterInfo = readLaterList?.let { classifyMemberList(it) }
                val listsLoaded = state.memberListsAreLoaded()
                val listsFailed = state.memberListsError != null || state.memberListsChallengeUrl != null
                val shortcutIds = listOfNotNull(favoriteList?.id, readLaterList?.id).toSet()
                val filteredLists = filterMemberListIndex(rawLists, listIndexFilter, excludeIds = shortcutIds)
                val showFavoriteShortcut = collectionShortcutMatchesQuery(
                    listIndexFilter,
                    "Favorite Stories",
                    MemberCollectionKind.FavoriteStories,
                )
                val showReadLaterShortcut = collectionShortcutMatchesQuery(
                    listIndexFilter,
                    "Read Later",
                    MemberCollectionKind.ReadLater,
                )
                val indexState = memberListIndexState(
                    totalListCount = rawLists.size,
                    visibleListCount = filteredLists.size,
                    hasMatchingShortcut = showFavoriteShortcut || showReadLaterShortcut,
                    query = listIndexFilter,
                    loading = state.memberListsLoading,
                    loaded = listsLoaded,
                    error = state.memberListsError,
                    challengeUrl = state.memberListsChallengeUrl,
                    interrupted = state.memberListsInterrupted,
                    restricted = state.memberListsRestricted,
                )
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeading("Collections", palette)
                        }
                        AppButton(
                            label = "Refresh",
                            onClick = { scope.launch { state.loadMemberLists(force = true) } },
                            palette = palette,
                            enabled = !state.memberListsLoading,
                            style = AppButtonStyle.Text,
                        )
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
                state.memberCollectionShortcutMessage?.let { message ->
                    item {
                        Text(
                            message,
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(vertical = 6.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                item {
                    val clearFilterTrailing: (@Composable () -> Unit)? = if (listIndexFilter.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { listIndexFilter = "" },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Clear list filter",
                                    tint = palette.act,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        null
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TonalField(
                            value = listIndexFilter,
                            onValueChange = { listIndexFilter = it },
                            placeholder = "Filter lists",
                            palette = palette,
                            leadingIcon = LitIcons.FilterSliders,
                            trailing = clearFilterTrailing,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            a11yLabel = "Filter lists",
                            minHeight = 48.dp,
                        )
                    }
                }
                if (showFavoriteShortcut) {
                    item {
                        CollectionShortcut(
                            title = "Favorite Stories",
                            info = favoriteInfo,
                            listsLoading = state.memberListsLoading,
                            listsLoaded = listsLoaded,
                            listsFailed = listsFailed,
                            listsRestricted = state.memberListsRestricted,
                            listsInterrupted = state.memberListsInterrupted,
                            palette = palette,
                            defaultBrowserDestination = BrowserDestination.FavoriteStories,
                            onOpenNative = { state.openMemberCollectionShortcut(MemberCollectionKind.FavoriteStories) },
                            onOpenUnavailable = { scope.launch { state.retryMemberLists() } },
                            onOpenBrowser = openBrowser,
                        )
                    }
                }
                if (showReadLaterShortcut) {
                    item {
                        CollectionShortcut(
                            title = "Read Later",
                            info = readLaterInfo,
                            listsLoading = state.memberListsLoading,
                            listsLoaded = listsLoaded,
                            listsFailed = listsFailed,
                            listsRestricted = state.memberListsRestricted,
                            listsInterrupted = state.memberListsInterrupted,
                            palette = palette,
                            defaultBrowserDestination = BrowserDestination.Lists,
                            onOpenNative = { state.openMemberCollectionShortcut(MemberCollectionKind.ReadLater) },
                            onOpenUnavailable = { scope.launch { state.retryMemberLists() } },
                            onOpenBrowser = openBrowser,
                        )
                    }
                }
                when (indexState) {
                    MemberListIndexState.Loading -> if (rawLists.isEmpty()) {
                        item {
                            Text(
                                "Loading website lists.",
                                color = palette.mut,
                                modifier = Modifier
                                    .padding(vertical = 12.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                    MemberListIndexState.ChallengeRequired -> Unit
                    MemberListIndexState.Restricted -> item {
                        val canRetry = state.memberCanRequestData()
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                if (canRetry) {
                                    "Lists can't be loaded right now."
                                } else {
                                    "Lists aren't available for this account right now. Sign out and sign in again."
                                },
                                color = palette.mut,
                                style = AppType.supporting,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            if (canRetry) {
                                AppButton(
                                    label = "Retry lists",
                                    onClick = { scope.launch { state.retryMemberLists() } },
                                    palette = palette,
                                    style = AppButtonStyle.Secondary,
                                )
                            } else {
                                TextButton(
                                    onClick = signOut,
                                    enabled = !state.memberSignOutBusy && !state.memberRemovalBusy,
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
                    }
                    MemberListIndexState.Interrupted -> item {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "Loading website lists was interrupted.",
                                color = palette.mut,
                                style = AppType.supporting,
                            )
                            AppButton(
                                label = "Retry lists",
                                onClick = { scope.launch { state.retryMemberLists() } },
                                palette = palette,
                                style = AppButtonStyle.Secondary,
                            )
                        }
                    }
                    MemberListIndexState.RetryRequired -> if (rawLists.isEmpty()) {
                        item {
                            Text(
                                "Lists couldn't load.",
                                color = palette.mut,
                                style = AppType.supporting,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    }
                    MemberListIndexState.NotLoaded -> if (rawLists.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "Lists have not loaded yet.",
                                    color = palette.mut,
                                    style = AppType.supporting,
                                )
                                AppButton(
                                    label = "Load lists",
                                    onClick = { scope.launch { state.retryMemberLists() } },
                                    palette = palette,
                                    style = AppButtonStyle.Secondary,
                                )
                            }
                        }
                    }
                    MemberListIndexState.Empty -> item {
                        Text(
                            "No website lists returned. You can open Reading Lists on the website.",
                            color = palette.mut,
                            modifier = Modifier
                                .padding(vertical = 12.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    MemberListIndexState.NoMatch -> item {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "No website lists match \"$listIndexFilter\".",
                                color = palette.mut,
                                style = AppType.supporting,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            AppButton(
                                label = "Clear filter",
                                onClick = { listIndexFilter = "" },
                                palette = palette,
                                style = AppButtonStyle.Secondary,
                            )
                        }
                    }
                    MemberListIndexState.LoadedResults -> Unit
                }
                val hasExternalLists = filteredLists.any { list ->
                    val info = collectionInfos[list.id] ?: classifyMemberList(list)
                    !(info.canOpenNativeList && state.memberLists.firstOrNull { it.id == list.id } != null)
                }
                if (filteredLists.isNotEmpty() &&
                    indexState != MemberListIndexState.Restricted &&
                    indexState != MemberListIndexState.Interrupted &&
                    indexState != MemberListIndexState.ChallengeRequired
                ) {
                    val nativeLists = filteredLists.filter { list ->
                        val info = collectionInfos[list.id] ?: classifyMemberList(list)
                        info.canOpenNativeList && state.memberLists.firstOrNull { it.id == list.id } != null
                    }
                    val webOnlyLists = filteredLists.filterNot { list -> list in nativeLists }
                    itemsIndexed(nativeLists, key = { index, list -> "list:${list.id}:$index" }) { _, list ->
                        val info = collectionInfos[list.id] ?: classifyMemberList(list)
                        val original = state.memberLists.firstOrNull { it.id == list.id }
                        if (original != null) {
                            MemberListRow(original, info, palette) {
                                state.launchUiLoad { state.openMemberList(original) }
                            }
                        }
                    }
                    if (webOnlyLists.isNotEmpty()) {
                        item {
                            SectionKicker("On Literotica", palette, modifier = Modifier.padding(top = 8.dp))
                        }
                        itemsIndexed(webOnlyLists, key = { index, list -> "web-list:${list.id}:$index" }) { _, list ->
                            val info = collectionInfos[list.id] ?: classifyMemberList(list)
                            val fallback = info.browserFallback.takeIf { it != BrowserDestination.Account }
                                ?: BrowserDestination.Lists
                            MemberToolRowItem(
                                row = MemberToolRow(
                                    id = "collection-${list.id}",
                                    title = list.title.orEmpty().ifBlank { info.displayLabel },
                                    subtitle = info.explanation,
                                    sourceLabel = "Website",
                                    browserDestination = fallback,
                                    requiresSiteSignIn = browserDestinationRequiresSiteSignIn(fallback),
                                    actionLabel = fallback.action,
                                ),
                                palette = palette,
                                onClick = { openBrowser(fallback) },
                            )
                        }
                    }
                }
                item {
                    if (!hasExternalLists) {
                        SectionKicker("On Literotica", palette, modifier = Modifier.padding(top = 8.dp))
                    }
                    val manageDestination = BrowserDestination.Lists
                    val manageLabel = websiteHandoffLabel(
                        sourceLabel = "Website",
                        title = "Reading Lists",
                        subtitle = "Manage lists on literotica.com.",
                        destination = manageDestination,
                    )
                    WebsiteRow(
                        title = "Reading Lists",
                        subtitle = "Manage lists on literotica.com.",
                        sourceLabel = manageLabel.visibleSourceLabel,
                        palette = palette,
                        onClick = { openBrowser(manageDestination) },
                        spokenLabel = manageLabel.spokenLabel,
                    )
                }
            }

            AccountSection.Following, AccountSection.Tools -> {
                item {
                    SectionHeading(WEBSITE_TOOLS_SECTION_TITLE, palette)
                }
                memberToolGroups().forEach { group ->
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
    listsRestricted: Boolean = false,
    listsInterrupted: Boolean = false,
    palette: Palette,
    defaultBrowserDestination: BrowserDestination,
    onOpenNative: () -> Unit,
    onOpenUnavailable: () -> Unit,
    onOpenBrowser: (BrowserDestination) -> Unit,
) {
    val presentation = collectionShortcutPresentation(
        title = title,
        info = info,
        listsLoaded = listsLoaded,
        listsLoading = listsLoading,
        listsFailed = listsFailed,
        listsRestricted = listsRestricted,
        listsInterrupted = listsInterrupted,
    )
    val openMode = collectionShortcutOpenMode(
        presentation = presentation,
        info = info,
        listsLoading = listsLoading,
        listsLoaded = listsLoaded,
        listsFailed = listsFailed,
        listsRestricted = listsRestricted,
        listsInterrupted = listsInterrupted,
    )
    val browserDestination = info?.browserFallback?.takeIf { it != BrowserDestination.Account }
        ?: defaultBrowserDestination.takeIf { it != BrowserDestination.Account }
        ?: BrowserDestination.Lists
    val handoff = if (openMode == CollectionShortcutOpenMode.WebsiteFallback) {
        websiteHandoffLabel(
            sourceLabel = presentation.sourceLabel,
            title = title,
            subtitle = presentation.subtitle,
            destination = browserDestination,
        )
    } else {
        null
    }
    WebsiteRow(
        title = title,
        subtitle = presentation.subtitle,
        sourceLabel = handoff?.visibleSourceLabel ?: presentation.sourceLabel,
        palette = palette,
        onClick = {
            when (openMode) {
                CollectionShortcutOpenMode.NativeList,
                CollectionShortcutOpenMode.PendingNativeShortcut,
                -> onOpenNative()
                CollectionShortcutOpenMode.Unavailable -> onOpenUnavailable()
                CollectionShortcutOpenMode.WebsiteFallback -> onOpenBrowser(browserDestination)
            }
        },
        spokenLabel = handoff?.spokenLabel ?: if (presentation.subtitle.isBlank()) {
            "$title. Open list."
        } else {
            "$title. ${presentation.subtitle}"
        },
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
    val diagnosis = state.memberSavedLoginNotice?.takeIf {
        it.isNotBlank() && it != notice && it != state.memberPersistenceWarning && it != state.memberAuthError
    }
    val warning = state.memberPersistenceWarning?.takeIf { it != notice && it != diagnosis }
    val pendingClear = state.memberVaultClearPending
    if (notice == null && diagnosis == null && warning == null && !pendingClear) return
    item {
        MemberAccountNoticeRow(state, palette)
        diagnosis?.let {
            Text(
                it,
                color = palette.act,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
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
    spokenLabel: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = spokenLabel ?: listOf(title, sourceLabel, subtitle)
                    .filter { it.isNotBlank() }
                    .joinToString(". ")
            }
            .padding(vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (sourceLabel.isNotBlank()) {
                    Text(sourceLabel, color = palette.acc, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                if (subtitle.isNotBlank()) {
                    Text(subtitle, color = palette.mut, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(1.dp).background(palette.rule))
    }
}

@Composable
private fun MemberToolRowItem(row: MemberToolRow, palette: Palette, onClick: () -> Unit) {
    val label = memberToolHandoffLabel(row)
    WebsiteRow(
        title = row.title,
        subtitle = row.subtitle,
        sourceLabel = label.visibleSourceLabel,
        palette = palette,
        onClick = onClick,
        spokenLabel = label.spokenLabel,
    )
}

internal data class MemberSortChoiceState(
    val effectiveSort: MemberListSort,
    val visibleSorts: List<MemberListSort>,
)

internal fun memberSortChoiceState(
    allowedSorts: List<MemberListSort>,
    items: List<SortableMemberItem>,
    selectedSort: MemberListSort,
): MemberSortChoiceState {
    val visibleSorts = allowedSorts.filter { sort ->
        sort == MemberListSort.DateAdded || memberListSortAvailable(items, sort)
    }
    val effectiveSort = selectedSort.takeIf { it in visibleSorts }
        ?: visibleSorts.firstOrNull()
        ?: allowedSorts.firstOrNull()
        ?: MemberListSort.DateAdded
    return MemberSortChoiceState(effectiveSort = effectiveSort, visibleSorts = visibleSorts)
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
    val dark = LocalIsDarkTheme.current
    val density = LocalDensityTokens.current
    val stackedFields = LocalDensity.current.fontScale >= 1.5f
    val info = remember(list) { classifyMemberList(list.toRawMemberList()) }
    val allowedSorts = remember(info.kind) { memberListAllowedSorts(info.kind) }
    // NX-12: one open info panel per member list/query/sort/session; paging appends keep it.
    val listInfoKey = StoryDisclosureState.listKey(
        route = "AccountList",
        listIdentity = "list:${list.id}",
        query = "${state.memberListSort}|${state.memberListQuery}",
        sessionGeneration = state.memberSessionGeneration,
    )
    LaunchedEffect(list.id, info.kind) {
        if (state.memberListSort !in allowedSorts) state.selectMemberListSort(MemberListSort.DateAdded)
    }
    val queryDraft = state.memberListQueryDraft
    val submitListSearch: () -> Unit = {
        val targetPage = resetPageOnQueryChange(state.memberListQuery, queryDraft, state.memberListPage)
        state.launchUiLoad { state.openMemberList(list, queryDraft, targetPage) }
    }
    val contextKey = Triple(list.id, state.memberListQuery, state.memberListPage)
    val listState = remember(contextKey) {
        LazyListState(state.memberListScrollIndex, state.memberListScrollOffset)
    }
    DisposableEffect(contextKey) {
        val contextId = list.id
        val contextQuery = state.memberListQuery
        val contextPage = state.memberListPage
        val contextGeneration = state.memberSessionGeneration
        onDispose {
            if (state.memberSessionGeneration == contextGeneration &&
                state.memberSelectedList?.id == contextId &&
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
    val sortChoices = remember(allowedSorts, sortable, state.memberListSort) {
        memberSortChoiceState(allowedSorts, sortable, state.memberListSort)
    }
    val effectiveSort = sortChoices.effectiveSort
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
            BrowserErrorText(message, palette, modifier = Modifier.padding(horizontal = density.gutter, vertical = 6.dp))
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = density.gutter),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        item {
            val tone = when (info.kind) {
                MemberCollectionKind.FavoriteStories -> ChickletPalettes.favorites(dark)
                MemberCollectionKind.ReadLater -> ChickletPalettes.readLater(dark)
                MemberCollectionKind.CustomStoryList -> ChickletPalettes.lists(dark)
                else -> ChickletPalettes.topStories(dark)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                IconButton(onClick = state::closeMemberList, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to lists", tint = palette.ink)
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(tone.fill, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        when (info.kind) {
                            MemberCollectionKind.FavoriteStories -> Icons.Filled.FavoriteBorder
                            MemberCollectionKind.ReadLater -> LitIcons.Clock
                            else -> Icons.AutoMirrored.Filled.List
                        },
                        contentDescription = null,
                        tint = tone.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(
                        list.title,
                        color = palette.ink,
                        style = AppType.sectionTitle,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        buildString {
                            append(privacyText)
                            memberListCountLabel(list)?.let { append(" · $it") }
                        },
                        color = palette.mut,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            if (stackedFields) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TonalField(
                        value = queryDraft,
                        onValueChange = state::editMemberListQueryDraft,
                        placeholder = "Filter this list",
                        palette = palette,
                        leadingIcon = LitIcons.FilterSliders,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitListSearch() }),
                        a11yLabel = "Filter this list",
                        minHeight = 48.dp,
                    )
                    AppButton(
                        label = "Search",
                        onClick = submitListSearch,
                        palette = palette,
                        enabled = !state.memberListItemsLoading,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        TonalField(
                            value = queryDraft,
                            onValueChange = state::editMemberListQueryDraft,
                            placeholder = "Filter this list",
                            palette = palette,
                            leadingIcon = LitIcons.FilterSliders,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submitListSearch() }),
                            a11yLabel = "Filter this list",
                            minHeight = 48.dp,
                        )
                    }
                    AppButton(
                        label = "Search",
                        onClick = submitListSearch,
                        palette = palette,
                        enabled = !state.memberListItemsLoading,
                        style = AppButtonStyle.Secondary,
                    )
                }
            }
            ChoiceFlowRow(
                selectableGroup = true,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                sortChoices.visibleSorts.forEach { sort ->
                    TagChip(
                        label = memberListSortLabel(sort),
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = effectiveSort == sort,
                        role = Role.RadioButton,
                        onClick = { state.selectMemberListSort(sort) },
                    )
                }
            }
            Text(
                "Search and paging use website order.",
                color = palette.mut,
                fontSize = 12.sp,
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
                onRetry = { state.launchUiLoad { state.retryLastLiveSubmission() } },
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
        when (state.memberListItemsState) {
            MemberCollectionLoadState.Loading -> item {
                Text(
                    "Loading list entries…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            MemberCollectionLoadState.Interrupted -> item {
                Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Loading this list was interrupted.",
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                    AppButton(
                        label = "Retry list",
                        onClick = { scope.launch { state.retryMemberListItems() } },
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                    )
                }
            }
            MemberCollectionLoadState.Failed -> item {
                Text(
                    "Couldn't load this list.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            MemberCollectionLoadState.ChallengeRequired -> Unit
            MemberCollectionLoadState.Restricted -> item {
                val canRetry = state.memberCanRequestData()
                Column(
                    modifier = Modifier.padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        if (canRetry) {
                            "This list can't be loaded for this account right now."
                        } else {
                            "This list can't be loaded until your session is verified. Sign out and sign in again."
                        },
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (canRetry) {
                        AppButton(
                            label = "Retry list",
                            onClick = { scope.launch { state.retryMemberListItems() } },
                            palette = palette,
                            style = AppButtonStyle.Secondary,
                        )
                    } else {
                        TextButton(
                            onClick = signOut,
                            enabled = !state.memberSignOutBusy && !state.memberRemovalBusy,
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
            }
            MemberCollectionLoadState.Empty -> item {
                val unsupported = state.memberListUnsupportedCount
                val invalid = state.memberListInvalidCount
                Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        memberListEmptyMessage(
                            state.memberListQuery,
                            unsupported,
                            invalid,
                        ),
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (memberListEmptyNeedsRetry(invalid)) {
                        AppButton(
                            label = "Retry list",
                            onClick = { scope.launch { state.retryMemberListItems() } },
                            palette = palette,
                            style = AppButtonStyle.Secondary,
                        )
                    }
                }
            }
            MemberCollectionLoadState.Loaded -> {
                val hidden = state.memberListUnsupportedCount + state.memberListInvalidCount
                if (hidden > 0) {
                    item {
                        Text(
                            "$hidden items on this page aren't shown in LitApp.",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
                item(key = "member-list-info-sync") {
                    LaunchedEffect(listInfoKey, sortedItems.map { it.workId }) {
                        state.syncStoryInfo(listInfoKey, sortedItems.map { it.workId })
                    }
                }
                items(sortedItems, key = { it.workId }) { item ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LiveSubmissionRow(
                            item,
                            palette,
                            isSaved = item.workId in state.downloadedIds,
                            expanded = state.storyInfoOpen(listInfoKey, item.workId),
                            withInfo = true,
                            primaryLabel = state.storyPrimaryLabel(item.workId),
                            onToggleInfo = { state.toggleStoryInfo(listInfoKey, item.workId) },
                            onOpen = { state.launchUiLoad { state.openStoryFromSubmission(item) } },
                        )
                        MemberStoryActionRow(state, item, palette, scope)
                    }
                }
            }
            MemberCollectionLoadState.NotRequested -> item {
                Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("List entries have not loaded yet.", color = palette.mut, style = AppType.supporting)
                    AppButton(
                        label = "Load list",
                        onClick = { scope.launch { state.retryMemberListItems() } },
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                    )
                }
            }
        }
        if ((state.memberListItemsState == MemberCollectionLoadState.Loaded || state.memberListItemsState == MemberCollectionLoadState.Empty) && state.memberListLastPage > 1) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    maxItemsInEachRow = 3,
                ) {
                    OutlinedButton(
                        onClick = { state.launchUiLoad { state.openMemberList(list, state.memberListQuery, state.memberListPage - 1) } },
                        enabled = state.memberListPage > 1 && !state.memberListItemsLoading,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Previous", color = palette.act) }
                    Text(
                        "Page ${state.memberListPage} of ${state.memberListLastPage}",
                        color = palette.mut,
                        fontSize = 13.sp,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.heightIn(min = 48.dp).padding(top = 14.dp),
                    )
                    OutlinedButton(
                        onClick = { state.launchUiLoad { state.openMemberList(list, state.memberListQuery, state.memberListPage + 1) } },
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
                    onClick = { state.launchUiLoad { state.openMemberList(list, state.memberListQuery, state.memberListPage) } },
                    enabled = !state.memberListItemsLoading,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Refresh list", color = palette.act) }
                val editListsLabel = websiteHandoffLabel(
                    sourceLabel = "Website",
                    title = "Manage lists on Literotica",
                    subtitle = "Manage lists and privacy on literotica.com.",
                    destination = BrowserDestination.Lists,
                )
                TextButton(
                    onClick = { openBrowser(BrowserDestination.Lists) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = editListsLabel.spokenLabel },
                ) {
                    Text(
                        "Manage lists on Literotica",
                        color = palette.act,
                    )
                }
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

private fun collectionCardSubtitle(
    count: Int?,
    loading: Boolean,
    loaded: Boolean,
    failed: Boolean,
): String = when {
    loading && !loaded -> "Loading"
    failed -> "Couldn't load"
    loaded && count != null -> ""
    else -> ""
}

private fun memberListCountLabel(list: LiveUserList): String? {
    if (!list.storiesCountKnown && list.storiesCount <= 0) return null
    return "${list.storiesCount} ${if (list.storiesCount == 1) "story" else "stories"}"
}

@Composable
private fun MemberActivityItem(
    state: AppState,
    row: LiveActivityRow,
    palette: Palette,
    scope: CoroutineScope,
    showActions: Boolean = true,
    infoListKey: String? = null,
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
            expanded = infoListKey != null && state.storyInfoOpen(infoListKey, row.submission.workId),
            primaryLabel = StorySelectorPolicy.primaryActionLabel(
                state.readingStatusFor(row.submission.workId) == ReadingStatus.InProgress,
            ),
            onToggleInfo = infoListKey?.let { key ->
                { state.toggleStoryInfo(key, row.submission.workId) }
            },
            onOpen = { state.launchUiLoad { state.openMemberActivityRow(row) } },
            onOpenSeries = link?.let { seriesLink ->
                {
                    state.launchUiLoad {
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
                { state.launchUiLoad { state.openSeriesItem(item) } }
            },
        )
        if (showActions) MemberStoryActionRow(state, row.submission, palette, scope)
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
            "$LOCAL_DEVICE_SOURCE_LABEL: ${readingStatusLabel(matchedReadingStatus(submission.workId, state::readingStatusFor))}",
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
            ) { Text("Remove from device queue", color = palette.mut, fontSize = 13.sp) }
        } else if (states.addToQueue.visible) {
            TextButton(
                onClick = { scope.launch { state.addToReadingQueue(work) } },
                enabled = states.addToQueue.enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Add to device queue", color = palette.act, fontSize = 13.sp) }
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
    expanded: Boolean = false,
    primaryLabel: String = "Read",
    onToggleInfo: (() -> Unit)? = null,
    onOpen: () -> Unit,
    onOpenSeries: (() -> Unit)? = null,
    onOpenNextUnread: (() -> Unit)? = null,
) {
    val duration = StoryDurationPolicy.label(row.submission.wordsCount)
    val density = LocalDensityTokens.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onOpen)
                    .padding(vertical = density.rowVerticalPad * 0.75f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (StoryRowDensityPolicy.usesSpine(density.density)) {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .width(3.dp)
                            .heightIn(min = 30.dp)
                            .background(palette.act, RoundedCornerShape(2.dp)),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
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
                    Text(
                        row.submission.title,
                        color = palette.ink,
                        style = AppType.storyTitle.copy(fontSize = 18.sp, lineHeight = 23.sp),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        buildList {
                            add(row.submission.categoryName.ifBlank { "Story" })
                            if (duration != null) add(duration)
                        }.joinToString(" · "),
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (onToggleInfo != null) {
                StoryInfoButton(
                    expanded = expanded,
                    title = row.submission.title,
                    onClick = onToggleInfo,
                    palette = palette,
                )
            }
        }
        if (expanded && onToggleInfo != null) {
            StoryInfoPanel(
                category = row.submission.categoryName,
                duration = duration,
                synopsis = row.submission.description,
                primaryLabel = primaryLabel,
                onPrimary = onOpen,
                onCollapse = onToggleInfo,
                palette = palette,
                tags = row.submission.tags,
            )
        }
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
    val dark = LocalIsDarkTheme.current
    val tone = when (info.kind) {
        MemberCollectionKind.FavoriteStories -> ChickletPalettes.favorites(dark)
        MemberCollectionKind.ReadLater -> ChickletPalettes.readLater(dark)
        MemberCollectionKind.CustomStoryList -> ChickletPalettes.lists(dark)
        else -> ChickletPalettes.topStories(dark)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics(mergeDescendants = true) {
                    contentDescription = buildString {
                        append("${list.title}. $privacy")
                        memberListCountLabel(list)?.let { append(", $it") }
                        append(". Open list.")
                    }
                }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(tone.fill, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    when (info.kind) {
                        MemberCollectionKind.FavoriteStories -> Icons.Filled.FavoriteBorder
                        MemberCollectionKind.ReadLater -> LitIcons.Clock
                        else -> Icons.AutoMirrored.Filled.List
                    },
                    contentDescription = null,
                    tint = tone.ink,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(list.title, color = palette.ink, style = AppType.storyTitle.copy(fontSize = 17.sp))
                Text(
                    buildString {
                        append(privacy)
                        memberListCountLabel(list)?.let { append(" · $it") }
                    },
                    color = palette.mut,
                    style = AppType.supporting,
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
    expanded: Boolean = false,
    withInfo: Boolean = false,
    primaryLabel: String = "Read",
    onToggleInfo: (() -> Unit)? = null,
    onOpen: () -> Unit,
) {
    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current
    val showJacket = StoryRowDensityPolicy.usesJacket(density.density)
    val duration = StoryDurationPolicy.label(submission.wordsCount)
    val metric = StorySelectorPolicy.extraMetric(extraMetric, duration)
    val meta = StorySelectorPolicy.metaText(
        author = submission.authorName,
        duration = duration,
        extraMetric = null,
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(
                        min = if (showJacket) density.jacketHeight + density.rowVerticalPad * 2 else 48.dp,
                    )
                    .clickable(role = Role.Button, onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        val description = buildString {
                            append("${submission.title} by ${submission.authorName}")
                            if (duration != null) append(", $duration")
                            if (metric != null) append(", $metric")
                            if (isSaved) append(", saved on this device")
                            if (submission.contestWinner) append(", contest winner")
                            append(". Open story.")
                        }
                        contentDescription = description
                    }
                    .padding(
                        vertical = if (showJacket) density.rowVerticalPad else density.rowVerticalPad * 0.75f,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showJacket) {
                    Jacket(
                        coverKey = submission.workId,
                        title = submission.title,
                        category = submission.categoryName.ifBlank { "STORY" },
                        surface = palette.bg,
                        modifier = Modifier.width(density.jacketWidth).height(density.jacketHeight),
                        cornerRadius = 3.dp,
                    )
                } else if (StoryRowDensityPolicy.usesSpine(density.density)) {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .width(3.dp)
                            .heightIn(min = 30.dp)
                            .background(palette.act, RoundedCornerShape(2.dp)),
                    )
                }
                Column(
                    Modifier.weight(1f).padding(
                        start = if (showJacket) 12.dp else 0.dp,
                        end = 8.dp,
                    ),
                ) {
                    Text(
                        submission.title,
                        color = palette.ink,
                        style = AppType.storyTitle.copy(fontSize = 18.sp, lineHeight = 23.sp),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (meta.isNotEmpty()) {
                        Text(
                            meta,
                            color = palette.mut,
                            style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (metric != null || submission.contestWinner || isSaved) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            if (metric != null) {
                                Text(
                                    metric,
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
                                SourceBadge("On this device", SourceKind.Local, palette)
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
            }
            if (withInfo && onToggleInfo != null) {
                StoryInfoButton(
                    expanded = expanded,
                    title = submission.title,
                    onClick = onToggleInfo,
                    palette = palette,
                )
            } else {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act, modifier = Modifier.size(18.dp))
            }
        }
        if (expanded && withInfo) {
            StoryInfoPanel(
                category = submission.categoryName,
                duration = duration,
                synopsis = submission.description,
                primaryLabel = primaryLabel,
                onPrimary = onOpen,
                onCollapse = { onToggleInfo?.invoke() },
                palette = palette,
                tags = submission.tags,
            )
        } else {
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        }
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
    val density = LocalDensityTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Account",
                color = palette.ink,
                style = AppType.screenTitle,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Signing out",
                color = palette.act,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
