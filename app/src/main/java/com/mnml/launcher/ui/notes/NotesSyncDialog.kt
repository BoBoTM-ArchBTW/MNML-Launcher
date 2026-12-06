package com.mnml.launcher.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mnml.launcher.data.notes.NotesSyncUiState
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors

@Composable
fun NotesSyncDialog(
    syncState: NotesSyncUiState,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onRegister: (serverUrl: String, username: String, password: String) -> Unit,
    onLogin: (serverUrl: String, username: String, password: String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenWeb: (String) -> Unit,
    onLogout: () -> Unit
) {
    val isCz = LocalStrings.current.isCzech
    var isRegisterMode by remember { mutableStateOf(true) }
    var serverUrl by remember(syncState.serverUrl) { mutableStateOf(syncState.serverUrl) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onClearError()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF5111113))
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (syncState.isLoggedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                            contentDescription = null,
                            tint = MnmlColors.PureWhite,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (isCz) "Cloud synchronizace" else "Cloud Sync",
                            color = MnmlColors.PureWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MnmlColors.FrostedCardStrong)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (isCz) "Zavřít" else "Close",
                            tint = MnmlColors.SoftWhite,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (syncState.isLoggedIn) {
                    ConnectedSyncContent(
                        syncState = syncState,
                        isCz = isCz,
                        onSyncNow = onSyncNow,
                        onOpenWeb = { onOpenWeb(syncState.serverUrl) },
                        onLogout = onLogout
                    )
                } else {
                    Text(
                        text = if (isCz) {
                            "Vytvoř si účet nebo se přihlas ke své Vercel stránce. Poznámky a checklist se budou automaticky synchronizovat oběma směry."
                        } else {
                            "Create an account or sign in to your Vercel page. Your notes & checklist will stay in two-way sync automatically."
                        },
                        color = MnmlColors.SoftWhite,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )

                    Spacer(Modifier.height(16.dp))

                    // Segmented mode switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A0A0C))
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ModeTab(
                            label = if (isCz) "Vytvořit účet" else "Create account",
                            selected = isRegisterMode,
                            onClick = {
                                isRegisterMode = true
                                onClearError()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ModeTab(
                            label = if (isCz) "Přihlásit se" else "Sign in",
                            selected = !isRegisterMode,
                            onClick = {
                                isRegisterMode = false
                                onClearError()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    SyncFieldLabel(if (isCz) "VERCEL URL STRÁNKY" else "VERCEL SERVER URL")
                    Spacer(Modifier.height(6.dp))
                    SyncTextField(
                        value = serverUrl,
                        onValueChange = {
                            serverUrl = it
                            onClearError()
                        },
                        placeholder = "https://mnml-notes.vercel.app",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(Modifier.height(12.dp))

                    SyncFieldLabel(if (isCz) "UŽIVATELSKÉ JMÉNO" else "USERNAME")
                    Spacer(Modifier.height(6.dp))
                    SyncTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            onClearError()
                        },
                        placeholder = if (isCz) "napr. jakub" else "e.g. alex",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(Modifier.height(12.dp))

                    SyncFieldLabel(if (isCz) "HESLO (MIN. 6 ZNAKŮ)" else "PASSWORD (MIN. 6 CHARS)")
                    Spacer(Modifier.height(6.dp))
                    SyncTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            onClearError()
                        },
                        placeholder = "••••••••",
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!syncState.isAuthenticating) {
                                    if (isRegisterMode) {
                                        onRegister(serverUrl, username, password)
                                    } else {
                                        onLogin(serverUrl, username, password)
                                    }
                                }
                            }
                        ),
                        trailingContent = {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = MnmlColors.MutedWhite,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { showPassword = !showPassword }
                            )
                        }
                    )

                    if (!syncState.authError.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x1FFFFFFF))
                                .border(0.75.dp, Color(0x55FFFFFF), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = syncState.authError,
                                color = MnmlColors.PureWhite,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    val canSubmit = !syncState.isAuthenticating &&
                        serverUrl.trim().isNotEmpty() &&
                        username.trim().length >= 3 &&
                        password.length >= 6

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (canSubmit) MnmlColors.PureWhite else Color(0x33FFFFFF))
                            .clickable(enabled = canSubmit) {
                                if (isRegisterMode) {
                                    onRegister(serverUrl, username, password)
                                } else {
                                    onLogin(serverUrl, username, password)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (syncState.isAuthenticating) {
                            CircularProgressIndicator(
                                color = MnmlColors.OnLight,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = if (isRegisterMode) {
                                    if (isCz) "Vytvořit účet a synchronizovat" else "Create account & sync"
                                } else {
                                    if (isCz) "Přihlásit se a synchronizovat" else "Sign in & sync"
                                },
                                color = if (canSubmit) MnmlColors.OnLight else MnmlColors.MutedWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedSyncContent(
    syncState: NotesSyncUiState,
    isCz: Boolean,
    onSyncNow: () -> Unit,
    onOpenWeb: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0A0A0C))
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "@${syncState.username}",
                    color = MnmlColors.PureWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = syncState.serverUrl,
                    color = MnmlColors.SoftWhite,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatSyncStatusLine(syncState, isCz),
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.sp
                )
            }
        }

        if (!syncState.syncError.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x1FFFFFFF))
                    .border(0.75.dp, Color(0x44FFFFFF), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = syncState.syncError,
                    color = MnmlColors.PureWhite,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        // Primary Sync Now button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MnmlColors.PureWhite)
                .clickable(enabled = !syncState.isSyncing, onClick = onSyncNow),
            contentAlignment = Alignment.Center
        ) {
            if (syncState.isSyncing) {
                CircularProgressIndicator(
                    color = MnmlColors.OnLight,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = MnmlColors.OnLight,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (isCz) "Synchronizovat teď" else "Sync now",
                        color = MnmlColors.OnLight,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MnmlColors.FrostedCardStrong)
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenWeb),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = MnmlColors.PureWhite,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isCz) "Otevřít web" else "Open web",
                    color = MnmlColors.PureWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MnmlColors.FrostedCardStrong)
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onLogout),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = MnmlColors.SoftWhite,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isCz) "Odhlásit se" else "Sign out",
                    color = MnmlColors.SoftWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MnmlColors.PureWhite else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) MnmlColors.OnLight else MnmlColors.MutedWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SyncFieldLabel(text: String) {
    Text(
        text = text,
        color = MnmlColors.MutedWhite,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.7.sp
    )
}

