import os
import tempfile

_tmp = tempfile.mkdtemp()
# Set TEST_DATABASE_URL to run the suite against Postgres (e.g. a local container); defaults to SQLite.
os.environ["DATABASE_URL"] = os.environ.get("TEST_DATABASE_URL", f"sqlite:///{_tmp}/test.db")
os.environ["UPLOAD_DIR"] = f"{_tmp}/uploads"
os.environ["ADMIN_PHONES"] = "+910000000001"
os.environ["ANTHROPIC_API_KEY"] = ""

import pytest
from fastapi.testclient import TestClient

from app.main import app


@pytest.fixture(scope="session")
def client():
    return TestClient(app)


def login(client, phone, name=""):
    code = client.post("/auth/otp/request", json={"phone": phone}).json()["dev_code"]
    r = client.post("/auth/otp/verify", json={"phone": phone, "code": code, "name": name})
    assert r.status_code == 200, r.text
    return {"Authorization": f"Bearer {r.json()['token']}"}, r.json()["user"]
