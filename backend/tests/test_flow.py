from .conftest import login


def test_all_modules(client):
    admin_h, admin = login(client, "+910000000001", "Admin")
    assert admin["role"] == "admin"
    cit_h, cit = login(client, "+911111111111", "Asha")
    off_h, off = login(client, "+912222222222", "Officer Ravi")
    assert client.post(f"/admin/users/{off['id']}/role", params={"role": "officer"}, headers=admin_h).status_code == 200

    # auth guards
    assert client.get("/reports").status_code == 401
    assert client.get("/admin/reports", headers=cit_h).status_code == 403
    assert client.post("/auth/otp/verify", json={"phone": "+911111111111", "code": "000000"}).status_code == 400

    # Citizen: report + photo
    r = client.post("/reports", headers=cit_h, json={"title": "Broken pipe", "category": "water", "lat": 18.52, "lng": 73.85})
    assert r.status_code == 201, r.text
    rid = r.json()["id"]
    assert client.post("/reports", headers=cit_h, json={"title": "x" * 5, "category": "bogus"}).status_code == 400
    p = client.post(f"/reports/{rid}/photo", headers=cit_h, files={"file": ("a.jpg", b"\xff\xd8fake", "image/jpeg")})
    assert p.status_code == 201
    assert client.get(p.json()["url"]).status_code == 200
    assert client.post(f"/reports/{rid}/photo", headers=cit_h, files={"file": ("a.txt", b"hi", "text/plain")}).status_code == 400
    assert len(client.get("/reports", headers=cit_h).json()) == 1
    # another citizen can't see it
    other_h, _ = login(client, "+913333333333", "Other")
    assert client.get(f"/reports/{rid}", headers=other_h).status_code == 404

    # Admin: verify -> assign -> officer resolves
    assert client.patch(f"/admin/reports/{rid}/status", headers=admin_h, json={"status": "verified"}).status_code == 200
    a = client.post(f"/admin/reports/{rid}/assign", headers=admin_h, json={"officer_id": off["id"]})
    assert a.status_code == 200 and a.json()["assigned_to"] == off["id"]
    assert client.patch(f"/admin/reports/{rid}/status", headers=off_h, json={"status": "in_progress"}).status_code == 200
    assert client.patch(f"/admin/reports/{rid}/status", headers=off_h, json={"status": "resolved", "note": "Pipe fixed"}).status_code == 200
    detail = client.get(f"/reports/{rid}", headers=cit_h).json()
    assert [e["status"] for e in detail["timeline"]] == ["submitted", "verified", "assigned", "in_progress", "resolved"]

    # Notifications
    inbox = client.get("/notifications", headers=cit_h).json()
    assert inbox["unread"] >= 4
    client.post("/notifications/read", headers=cit_h)
    assert client.get("/notifications", headers=cit_h).json()["unread"] == 0

    # Gamification: 5 + 10 + 20 = 35, first_report badge
    g = client.get("/me/gamification", headers=cit_h).json()
    assert g["points"] == 35 and any(b["code"] == "first_report" for b in g["badges"])
    lb = client.get("/leaderboard", headers=cit_h).json()
    assert lb["top"][0]["name"] == "Asha" and lb["me"]["rank"] == 1

    # Analytics
    an = client.get("/admin/analytics", headers=admin_h).json()
    assert an["total"] == 1 and an["by_status"]["resolved"] == 1 and an["avg_resolution_hours"] is not None

    # Community
    grp = client.post("/groups", headers=cit_h, json={"name": "Wagholi Clean-up"}).json()
    assert client.post(f"/groups/{grp['id']}/posts", headers=other_h, json={"body": "hi"}).status_code == 403
    client.post(f"/groups/{grp['id']}/join", headers=other_h)
    post = client.post(f"/groups/{grp['id']}/posts", headers=other_h, json={"body": "Clean-up Sunday?"}).json()
    assert client.post(f"/posts/{post['id']}/comments", headers=cit_h, json={"body": "Count me in"}).status_code == 201
    assert client.get(f"/groups/{grp['id']}/posts", headers=cit_h).json()[0]["comments"] == 1

    # SOS
    client.post("/sos/contacts", headers=cit_h, json={"name": "Mom", "phone": "+914444444444"})
    s = client.post("/sos", headers=cit_h, json={"lat": 18.5, "lng": 73.8, "message": "Followed"})
    assert s.status_code == 201 and s.json()["contacts_alerted"] == 1
    alerts = client.get("/admin/sos", headers=off_h).json()
    assert len(alerts) == 1 and alerts[0]["user"] == "Asha"
    assert client.get("/admin/sos", headers=cit_h).status_code == 403
    assert client.patch(f"/admin/sos/{alerts[0]['id']}", params={"status": "acknowledged"}, headers=off_h).status_code == 200
    assert any(n["kind"] == "sos" for n in client.get("/notifications", headers=off_h).json()["items"])

    # Chatbot (offline KB fallback)
    c = client.post("/chat", headers=cit_h, json={"message": "How do I track my complaint status?"})
    assert c.status_code == 200 and "My Reports" in c.json()["reply"]
    assert len(client.get("/chat/history", headers=cit_h).json()) == 2
    c = client.post("/chat", headers=cit_h, json={"message": "How do I track my complaint?"})
    assert "My Reports" in c.json()["reply"]


