"""
数据库模型定义
使用 SQLAlchemy ORM 管理数据持久化
"""
from sqlalchemy import Column, Integer, String, Text, DateTime, Boolean, create_engine
from sqlalchemy.ext.declarative import declarative_base
from sqlalchemy.orm import sessionmaker
import os
from datetime import datetime

Base = declarative_base()

# 数据库文件路径，可通过环境变量 MIMITV_DB_PATH 切换（如演示数据使用独立的 demo.db）
DB_PATH = os.getenv("MIMITV_DB_PATH", "./mimitv.db")
DATABASE_URL = f"sqlite+aiosqlite:///{DB_PATH}"
SYNC_DATABASE_URL = f"sqlite:///{DB_PATH}"


class Article(Base):
    """文章/条目模型"""
    __tablename__ = "articles"

    id = Column(Integer, primary_key=True, autoincrement=True)
    archive_id = Column(String(20), unique=True, nullable=False, index=True)
    title = Column(String(500), nullable=False)
    url = Column(String(500), nullable=False)
    cover_image = Column(String(500), default="")
    author = Column(String(100), default="")
    publish_date = Column(String(50), default="")
    categories = Column(String(200), default="")
    description = Column(Text, default="")
    images = Column(Text, default="[]")
    video_url = Column(String(1000), default="")
    video_type = Column(String(20), default="hls")
    is_crawled = Column(Boolean, default=False)
    created_at = Column(DateTime, default=datetime.now)
    updated_at = Column(DateTime, default=datetime.now, onupdate=datetime.now)


def init_sync_db():
    """同步初始化数据库（用于爬虫）"""
    engine = create_engine(SYNC_DATABASE_URL)
    Base.metadata.create_all(engine)
    return sessionmaker(bind=engine)
