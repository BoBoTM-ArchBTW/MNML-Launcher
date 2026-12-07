import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs/promises";
import http from "node:http";
import path from "node:path";
import { mergeSnapshots } from "../api/_lib/merge.mjs";
import { createAppServer } from "../dev-server.mjs";

const LOCAL_DATA_FILE = path.resolve(process.cwd(), ".local-data.json");

test("mergeSnapshots combines phone and web edits using Last-Write-Wins and respects tombstones", () => {
  const base = {
    checklist: [
      { id: "c1", text: "Buy milk", checked: false, createdAt: 100, updatedAt: 100 },
      { id: "c2", text: "Old task", checked: false, createdAt: 90, updatedAt: 90 }
    ],
    notes: [
      { id: "n1", title: "", content: "Phone draft v1", updatedAt: 200, pinnedToHome: false }
    ],
    deletedIds: {}
  };

  const incoming = {
    checklist: [
      { id: "c1", text: "Buy oat milk", checked: true, createdAt: 100, updatedAt: 300 },
      { id: "c3", text: "Added on PC", checked: false, createdAt: 350, updatedAt: 350 }
    ],
    notes: [
      { id: "n1", title: "", content: "Edited on PC v2", updatedAt: 400, pinnedToHome: false },
      { id: "n2", title: "", content: "New note from PC", updatedAt: 410, pinnedToHome: false }
    ],
    deletedIds: { c2: 320 }
  };

  const merged = mergeSnapshots(base, incoming, 500);
  assert.equal(merged.checklist.length, 2);
  assert.equal(merged.checklist[0].id, "c1");
  assert.equal(merged.checklist[0].text, "Buy oat milk");
  assert.equal(merged.checklist[0].checked, true);
  assert.equal(merged.checklist[1].id, "c3");
  assert.equal(merged.notes.length, 2);
  assert.equal(merged.notes.find((n) => n.id === "n1")?.content, "Edited on PC v2");
  assert.equal(merged.deletedIds.c2, 320);
});

test("full HTTP auth + two-way sync flow works with Bearer token and session cookie", async () => {
  await fs.rm(LOCAL_DATA_FILE, { force: true });
  const server = createAppServer();
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. Health check
    const healthRes = await fetch(`${baseUrl}/api/health`);
    assert.equal(healthRes.status, 200);
    const health = await healthRes.json();
    assert.equal(health.ok, true);
    assert.equal(health.storage, "local");

    // 2. Register from Android phone
    const regRes = await fetch(`${baseUrl}/api/auth/register`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ username: "JakubTest", password: "secretpassword" })
    });
    assert.equal(regRes.status, 201);
    const reg = await regRes.json();
    assert.equal(reg.ok, true);
    assert.equal(reg.username, "jakubtest");
    assert.ok(reg.token);

    // 3. Phone syncs initial notes via Bearer token
    const phoneSyncRes = await fetch(`${baseUrl}/api/sync`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${reg.token}`
      },
      body: JSON.stringify({
        checklist: [{ id: "t1", text: "From phone", checked: false, createdAt: 1000, updatedAt: 1000 }],
        notes: [{ id: "n1", title: "", content: "Hello from Nothing Phone", updatedAt: 1000 }],
        deletedIds: {}
      })
    });
    assert.equal(phoneSyncRes.status, 200);
    const phoneSync = await phoneSyncRes.json();
    assert.equal(phoneSync.checklist.length, 1);
    assert.equal(phoneSync.notes.length, 1);

    // 4. Web browser logs in and receives session cookie
    const loginRes = await fetch(`${baseUrl}/api/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ username: "jakubtest", password: "secretpassword" })
    });
    assert.equal(loginRes.status, 200);
    const setCookie = loginRes.headers.get("set-cookie");
    assert.ok(setCookie && setCookie.includes("mnml_session="));
    const cookieValue = setCookie.split(";")[0];

    // 5. Web browser fetches via cookie & adds a PC note + checks off phone task
    const webSyncRes = await fetch(`${baseUrl}/api/sync`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Cookie: cookieValue
      },
      body: JSON.stringify({
        checklist: [
          { id: "t1", text: "From phone", checked: true, createdAt: 1000, updatedAt: 2000 },
          { id: "t2", text: "From PC", checked: false, createdAt: 2100, updatedAt: 2100 }
        ],
        notes: [
          { id: "n1", title: "", content: "Hello from Nothing Phone + PC", updatedAt: 2200 }
        ],
        deletedIds: {}
      })
    });
    assert.equal(webSyncRes.status, 200);

    // 6. Phone pulls merged result
    const phonePullRes = await fetch(`${baseUrl}/api/sync`, {
      method: "GET",
      headers: { Authorization: `Bearer ${reg.token}` }
    });
    assert.equal(phonePullRes.status, 200);
    const pulled = await phonePullRes.json();
    assert.equal(pulled.checklist.length, 2);
    assert.equal(pulled.checklist.find((i) => i.id === "t1")?.checked, true);
    assert.equal(pulled.notes[0].content, "Hello from Nothing Phone + PC");

    // 7. Static index.html serves cleanly with launcher CTA
    const htmlRes = await fetch(`${baseUrl}/`);
    assert.equal(htmlRes.status, 200);
    const html = await htmlRes.text();
    assert.ok(html.includes("MNML"));
    assert.ok(html.includes("https://mnml-launcher.havrda.dev"));
    assert.ok(html.includes("Ještě nemáš MNML?"));

    // 8. Host mnml-launcher.havrda.dev serves landing.html showcase
    const landingHtml = await new Promise((resolve, reject) => {
      http
        .get(
          {
            hostname: "127.0.0.1",
            port,
            path: "/",
            headers: { Host: "mnml-launcher.havrda.dev" }
          },
          (res) => {
            assert.equal(res.statusCode, 200);
            let body = "";
            res.setEncoding("utf8");
            res.on("data", (chunk) => (body += chunk));
            res.on("end", () => resolve(body));
          }
        )
        .on("error", reject);
    });
    assert.ok(landingHtml.includes("MNML Launcher"));
    assert.ok(landingHtml.includes("landing.css"));

    // 9. Clean URL /landing also serves landing.html
    const cleanLandingRes = await fetch(`${baseUrl}/landing`);
    assert.equal(cleanLandingRes.status, 200);
    assert.ok((await cleanLandingRes.text()).includes("landing.css"));

    // 10. /api/latest-release returns valid APK URL
    const relRes = await fetch(`${baseUrl}/api/latest-release`);
    assert.equal(relRes.status, 200);
    const rel = await relRes.json();
    assert.equal(rel.ok, true);
    assert.match(rel.version, /^v\d+\.\d+\.\d+$/);
    assert.ok(rel.apkUrl.endsWith(`.apk`));
  } finally {
    server.close();
    await fs.rm(LOCAL_DATA_FILE, { force: true });
  }
});
