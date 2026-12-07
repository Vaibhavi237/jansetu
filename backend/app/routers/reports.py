"""Citizen Module (report, track) + Admin/Government Module (assign, status, analytics)."""
import uuid
from datetime import datetime, timedelta, timezone
from pathlib import Path

from fastapi import APIRouter, Depends, File, HTTPException, UploadFile
from pydantic import BaseModel, Field
from sqlalchemy import func
from sqlalchemy.orm import Session

from ..config import settings
from ..db import get_db
from ..deps import current_user, staff_user
from ..models import Report, ReportPhoto, StatusEvent, User
from ..services.notify import notify_user
from ..services import storage
from ..services.points import award

router = APIRouter(tags=["reports"])

CATEGORIES = ["water", "sanitation", "roads", "electricity", "garbage", "drainage", "streetlight", "other"]
STATUSES = ["submitted", "verified", "assigned", "in_progress", "resolved", "rejected"]
MAX_PHOTO = 4 * 1024 * 1024  # Vercel rejects request bodies over 4.5 MB


class ReportCreate(BaseModel):
    title: str = Field(min_length=3, max_length=200)
    description: str = ""
    category: str
    lat: float | None = Field(default=None, ge=-90, le=90)
    lng: float | None = Field(default=None, ge=-180, le=180)
    address: str = ""


class StatusChange(BaseModel):
    status: str
    note: str = ""


class Assign(BaseModel):
    officer_id: int
    note: str = ""


def report_out(r: Report, full: bool = False) -> dict:
    d = {"id": r.id, "title": r.title, "category": r.category, "status": r.status,
         "lat": r.lat, "lng": r.lng, "address": r.address, "assigned_to": r.assigned_to,
         "created_at": r.created_at, "updated_at": r.updated_at,
         "photo_count": len(r.photos), "photo": storage.url(r.photos[0].path) if r.photos else None}
    if full:
        d.update(description=r.description, user_id=r.user_id,
                 photos=[storage.url(p.path) for p in r.photos],
                 timeline=[{"status": e.status, "note": e.note, "at": e.created_at} for e in r.events])
    return d


def change_status(db: Session, r: Report, status: str, actor: User | None, note: str = "") -> None:
    if status not in STATUSES:
        raise HTTPException(400, f"status must be one of {STATUSES}")
    if r.status == status:
        return
    r.status = status
    db.add(StatusEvent(report_id=r.id, status=status, note=note, actor_id=actor.id if actor else None))
    if status == "resolved":
        r.resolved_at = datetime.now(timezone.utc)
    owner = db.get(User, r.user_id)
    notify_user(db, r.user_id, f"Report #{r.id} {status.replace('_', ' ')}", note or r.title,
                kind="report_status", ref_id=r.id,
                sms_phone=owner.phone if status in ("resolved", "rejected") else None)
    if status == "verified":
        award(db, owner, "report_verified", r.id)
    elif status == "resolved":
        award(db, owner, "report_resolved", r.id)


# ---------------- Citizen ----------------
@router.get("/meta/categories")
def categories():
    return {"categories": CATEGORIES, "statuses": STATUSES}


@router.post("/reports", status_code=201)
def create_report(body: ReportCreate, user: User = Depends(current_user), db: Session = Depends(get_db)):
    if body.category not in CATEGORIES:
        raise HTTPException(400, f"category must be one of {CATEGORIES}")
    since = datetime.now(timezone.utc) - timedelta(days=1)
    if db.query(Report).filter(Report.user_id == user.id, Report.created_at > since).count() >= settings.REPORTS_PER_DAY:
        raise HTTPException(429, "Daily report limit reached. Try again tomorrow.")
    r = Report(user_id=user.id, **body.model_dump())
    db.add(r)
    db.flush()
    db.add(StatusEvent(report_id=r.id, status="submitted", actor_id=user.id))
    award(db, user, "report_submitted", r.id)
    notify_user(db, user.id, f"Report #{r.id} received", r.title, kind="report_status", ref_id=r.id)
    db.commit()
    db.refresh(r)
    return report_out(r, full=True)


@router.post("/reports/{report_id}/photo", status_code=201)
async def add_photo(report_id: int, file: UploadFile = File(...),
                    user: User = Depends(current_user), db: Session = Depends(get_db)):
    r = db.get(Report, report_id)
    if not r or (r.user_id != user.id and user.role == "citizen"):
        raise HTTPException(404, "Report not found")
    if not (file.content_type or "").startswith("image/"):
        raise HTTPException(400, "Image files only")
    data = await file.read()
    if len(data) > MAX_PHOTO:
        raise HTTPException(413, "Photo too large (4 MB max)")
    ext = Path(file.filename or "x.jpg").suffix.lower()
    if ext not in (".jpg", ".jpeg", ".png", ".webp"):
        ext = ".jpg"
    name = f"{uuid.uuid4().hex}{ext}"
    storage.save(name, data, file.content_type or "image/jpeg")
    db.add(ReportPhoto(report_id=r.id, path=name))
    db.commit()
    return {"url": storage.url(name)}


