import crypto from "node:crypto";
import { kvGetJson, kvSetJson } from "./storage.mjs";

export const SESSION_COOKIE = "mnml_session";
const MAX_TOKENS_PER_USER = 12;

export function normalizeUsername(raw) {
  if (typeof raw !== "string") return "";
  return raw.trim().toLowerCase();
}

export function validateCredentials(usernameRaw, passwordRaw) {
  const username = normalizeUsername(usernameRaw);
  const password = typeof passwordRaw === "string" ? passwordRaw : "";

  if (username.length < 3 || username.length > 32) {
    return { error: "Username must be 3–32 characters." };
  }
  if (!/^[a-z0-9._-]+$/.test(username)) {
    return { error: "Username may only contain letters, numbers, '.', '_' and '-'." };
  }
  if (password.length < 6 || password.length > 128) {
    return { error: "Password must be at least 6 characters." };
  }
  return { username, password };
}

export function hashPassword(password, salt = crypto.randomBytes(16).toString("hex")) {
  const derived = crypto.scryptSync(password, salt, 64).toString("hex");
  return { salt, hash: derived };
}

export function verifyPassword(password, salt, expectedHash) {
  if (!salt || !expectedHash) return false;
  const actual = crypto.scryptSync(password, salt, 64);
  const expected = Buffer.from(expectedHash, "hex");
  if (actual.length !== expected.length) return false;
  return crypto.timingSafeEqual(actual, expected);
}

export function generateSessionToken() {
  return crypto.randomBytes(32).toString("base64url");
}

export function hashToken(token) {
  return crypto.createHash("sha256").update(token).digest("hex");
}

export function userKey(username) {
  return `mnml:user:${username}`;
}

export function tokenKey(tokenHash) {
  return `mnml:tok:${tokenHash}`;
}

export function notesKey(username) {
  return `mnml:notes:${username}`;
}

export async function issueSession(username) {
  const token = generateSessionToken();
  const tHash = hashToken(token);
  const now = Date.now();

  await kvSetJson(tokenKey(tHash), {
    username,
    createdAt: now
  });

  const user = await kvGetJson(userKey(username));
  if (user) {
    const hashes = Array.isArray(user.tokenHashes) ? user.tokenHashes : [];
    hashes.push(tHash);
    // Keep most recent N sessions
    user.tokenHashes = hashes.slice(-MAX_TOKENS_PER_USER);
    await kvSetJson(userKey(username), user);
  }

  return token;
}

export function parseCookies(cookieHeader) {
  const out = {};
  if (!cookieHeader || typeof cookieHeader !== "string") return out;
  for (const part of cookieHeader.split(";")) {
    const idx = part.indexOf("=");
    if (idx === -1) continue;
    const key = part.slice(0, idx).trim();
    const val = part.slice(idx + 1).trim();
    if (key) out[key] = decodeURIComponent(val);
  }
  return out;
}

export function extractToken(req) {
  const auth = req.headers?.authorization || req.headers?.Authorization;
  if (typeof auth === "string" && auth.toLowerCase().startsWith("bearer ")) {
    const token = auth.slice(7).trim();
    if (token) return token;
  }
  const cookies = parseCookies(req.headers?.cookie);
  return cookies[SESSION_COOKIE] || null;
}

export async function authenticateRequest(req) {
  const token = extractToken(req);
  if (!token) return null;
  const session = await kvGetJson(tokenKey(hashToken(token)));
  if (!session || !session.username) return null;
  return {
    username: session.username,
    token,
    tokenHash: hashToken(token)
  };
}

export function buildSessionCookie(token, req, maxAgeSeconds = 60 * 60 * 24 * 180) {
  const proto = req.headers?.["x-forwarded-proto"] || "";
  const isSecure = proto === "https" || process.env.VERCEL === "1";
  const parts = [
    `${SESSION_COOKIE}=${encodeURIComponent(token)}`,
    "Path=/",
    "HttpOnly",
    "SameSite=Lax",
    `Max-Age=${maxAgeSeconds}`
  ];
  if (isSecure) parts.push("Secure");
  return parts.join("; ");
}

export async function readJsonBody(req) {
  if (req.body && typeof req.body === "object") return req.body;
  if (typeof req.body === "string") {
    return req.body.trim() ? JSON.parse(req.body) : {};
  }
  const chunks = [];
  let total = 0;
  for await (const chunk of req) {
    total += chunk.length;
    if (total > 2 * 1024 * 1024) {
      const err = new Error("Payload too large");
      err.statusCode = 413;
      throw err;
    }
    chunks.push(chunk);
  }
  const raw = Buffer.concat(chunks).toString("utf8").trim();
  if (!raw) return {};
  return JSON.parse(raw);
}

export function sendJson(res, statusCode, payload, extraHeaders = {}) {
  res.statusCode = statusCode;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store");
  for (const [k, v] of Object.entries(extraHeaders)) {
    res.setHeader(k, v);
  }
  res.end(JSON.stringify(payload));
}

export function handleApiError(res, err) {
  const status = err?.statusCode || 500;
  const message = err?.message || "Internal server error";
  const code = err?.code || undefined;
  sendJson(res, status, { ok: false, error: message, ...(code ? { code } : {}) });
}
