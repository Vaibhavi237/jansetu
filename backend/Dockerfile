# Runs on any container host (Hugging Face Spaces, Koyeb, Google Cloud Run, ...).
FROM python:3.12-slim
# Hugging Face Spaces run the container as user 1000, so the app (and its uploads folder) must belong to it.
RUN useradd -m -u 1000 user
WORKDIR /home/user/app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY --chown=user app ./app
RUN mkdir -p uploads && chown -R user /home/user/app
USER user
ENV PORT=8000
EXPOSE 8000
CMD uvicorn app.main:app --host 0.0.0.0 --port $PORT
