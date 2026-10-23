"""Emergency SOS: instant alert to emergency contacts + control room (staff)."""
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field
from sqlalchemy.orm import Session

from ..db import get_db
from ..deps import current_user, staff_user
from ..models import EmergencyContact, SosAlert, User
from ..services.notify import notify_user, sms_sender

router = APIRouter(tags=["sos"])
MAX_CONTACTS = 5


class ContactIn(BaseModel):
    name: str = Field(min_length=1, max_length=100)
    phone: str = Field(min_length=8, max_length=20)


class SosIn(BaseModel):
    lat: float | None = Field(default=None, ge=-90, le=90)
    lng: float | None = Field(default=None, ge=-180, le=180)
    message: str = ""


@router.get("/sos/contacts")
def list_contacts(user: User = Depends(current_user), db: Session = Depends(get_db)):
    return [{"id": c.id, "name": c.name, "phone": c.phone} for c in db.query(EmergencyContact).filter_by(user_id=user.id)]


@router.post("/sos/contacts", status_code=201)
def add_contact(body: ContactIn, user: User = Depends(current_user), db: Session = Depends(get_db)):
    if db.query(EmergencyContact).filter_by(user_id=user.id).count() >= MAX_CONTACTS:
        raise HTTPException(400, f"Max {MAX_CONTACTS} contacts")
    c = EmergencyContact(user_id=user.id, **body.model_dump())
    db.add(c)
    db.commit()
    return {"id": c.id}


@router.delete("/sos/contacts/{contact_id}")
def delete_contact(contact_id: int, user: User = Depends(current_user), db: Session = Depends(get_db)):
    db.query(EmergencyContact).filter_by(id=contact_id, user_id=user.id).delete()
    db.commit()
    return {"ok": True}


@router.post("/sos", status_code=201)
def trigger(body: SosIn, user: User = Depends(current_user), db: Session = Depends(get_db)):
    a = SosAlert(user_id=user.id, **body.model_dump())
    db.add(a)
    db.flush()
    where = f"https://maps.google.com/?q={body.lat},{body.lng}" if body.lat is not None and body.lng is not None else "location unavailable"
    text = f"EMERGENCY: {user.name or user.phone} needs help. {body.message} {where}".strip()
    contacts = db.query(EmergencyContact).filter_by(user_id=user.id).all()
    for c in contacts:
        sms_sender.send(c.phone, text)
    # control room: every staff user gets a high-priority in-app + push alert
    for s in db.query(User).filter(User.role.in_(["officer", "admin"])):
        notify_user(db, s.id, "SOS ALERT", text, kind="sos", ref_id=a.id)
    db.commit()
    return {"id": a.id, "status": a.status, "contacts_alerted": len(contacts)}


@router.get("/admin/sos")
def active_alerts(status: str = "active", _: User = Depends(staff_user), db: Session = Depends(get_db)):
    rows = db.query(SosAlert, User).join(User, User.id == SosAlert.user_id).filter(SosAlert.status == status).order_by(SosAlert.id.desc()).all()
    return [{"id": a.id, "user": u.name or u.phone, "phone": u.phone, "lat": a.lat, "lng": a.lng,
             "message": a.message, "status": a.status, "created_at": a.created_at} for a, u in rows]


@router.patch("/admin/sos/{alert_id}")
def update_alert(alert_id: int, status: str, staff: User = Depends(staff_user), db: Session = Depends(get_db)):
    if status not in ("acknowledged", "closed"):
        raise HTTPException(400, "status must be acknowledged or closed")
    a = db.get(SosAlert, alert_id)
    if not a:
        raise HTTPException(404, "Alert not found")
    a.status = status
    notify_user(db, a.user_id, "Help is on the way" if status == "acknowledged" else "SOS closed",
                "Your emergency alert was " + status, kind="sos", ref_id=a.id)
    db.commit()
    return {"id": a.id, "status": a.status}
