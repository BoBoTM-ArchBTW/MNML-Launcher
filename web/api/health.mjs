import { getStorageMode } from "./_lib/storage.mjs";
import { sendJson } from "./_lib/auth.mjs";

export default async function handler(req, res) {
  if (req.method !== "GET" && req.method !== "HEAD") {
    return sendJson(res, 405, { ok: false, error: "Method not allowed" });
  }
  const storage = getStorageMode();
  return sendJson(res, storage === "unconfigured" ? 503 : 200, {
    ok: storage !== "unconfigured",
    app: "MNML Notes",
    storage,
    ...(storage === "unconfigured"
      ? {
          code: "STORAGE_NOT_CONFIGURED",
          error:
            "No database attached to Vercel yet. Add free Upstash Redis or Neon Postgres in Vercel Dashboard -> Storage."
        }
      : {})
  });
}
