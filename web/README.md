# MNML Notes Web (Vercel Companion)

Minimalist Pure B&W web app + serverless two-way sync API for **MNML Launcher** Notes & Checklist.

## Deploy to Vercel in 3 Steps

1. **Import GitHub Repo on Vercel**
   - Go to [vercel.com/new](https://vercel.com/new) and select **`BoBoTM-ArchBTW/MNML-Launcher`**.
   - Set **Root Directory** to **`web`** (leave Framework Preset as **Other** and Build Command empty).
   - Click **Deploy**.

2. **Connect Free Cloud Storage (1 Click)**
   - Open your new project in Vercel → **Storage** → **Create Database**.
   - Pick either free **Upstash Redis** *or* free **Neon Postgres** — both are auto-detected automatically with zero manual config.
   - Trigger one **Redeploy** so the new environment variables take effect.

3. **Connect Custom Domains (Single Vercel Project)**
   - `mnml.havrda.dev` → serves the **MNML Notes** companion (`public/index.html`)
   - `mnml-launcher.havrda.dev` → automatically serves the **MNML Launcher Showcase** (`public/landing.html`) via the host rewrite in `vercel.json` — just add `mnml-launcher.havrda.dev` in Vercel **Settings → Domains** on the same project!

## Local Development & Tests

```bash
cd web
npm install
npm test
npm run dev
```