def test_otp_limits(client):
    phone = "+915555555555"
    code = client.post("/auth/otp/request", json={"phone": phone}).json()["dev_code"]
    wrong = "000000" if code != "000000" else "111111"
    for _ in range(5):
        assert client.post("/auth/otp/verify", json={"phone": phone, "code": wrong}).status_code == 400
    # locked after 5 wrong guesses, even with the right code
    assert client.post("/auth/otp/verify", json={"phone": phone, "code": code}).status_code == 400
    for _ in range(4):
        assert client.post("/auth/otp/request", json={"phone": phone}).status_code == 200
    assert client.post("/auth/otp/request", json={"phone": phone}).status_code == 429


def test_post_report_and_moderation(client):
    admin_h, _ = login(client, "+910000000001")
    a_h, _ = login(client, "+916000000001", "Meera")
    b_h, _ = login(client, "+916000000002", "Spammer")
    gid = client.post("/groups", headers=a_h, json={"name": "Moderation test"}).json()["id"]
    client.post(f"/groups/{gid}/join", headers=b_h)
    pid = client.post(f"/groups/{gid}/posts", headers=b_h, json={"body": "spam spam"}).json()["id"]
    assert client.post(f"/posts/{pid}/report", headers=a_h, json={"reason": "spam"}).status_code == 201
    assert client.get(f"/groups/{gid}/posts", headers=a_h).json() == []  # hidden for the reporter
    assert len(client.get(f"/groups/{gid}/posts", headers=b_h).json()) == 1
    assert client.get("/admin/flags", headers=a_h).status_code == 403
    assert any(f["post_id"] == pid for f in client.get("/admin/flags", headers=admin_h).json())
    assert client.delete(f"/admin/posts/{pid}", headers=admin_h).status_code == 200
    assert client.get(f"/groups/{gid}/posts", headers=b_h).json() == []


def test_delete_account(client):
    import os
    h, _ = login(client, "+917000000001", "Leaver")
    stay_h, _ = login(client, "+917000000002", "Stayer")
    rid = client.post("/reports", headers=h, json={"title": "Leak", "category": "water"}).json()["id"]
    url = client.post(f"/reports/{rid}/photo", headers=h, files={"file": ("a.jpg", b"\xff\xd8x", "image/jpeg")}).json()["url"]
    assert client.get("/reports", headers=h).json()[0]["photo"] == url
    gid = client.post("/groups", headers=h, json={"name": "Leaver group"}).json()["id"]
    client.post(f"/groups/{gid}/join", headers=stay_h)
    client.post(f"/groups/{gid}/posts", headers=h, json={"body": "bye"})
    client.post("/sos/contacts", headers=h, json={"name": "Dad", "phone": "+918888888888"})
    client.post("/chat", headers=h, json={"message": "hello"})

    assert client.delete("/auth/me", headers=h).status_code == 200
    assert client.get("/auth/me", headers=h).status_code == 401  # old token is dead
    assert client.get(url).status_code == 404  # photo file removed
    assert not os.listdir(os.environ["UPLOAD_DIR"]) or url.rsplit("/", 1)[1] not in os.listdir(os.environ["UPLOAD_DIR"])
    assert client.get(f"/groups/{gid}/posts", headers=stay_h).json() == []  # group survives, posts gone
    # signing in again creates a brand-new, empty account
    h2, u2 = login(client, "+917000000001")
    assert u2["points"] == 0 and client.get("/reports", headers=h2).json() == []


def test_legal_pages(client):
    assert "Privacy Policy" in client.get("/legal/privacy").text
    assert "Delete your JanSetu account" in client.get("/legal/delete-account").text
