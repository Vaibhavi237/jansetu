import secrets
from datetime import datetime, timedelta, timezone

from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field
from sqlalchemy.orm import Session

from ..config import settings
from ..db import get_db
from ..deps import current_user
from ..models import DeviceToken, OtpCode, User
from ..services.account import delete_account
from ..security import make_token
from ..services.notify import sms_sender

router = APIRouter(prefix="/auth", tags=["auth"])


class OtpRequest(BaseModel):
    phone: str = Field(min_length=8, max_length=20)


class OtpVerify(OtpRequest):
    code: str = Field(min_length=4, max_length=6)
    name: str = ""


class ProfileUpdate(BaseModel):
    name: str | None = None
    language: str | None = None


class DeviceReg(BaseModel):
    token: str
    platform: str = "android"


def user_out(u: User) -> dict:
    return {"id": u.id, "phone": u.phone, "name": u.name, "role": u.role,
            "language": u.language, "points": u.points}


@router.post("/otp/request")
def request_otp(body: OtpRequest, db: Session = Depends(get_db)):
    active = db.query(OtpCode).filter(OtpCode.phone == body.phone,
                                      OtpCode.expires_at > datetime.now(timezone.utc)).count()
    if active >= settings.OTP_MAX_ACTIVE:
        raise HTTPException(429, "Too many codes requested. Try again in a few minutes.")
    code = f"{secrets.randbelow(1_000_000):06d}"
    db.add(OtpCode(phone=body.phone, code=code,
                   expires_at=datetime.now(timezone.utc) + timedelta(seconds=settings.OTP_TTL_SECONDS)))
    db.commit()
    sms_sender.send(body.phone, f"Your JanSetu OTP is {code}")
    out = {"sent": True}
    if settings.DEV_OTP_ECHO:
        out["dev_code"] = code
    return out


@router.post("/otp/verify")
def verify_otp(body: OtpVerify, db: Session = Depends(get_db)):
    # only the latest code is valid, and it locks after a few wrong guesses
    otp = db.query(OtpCode).filter_by(phone=body.phone, used=False).order_by(OtpCode.id.desc()).first()
    exp = otp.expires_at if otp else None
    if exp is not None and exp.tzinfo is None:
        exp = exp.replace(tzinfo=timezone.utc)
    if not otp or exp < datetime.now(timezone.utc) or otp.attempts >= settings.OTP_MAX_ATTEMPTS:
        raise HTTPException(400, "Invalid or expired OTP")
    if not secrets.compare_digest(otp.code, body.code):
        otp.attempts += 1
        db.commit()
        raise HTTPException(400, "Invalid or expired OTP")
    otp.used = True
    user = db.query(User).filter_by(phone=body.phone).first()
    if not user:
        admins = [p.strip() for p in settings.ADMIN_PHONES.split(",") if p.strip()]
        user = User(phone=body.phone, name=body.name,
                    role="admin" if body.phone in admins else "citizen")
        db.add(user)
    db.commit()
    return {"token": make_token(user.id), "user": user_out(user)}


@router.get("/me")
def me(user: User = Depends(current_user)):
    return user_out(user)


@router.patch("/me")
def update_me(body: ProfileUpdate, user: User = Depends(current_user), db: Session = Depends(get_db)):
    if body.name is not None:
        user.name = body.name
    if body.language is not None:
        user.language = body.language
    db.commit()
    return user_out(user)


@router.delete("/me")
def delete_me(user: User = Depends(current_user), db: Session = Depends(get_db)):
    """Permanently delete the account and everything tied to it (Google Play requirement)."""
    delete_account(db, user)
    return {"deleted": True}


@router.post("/device")
def register_device(body: DeviceReg, user: User = Depends(current_user), db: Session = Depends(get_db)):
    existing = db.query(DeviceToken).filter_by(token=body.token).first()
    if existing:
        existing.user_id = user.id
    else:
        db.add(DeviceToken(user_id=user.id, token=body.token, platform=body.platform))
    db.commit()
    return {"ok": True}
