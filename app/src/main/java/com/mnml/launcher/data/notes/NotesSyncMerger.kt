package com.mnml.launcher.data.notes

/**
 * Deterministic Last-Write-Wins two-way merge with 30-day tombstones.
 * Matches web/api/_lib/merge.mjs so Android and Vercel web always converge cleanly.
 */
object NotesSyncMerger {
    private const val TOMBSTONE_TTL_MS = 30L * 24L * 60L * 60L * 1000L
    private const val MAX_CHECKLIST_ITEMS = 500
    private const val MAX_NOTES = 300

    fun merge(
        local: NotesSnapshot,
        remote: NotesSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): NotesSnapshot {
        val cutoff = nowMillis - TOMBSTONE_TTL_MS

        // Merge tombstones, keeping newest deletion timestamp and pruning expired entries
        val mergedDeleted = LinkedHashMap<String, Long>()
        (local.deletedIds.keys + remote.deletedIds.keys).forEach { id ->
            val ts = maxOf(local.deletedIds[id] ?: 0L, remote.deletedIds[id] ?: 0L)
            if (ts > 0L && ts >= cutoff) {
                mergedDeleted[id] = ts
            }
        }

        // Merge checklist items
        val localChecklistMap = local.checklist.associateBy { it.id }
        val remoteChecklistMap = remote.checklist.associateBy { it.id }
        val winningChecklist = LinkedHashMap<String, ChecklistItem>()
        for (id in (localChecklistMap.keys + remoteChecklistMap.keys)) {
            val a = localChecklistMap[id]
            val b = remoteChecklistMap[id]
            val winner = when {
                a != null && b != null -> if (b.updatedAt >= a.updatedAt) b else a
                else -> a ?: b ?: continue
            }
            val deletedAt = mergedDeleted[id] ?: 0L
            if (deletedAt > winner.updatedAt) continue
            winningChecklist[id] = winner
        }

        val orderedChecklist = ArrayList<ChecklistItem>(winningChecklist.size)
        val seenChecklist = HashSet<String>(winningChecklist.size)
        // Prefer remote ordering when remote snapshot arrived, then append local-only items
        for (item in remote.checklist) {
            val winner = winningChecklist[item.id]
            if (winner != null && seenChecklist.add(item.id)) {
                orderedChecklist.add(winner)
            }
        }
        for (item in local.checklist) {
            val winner = winningChecklist[item.id]
            if (winner != null && seenChecklist.add(item.id)) {
                orderedChecklist.add(winner)
            }
        }

        // Merge notes
        val localNotesMap = local.notes.associateBy { it.id }
        val remoteNotesMap = remote.notes.associateBy { it.id }
        val winningNotes = LinkedHashMap<String, LocalNote>()
        for (id in (localNotesMap.keys + remoteNotesMap.keys)) {
            val a = localNotesMap[id]
            val b = remoteNotesMap[id]
            val winner = when {
                a != null && b != null -> if (b.updatedAt >= a.updatedAt) b else a
                else -> a ?: b ?: continue
            }
            val deletedAt = mergedDeleted[id] ?: 0L
            if (deletedAt > winner.updatedAt) continue
            if (winner.title.isBlank() && winner.content.isBlank() && winner.updatedAt == 0L) continue
            winningNotes[id] = winner
        }

        val orderedNotes = ArrayList<LocalNote>(winningNotes.size)
        val seenNotes = HashSet<String>(winningNotes.size)
        for (note in remote.notes) {
            val winner = winningNotes[note.id]
            if (winner != null && seenNotes.add(note.id)) {
                orderedNotes.add(winner)
            }
        }
        for (note in local.notes) {
            val winner = winningNotes[note.id]
            if (winner != null && seenNotes.add(note.id)) {
                orderedNotes.add(winner)
            }
        }

        return NotesSnapshot(
            checklist = orderedChecklist.take(MAX_CHECKLIST_ITEMS),
            notes = orderedNotes.take(MAX_NOTES),
            deletedIds = mergedDeleted
        )
    }
}
