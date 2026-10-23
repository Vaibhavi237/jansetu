# JanSetu Backend (FastAPI)

Covers all six modules from the design slide.

| Module | Routes |
|---|---|
| Citizen | `/auth/*`, `/reports`, `/reports/{id}`, `/reports/{id}/photo`, `/meta/categories` |
| Admin/Government | `/admin/reports`, `/admin/reports/{id}/status`, `/admin/reports/{id}/assign`, `/admin/analytics`, `/admin/officers`, `/admin/users/{id}/role` |
| Jal Saathi chatbot | `POST /chat`, `GET /chat/history` |
| Community & Gamification | `/groups`, `/groups/{id}/join`, `/groups/{id}/posts`, `/posts/{id}/comments`, `/leaderboard`, `/me/gamification` |
| Emergency SOS | `/sos`, `/sos/contacts`, `/admin/sos` |
| Notification & Tracking | `/notifications`, `/notifications/read`, `/auth/device` (FCM token), report `timeline` |
| Account & moderation | `DELETE /auth/me` (delete account), `POST /posts/{id}/report`, `/admin/flags`, `DELETE /admin/posts/{id}` |
| Legal (public pages) | `/legal/privacy`, `/legal/delete-account` |

## Run
    python -m venv .venv && source .venv/bin/activate
    pip install -r requirements.txt
    cp .env.example .env
    uvicorn app.main:app --reload       # docs at /docs
    pytest

## Before production
- Postgres: set `DATABASE_URL=postgresql+psycopg://...`; add Alembic (tables are auto-created now).
- `DEV_OTP_ECHO=false`; implement `SmsSender` in `app/services/notify.py` (SMS gateway) and `PushSender` (FCM).
- Set a strong `JWT_SECRET` (32+ characters) and `SUPPORT_EMAIL`; set `CORS_ORIGINS` to the dashboard's origin.
- OTP requests are capped per phone and codes lock after 5 wrong guesses; add IP-level rate limiting at the proxy.
- Jal Saathi uses an LLM when `ANTHROPIC_API_KEY` is set, else a keyword fallback. Load real scheme data into the KB.
- SOS dispatch to real authorities needs an official integration; currently SMS to the user's contacts + alerts to staff.
- Photos are stored on local disk; move to object storage (S3) behind the same interface.
