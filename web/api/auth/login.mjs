import { kvGetJson } from "../_lib/storage.mjs";
import {
  buildSessionCookie,
  handleApiError,
  issueSession,
  normalizeUsername,
  readJsonBody,
  sendJson,
  userKey,
  verifyPassword
} from "../_lib/auth.mjs";

export default async function handler(req, res) {
  if (req.method !== "POST") {
    return sendJson(res, 405, { ok: false, error: "Method not allowed" });
  }

  try {
    const body = await readJsonBody(req);
    const username = normalizeUsername(body?.username);
    const password = typeof body?.password === "string" ? body.password : "";

    if (!username || !password) {
      return sendJson(res, 400, {
        ok: false,
        error: "Username and password are required.",
        code: "MISSING_CREDENTIALS"
      });
    }

    const user = await kvGetJson(userKey(username));
    if (!user || !verifyPassword(password, user.salt, user.hash)) {
      return sendJson(res, 401, {
        ok: false,
        error: "Invalid username or password.",
        code: "WRONG_CREDENTIALS"
      });
    }

    const token = await issueSession(username);
    return sendJson(
      res,
      200,
      { ok: true, username, token },
      { "Set-Cookie": buildSessionCookie(token, req) }
    );
  } catch (err) {
    return handleApiError(res, err);
  }
}
