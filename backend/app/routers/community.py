"""Community & Gamification: groups, posts, comments, points, badges, leaderboard."""
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field
from sqlalchemy import func
from sqlalchemy.orm import Session

from ..db import get_db
from ..deps import current_user, staff_user
from ..models import Badge, Comment, Group, GroupMember, PointEvent, Post, PostFlag, User
from ..services.account import delete_posts
from ..services.points import BADGES, award

router = APIRouter(tags=["community"])


class GroupCreate(BaseModel):
    name: str = Field(min_length=3, max_length=100)
    description: str = ""


class Body(BaseModel):
    body: str = Field(min_length=1, max_length=2000)


class FlagIn(BaseModel):
    reason: str = Field(default="", max_length=300)


def _member(db: Session, group_id: int, user: User) -> None:
    if not db.query(GroupMember).filter_by(group_id=group_id, user_id=user.id).first():
        raise HTTPException(403, "Join the group first")


@router.post("/groups", status_code=201)
def create_group(body: GroupCreate, user: User = Depends(current_user), db: Session = Depends(get_db)):
    if db.query(Group).filter_by(name=body.name).first():
        raise HTTPException(409, "Group name taken")
    g = Group(name=body.name, description=body.description, created_by=user.id)
    db.add(g)
    db.flush()
    db.add(GroupMember(group_id=g.id, user_id=user.id))
    db.commit()
    return {"id": g.id, "name": g.name, "description": g.description}


@router.get("/groups")
def list_groups(user: User = Depends(current_user), db: Session = Depends(get_db)):
    mine = {m.group_id for m in db.query(GroupMember).filter_by(user_id=user.id)}
    counts = dict(db.query(GroupMember.group_id, func.count()).group_by(GroupMember.group_id).all())
    return [{"id": g.id, "name": g.name, "description": g.description,
             "members": counts.get(g.id, 0), "joined": g.id in mine}
            for g in db.query(Group).order_by(Group.id.desc()).limit(200)]


@router.post("/groups/{group_id}/join")
def join(group_id: int, user: User = Depends(current_user), db: Session = Depends(get_db)):
    if not db.get(Group, group_id):
        raise HTTPException(404, "Group not found")
    if not db.query(GroupMember).filter_by(group_id=group_id, user_id=user.id).first():
        db.add(GroupMember(group_id=group_id, user_id=user.id))
        db.commit()
    return {"joined": True}


@router.delete("/groups/{group_id}/join")
def leave(group_id: int, user: User = Depends(current_user), db: Session = Depends(get_db)):
    db.query(GroupMember).filter_by(group_id=group_id, user_id=user.id).delete()
    db.commit()
    return {"joined": False}


@router.post("/groups/{group_id}/posts", status_code=201)
def create_post(group_id: int, body: Body, user: User = Depends(current_user), db: Session = Depends(get_db)):
    _member(db, group_id, user)
    p = Post(group_id=group_id, user_id=user.id, body=body.body)
    db.add(p)
    db.flush()
    award(db, user, "post_created", p.id)
    db.commit()
    return {"id": p.id}


@router.get("/groups/{group_id}/posts")
def list_posts(group_id: int, limit: int = 50, before_id: int | None = None,
               user: User = Depends(current_user), db: Session = Depends(get_db)):
    _member(db, group_id, user)
    q = db.query(Post, User.name).join(User, User.id == Post.user_id).filter(Post.group_id == group_id)
    if before_id:
        q = q.filter(Post.id < before_id)
    # posts this user reported stay hidden for them
    q = q.filter(Post.id.notin_(db.query(PostFlag.post_id).filter(PostFlag.user_id == user.id)))
    rows = q.order_by(Post.id.desc()).limit(min(limit, 100)).all()
    ccount = dict(db.query(Comment.post_id, func.count()).filter(
        Comment.post_id.in_([p.id for p, _ in rows] or [0])).group_by(Comment.post_id).all())
    return [{"id": p.id, "author": n or "Citizen", "body": p.body, "created_at": p.created_at,
             "comments": ccount.get(p.id, 0)} for p, n in rows]


