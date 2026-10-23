"""Notification & Tracking Module: in-app inbox."""
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from ..db import get_db
from ..deps import current_user
from ..models import Notification, User

router = APIRouter(prefix="/notifications", tags=["notifications"])


@router.get("")
def inbox(unread_only: bool = False, limit: int = 50, user: User = Depends(current_user), db: Session = Depends(get_db)):
    q = db.query(Notification).filter_by(user_id=user.id)
    if unread_only:
        q = q.filter_by(read=False)
    unread = db.query(Notification).filter_by(user_id=user.id, read=False).count()
    items = q.order_by(Notification.id.desc()).limit(min(limit, 200)).all()
    return {"unread": unread, "items": [{"id": n.id, "title": n.title, "body": n.body, "kind": n.kind,
                                         "ref_id": n.ref_id, "read": n.read, "created_at": n.created_at} for n in items]}


@router.post("/read")
def mark_read(ids: list[int] | None = None, user: User = Depends(current_user), db: Session = Depends(get_db)):
    q = db.query(Notification).filter_by(user_id=user.id, read=False)
    if ids:
        q = q.filter(Notification.id.in_(ids))
    q.update({"read": True}, synchronize_session=False)
    db.commit()
    return {"ok": True}
