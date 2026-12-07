import http from "node:http";
import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

import healthHandler from "./api/health.mjs";
import latestReleaseHandler from "./api/latest-release.mjs";
import registerHandler from "./api/auth/register.mjs";
import loginHandler from "./api/auth/login.mjs";
import logoutHandler from "./api/auth/logout.mjs";
import meHandler from "./api/auth/me.mjs";
import syncHandler from "./api/sync.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PUBLIC_DIR = path.join(__dirname, "public");

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".svg": "image/svg+xml",
  ".json": "application/json; charset=utf-8",
  ".png": "image/png",
  ".webp": "image/webp",
  ".ico": "image/x-icon"
};

const API_ROUTES = {
  "/api/health": healthHandler,
  "/api/latest-release": latestReleaseHandler,
  "/api/auth/register": registerHandler,
  "/api/auth/login": loginHandler,
  "/api/auth/logout": logoutHandler,
  "/api/auth/me": meHandler,
  "/api/sync": syncHandler
};

export function createAppServer() {
  return http.createServer(async (req, res) => {
    const rawHost = (req.headers.host || "localhost").split(":")[0].toLowerCase();
    const url = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);
    const pathname = url.pathname;

    if (API_ROUTES[pathname]) {
      return API_ROUTES[pathname](req, res);
    }

    if (pathname.startsWith("/api/")) {
      res.statusCode = 404;
      res.setHeader("Content-Type", "application/json");
      res.end(JSON.stringify({ ok: false, error: "Not found" }));
      return;
    }

    let relPath;
    if (pathname === "/") {
      relPath = rawHost === "mnml-launcher.havrda.dev" ? "landing.html" : "notes.html";
    } else {
      relPath = pathname.replace(/^\/+/, "");
      if (!path.extname(relPath)) {
        relPath = `${relPath}.html`;
      }
    }

    const safePath = path.normalize(path.join(PUBLIC_DIR, relPath));
    if (!safePath.startsWith(PUBLIC_DIR)) {
      res.statusCode = 403;
      res.end("Forbidden");
      return;
    }

    try {
      const data = await fs.readFile(safePath);
      const ext = path.extname(safePath).toLowerCase();
      res.statusCode = 200;
      res.setHeader("Content-Type", MIME_TYPES[ext] || "application/octet-stream");
      res.end(data);
    } catch {
      res.statusCode = 404;
      res.end("Not found");
    }
  });
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const port = Number(process.env.PORT) || 3000;
  const server = createAppServer();
  server.listen(port, "127.0.0.1", () => {
    console.log(`MNML web dev server running at http://127.0.0.1:${port}`);
  });
}
