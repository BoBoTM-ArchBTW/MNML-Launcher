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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mnml.launcher.data.notes.ChecklistItem
import com.mnml.launcher.data.notes.LocalNote
import com.mnml.launcher.data.notes.NotesSnapshot
import com.mnml.launcher.data.notes.NotesSyncUiState
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.rememberMnmlWindowLayout
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Page 2 (swipe left from Home): Local offline Checklist (unchanged, content-sized)
 * & title-less inline Quick Notes rectangles that scroll cleanly to the top when focused.
 * Adapts to a 2-column split on landscape tablets (Checklist left, Quick Notes right).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesPanelScreen(
    notesSnapshot: NotesSnapshot,
    syncState: NotesSyncUiState,
    isActivePage: Boolean,
    editingNoteIdRequest: String?,
    onConsumeEditRequest: () -> Unit,
    onNotesPageOpened: () -> Unit,
    onClearSyncError: () -> Unit,
    onRegisterSync: (username: String, password: String) -> Unit,
    onLoginSync: (username: String, password: String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSyncWeb: () -> Unit,
    onLogoutSync: () -> Unit,
    onAddChecklistItem: (String) -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onUpdateChecklistItemText: (id: String, newText: String) -> Unit,
    onReorderChecklist: (fromId: String, toId: String) -> Unit,
    onDeleteChecklistItem: (String) -> Unit,
    onClearCompletedChecklist: () -> Unit,
    onCreateEmptyNote: () -> String,
    onSaveNote: (id: String?, title: String, content: String, pinnedToHome: Boolean) -> Unit,
    onTogglePinNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val layout = rememberMnmlWindowLayout()
    val listState = rememberLazyListState()
    var newTaskText by remember { mutableStateOf("") }
    var starterId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var focusNoteId by remember { mutableStateOf<String?>(null) }
    var activeFocusedNoteId by remember { mutableStateOf<String?>(null) }
    var showSyncDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isActivePage) {
        if (isActivePage) {
            onNotesPageOpened()
        }
    }

    // Always display at least one inline editable note rectangle so the user can type immediately
    val displayNotes = remember(notesSnapshot.notes, starterId) {
        if (notesSnapshot.notes.isEmpty()) {
            listOf(
                LocalNote(
                    id = starterId,
                    title = "",
                    content = "",
                    updatedAt = 0L,
                    pinnedToHome = false
                )
            )
        } else {
            notesSnapshot.notes
        }
    }

    val firstNoteHasContent = notesSnapshot.notes.firstOrNull()
        ?.let { it.title.isNotBlank() || it.content.isNotBlank() }
        ?: false

    LaunchedEffect(editingNoteIdRequest, displayNotes) {
        val reqId = editingNoteIdRequest ?: return@LaunchedEffect
        val idx = displayNotes.indexOfFirst { it.id == reqId }
        if (idx >= 0) {
            focusNoteId = reqId
            activeFocusedNoteId = reqId
        }
        onConsumeEditRequest()
    }

    // Smoothly scroll the focused note rectangle right to the top when keyboard opens
    LaunchedEffect(activeFocusedNoteId, displayNotes.size, layout.isExpandedLandscape) {
        val targetId = activeFocusedNoteId ?: return@LaunchedEffect
        val idx = displayNotes.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            delay(130L)
            val targetIndex = if (layout.isExpandedLandscape) idx else 2 + idx
            listState.animateScrollToItem(index = targetIndex, scrollOffset = 0)
        }
    }

    val addOrFocusNewNote: () -> Unit = {
        if (firstNoteHasContent) {
            val createdId = onCreateEmptyNote()
            focusNoteId = createdId
            activeFocusedNoteId = createdId
        } else {
            val targetId = displayNotes.firstOrNull()?.id ?: starterId
            focusNoteId = targetId
            activeFocusedNoteId = targetId
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (layout.isExpandedLandscape) 1120.dp else 680.dp)
                .fillMaxSize()
                .padding(horizontal = if (layout.isExpandedLandscape) 24.dp else 18.dp)
        ) {
            // Centered "Notes" / "Poznámky" title with subtle Cloud Sync button on the right
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 12.dp)
            ) {
                Text(
                    text = strings.notesTitle,
                    color = MnmlColors.PureWhite,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )

                val syncIcon = when {
                    syncState.isSyncing -> Icons.Rounded.CloudSync
                    syncState.isLoggedIn && !syncState.syncError.isNullOrBlank() -> Icons.Rounded.CloudOff
                    syncState.isLoggedIn -> Icons.Rounded.CloudDone
                    else -> Icons.Rounded.CloudQueue
                }
                val syncTint = when {
                    syncState.isLoggedIn && syncState.syncError.isNullOrBlank() -> MnmlColors.PureWhite
                    else -> MnmlColors.MutedWhite
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MnmlColors.FrostedCardStrong)
                        .border(
                            0.75.dp,
                            if (syncState.isLoggedIn) Color(0x44FFFFFF) else MnmlColors.SubtleBorder,
                            RoundedCornerShape(11.dp)
                        )
                        .clickable { showSyncDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = syncIcon,
                        contentDescription = if (strings.isCzech) "Cloud synchronizace" else "Cloud sync",
                        tint = syncTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (layout.isExpandedLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Left column: Checklist
                    Column(
                        modifier = Modifier
                            .weight(0.43f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 36.dp)
                    ) {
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

                    // Right column: Quick Notes
                    Column(
                        modifier = Modifier
                            .weight(0.57f)
                            .fillMaxHeight()
                    ) {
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

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MnmlColors.FrostedCardStrong)
                                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(10.dp))
                                    .clickable(onClick = addOrFocusNewNote),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = strings.newNote,
                                    tint = MnmlColors.PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                bottom = if (activeFocusedNoteId != null) 260.dp else 44.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(items = displayNotes, key = { "note_${it.id}" }) { note ->
                                val isPersisted = notesSnapshot.notes.any { it.id == note.id }
                                InlineNoteCard(
                                    note = note,
                                    canDelete = isPersisted && (notesSnapshot.notes.size > 1 || note.title.isNotBlank() || note.content.isNotBlank()),
                                    requestFocus = focusNoteId == note.id,
                                    onFocusConsumed = {
                                        if (focusNoteId == note.id) focusNoteId = null
                                    },
                                    onFocusChanged = { focused ->
                                        if (focused) {
                                            activeFocusedNoteId = note.id
                                        } else if (activeFocusedNoteId == note.id) {
                                            activeFocusedNoteId = null
                                        }
                                    },
                                    onSave = { content ->
                                        onSaveNote(note.id, "", content, false)
                                    },
                                    onDelete = {
                                        if (activeFocusedNoteId == note.id) activeFocusedNoteId = null
                                        onDeleteNote(note.id)
                                        if (notesSnapshot.notes.size <= 1) {
                                            starterId = UUID.randomUUID().toString()
                                        }
                                    },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        bottom = if (activeFocusedNoteId != null) 340.dp else 44.dp
                    ),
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

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MnmlColors.FrostedCardStrong)
                                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(10.dp))
                                    .clickable(onClick = addOrFocusNewNote),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = strings.newNote,
                                    tint = MnmlColors.PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    items(items = displayNotes, key = { "note_${it.id}" }) { note ->
                        val isPersisted = notesSnapshot.notes.any { it.id == note.id }
                        InlineNoteCard(
                            note = note,
                            canDelete = isPersisted && (notesSnapshot.notes.size > 1 || note.title.isNotBlank() || note.content.isNotBlank()),
                            requestFocus = focusNoteId == note.id,
                            onFocusConsumed = {
                                if (focusNoteId == note.id) focusNoteId = null
                            },
                            onFocusChanged = { focused ->
                                if (focused) {
                                    activeFocusedNoteId = note.id
                                } else if (activeFocusedNoteId == note.id) {
                                    activeFocusedNoteId = null
                                }
                            },
                            onSave = { content ->
                                onSaveNote(note.id, "", content, false)
                            },
                            onDelete = {
                                if (activeFocusedNoteId == note.id) activeFocusedNoteId = null
                                onDeleteNote(note.id)
                                if (notesSnapshot.notes.size <= 1) {
                                    starterId = UUID.randomUUID().toString()
                                }
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }

        if (showSyncDialog) {
            NotesSyncDialog(
                syncState = syncState,
                onDismiss = { showSyncDialog = false },
                onClearError = onClearSyncError,
                onRegister = onRegisterSync,
                onLogin = onLoginSync,
                onSyncNow = onSyncNow,
                onOpenWeb = onOpenSyncWeb,
                onLogout = onLogoutSync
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
private fun InlineNoteCard(
    note: LocalNote,
    canDelete: Boolean,
    requestFocus: Boolean,
    onFocusConsumed: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onSave: (content: String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val bodyFocusRequester = remember { FocusRequester() }
    val latestBody = remember(note.title, note.content) {
        listOf(note.title.trim(), note.content).filter { it.isNotBlank() }.joinToString("\n")
    }
    var draftContent by remember(note.id) { mutableStateOf(latestBody) }
    var isFocused by remember(note.id) { mutableStateOf(false) }

    LaunchedEffect(latestBody, isFocused) {
        if (!isFocused && draftContent != latestBody) {
            draftContent = latestBody
        }
    }

    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            runCatching { bodyFocusRequester.requestFocus() }
            onFocusConsumed()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (draftContent.isEmpty()) {
                    Text(
                        text = strings.emptyNotesHint,
                        color = MnmlColors.MutedWhite,
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp
                    )
                }
                BasicTextField(
                    value = draftContent,
                    onValueChange = { updated ->
                        draftContent = updated
                        onSave(updated)
                    },
                    minLines = 2,
                    cursorBrush = SolidColor(MnmlColors.PureWhite),
                    textStyle = androidx.compose.material3.LocalTextStyle.current.copy(
                        color = MnmlColors.PureWhite,
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(bodyFocusRequester)
                        .onFocusChanged { state ->
                            isFocused = state.isFocused
                            onFocusChanged(state.isFocused)
                        }
                )
            }

            if (canDelete) {
                Spacer(modifier = Modifier.width(8.dp))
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
    }
}


