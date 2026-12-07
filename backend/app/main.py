from pathlib import Path

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles

from .config import settings
from .db import Base, engine
from .routers import auth, chat, community, legal, notifications, reports, sos
from .services import storage

Base.metadata.create_all(engine)  # use Alembic migrations once the schema stabilises

app = FastAPI(title="JanSetu API", version="0.1.0")
app.add_middleware(CORSMiddleware, allow_origins=[o.strip() for o in settings.CORS_ORIGINS.split(",") if o.strip()],
                   allow_methods=["*"], allow_headers=["*"])
if storage.serves_local_files():  # with Supabase Storage, photo URLs point straight at Supabase
    Path(settings.UPLOAD_DIR).mkdir(parents=True, exist_ok=True)
    app.mount("/media", StaticFiles(directory=settings.UPLOAD_DIR), name="media")

for r in (auth.router, reports.router, reports.admin, community.router, community.admin, sos.router,
          chat.router, notifications.router, legal.router):
    app.include_router(r)


@app.get("/health")
def health():
    return {"ok": True}
