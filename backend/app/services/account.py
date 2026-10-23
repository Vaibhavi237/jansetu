"""Account deletion: removes a user and everything tied to them."""
from pathlib import Path

from sqlalchemy.orm import Session

from ..config import settings
from ..models import (Badge, ChatMessage, Comment, DeviceToken, EmergencyContact, Group, GroupMember,
                      Notification, OtpCode, PointEvent, Post, PostFlag, Report, SosAlert, StatusEvent, User)


def delete_posts(db: Session, post_ids: list[int]) -> None:
    if not post_ids:
        return
    db.query(PostFlag).filter(PostFlag.post_id.in_(post_ids)).delete(synchronize_session=False)
    db.query(Comment).filter(Comment.post_id.in_(post_ids)).delete(synchronize_session=False)
    db.query(Post).filter(Post.id.in_(post_ids)).delete(synchronize_session=False)


def delete_account(db: Session, user: User) -> None:
    uid = user.id
    files: list[str] = []
    for r in db.query(Report).filter_by(user_id=uid).all():
        files += [p.path for p in r.photos]
        db.delete(r)  # cascades to photos + status events
    db.flush()  # session has autoflush off; rows must go before the user row does
    # work this user did on other people's reports stays, but is no longer linked to them
    db.query(Report).filter_by(assigned_to=uid).update({"assigned_to": None}, synchronize_session=False)
    db.query(StatusEvent).filter_by(actor_id=uid).update({"actor_id": None}, synchronize_session=False)

    delete_posts(db, [p.id for p in db.query(Post.id).filter_by(user_id=uid)])
    db.query(Comment).filter_by(user_id=uid).delete(synchronize_session=False)
    db.query(PostFlag).filter_by(user_id=uid).delete(synchronize_session=False)
    db.query(GroupMember).filter_by(user_id=uid).delete(synchronize_session=False)
    for g in db.query(Group).filter_by(created_by=uid).all():
        heir = db.query(GroupMember).filter_by(group_id=g.id).order_by(GroupMember.id).first()
        if heir:  # hand the group to its longest-standing member
            g.created_by = heir.user_id
        else:
            delete_posts(db, [p.id for p in db.query(Post.id).filter_by(group_id=g.id)])
            db.delete(g)
    db.flush()

    for model in (DeviceToken, Notification, PointEvent, Badge, EmergencyContact, SosAlert, ChatMessage):
        db.query(model).filter_by(user_id=uid).delete(synchronize_session=False)
    db.query(OtpCode).filter_by(phone=user.phone).delete(synchronize_session=False)
    db.delete(user)
    db.commit()
    for name in files:  # only after the DB commit succeeded
        (Path(settings.UPLOAD_DIR) / name).unlink(missing_ok=True)
