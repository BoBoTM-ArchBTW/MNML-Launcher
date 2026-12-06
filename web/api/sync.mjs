import { kvGetJson, kvSetJson } from "./_lib/storage.mjs";
import {
  authenticateRequest,
  handleApiError,
  notesKey,
  readJsonBody,
  sendJson
} from "./_lib/auth.mjs";
import { mergeSnapshots, sanitizeSnapshot } from "./_lib/merge.mjs";

export default async function handler(req, res) {
  if (req.method !== "GET" && req.method !== "POST") {
    return sendJson(res, 405, { ok: false, error: "Method not allowed" });
  }

  try {
    const auth = await authenticateRequest(req);
    if (!auth) {
      return sendJson(res, 401, {
        ok: false,
        error: "Authentication required.",
        code: "UNAUTHORIZED"
      });
    }

    const key = notesKey(auth.username);
    const existing = (await kvGetJson(key)) || {
      checklist: [],
      notes: [],
      deletedIds: {},
      revision: 0,
      syncedAt: 0
    };

    if (req.method === "GET") {
      const clean = sanitizeSnapshot(existing);
      return sendJson(res, 200, {
        ok: true,
        username: auth.username,
        checklist: clean.checklist,
        notes: clean.notes,
        deletedIds: clean.deletedIds,
        revision: Number(existing.revision) || 1,
        syncedAt: Number(existing.syncedAt) || Date.now()
      });
    }

    // POST /api/sync -> atomic two-way merge
    const incoming = await readJsonBody(req);
    const now = Date.now();
    const merged = mergeSnapshots(existing, incoming, now);
    const nextRevision = (Number(existing.revision) || 0) + 1;

    const stored = {
      checklist: merged.checklist,
      notes: merged.notes,
      deletedIds: merged.deletedIds,
      revision: nextRevision,
      syncedAt: now
    };
    await kvSetJson(key, stored);

    return sendJson(res, 200, {
      ok: true,
      username: auth.username,
      ...stored
    });
  } catch (err) {
    return handleApiError(res, err);
  }
}
