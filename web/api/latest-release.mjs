const REPO = "BoBoTM-ArchBTW/MNML-Launcher";
const FALLBACK_VERSION = "v1.4.0";

function buildPayload(version) {
  return {
    ok: true,
    version,
    apkUrl: `https://github.com/${REPO}/releases/download/${version}/MNML-${version}.apk`,
    releaseUrl: `https://github.com/${REPO}/releases/tag/${version}`,
    repoUrl: `https://github.com/${REPO}`
  };
}

export default async function handler(req, res) {
  if (req.method !== "GET" && req.method !== "HEAD") {
    res.statusCode = 405;
    res.setHeader("Content-Type", "application/json; charset=utf-8");
    res.end(JSON.stringify({ ok: false, error: "Method not allowed" }));
    return;
  }

  let version = FALLBACK_VERSION;
  try {
    const response = await fetch(`https://github.com/${REPO}/releases.atom`, {
      headers: { "User-Agent": "MNML-Launcher-Web" },
      signal: AbortSignal.timeout(4500)
    });
    if (response.ok) {
      const xml = await response.text();
      const matches = [...xml.matchAll(/\/releases\/tag\/(v\d+\.\d+\.\d+(?:-[a-zA-Z0-9.]+)?)/g)];
      const stable = matches.map((m) => m[1]).find((tag) => !tag.includes("-"));
      if (stable) {
        version = stable;
      }
    }
  } catch {
    // Use safe fallback version when offline or timed out
  }

  res.statusCode = 200;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "public, s-maxage=600, stale-while-revalidate=3600");
  res.end(JSON.stringify(buildPayload(version)));
}
