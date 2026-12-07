import os

from sqlalchemy import create_engine
from sqlalchemy.pool import NullPool
from sqlalchemy.orm import DeclarativeBase, sessionmaker

from .config import settings

# Hosts like Render hand out postgres:// URLs; SQLAlchemy needs the psycopg driver named explicitly.
_url = settings.DATABASE_URL.replace("postgres://", "postgresql+psycopg://", 1).replace(
    "postgresql://", "postgresql+psycopg://", 1)
# connect_timeout: a wrong DATABASE_URL fails in 10 s with a clear error instead of hanging startup.
# prepare_threshold=None: poolers in transaction mode (Supabase port 6543, Neon "-pooler" hosts) hand each
# transaction a different server connection, where psycopg's auto-prepared statements do not exist.
_args = ({"check_same_thread": False} if _url.startswith("sqlite")
         else {"connect_timeout": 10, "prepare_threshold": None})
# pool_pre_ping: Neon closes idle connections when its compute sleeps; reconnect instead of failing.
# On Vercel each request may run in a fresh, short-lived instance: open a connection per request instead of
# keeping a pool that would pile up idle connections on the database.
_pool = {"poolclass": NullPool} if os.environ.get("VERCEL") else {"pool_pre_ping": True}
engine = create_engine(_url, connect_args=_args, **_pool)
SessionLocal = sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


class Base(DeclarativeBase):
    pass


def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
