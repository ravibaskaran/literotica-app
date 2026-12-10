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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Fixture-only sign-in preview. Callbacks describe actions but this screen performs none. */
@Composable
internal fun FixtureSignInScreen(
    palette: Palette,
    notice: String? = null,
    onContinueToSite: () -> Unit = {},
    onForgotPassword: () -> Unit = {},
    onResendActivationCode: () -> Unit = {},
    onCreateAccount: () -> Unit = {},
    onContinueReadingLocally: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 12.dp),
    ) {
        Text(
            "Sign in to Literotica",
            color = palette.ink,
            fontSize = 36.sp,
            lineHeight = 42.sp,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "Use your Literotica account to manage reading lists, follow authors and publish work.",
            color = palette.mut,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            "Sign-in is optional for local reading.",
            color = palette.mut,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(top = 8.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.soft)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                "Fixture preview only. No browser or website opens here.",
                color = palette.ink,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                "In real use, continuing opens Literotica in your default browser.",
                color = palette.ink,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }

        Spacer(Modifier.height(16.dp))
        PrimaryActionButton("Continue to Literotica", palette, onContinueToSite)
        if (notice != null) Text(notice, color = palette.ink, fontSize = 14.sp,
            modifier = Modifier.padding(top = 10.dp))

        Text(
            "Account help",
            color = palette.ink,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() },
        )
        HelpActionRow(
            label = "Forgot password?",
            explanation = "Use password help on the sign-in page",
            palette = palette,
            onClick = onForgotPassword,
        )
        HelpActionRow(
            label = "Resend activation code",
            explanation = "Open the activation option on the website",
            palette = palette,
            onClick = onResendActivationCode,
        )
        HelpActionRow(
            label = "Create an account",
            explanation = "Choose Sign Up on Literotica",
            palette = palette,
            onClick = onCreateAccount,
        )

        Spacer(Modifier.height(8.dp))
        LocalReadingButton(palette, onContinueReadingLocally)
    }
}

@Composable
private fun PrimaryActionButton(label: String, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.act)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ExitToApp,
            contentDescription = null,
            tint = palette.on,
            modifier = Modifier.size(20.dp),
        )
        Text(label, color = palette.on, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun HelpActionRow(label: String, explanation: String, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(
                explanation,
                color = palette.mut,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.ExitToApp,
            contentDescription = null,
            tint = palette.act,
            modifier = Modifier.size(18.dp),
        )
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
}

@Composable
private fun LocalReadingButton(palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, palette.act, RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.List, contentDescription = null, tint = palette.act, modifier = Modifier.size(20.dp))
        Text("Continue reading locally", color = palette.act, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}
