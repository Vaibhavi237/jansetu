from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")
    DATABASE_URL: str = "sqlite:///./jansetu.db"
    JWT_SECRET: str = "dev-secret-change-me"
    JWT_EXPIRE_MINUTES: int = 60 * 24 * 7
    DEV_OTP_ECHO: bool = True  # return OTP in API response (dev only)
    OTP_TTL_SECONDS: int = 300
    ADMIN_PHONES: str = ""  # comma separated; get admin role on first login
    ANTHROPIC_API_KEY: str = ""
    CHAT_MODEL: str = "claude-sonnet-4-6"
    UPLOAD_DIR: str = "./uploads"
    # Supabase Storage for photos (needed on Vercel, which has no lasting disk). Empty = keep photos in UPLOAD_DIR.
    SUPABASE_URL: str = ""
    SUPABASE_SERVICE_KEY: str = ""
    SUPABASE_BUCKET: str = "report-photos"
    OTP_MAX_ACTIVE: int = 5  # unexpired codes allowed per phone (limits OTP spam)
    OTP_MAX_ATTEMPTS: int = 5  # wrong guesses allowed per code
    REPORTS_PER_DAY: int = 20  # per-user submission cap
    SUPPORT_EMAIL: str = "support@example.com"  # shown on /legal pages
    CORS_ORIGINS: str = "*"  # comma separated; restrict in production


settings = Settings()
