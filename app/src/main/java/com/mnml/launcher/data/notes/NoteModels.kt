package com.mnml.launcher.data.notes

import androidx.compose.runtime.Immutable

@Immutable
data class ChecklistItem(
    val id: String,
    val text: String,
    val checked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt
)

@Immutable
data class LocalNote(
    val id: String,
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val pinnedToHome: Boolean = false
)

@Immutable
data class NotesSnapshot(
    val checklist: List<ChecklistItem> = emptyList(),
    val notes: List<LocalNote> = emptyList(),
    val deletedIds: Map<String, Long> = emptyMap()
)

@Immutable
data class NotesSyncConfig(
    val serverUrl: String = NotesSyncClient.DEFAULT_SERVER_URL,
    val username: String = "",
    val token: String = "",
    val lastSyncedAt: Long = 0L
) {
    val isLoggedIn: Boolean
        get() = username.isNotBlank() && token.isNotBlank()
}

@Immutable
data class NotesSyncUiState(
    val serverUrl: String = NotesSyncClient.DEFAULT_SERVER_URL,
    val username: String = "",
    val isLoggedIn: Boolean = false,
    val isSyncing: Boolean = false,
    val isAuthenticating: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val authError: String? = null,
    val syncError: String? = null
)
