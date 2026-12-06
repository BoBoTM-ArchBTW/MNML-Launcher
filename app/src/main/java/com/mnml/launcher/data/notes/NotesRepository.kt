package com.mnml.launcher.data.notes

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.notesDataStore: DataStore<Preferences> by preferencesDataStore(name = "mnml_notes_store")

/**
 * Pure JSON serializer/deserializer for local & synced checklist items, notes, and tombstones.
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
                    put("updatedAt", item.updatedAt)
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
                    val createdAt = obj.optLong("createdAt", 0L)
                    val updatedAt = obj.optLong("updatedAt", createdAt).coerceAtLeast(createdAt)
                    add(
                        ChecklistItem(
                            id = id,
                            text = text,
                            checked = obj.optBoolean("checked", false),
                            createdAt = createdAt,
                            updatedAt = updatedAt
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

    fun encodeDeletedIds(deletedIds: Map<String, Long>): String {
        val obj = JSONObject()
        deletedIds.forEach { (id, ts) ->
            if (id.isNotBlank() && ts > 0L) {
                obj.put(id, ts)
            }
        }
        return obj.toString()
    }

    fun decodeDeletedIds(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val ts = obj.optLong(id, 0L)
                if (id.isNotBlank() && ts > 0L) {
                    result[id] = ts
                }
            }
            result
        }.getOrDefault(emptyMap())
    }
}

class NotesRepository(private val context: Context) {

    private object Keys {
        val CHECKLIST_JSON = stringPreferencesKey("checklist_json")
        val NOTES_JSON = stringPreferencesKey("notes_json")
        val DELETED_IDS_JSON = stringPreferencesKey("deleted_ids_json")
        val SYNC_SERVER_URL = stringPreferencesKey("sync_server_url")
        val SYNC_USERNAME = stringPreferencesKey("sync_username")
        val SYNC_TOKEN = stringPreferencesKey("sync_token")
        val SYNC_LAST_AT = longPreferencesKey("sync_last_at")
    }

    val snapshotFlow: Flow<NotesSnapshot> = context.notesDataStore.data.map { prefs ->
        NotesSnapshot(
            checklist = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]),
            notes = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON]),
            deletedIds = NotesCodec.decodeDeletedIds(prefs[Keys.DELETED_IDS_JSON])
        )
    }

    val syncConfigFlow: Flow<NotesSyncConfig> = context.notesDataStore.data.map { prefs ->
        NotesSyncConfig(
            serverUrl = prefs[Keys.SYNC_SERVER_URL].orEmpty(),
            username = prefs[Keys.SYNC_USERNAME].orEmpty(),
            token = prefs[Keys.SYNC_TOKEN].orEmpty(),
            lastSyncedAt = prefs[Keys.SYNC_LAST_AT] ?: 0L
        )
    }

    suspend fun getCurrentSnapshot(): NotesSnapshot = snapshotFlow.first()

    suspend fun getCurrentSyncConfig(): NotesSyncConfig = syncConfigFlow.first()

    suspend fun saveSyncSession(serverUrl: String, username: String, token: String) {
        context.notesDataStore.edit { prefs ->
            prefs[Keys.SYNC_SERVER_URL] = serverUrl
            prefs[Keys.SYNC_USERNAME] = username
            prefs[Keys.SYNC_TOKEN] = token
        }
    }

    suspend fun updateLastSyncedAt(timestampMs: Long) {
        context.notesDataStore.edit { prefs ->
            prefs[Keys.SYNC_LAST_AT] = timestampMs
        }
    }

    suspend fun clearSyncSession(keepServerUrl: Boolean = true) {
        context.notesDataStore.edit { prefs ->
            if (!keepServerUrl) {
                prefs.remove(Keys.SYNC_SERVER_URL)
            }
            prefs.remove(Keys.SYNC_USERNAME)
            prefs.remove(Keys.SYNC_TOKEN)
            prefs.remove(Keys.SYNC_LAST_AT)
        }
    }

    /**
     * Atomically merges an incoming remote snapshot into local storage without overwriting
     * any concurrent edits made while the network request was in flight.
     */
    suspend fun mergeRemoteSnapshot(remote: NotesSnapshot, syncedAt: Long) {
        context.notesDataStore.edit { prefs ->
            val local = NotesSnapshot(
                checklist = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]),
                notes = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON]),
                deletedIds = NotesCodec.decodeDeletedIds(prefs[Keys.DELETED_IDS_JSON])
            )
            val merged = NotesSyncMerger.merge(local = local, remote = remote)
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(merged.checklist)
            prefs[Keys.NOTES_JSON] = NotesCodec.encodeNotes(merged.notes)
            prefs[Keys.DELETED_IDS_JSON] = NotesCodec.encodeDeletedIds(merged.deletedIds)
            prefs[Keys.SYNC_LAST_AT] = syncedAt
        }
    }

    suspend fun addChecklistItem(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]).toMutableList()
            current.add(
                0,
                ChecklistItem(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                    checked = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
        }
    }

    suspend fun toggleChecklistItem(id: String) {
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]).map { item ->
                if (item.id == id) item.copy(checked = !item.checked, updatedAt = now) else item
            }
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
        }
    }

    suspend fun updateChecklistItemText(id: String, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON]).map { item ->
                if (item.id == id) item.copy(text = trimmed, updatedAt = now) else item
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
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON])
                .filterNot { it.id == id }
            val deleted = NotesCodec.decodeDeletedIds(prefs[Keys.DELETED_IDS_JSON]).toMutableMap()
            deleted[id] = now
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(current)
            prefs[Keys.DELETED_IDS_JSON] = NotesCodec.encodeDeletedIds(deleted)
        }
    }

    suspend fun clearCompletedChecklist() {
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val existing = NotesCodec.decodeChecklist(prefs[Keys.CHECKLIST_JSON])
            val deleted = NotesCodec.decodeDeletedIds(prefs[Keys.DELETED_IDS_JSON]).toMutableMap()
            existing.filter { it.checked }.forEach { deleted[it.id] = now }
            val remaining = existing.filterNot { it.checked }
            prefs[Keys.CHECKLIST_JSON] = NotesCodec.encodeChecklist(remaining)
            prefs[Keys.DELETED_IDS_JSON] = NotesCodec.encodeDeletedIds(deleted)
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
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON]).map { note ->
                if (note.id == id) note.copy(pinnedToHome = !note.pinnedToHome, updatedAt = now) else note
            }
            prefs[Keys.NOTES_JSON] = NotesCodec.encodeNotes(current)
        }
    }

    suspend fun deleteNote(id: String) {
        val now = System.currentTimeMillis()
        context.notesDataStore.edit { prefs ->
            val current = NotesCodec.decodeNotes(prefs[Keys.NOTES_JSON])
                .filterNot { it.id == id }
            val deleted = NotesCodec.decodeDeletedIds(prefs[Keys.DELETED_IDS_JSON]).toMutableMap()
            deleted[id] = now
            prefs[Keys.NOTES_JSON] = NotesCodec.encodeNotes(current)
            prefs[Keys.DELETED_IDS_JSON] = NotesCodec.encodeDeletedIds(deleted)
        }
    }
}
