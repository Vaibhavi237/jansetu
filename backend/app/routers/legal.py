"""Public legal pages. Google Play needs a privacy policy URL and a web account-deletion URL."""
from fastapi import APIRouter
from fastapi.responses import HTMLResponse

from ..config import settings

router = APIRouter(prefix="/legal", tags=["legal"])

_PAGE = """<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>{title} · JanSetu</title>
<style>body{{font:16px/1.6 system-ui,sans-serif;color:#16241f;max-width:720px;margin:0 auto;padding:32px 20px}}
h1,h2{{font-family:Georgia,serif;color:#0d5c50}}h2{{margin-top:28px;font-size:19px}}a{{color:#0d5c50}}
li{{margin:4px 0}}small{{color:#6b7773}}</style></head><body>{body}</body></html>"""

_PRIVACY = """<h1>JanSetu Privacy Policy</h1><small>Last updated: 10 October 2026</small>
<p>JanSetu lets citizens report civic problems to their local authority and follow them until they are fixed.
This page explains what the app collects and why.</p>
<h2>What we collect</h2><ul>
<li><b>Phone number and name</b> – to sign you in with a one-time code and show your name on your posts and the leaderboard.</li>
<li><b>Reports</b> – the title, description, category, photos and location you attach to a report.</li>
<li><b>Location</b> – only when you tap to add it to a report or send an SOS alert. JanSetu does not track location in the background.</li>
<li><b>Emergency contacts</b> – the names and phone numbers you save for SOS.</li>
<li><b>Community content</b> – groups you join, and posts and comments you write.</li>
<li><b>Chat messages</b> – questions you ask the Jal Saathi assistant and its answers.</li>
<li><b>Notification token</b> – a device identifier used to deliver status updates, if push notifications are enabled.</li></ul>
<h2>How it is used</h2><ul>
<li>Reports (including photo and location) are shown to the officers and administrators responsible for resolving them.</li>
<li>An SOS alert sends your name, message and location by SMS to your saved emergency contacts and to the authority's staff.</li>
<li>Posts and comments are visible to members of the group you post in.</li>
<li>Chat messages may be processed by an AI model provider solely to generate the assistant's reply.</li>
<li>SMS providers receive the phone numbers needed to deliver codes and alerts.</li></ul>
<p>We do not sell your data and JanSetu contains no advertising or third-party analytics.</p>
<h2>Security and retention</h2>
<p>Data is sent over an encrypted (HTTPS) connection and access is limited by role. We keep your data while your
account exists. Deleting your account permanently removes your profile, reports, photos, posts, comments,
emergency contacts, chat history and notifications.</p>
<h2>Your choices</h2><ul>
<li>Delete your account any time in the app: <b>Profile → Delete account</b>, or see <a href="/legal/delete-account">how to request deletion</a>.</li>
<li>Location and camera access can be refused; you can still file a report without them.</li></ul>
<h2>Children</h2><p>JanSetu is not directed at children under 13.</p>
<h2>Contact</h2><p>Questions or requests: <a href="mailto:{email}">{email}</a></p>"""

_DELETE = """<h1>Delete your JanSetu account</h1>
<p>You can delete your JanSetu account and its data at any time.</p>
<h2>In the app</h2><ol><li>Open JanSetu and sign in.</li><li>Go to <b>Profile</b>.</li>
<li>Tap <b>Delete account</b> and confirm.</li></ol><p>Deletion is immediate and cannot be undone.</p>
<h2>Without the app</h2>
<p>Email <a href="mailto:{email}?subject=Delete%20my%20JanSetu%20account">{email}</a> from any address and include the
phone number you registered with. We will confirm by sending a code to that number and delete the account within 7 days.</p>
<h2>What is deleted</h2>
<p>Your profile (name, phone number), reports and their photos, community posts and comments, emergency contacts,
SOS alerts, chat history, points, badges and notifications. Nothing is retained after deletion.</p>"""


def _render(title: str, body: str) -> str:
    return _PAGE.format(title=title, body=body.format(email=settings.SUPPORT_EMAIL))


@router.get("/privacy", response_class=HTMLResponse)
def privacy():
    return _render("Privacy Policy", _PRIVACY)


@router.get("/delete-account", response_class=HTMLResponse)
def delete_account_page():
    return _render("Delete account", _DELETE)
