"""Where report photos live.

With SUPABASE_URL and SUPABASE_SERVICE_KEY set, photos go to a public Supabase Storage bucket: serverless hosts
such as Vercel have no lasting disk. Without them (local development, tests) photos are files in UPLOAD_DIR,
served by the app under /media.
"""
from pathlib import Path

import httpx

from ..config import settings


def _remote() -> bool:
    return bool(settings.SUPABASE_URL and settings.SUPABASE_SERVICE_KEY)


def _headers() -> dict:
    key = settings.SUPABASE_SERVICE_KEY
    return {"Authorization": f"Bearer {key}", "apikey": key}


def _base() -> str:
    return f"{settings.SUPABASE_URL.rstrip('/')}/storage/v1/object"


def save(name: str, data: bytes, content_type: str) -> None:
    if _remote():
        r = httpx.post(f"{_base()}/{settings.SUPABASE_BUCKET}/{name}", content=data, timeout=30,
                       headers={**_headers(), "Content-Type": content_type, "x-upsert": "true"})
        r.raise_for_status()
    else:
        Path(settings.UPLOAD_DIR).mkdir(parents=True, exist_ok=True)
        (Path(settings.UPLOAD_DIR) / name).write_bytes(data)


def delete(names: list[str]) -> None:
    if not names:
        return
    if _remote():
        httpx.request("DELETE", f"{_base()}/{settings.SUPABASE_BUCKET}", json={"prefixes": names},
                      headers=_headers(), timeout=30)
    else:
        for name in names:
            (Path(settings.UPLOAD_DIR) / name).unlink(missing_ok=True)


def url(name: str) -> str:
    """Full public URL in Supabase, or a server-relative /media path that the app prefixes with the server address."""
    if _remote():
        return f"{_base()}/public/{settings.SUPABASE_BUCKET}/{name}"
    return f"/media/{name}"


def serves_local_files() -> bool:
    return not _remote()
