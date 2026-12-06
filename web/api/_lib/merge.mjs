const TOMBSTONE_TTL_MS = 30 * 24 * 60 * 60 * 1000; // 30 days
const MAX_CHECKLIST_ITEMS = 500;
const MAX_NOTES = 300;

function toSafeLong(value, fallback = 0) {
  const n = Number(value);
  return Number.isFinite(n) && n >= 0 ? Math.floor(n) : fallback;
}

export function sanitizeChecklistItem(raw) {
  if (!raw || typeof raw !== "object") return null;
  const id = typeof raw.id === "string" ? raw.id.trim().slice(0, 128) : "";
  const text = typeof raw.text === "string" ? raw.text.trim().slice(0, 2000) : "";
  if (!id || !text) return null;
  const createdAt = toSafeLong(raw.createdAt, 0);
  const updatedAt = toSafeLong(raw.updatedAt, createdAt);
  return {
    id,
    text,
    checked: Boolean(raw.checked),
    createdAt,
    updatedAt: Math.max(updatedAt, createdAt)
  };
}

export function sanitizeNote(raw) {
  if (!raw || typeof raw !== "object") return null;
  const id = typeof raw.id === "string" ? raw.id.trim().slice(0, 128) : "";
  if (!id) return null;
  const title = typeof raw.title === "string" ? raw.title.slice(0, 500) : "";
  const content = typeof raw.content === "string" ? raw.content.slice(0, 50000) : "";
  const updatedAt = toSafeLong(raw.updatedAt, 0);
  return {
    id,
    title,
    content,
    updatedAt,
    pinnedToHome: false
  };
}

export function sanitizeDeletedIds(raw, now = Date.now()) {
  const result = {};
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return result;
  const cutoff = now - TOMBSTONE_TTL_MS;
  for (const [id, ts] of Object.entries(raw)) {
    const cleanId = String(id).trim().slice(0, 128);
    const cleanTs = toSafeLong(ts, 0);
    if (cleanId && cleanTs > 0 && cleanTs >= cutoff) {
      result[cleanId] = cleanTs;
    }
  }
  return result;
}

export function sanitizeSnapshot(raw, now = Date.now()) {
  const checklist = Array.isArray(raw?.checklist)
    ? raw.checklist.map(sanitizeChecklistItem).filter(Boolean).slice(0, MAX_CHECKLIST_ITEMS)
    : [];
  const notes = Array.isArray(raw?.notes)
    ? raw.notes.map(sanitizeNote).filter(Boolean).slice(0, MAX_NOTES)
    : [];
  const deletedIds = sanitizeDeletedIds(raw?.deletedIds, now);
  return {
    checklist,
    notes,
    deletedIds
  };
}

/**
 * Deterministic Last-Write-Wins two-way merge with tombstones.
 * Identical semantics to Android's NotesSyncMerger so phone and web always converge.
 */
export function mergeSnapshots(baseRaw, incomingRaw, now = Date.now()) {
  const base = sanitizeSnapshot(baseRaw, now);
  const incoming = sanitizeSnapshot(incomingRaw, now);

  // Merge tombstones: keep latest deletion timestamp per ID
  const mergedDeleted = { ...base.deletedIds };
  for (const [id, ts] of Object.entries(incoming.deletedIds)) {
    if (!mergedDeleted[id] || ts > mergedDeleted[id]) {
      mergedDeleted[id] = ts;
    }
  }

  // Merge checklist items
  const baseChecklistMap = new Map(base.checklist.map((item) => [item.id, item]));
  const incomingChecklistMap = new Map(incoming.checklist.map((item) => [item.id, item]));
  const allChecklistIds = new Set([...incomingChecklistMap.keys(), ...baseChecklistMap.keys()]);

  const winningChecklist = new Map();
  for (const id of allChecklistIds) {
    const a = baseChecklistMap.get(id);
    const b = incomingChecklistMap.get(id);
    let winner;
    if (a && b) {
      winner = b.updatedAt >= a.updatedAt ? b : a;
    } else {
      winner = b || a;
    }
    const deletedAt = mergedDeleted[id] || 0;
    if (deletedAt > winner.updatedAt) {
      continue;
    }
    winningChecklist.set(id, winner);
  }

  // Preserve incoming order first (reflects user's latest drag-reorder), then append base-only items
  const orderedChecklist = [];
  const addedChecklistIds = new Set();
  for (const item of incoming.checklist) {
    const w = winningChecklist.get(item.id);
    if (w && !addedChecklistIds.has(item.id)) {
      orderedChecklist.push(w);
      addedChecklistIds.add(item.id);
    }
  }
  const baseOnlyChecklist = [];
  for (const item of base.checklist) {
    const w = winningChecklist.get(item.id);
    if (w && !addedChecklistIds.has(item.id)) {
      baseOnlyChecklist.push(w);
      addedChecklistIds.add(item.id);
    }
  }
  orderedChecklist.push(...baseOnlyChecklist);

  // Merge notes
  const baseNotesMap = new Map(base.notes.map((n) => [n.id, n]));
  const incomingNotesMap = new Map(incoming.notes.map((n) => [n.id, n]));
  const allNoteIds = new Set([...incomingNotesMap.keys(), ...baseNotesMap.keys()]);

  const winningNotes = new Map();
  for (const id of allNoteIds) {
    const a = baseNotesMap.get(id);
    const b = incomingNotesMap.get(id);
    let winner;
    if (a && b) {
      winner = b.updatedAt >= a.updatedAt ? b : a;
    } else {
      winner = b || a;
    }
    const deletedAt = mergedDeleted[id] || 0;
    if (deletedAt > winner.updatedAt) {
      continue;
    }
    // Skip completely empty unsaved starter placeholders if other notes exist
    if (!winner.title.trim() && !winner.content.trim() && winner.updatedAt === 0) {
      continue;
    }
    winningNotes.set(id, winner);
  }

  // Preserve incoming order then append remote-only notes
  const orderedNotes = [];
  const addedNoteIds = new Set();
  for (const note of incoming.notes) {
    const w = winningNotes.get(note.id);
    if (w && !addedNoteIds.has(note.id)) {
      orderedNotes.push(w);
      addedNoteIds.add(note.id);
    }
  }
  for (const note of base.notes) {
    const w = winningNotes.get(note.id);
    if (w && !addedNoteIds.has(note.id)) {
      orderedNotes.push(w);
      addedNoteIds.add(note.id);
    }
  }

  return {
    checklist: orderedChecklist.slice(0, MAX_CHECKLIST_ITEMS),
    notes: orderedNotes.slice(0, MAX_NOTES),
    deletedIds: mergedDeleted
  };
}