@router.post("/posts/{post_id}/comments", status_code=201)
def add_comment(post_id: int, body: Body, user: User = Depends(current_user), db: Session = Depends(get_db)):
    p = db.get(Post, post_id)
    if not p:
        raise HTTPException(404, "Post not found")
    _member(db, p.group_id, user)
    c = Comment(post_id=post_id, user_id=user.id, body=body.body)
    db.add(c)
    db.commit()
    return {"id": c.id}


@router.get("/posts/{post_id}/comments")
def list_comments(post_id: int, user: User = Depends(current_user), db: Session = Depends(get_db)):
    p = db.get(Post, post_id)
    if not p:
        raise HTTPException(404, "Post not found")
    _member(db, p.group_id, user)
    rows = (db.query(Comment, User.name).join(User, User.id == Comment.user_id)
            .filter(Comment.post_id == post_id).order_by(Comment.id).all())
    return [{"id": c.id, "author": n or "Citizen", "body": c.body, "created_at": c.created_at} for c, n in rows]


@router.post("/posts/{post_id}/report", status_code=201)
def report_post(post_id: int, body: FlagIn, user: User = Depends(current_user), db: Session = Depends(get_db)):
    p = db.get(Post, post_id)
    if not p:
        raise HTTPException(404, "Post not found")
    _member(db, p.group_id, user)
    if not db.query(PostFlag).filter_by(post_id=post_id, user_id=user.id).first():
        db.add(PostFlag(post_id=post_id, user_id=user.id, reason=body.reason))
        db.commit()
    return {"reported": True}


@router.get("/leaderboard")
def leaderboard(limit: int = 20, user: User = Depends(current_user), db: Session = Depends(get_db)):
    top = db.query(User).filter(User.role == "citizen").order_by(User.points.desc(), User.id).limit(min(limit, 100)).all()
    rank = db.query(func.count(User.id)).filter(User.role == "citizen", User.points > user.points).scalar() + 1
    return {"top": [{"rank": i + 1, "name": u.name or "Citizen", "points": u.points} for i, u in enumerate(top)],
            "me": {"rank": rank, "points": user.points}}


@router.get("/me/gamification")
def my_gamification(user: User = Depends(current_user), db: Session = Depends(get_db)):
    badges = db.query(Badge).filter_by(user_id=user.id).all()
    events = db.query(PointEvent).filter_by(user_id=user.id).order_by(PointEvent.id.desc()).limit(30).all()
    return {"points": user.points,
            "badges": [{"code": b.code, "title": BADGES.get(b.code, b.code), "awarded_at": b.awarded_at} for b in badges],
            "recent": [{"points": e.points, "reason": e.reason, "at": e.created_at} for e in events]}


# ---------------- Moderation (staff) ----------------
admin = APIRouter(prefix="/admin", tags=["admin"])


@admin.get("/flags")
def flagged_posts(_: User = Depends(staff_user), db: Session = Depends(get_db)):
    rows = (db.query(Post, User.name, func.count(PostFlag.id))
            .join(PostFlag, PostFlag.post_id == Post.id).join(User, User.id == Post.user_id)
            .group_by(Post.id, User.name).order_by(func.count(PostFlag.id).desc()).limit(200).all())
    return [{"post_id": p.id, "group_id": p.group_id, "author": n or "Citizen", "body": p.body,
             "flags": c, "created_at": p.created_at} for p, n, c in rows]


@admin.delete("/posts/{post_id}")
def remove_post(post_id: int, _: User = Depends(staff_user), db: Session = Depends(get_db)):
    p = db.get(Post, post_id)
    if not p:
        raise HTTPException(404, "Post not found")
    delete_posts(db, [post_id])
    db.commit()
    return {"ok": True}
