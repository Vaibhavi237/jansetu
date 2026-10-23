"""Jal Saathi: guided assistance + query resolution.

Uses an LLM when ANTHROPIC_API_KEY is set; otherwise falls back to a small keyword KB
so the module works offline. Extend KB with real scheme / helpline data.
"""
import httpx

from ..config import settings

SYSTEM = (
    "You are Jal Saathi, the assistant inside JanSetu, a civic reporting app for citizens in India. "
    "Help users report civic issues (photo + location), track complaint status, find relevant "
    "government schemes, and understand how the app works. Be concise and practical. "
    "If you are unsure about a scheme's eligibility or details, say so and point to the official "
    "portal rather than guessing. For emergencies tell the user to use the SOS button or call 112."
)

KB = [
    # ties go to the earlier entry, so tracking sits above reporting ("track my complaint")
    (("status", "track"), "Open My Reports and tap a report to see its timeline. You also get a notification on every status change."),
    (("report", "complain", "issue", "new"), "To report an issue: tap New Report, pick a category, add a photo, confirm the location and submit. You'll get status updates as it moves from verified to assigned to resolved."),
    (("point", "badge", "leaderboard"), "You earn points when a report is submitted, verified and resolved, and for community posts. Badges unlock at milestones; see the leaderboard under Community."),
    (("sos", "emergency", "help"), "In an emergency tap SOS: it alerts your emergency contacts and the control room with your location. You can also call 112."),
    (("scheme", "yojana", "benefit"), "Tell me what you're looking for (housing, water, sanitation, pension...) and your state, and I'll point you to relevant schemes. Always confirm eligibility on the official portal."),
]


def _fallback(msg: str) -> str:
    low = msg.lower()
    best, best_hits = None, 0
    for keys, answer in KB:
        hits = sum(k in low for k in keys)
        if hits > best_hits:
            best, best_hits = answer, hits
    return best or "I can help with reporting issues, tracking complaints, points and badges, SOS, and government schemes. What would you like to know?"


async def reply(history: list[dict], message: str) -> str:
    if not settings.ANTHROPIC_API_KEY:
        return _fallback(message)
    msgs = history[-12:] + [{"role": "user", "content": message}]
    try:
        async with httpx.AsyncClient(timeout=30) as c:
            r = await c.post(
                "https://api.anthropic.com/v1/messages",
                headers={"x-api-key": settings.ANTHROPIC_API_KEY, "anthropic-version": "2023-06-01"},
                json={"model": settings.CHAT_MODEL, "max_tokens": 600, "system": SYSTEM, "messages": msgs},
            )
            r.raise_for_status()
            return "".join(b.get("text", "") for b in r.json()["content"]).strip() or _fallback(message)
    except Exception:
        return _fallback(message)
