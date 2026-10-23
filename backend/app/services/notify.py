"""Notification Module: in-app record + pluggable push/SMS senders.

Swap `PushSender` / `SmsSender` for FCM / an SMS gateway (MSG91, Twilio...) in prod.
Dev senders just log.
"""
import logging

from sqlalchemy.orm import Session

from ..models import DeviceToken, Notification

log = logging.getLogger("jansetu.notify")


class PushSender:
    def send(self, tokens: list[str], title: str, body: str, data: dict | None = None) -> None:
        for t in tokens:
            log.info("PUSH -> %s | %s | %s", t[:12], title, body)  # TODO: FCM


class SmsSender:
    def send(self, phone: str, text: str) -> None:
        log.info("SMS -> %s | %s", phone, text)  # TODO: SMS gateway


push_sender = PushSender()
sms_sender = SmsSender()


def notify_user(db: Session, user_id: int, title: str, body: str = "", kind: str = "info",
                ref_id: int | None = None, sms_phone: str | None = None) -> Notification:
    n = Notification(user_id=user_id, title=title, body=body, kind=kind, ref_id=ref_id)
    db.add(n)
    tokens = [t.token for t in db.query(DeviceToken).filter_by(user_id=user_id)]
    if tokens:
        push_sender.send(tokens, title, body, {"kind": kind, "ref_id": ref_id})
    if sms_phone:
        sms_sender.send(sms_phone, f"{title}: {body}")
    return n
