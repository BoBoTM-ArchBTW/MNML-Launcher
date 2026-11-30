package com.mnml.launcher.ui.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mnml.launcher.data.notes.ChecklistItem
import com.mnml.launcher.data.notes.LocalNote
import com.mnml.launcher.data.notes.NotesSnapshot
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlin.math.roundToInt

/**
 * Page 2 (swipe left from Home): Local offline Checklist (tap text to edit, drag handle to reorder)
 * & Freeform Notes panel (pin any individual note onto the Home screen).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesPanelScreen(
    notesSnapshot: NotesSnapshot,
    editingNoteIdRequest: String?,
    onConsumeEditRequest: () -> Unit,
    onAddChecklistItem: (String) -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onUpdateChecklistItemText: (id: String, newText: String) -> Unit,
    onReorderChecklist: (fromId: String, toId: String) -> Unit,
    onDeleteChecklistItem: (String) -> Unit,
    onClearCompletedChecklist: () -> Unit,
    onSaveNote: (id: String?, title: String, content: String, pinnedToHome: Boolean) -> Unit,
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
    var draftPinned by remember { mutableStateOf(false) }

    LaunchedEffect(editingNoteIdRequest, notesSnapshot.notes) {
        val reqId = editingNoteIdRequest ?: return@LaunchedEffect
        val target = notesSnapshot.notes.firstOrNull { it.id == reqId }
        if (target != null) {
            editingId = target.id
            draftTitle = target.title
            draftContent = target.content
            draftPinned = target.pinnedToHome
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

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MnmlColors.FrostedCard)
                        .clickable {
                            editingId = null
                            draftTitle = ""
                            draftContent = ""
                            draftPinned = false
                            editorOpen = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.newNote,
                        tint = MnmlColors.PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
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
                        onUpdateText = onUpdateChecklistItemText,
                        onReorder = onReorderChecklist,
                        onDelete = onDeleteChecklistItem,
                        onClearCompleted = onClearCompletedChecklist
                    )
                }

                item(key = "notes_section_header") {
                    Text(
                        text = strings.freeNotesTitle.uppercase(),
                        color = MnmlColors.MutedWhite,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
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
                                    draftPinned = false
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
                                draftPinned = note.pinnedToHome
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

        AnimatedVisibility(
            visible = editorOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            NoteEditorOverlay(
                title = draftTitle,
                content = draftContent,
                pinnedToHome = draftPinned,
                isExisting = editingId != null,
                onTitleChange = { draftTitle = it },
                onContentChange = { draftContent = it },
                onTogglePinned = { draftPinned = !draftPinned },
                onSave = {
                    onSaveNote(editingId, draftTitle, draftContent, draftPinned)
                    editorOpen = false
                },
                onDelete = {
                    editingId?.let(onDeleteNote)
                    editorOpen = false
                },
                onClose = {
                    if (draftTitle.isNotBlank() || draftContent.isNotBlank()) {
                        onSaveNote(editingId, draftTitle, draftContent, draftPinned)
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
    onUpdateText: (String, String) -> Unit,
    onReorder: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onClearCompleted: () -> Unit
) {
    val strings = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val hasCompleted = items.any { it.checked }

    var editingItemId by remember { mutableStateOf<String?>(null) }
    var editingDraft by remember { mutableStateOf("") }

    var draggingItemId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(110f) }
    val latestItems by rememberUpdatedState(items)
    val latestOnReorder by rememberUpdatedState(onReorder)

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
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSubmitTask),
                contentAlignment = Alignment.Center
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
            items.forEach { item ->
                key(item.id) {
                    val isDragging = draggingItemId == item.id
                    val isEditing = editingItemId == item.id

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 10f else 0f)
                            .onSizeChanged { if (it.height > 0) rowHeightPx = it.height.toFloat() }
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDragging) Color(0xFF2B2935) else Color.Transparent)
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Tap circle icon to toggle check
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggle(item.id) },
                            contentAlignment = Alignment.Center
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
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Tap text to edit inline
                        if (isEditing) {
                            val focusRequester = remember { FocusRequester() }
                            LaunchedEffect(item.id) { focusRequester.requestFocus() }

                            BasicTextField(
                                value = editingDraft,
                                onValueChange = { editingDraft = it },
                                singleLine = true,
                                cursorBrush = SolidColor(MnmlColors.PureWhite),
                                textStyle = TextStyle(color = MnmlColors.PureWhite, fontSize = 14.5.sp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        onUpdateText(item.id, editingDraft)
                                        editingItemId = null
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF262430))
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .focusRequester(focusRequester)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onUpdateText(item.id, editingDraft)
                                        editingItemId = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = strings.save,
                                    tint = MnmlColors.BatteryGood,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        } else {
                            Text(
                                text = item.text,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        editingItemId = item.id
                                        editingDraft = item.text
                                    }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                color = if (item.checked) MnmlColors.MutedWhite else MnmlColors.PureWhite,
                                fontSize = 14.5.sp,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }

                        // Drag-and-drop handle right beside Delete
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .pointerInput(item.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingItemId = item.id
                                            dragOffsetY = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragEnd = {
                                            draggingItemId = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingItemId = null
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val step = rowHeightPx.coerceAtLeast(40f)
                                            val shift = (dragOffsetY / step).roundToInt()
                                            if (shift != 0) {
                                                val list = latestItems
                                                val curIdx = list.indexOfFirst { it.id == item.id }
                                                if (curIdx != -1) {
                                                    val targetIdx = (curIdx + shift).coerceIn(0, list.lastIndex)
                                                    if (targetIdx != curIdx) {
                                                        latestOnReorder(item.id, list[targetIdx].id)
                                                        dragOffsetY -= (targetIdx - curIdx) * step
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = strings.dragToReorderHint,
                                tint = if (isDragging) MnmlColors.PureWhite else MnmlColors.MutedWhite.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Delete button
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onDelete(item.id) },
                            contentAlignment = Alignment.Center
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
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (note.pinnedToHome) MnmlColors.PureWhite else Color(0x22FFFFFF))
                        .clickable(onClick = onTogglePin)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = strings.pinToHome,
                            tint = if (note.pinnedToHome) Color(0xFF141418) else MnmlColors.SoftWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        if (note.pinnedToHome) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.pinnedToHome,
                                color = Color(0xFF141418),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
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
            Spacer(modifier = Modifier.height(5.dp))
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
    pinnedToHome: Boolean,
    isExisting: Boolean,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onTogglePinned: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E13))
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
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (pinnedToHome) MnmlColors.PureWhite else Color(0xFF23212A))
                        .clickable(onClick = onTogglePinned)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = strings.pinToHome,
                        tint = if (pinnedToHome) Color(0xFF141418) else MnmlColors.SoftWhite,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (pinnedToHome) strings.pinnedToHome else strings.pinToHome,
                        color = if (pinnedToHome) Color(0xFF141418) else MnmlColors.SoftWhite,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (isExisting) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x33F87171))
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = strings.delete,
                            tint = MnmlColors.BatteryLow,
                            modifier = Modifier.size(18.dp)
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
