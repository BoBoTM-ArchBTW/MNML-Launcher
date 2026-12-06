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

3. **Connect MNML Launcher on Your Phone**
   - Open the **Notes** page in MNML Launcher and tap the **Cloud** icon in the top-right corner.
   - Enter your Vercel URL (e.g. `https://mnml-notes.vercel.app`), create a **username + password**, and tap **Create account & sync**.
   - Sign in with the same username + password on your Vercel URL from any browser!

## Local Development & Tests

```bash
cd web
npm install
npm test
npm run dev
```
