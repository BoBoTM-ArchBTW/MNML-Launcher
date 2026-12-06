import fs from "node:fs/promises";
import path from "node:path";

const LOCAL_FILE = path.resolve(process.cwd(), ".local-data.json");
let pgTableReady = false;

function findRedisConfig(env = process.env) {
  const directPairs = [
    ["UPSTASH_REDIS_REST_URL", "UPSTASH_REDIS_REST_TOKEN"],
    ["KV_REST_API_URL", "KV_REST_API_TOKEN"],
    ["REDIS_REST_URL", "REDIS_REST_TOKEN"]
  ];

  for (const [urlKey, tokenKey] of directPairs) {
    if (env[urlKey] && env[tokenKey]) {
      return { url: env[urlKey].replace(/\/+$/, ""), token: env[tokenKey] };
    }
  }

  // Auto-detect prefixed Vercel Marketplace Redis/KV variables (e.g. STORAGE_KV_REST_API_URL)
  for (const key of Object.keys(env)) {
    if (key.endsWith("_REDIS_REST_URL")) {
      const tokenKey = key.replace(/_REDIS_REST_URL$/, "_REDIS_REST_TOKEN");
      if (env[key] && env[tokenKey]) {
        return { url: env[key].replace(/\/+$/, ""), token: env[tokenKey] };
      }
    }
    if (key.endsWith("_KV_REST_API_URL")) {
      const tokenKey = key.replace(/_KV_REST_API_URL$/, "_KV_REST_API_TOKEN");
      if (env[key] && env[tokenKey]) {
        return { url: env[key].replace(/\/+$/, ""), token: env[tokenKey] };
      }
    }
  }

  return null;
}

function findPostgresUrl(env = process.env) {
  const directKeys = [
    "POSTGRES_URL",
    "DATABASE_URL",
    "POSTGRES_PRISMA_URL",
    "NEON_DATABASE_URL"
  ];
  for (const key of directKeys) {
    if (env[key]) return env[key];
  }
  for (const key of Object.keys(env)) {
    if (
      (key.endsWith("_POSTGRES_URL") || key.endsWith("_DATABASE_URL")) &&
      env[key] &&
      env[key].startsWith("postgres")
    ) {
      return env[key];
    }
  }
  return null;
}

export function getStorageMode() {
  if (findRedisConfig()) return "redis";
  if (findPostgresUrl()) return "postgres";
  if (process.env.VERCEL === "1") return "unconfigured";
  return "local";
}

async function redisCommand(config, args) {
  const res = await fetch(config.url, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${config.token}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify(args)
  });
  if (!res.ok) {
    const text = await res.text().catch(() => "");
    throw new Error(`Redis REST error ${res.status}: ${text}`);
  }
  const data = await res.json();
  if (data.error) throw new Error(`Redis error: ${data.error}`);
  return data.result;
}

async function getPgClient() {
  const connUrl = findPostgresUrl();
  if (!connUrl) throw new Error("Postgres URL not configured");
  const { neon } = await import("@neondatabase/serverless");
  const sql = neon(connUrl);
  if (!pgTableReady) {
    await sql`
      CREATE TABLE IF NOT EXISTS mnml_kv (
        k TEXT PRIMARY KEY,
        v TEXT NOT NULL,
        updated_at BIGINT NOT NULL
      )
    `;
    pgTableReady = true;
  }
  return sql;
}

async function readLocalStore() {
  try {
    const raw = await fs.readFile(LOCAL_FILE, "utf8");
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === "object" ? parsed : {};
  } catch {
    return {};
  }
}

async function writeLocalStore(store) {
  await fs.writeFile(LOCAL_FILE, JSON.stringify(store, null, 2), "utf8");
}

function assertConfigured() {
  const mode = getStorageMode();
  if (mode === "unconfigured") {
    const err = new Error(
      "No cloud database connected to Vercel yet. In Vercel Dashboard -> Storage -> Create Database, connect free Upstash Redis or Neon Postgres and redeploy."
    );
    err.statusCode = 503;
    err.code = "STORAGE_NOT_CONFIGURED";
    throw err;
  }
  return mode;
}

export async function kvGetJson(key) {
  const mode = assertConfigured();

  if (mode === "redis") {
    const raw = await redisCommand(findRedisConfig(), ["GET", key]);
    if (raw == null) return null;
    return typeof raw === "string" ? JSON.parse(raw) : raw;
  }

  if (mode === "postgres") {
    const sql = await getPgClient();
    const rows = await sql`SELECT v FROM mnml_kv WHERE k = ${key} LIMIT 1`;
    if (!rows || rows.length === 0) return null;
    return JSON.parse(rows[0].v);
  }

  const store = await readLocalStore();
  return Object.prototype.hasOwnProperty.call(store, key) ? store[key] : null;
}

export async function kvSetJson(key, value) {
  const mode = assertConfigured();
  const encoded = JSON.stringify(value);

  if (mode === "redis") {
    await redisCommand(findRedisConfig(), ["SET", key, encoded]);
    return;
  }

  if (mode === "postgres") {
    const sql = await getPgClient();
    const now = Date.now();
    await sql`
      INSERT INTO mnml_kv (k, v, updated_at)
      VALUES (${key}, ${encoded}, ${now})
      ON CONFLICT (k) DO UPDATE SET v = EXCLUDED.v, updated_at = EXCLUDED.updated_at
    `;
    return;
  }

  const store = await readLocalStore();
  store[key] = value;
  await writeLocalStore(store);
}

export async function kvDelete(key) {
  const mode = assertConfigured();

  if (mode === "redis") {
    await redisCommand(findRedisConfig(), ["DEL", key]);
    return;
  }

  if (mode === "postgres") {
    const sql = await getPgClient();
    await sql`DELETE FROM mnml_kv WHERE k = ${key}`;
    return;
  }

  const store = await readLocalStore();
  delete store[key];
  await writeLocalStore(store);
}
