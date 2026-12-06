package com.mnml.launcher

import com.mnml.launcher.data.notes.ChecklistItem
import com.mnml.launcher.data.notes.LocalNote
import com.mnml.launcher.data.notes.NotesCodec
import com.mnml.launcher.data.notes.NotesSnapshot
import com.mnml.launcher.data.notes.NotesSyncClient
import com.mnml.launcher.data.notes.NotesSyncMerger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesSyncMergerTest {

    @Test
    fun mergeResolvesConflictsWithLastWriteWinsAndRespectsTombstones() {
        val local = NotesSnapshot(
            checklist = listOf(
                ChecklistItem(id = "c1", text = "Phone milk", checked = false, createdAt = 100L, updatedAt = 100L),
                ChecklistItem(id = "c2", text = "Delete me on PC", checked = false, createdAt = 90L, updatedAt = 90L),
                ChecklistItem(id = "c3", text = "Added offline on phone", checked = false, createdAt = 400L, updatedAt = 400L)
            ),
            notes = listOf(
                LocalNote(id = "n1", title = "", content = "Phone v1", updatedAt = 200L)
            ),
            deletedIds = emptyMap()
        )

        val remote = NotesSnapshot(
            checklist = listOf(
                ChecklistItem(id = "c1", text = "Oat milk (PC)", checked = true, createdAt = 100L, updatedAt = 300L),
                ChecklistItem(id = "c4", text = "Added on PC", checked = false, createdAt = 350L, updatedAt = 350L)
            ),
            notes = listOf(
                LocalNote(id = "n1", title = "", content = "Edited on PC v2", updatedAt = 500L),
                LocalNote(id = "n2", title = "", content = "New PC note", updatedAt = 510L)
            ),
            deletedIds = mapOf("c2" to 320L)
        )

        val merged = NotesSyncMerger.merge(local = local, remote = remote, nowMillis = 600L)

        assertEquals(3, merged.checklist.size)
        val c1 = merged.checklist.first { it.id == "c1" }
        assertEquals("Oat milk (PC)", c1.text)
        assertTrue(c1.checked)
        assertTrue(merged.checklist.none { it.id == "c2" })
        assertTrue(merged.checklist.any { it.id == "c3" })
        assertTrue(merged.checklist.any { it.id == "c4" })

        assertEquals(2, merged.notes.size)
        assertEquals("Edited on PC v2", merged.notes.first { it.id == "n1" }.content)
        assertEquals("New PC note", merged.notes.first { it.id == "n2" }.content)
        assertEquals(320L, merged.deletedIds["c2"])
    }

    @Test
    fun codecRemainsBackwardsCompatibleWhenUpdatedAtIsMissing() {
        val legacyJson = """[{"id":"old1","text":"Legacy task","checked":true,"createdAt":12345}]"""
        val decoded = NotesCodec.decodeChecklist(legacyJson)
        assertEquals(1, decoded.size)
        assertEquals(12345L, decoded[0].createdAt)
        assertEquals(12345L, decoded[0].updatedAt)
    }

    @Test
    fun normalizeServerUrlAddsHttpsAndStripsTrailingSlash() {
        assertEquals(
            "https://mnml-notes.vercel.app",
            NotesSyncClient.normalizeServerUrl("  mnml-notes.vercel.app/ ")
        )
        assertEquals(
            "http://127.0.0.1:3000",
            NotesSyncClient.normalizeServerUrl("http://127.0.0.1:3000/")
        )
    }
}
