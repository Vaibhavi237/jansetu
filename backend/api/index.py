"""Vercel entry point: Vercel runs this file as a Python function and serves the ASGI `app` it exports."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))  # make the `app` package importable

from app.main import app  # noqa: E402,F401