@Composable
private fun SyncTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A0A0C))
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = MnmlColors.MutedWhite.copy(alpha = 0.65f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    color = MnmlColors.PureWhite,
                    fontSize = 14.sp
                ),
                cursorBrush = SolidColor(MnmlColors.PureWhite),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(8.dp))
            trailingContent()
        }
    }
}

private fun formatSyncStatusLine(syncState: NotesSyncUiState, isCz: Boolean): String {
    if (syncState.isSyncing) {
        return if (isCz) "Synchronizuji…" else "Syncing…"
    }
    val ts = syncState.lastSyncedAt
    if (ts <= 0L) {
        return if (isCz) "Připojeno · čeká na synchronizaci" else "Connected · pending sync"
    }
    val diffSec = ((System.currentTimeMillis() - ts) / 1000L).coerceAtLeast(0L)
    val rel = when {
        diffSec < 45L -> if (isCz) "právě teď" else "just now"
        diffSec < 3600L -> {
            val mins = diffSec / 60L
            if (isCz) "před $mins min" else "${mins}m ago"
        }
        diffSec < 86400L -> {
            val hrs = diffSec / 3600L
            if (isCz) "před $hrs h" else "${hrs}h ago"
        }
        else -> {
            val days = diffSec / 86400L
            if (isCz) "před $days d" else "${days}d ago"
        }
    }
    return if (isCz) "Synchronizováno · $rel" else "Synced · $rel"
}