@router.get("/reports")
def my_reports(status: str | None = None, user: User = Depends(current_user), db: Session = Depends(get_db)):
    q = db.query(Report).filter_by(user_id=user.id)
    if status:
        q = q.filter_by(status=status)
    return [report_out(r) for r in q.order_by(Report.id.desc()).limit(200)]


@router.get("/reports/{report_id}")
def report_detail(report_id: int, user: User = Depends(current_user), db: Session = Depends(get_db)):
    r = db.get(Report, report_id)
    if not r or (r.user_id != user.id and user.role == "citizen"):
        raise HTTPException(404, "Report not found")
    return report_out(r, full=True)


# ---------------- Admin / Government ----------------
admin = APIRouter(prefix="/admin", tags=["admin"])


@admin.get("/reports")
def admin_reports(status: str | None = None, category: str | None = None,
                  assigned_to: int | None = None, limit: int = 100, offset: int = 0,
                  _: User = Depends(staff_user), db: Session = Depends(get_db)):
    q = db.query(Report)
    if status:
        q = q.filter_by(status=status)
    if category:
        q = q.filter_by(category=category)
    if assigned_to:
        q = q.filter_by(assigned_to=assigned_to)
    return [report_out(r) for r in q.order_by(Report.id.desc()).offset(offset).limit(min(limit, 500))]


@admin.patch("/reports/{report_id}/status")
def set_status(report_id: int, body: StatusChange, staff: User = Depends(staff_user),
               db: Session = Depends(get_db)):
    r = db.get(Report, report_id)
    if not r:
        raise HTTPException(404, "Report not found")
    if staff.role == "officer" and r.assigned_to != staff.id:
        raise HTTPException(403, "Not assigned to you")
    change_status(db, r, body.status, staff, body.note)
    db.commit()
    return report_out(r, full=True)


@admin.post("/reports/{report_id}/assign")
def assign(report_id: int, body: Assign, staff: User = Depends(staff_user), db: Session = Depends(get_db)):
    if staff.role != "admin":
        raise HTTPException(403, "Admin only")
    r = db.get(Report, report_id)
    officer = db.get(User, body.officer_id)
    if not r or not officer or officer.role not in ("officer", "admin"):
        raise HTTPException(404, "Report or officer not found")
    r.assigned_to = officer.id
    change_status(db, r, "assigned", staff, body.note or f"Assigned to {officer.name or officer.phone}")
    notify_user(db, officer.id, f"Report #{r.id} assigned to you", r.title, kind="assignment", ref_id=r.id)
    db.commit()
    return report_out(r, full=True)


@admin.post("/users/{user_id}/role")
def set_role(user_id: int, role: str, staff: User = Depends(staff_user), db: Session = Depends(get_db)):
    if staff.role != "admin":
        raise HTTPException(403, "Admin only")
    if role not in ("citizen", "officer", "admin"):
        raise HTTPException(400, "bad role")
    u = db.get(User, user_id)
    if not u:
        raise HTTPException(404, "User not found")
    u.role = role
    db.commit()
    return {"id": u.id, "role": u.role}


@admin.get("/officers")
def officers(_: User = Depends(staff_user), db: Session = Depends(get_db)):
    return [{"id": u.id, "name": u.name, "phone": u.phone, "role": u.role}
            for u in db.query(User).filter(User.role.in_(["officer", "admin"]))]


@admin.get("/analytics")
def analytics(_: User = Depends(staff_user), db: Session = Depends(get_db)):
    by_status = dict(db.query(Report.status, func.count()).group_by(Report.status).all())
    by_category = dict(db.query(Report.category, func.count()).group_by(Report.category).all())
    resolved = db.query(Report).filter(Report.resolved_at.isnot(None)).all()
    hrs = []
    for r in resolved:
        c, e = r.created_at, r.resolved_at
        c = c.replace(tzinfo=timezone.utc) if c.tzinfo is None else c
        e = e.replace(tzinfo=timezone.utc) if e.tzinfo is None else e
        hrs.append((e - c).total_seconds() / 3600)
    total = sum(by_status.values())
    return {"total": total, "by_status": by_status, "by_category": by_category,
            "open": total - by_status.get("resolved", 0) - by_status.get("rejected", 0),
            "avg_resolution_hours": round(sum(hrs) / len(hrs), 2) if hrs else None,
            "users": db.query(func.count(User.id)).scalar()}
