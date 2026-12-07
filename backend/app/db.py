from sqlalchemy import create_engine
from sqlalchemy.orm import DeclarativeBase, sessionmaker

from .config import settings

# Hosts like Render hand out postgres:// URLs; SQLAlchemy needs the psycopg driver named explicitly.
_url = settings.DATABASE_URL.replace("postgres://", "postgresql+psycopg://", 1).replace(
    "postgresql://", "postgresql+psycopg://", 1)
_args = {"check_same_thread": False} if _url.startswith("sqlite") else {}
# pool_pre_ping: Neon closes idle connections when its compute sleeps; reconnect instead of failing.
engine = create_engine(_url, connect_args=_args, pool_pre_ping=True)
SessionLocal = sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


class Base(DeclarativeBase):
    pass


def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
