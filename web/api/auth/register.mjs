import { kvGetJson, kvSetJson } from "../_lib/storage.mjs";
import {
  buildSessionCookie,
  handleApiError,
  hashPassword,
  issueSession,
  notesKey,
  readJsonBody,
  sendJson,
  userKey,
  validateCredentials
} from "../_lib/auth.mjs";

export default async function handler(req, res) {
  if (req.method !== "POST") {
    return sendJson(res, 405, { ok: false, error: "Method not allowed" });
  }

  try {
    const body = await readJsonBody(req);
    const check = validateCredentials(body?.username, body?.password);
    if (check.error) {
      return sendJson(res, 400, { ok: false, error: check.error, code: "INVALID_CREDENTIALS" });
    }

    const { username, password } = check;
    const existing = await kvGetJson(userKey(username));
    if (existing) {
      return sendJson(res, 409, {
        ok: false,
        error: "Username is already taken.",
        code: "USERNAME_TAKEN"
      });
    }

    const { salt, hash } = hashPassword(password);
    const now = Date.now();
    await kvSetJson(userKey(username), {
      username,
      salt,
      hash,
      createdAt: now,
      tokenHashes: []
    });

    await kvSetJson(notesKey(username), {
      checklist: [],
      notes: [],
      deletedIds: {},
      revision: 1,
      syncedAt: now
    });

    const token = await issueSession(username);
    return sendJson(
      res,
      201,
      { ok: true, username, token },
      { "Set-Cookie": buildSessionCookie(token, req) }
    );
  } catch (err) {
    return handleApiError(res, err);
  }
}
