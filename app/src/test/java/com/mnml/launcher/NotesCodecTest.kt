package com.mnml.launcher

import com.mnml.launcher.data.notes.ChecklistItem
import com.mnml.launcher.data.notes.LocalNote
import com.mnml.launcher.data.notes.NotesCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class NotesCodecTest {

    @Test
    fun checklistAndNotesRoundTripThroughJson() {
        val tasks = listOf(
            ChecklistItem(id = "t1", text = "Buy coffee", checked = false, createdAt = 100L),
            ChecklistItem(id = "t2", text = "Charge Steam Deck", checked = true, createdAt = 200L)
        )
        assertEquals(tasks, NotesCodec.decodeChecklist(NotesCodec.encodeChecklist(tasks)))

        val notes = listOf(
            LocalNote(
                id = "n1",
                title = "Ideas",
                content = "Line 1\nLine 2",
                updatedAt = 300L,
                pinnedToHome = true
            )
        )
        assertEquals(notes, NotesCodec.decodeNotes(NotesCodec.encodeNotes(notes)))
    }
}
