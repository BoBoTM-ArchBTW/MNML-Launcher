package com.mnml.launcher.data.notes

import androidx.compose.runtime.Immutable

@Immutable
data class ChecklistItem(
    val id: String,
    val text: String,
    val checked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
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
    val notes: List<LocalNote> = emptyList()
)
