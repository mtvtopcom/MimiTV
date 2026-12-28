"""
MimiTV 示例后端 API（公开仓库版）

仅提供本地示例数据接口，不包含业务源抓取逻辑。
"""
import json
import logging
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, Query, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from sqlalchemy import create_engine, desc
from sqlalchemy.orm import sessionmaker, Session

from models import Article, Base, SYNC_DATABASE_URL

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

engine = create_engine(SYNC_DATABASE_URL)
Base.metadata.create_all(engine)
SessionLocal = sessionmaker(bind=engine)


def get_db() -> Session:
    """获取数据库会话。"""
    db = SessionLocal()
    try:
        return db
    finally:
        pass


def models_db_path() -> str:
    """返回当前使用的数据库文件路径（与 models.py 一致）。"""
    import os
    return os.getenv("MIMITV_DB_PATH", "./mimitv.db")


def _sync_data_json() -> None:
    """从 data.json 同步示例数据到数据库。"""
    data_json = Path(__file__).parent / "data.json"
    if not data_json.exists():
        logger.info("未找到 data.json，跳过数据同步")
        return
    try:
        from import_json import import_data
        import_data(str(data_json), models_db_path(), clear=True)
        logger.info("示例数据已同步到数据库")
    except Exception as error:
        logger.error("同步 data.json 失败: %s", error)


@asynccontextmanager
async def lifespan(app: FastAPI):
    """应用生命周期。"""
    _sync_data_json()
    logger.info("MimiTV 示例 API 启动")
    yield
    logger.info("MimiTV 示例 API 关闭")


app = FastAPI(
    title="MimiTV Example API",
    description="MimiTV 公开仓库示例数据接口",
    version="2.0.0",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


class ArticleListItem(BaseModel):
    """文章列表项响应模型。"""

    id: int
    archive_id: str
    title: str
    cover_image: str
    author: str
    publish_date: str
    categories: str
    has_video: bool


class ArticleDetail(BaseModel):
    """文章详情响应模型。"""

    id: int
    archive_id: str
    title: str
    cover_image: str
    author: str
    publish_date: str
    categories: str
    description: str
    images: list[str]
    video_url: str
    video_type: str


class PaginatedResponse(BaseModel):
    """分页响应模型。"""

    total: int
    page: int
    page_size: int
    total_pages: int
    items: list[ArticleListItem]


@app.get("/api/articles", response_model=PaginatedResponse)
def get_articles(
    page: int = Query(1, ge=1, description="页码"),
    page_size: int = Query(20, ge=1, le=100, description="每页数量"),
    category: str = Query("", description="分类过滤"),
    keyword: str = Query("", description="关键词搜索"),
):
    """
    获取文章列表。

    @param page 页码
    @param page_size 每页数量
    @param category 分类过滤
    @param keyword 关键词搜索
    """
    db = SessionLocal()
    try:
        query = db.query(Article).filter(Article.is_crawled == True)

        if category:
            query = query.filter(Article.categories.contains(category))
        if keyword:
            query = query.filter(Article.title.contains(keyword))

        total = query.count()
        total_pages = (total + page_size - 1) // page_size

        articles = (
            query.order_by(desc(Article.id))
            .offset((page - 1) * page_size)
            .limit(page_size)
            .all()
        )

        items = [
            ArticleListItem(
                id=article.id,
                archive_id=article.archive_id,
                title=article.title,
                cover_image=article.cover_image or "",
                author=article.author or "",
                publish_date=article.publish_date or "",
                categories=article.categories or "",
                has_video=bool(article.video_url),
            )
            for article in articles
        ]

        return PaginatedResponse(
            total=total,
            page=page,
            page_size=page_size,
            total_pages=total_pages,
            items=items,
        )
    finally:
        db.close()


@app.get("/api/articles/{archive_id}", response_model=ArticleDetail)
def get_article_detail(archive_id: str):
    """
    获取文章详情（包含图片和视频）。

    @param archive_id 文章归档 ID
    """
    db = SessionLocal()
    try:
        article = db.query(Article).filter_by(archive_id=archive_id).first()
        if not article:
            raise HTTPException(status_code=404, detail="文章不存在")

        images: list[str]
        try:
            images = json.loads(article.images) if article.images else []
        except json.JSONDecodeError:
            images = []

        return ArticleDetail(
            id=article.id,
            archive_id=article.archive_id,
            title=article.title,
            cover_image=article.cover_image or "",
            author=article.author or "",
            publish_date=article.publish_date or "",
            categories=article.categories or "",
            description=article.description or "",
            images=images,
            video_url=article.video_url or "",
            video_type=article.video_type or "hls",
        )
    finally:
        db.close()


@app.get("/api/categories")
def get_categories():
    """获取分类列表。"""
    db = SessionLocal()
    try:
        articles = db.query(Article.categories).filter(Article.is_crawled == True).all()
        category_set = set()
        for (categories,) in articles:
            if categories:
                for category in categories.split(","):
                    normalized = category.strip()
                    if normalized:
                        category_set.add(normalized)
        return {"categories": sorted(category_set)}
    finally:
        db.close()


@app.post("/api/reload")
def reload_data():
    """重新从 data.json 加载示例数据。"""
    _sync_data_json()
    db = SessionLocal()
    try:
        total = db.query(Article).count()
        return {"message": f"示例数据已重新加载，共 {total} 条", "total": total}
    finally:
        db.close()


@app.get("/api/stats")
def get_stats():
    """获取数据统计。"""
    db = SessionLocal()
    try:
        total = db.query(Article).count()
        crawled = db.query(Article).filter(Article.is_crawled == True).count()
        with_video = db.query(Article).filter(Article.video_url != "").count()
        return {
            "total_articles": total,
            "crawled_articles": crawled,
            "articles_with_video": with_video,
        }
    finally:
        db.close()


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="0.0.0.0", port=8000)
