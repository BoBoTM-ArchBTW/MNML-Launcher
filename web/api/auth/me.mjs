import { authenticateRequest, handleApiError, sendJson } from "../_lib/auth.mjs";

export default async function handler(req, res) {
  if (req.method !== "GET") {
    return sendJson(res, 405, { ok: false, error: "Method not allowed" });
  }

  try {
    const auth = await authenticateRequest(req);
    if (!auth) {
      return sendJson(res, 200, { ok: true, authenticated: false });
    }
    return sendJson(res, 200, {
      ok: true,
      authenticated: true,
      username: auth.username
    });
  } catch (err) {
    return handleApiError(res, err);
  }
}
