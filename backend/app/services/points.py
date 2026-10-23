"""Gamification: points are awarded server-side only, from trusted events."""
from sqlalchemy import func
from sqlalchemy.orm import Session

from ..models import Badge, PointEvent, Report, User
from .notify import notify_user

POINTS = {"report_submitted": 5, "report_verified": 10, "report_resolved": 20, "post_created": 2}

BADGES = {
    "first_report": "Reported your first issue",
    "active_citizen": "5 reports submitted",
    "problem_solver": "3 reports resolved",
    "centurion": "Reached 100 points",
}


def award(db: Session, user: User, reason: str, ref_id: int | None = None) -> None:
    pts = POINTS[reason]
    db.add(PointEvent(user_id=user.id, points=pts, reason=reason, ref_id=ref_id))
    user.points += pts
    db.flush()
    _check_badges(db, user)


def _give(db: Session, user: User, code: str) -> None:
    if db.query(Badge).filter_by(user_id=user.id, code=code).first():
        return
    db.add(Badge(user_id=user.id, code=code))
    notify_user(db, user.id, "New badge!", BADGES[code], kind="badge")


def _check_badges(db: Session, user: User) -> None:
    total = db.query(func.count(Report.id)).filter_by(user_id=user.id).scalar()
    resolved = db.query(func.count(Report.id)).filter_by(user_id=user.id, status="resolved").scalar()
    if total >= 1:
        _give(db, user, "first_report")
    if total >= 5:
        _give(db, user, "active_citizen")
    if resolved >= 3:
        _give(db, user, "problem_solver")
    if user.points >= 100:
        _give(db, user, "centurion")
