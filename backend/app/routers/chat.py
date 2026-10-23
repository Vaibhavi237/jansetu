"""AI Chatbot Module: Jal Saathi."""
from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field
from sqlalchemy.orm import Session

from ..db import get_db
from ..deps import current_user
from ..models import ChatMessage, User
from ..services import chatbot

router = APIRouter(prefix="/chat", tags=["chatbot"])


class ChatIn(BaseModel):
    message: str = Field(min_length=1, max_length=1000)


@router.post("")
async def chat(body: ChatIn, user: User = Depends(current_user), db: Session = Depends(get_db)):
    rows = db.query(ChatMessage).filter_by(user_id=user.id).order_by(ChatMessage.id.desc()).limit(12).all()
    history = [{"role": m.role, "content": m.content} for m in reversed(rows)]
    answer = await chatbot.reply(history, body.message)
    db.add(ChatMessage(user_id=user.id, role="user", content=body.message))
    db.add(ChatMessage(user_id=user.id, role="assistant", content=answer))
    db.commit()
    return {"reply": answer}


@router.get("/history")
def history(limit: int = 50, user: User = Depends(current_user), db: Session = Depends(get_db)):
    rows = db.query(ChatMessage).filter_by(user_id=user.id).order_by(ChatMessage.id.desc()).limit(min(limit, 200)).all()
    return [{"role": m.role, "content": m.content, "at": m.created_at} for m in reversed(rows)]
