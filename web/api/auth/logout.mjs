import { kvDelete } from "../_lib/storage.mjs";
import {
  authenticateRequest,
  buildSessionCookie,
  handleApiError,
  sendJson,
  tokenKey
} from "../_lib/auth.mjs";

export default async function handler(req, res) {
  if (req.method !== "POST") {
    return sendJson(res, 405, { ok: false, error: "Method not allowed" });
  }

  try {
    const auth = await authenticateRequest(req);
    if (auth) {
      await kvDelete(tokenKey(auth.tokenHash));
    }
    return sendJson(
      res,
      200,
      { ok: true },
      { "Set-Cookie": buildSessionCookie("", req, 0) }
    );
  } catch (err) {
    return handleApiError(res, err);
  }
}
