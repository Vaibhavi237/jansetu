# JanSetu

Civic reporting app: citizens report a problem with a photo and location, the authority assigns and
resolves it, and the citizen is kept informed at every step.

| Folder | What it is |
|---|---|
| `android/` | The Android app (Kotlin + Jetpack Compose). Package `com.jansetu.app`, min Android 8.0, targets Android 16 (API 36). |
| `backend/` | The FastAPI backend from `jansetu-backend.zip`, plus account deletion, post reporting, OTP limits and the legal pages. |
| `play-store/` | Store icon, feature graphic, screenshots, and `LISTING.md` (listing text, Data safety answers, release checklist). |

## Run it locally

Backend (terminal 1):

    cd backend
    cp .env.example .env            # set ADMIN_PHONES to your own number to get an admin login
    .venv/bin/python -m uvicorn app.main:app --port 8000      # API docs at http://127.0.0.1:8000/docs
    .venv/bin/python -m pytest
    # against Postgres instead of SQLite: TEST_DATABASE_URL=postgresql://user:pass@host:5432/db .venv/bin/python -m pytest

App (terminal 2), with a phone or emulator attached:

    cd android
    adb reverse tcp:8000 tcp:8000   # lets the device reach the backend on this computer
    ./gradlew installDebug

In development the backend shows the OTP on the login screen instead of sending an SMS.

## What the app does

- **Citizen:** phone + OTP login, new report (camera or gallery photo, category, GPS location), report success,
  my reports, report detail with status timeline, notifications inbox.
- **Community & gamification:** groups, posts, comments, report-a-post, points, badges, leaderboard.
- **Jal Saathi:** chat assistant (uses Claude when `ANTHROPIC_API_KEY` is set on the backend, otherwise a keyword fallback).
- **Emergency SOS:** one-tap dial for 112/100/108/101/1091, emergency contacts, and an alert that notifies staff
  through the backend and opens a pre-filled SMS (with a map link) to the user's contacts.
- **Staff (officer/admin accounts):** report queue with filters, assign to an officer, change status with a note.
- **Account:** edit name, privacy policy, sign out, delete account.

## Build the release for Google Play

1. Deploy the backend over HTTPS (see "Deploy the backend for free" below) and put its address in
   `android/gradle.properties` → `jansetu.releaseApiUrl`.
2. `cd android && ./gradlew bundleRelease`
3. Upload `android/app/build/outputs/bundle/release/app-release.aab` in Play Console.

The bundle is signed with the upload key in `android/keystore/jansetu-upload.jks`; its passwords are in
`android/keystore.properties`. **Back up both files somewhere safe and never commit them.**
For each later release, raise `versionCode` and `versionName` in `android/app/build.gradle.kts`.

See `play-store/LISTING.md` for everything to enter in Play Console.

## Deploy the backend for free (Koyeb + Supabase or Neon)

1. **Database** (free Postgres; pick one):
   - **Supabase** (supabase.com): New project → **Connect** → copy the **Session pooler** string,
     `postgresql://postgres.<ref>:<password>@aws-0-<region>.pooler.supabase.com:5432/postgres`.
     Don't use the "Direct connection" (`db.<ref>.supabase.co`): it is IPv6-only and most free hosts can't reach it.
     If the password has symbols like `@ # / ?`, URL-encode them or pick a password without them.
     Free projects pause after about a week without traffic: open the Supabase dashboard and press **Restore**.
   - **Neon** (neon.tech): copy the connection string
     (`postgresql://user:pass@ep-xxx.neon.tech/neondb?sslmode=require`, no `psql` or quotes).
2. **Server:** at koyeb.com → Create Web Service → GitHub → this repo, then set:
   - Builder: **Dockerfile**, work directory **`backend`**
   - Instance: **Free**, exposed port **8000**, health check path **`/health`**
   - Environment variables: `DATABASE_URL` (from step 1), `JWT_SECRET` (any long random text),
     `DEV_OTP_ECHO=true` (until SMS works), `ADMIN_PHONES`, `ANTHROPIC_API_KEY`, `SUPPORT_EMAIL`
3. Deploy, then open `https://<your-app>.koyeb.app/health`. Free instances sleep when idle, so the first request
   after a quiet spell is slow.

Uploaded photos are stored on the server's disk, which free hosts wipe on every redeploy.

