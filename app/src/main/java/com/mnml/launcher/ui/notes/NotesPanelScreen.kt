package com.mnml.launcher.ui.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.notes.ChecklistItem
import com.mnml.launcher.data.notes.LocalNote
import com.mnml.launcher.data.notes.NotesSnapshot
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors

/**
 * Page 2 (swipe left from Home): Local offline Checklist & Freeform Notes panel,
 * with the ability to pin Notes (or individual notes) as an icon on the Home screen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesPanelScreen(
    notesSnapshot: NotesSnapshot,
    isNotesPinnedToHome: Boolean,
    editingNoteIdRequest: String?,
    onConsumeEditRequest: () -> Unit,
    onTogglePinNotesHome: () -> Unit,
    onAddChecklistItem: (String) -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onDeleteChecklistItem: (String) -> Unit,
    onClearCompletedChecklist: () -> Unit,
    onSaveNote: (id: String?, title: String, content: String) -> Unit,
    onTogglePinNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var newTaskText by remember { mutableStateOf("") }
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var draftTitle by remember { mutableStateOf("") }
    var draftContent by remember { mutableStateOf("") }

    // If user tapped a specific pinned note on the Home screen, open it immediately for editing
    LaunchedEffect(editingNoteIdRequest, notesSnapshot.notes) {
        val reqId = editingNoteIdRequest ?: return@LaunchedEffect
        val target = notesSnapshot.notes.firstOrNull { it.id == reqId }
        if (target != null) {
            editingId = target.id
            draftTitle = target.title
            draftContent = target.content
            editorOpen = true
        }
        onConsumeEditRequest()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 12.dp, start = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.notesTitle,
                    color = MnmlColors.PureWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Pin Notes icon to Home screen toggle
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isNotesPinnedToHome) MnmlColors.PureWhite else MnmlColors.FrostedCard)
                            .clickable(onClick = onTogglePinNotesHome)
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = strings.pinToHome,
                            tint = if (isNotesPinnedToHome) Color(0xFF141418) else MnmlColors.SoftWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isNotesPinnedToHome) strings.pinnedToHome else strings.pinToHome,
                            color = if (isNotesPinnedToHome) Color(0xFF141418) else MnmlColors.SoftWhite,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    IconButton(
                        onClick = {
                            editingId = null
                            draftTitle = ""
                            draftContent = ""
                            editorOpen = true
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MnmlColors.FrostedCard)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = strings.newNote,
                            tint = MnmlColors.PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Checklist card
                item(key = "checklist_card") {
                    ChecklistCard(
                        items = notesSnapshot.checklist,
                        newTaskText = newTaskText,
                        onNewTaskTextChange = { newTaskText = it },
                        onSubmitTask = {
                            if (newTaskText.isNotBlank()) {
                                onAddChecklistItem(newTaskText)
                                newTaskText = ""
                            }
                        },
                        onToggle = onToggleChecklistItem,
                        onDelete = onDeleteChecklistItem,
                        onClearCompleted = onClearCompletedChecklist
                    )
                }

                // 2. Quick Notes header
                item(key = "notes_section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.freeNotesTitle.uppercase(),
                            color = MnmlColors.MutedWhite,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                if (notesSnapshot.notes.isEmpty()) {
                    item(key = "notes_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(MnmlColors.FrostedCard)
                                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(20.dp))
                                .clickable {
                                    editingId = null
                                    draftTitle = ""
                                    draftContent = ""
                                    editorOpen = true
                                }
                                .padding(18.dp)
                        ) {
                            Text(
                                text = strings.emptyNotesHint,
                                color = MnmlColors.MutedWhite,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                } else {
                    items(items = notesSnapshot.notes, key = { "note_${it.id}" }) { note ->
                        NoteCard(
                            note = note,
                            onClick = {
                                editingId = note.id
                                draftTitle = note.title
                                draftContent = note.content
                                editorOpen = true
                            },
                            onTogglePin = { onTogglePinNote(note.id) },
                            onDelete = { onDeleteNote(note.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }

        // Distraction-free Note Editor overlay
        AnimatedVisibility(
            visible = editorOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            NoteEditorOverlay(
                title = draftTitle,
                content = draftContent,
                isExisting = editingId != null,
                onTitleChange = { draftTitle = it },
                onContentChange = { draftContent = it },
                onSave = {
                    onSaveNote(editingId, draftTitle, draftContent)
                    editorOpen = false
                },
                onDelete = {
                    editingId?.let(onDeleteNote)
                    editorOpen = false
                },
                onClose = {
                    if (draftTitle.isNotBlank() || draftContent.isNotBlank()) {
                        onSaveNote(editingId, draftTitle, draftContent)
                    }
                    editorOpen = false
                }
            )
        }
    }
}

@Composable
private fun ChecklistCard(
    items: List<ChecklistItem>,
    newTaskText: String,
    onNewTaskTextChange: (String) -> Unit,
    onSubmitTask: () -> Unit,
    onToggle: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClearCompleted: () -> Unit
) {
    val strings = LocalStrings.current
    val hasCompleted = items.any { it.checked }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.checklistTitle.uppercase(),
                color = MnmlColors.MutedWhite,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            if (hasCompleted) {
                Text(
                    text = strings.clearCompleted,
                    color = MnmlColors.SoftWhite,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onClearCompleted)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick inline add field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF23212A))
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (newTaskText.isEmpty()) {
                    Text(
                        text = strings.addTaskHint,
                        color = MnmlColors.MutedWhite,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = newTaskText,
                    onValueChange = onNewTaskTextChange,
                    singleLine = true,
                    cursorBrush = SolidColor(MnmlColors.PureWhite),
                    textStyle = TextStyle(color = MnmlColors.PureWhite, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmitTask() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            IconButton(
                onClick = onSubmitTask,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = strings.addTaskHint,
                    tint = if (newTaskText.isNotBlank()) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (items.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            val ordered = remember(items) {
                items.sortedWith(compareBy<ChecklistItem> { it.checked }.thenByDescending { it.createdAt })
            }
            ordered.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggle(item.id) }
                        .padding(vertical = 7.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (item.checked) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (item.checked) MnmlColors.BatteryGood else MnmlColors.SoftWhite,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = item.text,
                        modifier = Modifier.weight(1f),
                        color = if (item.checked) MnmlColors.MutedWhite else MnmlColors.PureWhite,
                        fontSize = 14.5.sp,
                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                    )
                    IconButton(
                        onClick = { onDelete(item.id) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.delete,
                            tint = MnmlColors.MutedWhite,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: LocalNote,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = note.title.ifBlank { note.content.lineSequence().firstOrNull().orEmpty() },
                color = MnmlColors.PureWhite,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = strings.pinToHome,
                        tint = if (note.pinnedToHome) MnmlColors.PureWhite else MnmlColors.MutedWhite.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.delete,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (note.content.isNotBlank() && note.title.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = note.content,
                color = MnmlColors.SoftWhite,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NoteEditorOverlay(
    title: String,
    content: String,
    isExisting: Boolean,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFA0E0E13))
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.dismiss,
                    tint = MnmlColors.SoftWhite
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isExisting) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = strings.delete,
                            tint = MnmlColors.BatteryLow
                        )
                    }
                }
                Text(
                    text = strings.save,
                    color = Color(0xFF141418),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MnmlColors.PureWhite)
                        .clickable(onClick = onSave)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            if (title.isEmpty()) {
                Text(
                    text = strings.noteTitleHint,
                    color = MnmlColors.MutedWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                singleLine = true,
                cursorBrush = SolidColor(MnmlColors.PureWhite),
                textStyle = TextStyle(
                    color = MnmlColors.PureWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = Color(0x1FFFFFFF))
        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (content.isEmpty()) {
                Text(
                    text = strings.noteBodyHint,
                    color = MnmlColors.MutedWhite,
                    fontSize = 15.5.sp,
                    lineHeight = 22.sp
                )
            }
            BasicTextField(
                value = content,
                onValueChange = onContentChange,
                cursorBrush = SolidColor(MnmlColors.PureWhite),
                textStyle = TextStyle(
                    color = MnmlColors.PureWhite,
                    fontSize = 15.5.sp,
                    lineHeight = 22.sp
                ),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
