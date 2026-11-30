package com.mnml.launcher.data.notes

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.notesDataStore: DataStore<Preferences> by preferencesDataStore(name = "mnml_notes_store")

/**
 * Pure JSON serializer/deserializer for local checklist items and notes.
 */
object NotesCodec {
    fun encodeChecklist(items: List<ChecklistItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("checked", item.checked)
                    put("createdAt", item.createdAt)
                }
            )
        }
        return arr.toString()
    }

    fun decodeChecklist(raw: String?): List<ChecklistItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    if (id.isBlank()) continue
                    val text = obj.optString("text", "")
                    if (text.isBlank()) continue
                    add(
                        ChecklistItem(
                            id = id,
                            text = text,
                            checked = obj.optBoolean("checked", false),
                            createdAt = obj.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeNotes(notes: List<LocalNote>): String {
        val arr = JSONArray()
        notes.forEach { note ->
            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("content", note.content)
                    put("updatedAt", note.updatedAt)
                    put("pinnedToHome", note.pinnedToHome)
                }
            )
        }
        return arr.toString()
    }

    fun decodeNotes(raw: String?): List<LocalNote> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    if (id.isBlank()) continue
                    add(
                        LocalNote(
                            id = id,
                            title = obj.optString("title", ""),
                            content = obj.optString("content", ""),
                            updatedAt = obj.optLong("updatedAt", 0L),
                            pinnedToHome = obj.optBoolean("pinnedToHome", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

class NotesRepository(private val context: Context) {

    private object Keys {
        val CHECKLIST_JSON = stringPreferencesKey("checklist_json")
        val NOTES_JSON = stringPreferencesKey("notes_json")
    }

    val snapshotFlow: Flow<NotesSnapshot> = context.notesDataStore.data.map { prefs ->
        NotesSnapshot(
            checklist = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]),
            notes = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON])
        )
    }

    suspend fun addChecklistItem(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]).toMutableList()
            current.add(
                0,
                ChecklistItem(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                    checked = false,
                    createdAt = System.currentTimeMillis()
                )
            )
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
        }
    }

    suspend fun toggleChecklistItem(id: String) {
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]).map { item ->
                if (item.id == id) item.copy(checked = !item.checked) else item
            }
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
        }
    }

    suspend fun updateChecklistItemText(id: String, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]).map { item ->
                if (item.id == id) item.copy(text = trimmed) else item
            }
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
        }
    }

    suspend fun reorderChecklist(fromId: String, toId: String) {
        if (fromId == toId) return
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]).toMutableList()
            val fromIdx = current.indexOfFirst { it.id == fromId }
            val toIdx = current.indexOfFirst { it.id == toId }
            if (fromIdx == -1 || toIdx == -1 || fromIdx == toIdx) return@edit
            val moved = current.removeAt(fromIdx)
            current.add(toIdx, moved)
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
        }
    }

    suspend fun deleteChecklistItem(id: String) {
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON])
                .filterNot { it.id == id }
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
        }
    }

    suspend fun clearCompletedChecklist() {
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON])
                .filterNot { it.checked }
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
        }
    }

    suspend fun createEmptyNote(id: String = UUID.randomUUID().toString()): String {
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON]).toMutableList()
            current.add(
                LocalNote(
                    id = id,
                    title = "",
                    content = "",
                    updatedAt = now,
                    pinnedToHome = false
                )
            )
            prefs[Keys.NOTES_JSON] = NotesCodec.encodeNotes(current)
        }
        return id
    }

    suspend fun saveNote(id: String?, title: String, content: String, pinnedToHome: Boolean = false) {
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON]).toMutableList()
            val existingIdx = if (id != null) current.indexOfFirst { it.id == id } else -1
            if (existingIdx >= 0) {
                val existing = current[existingIdx]
                current[existingIdx] = existing.copy(
                    title = title,
                    content = content,
                    updatedAt = now,
                    pinnedToHome = pinnedToHome
                )
            } else {
                if (title.isBlank() && content.isBlank()) return@edit
                current.add(
                    LocalNote(
                        id = id ?: UUID.randomUUID().toString(),
                        title = title,
                        content = content,
                        updatedAt = now,
                        pinnedToHome = pinnedToHome
                    )
                )
            }
            prefs[Keys.NOTES_JSON] = NotesCodec.encodeNotes(current)
        }
    }

    suspend fun toggleNotePinned(id: String) {
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON]).map { note ->
                if (note.id == id) note.copy(pinnedToHome = !note.pinnedToHome) else note
            }
            prefs[Keys.NOTES_JSON] = NotesCodec.encodeNotes(current)
        }
    }

    suspend fun deleteNote(id: String) {
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON])
                .filterNot { it.id == id }
            prefs[Keys.NOTES_JSON] = NotesCodec.encodeNotes(current)
        }
    }
}
