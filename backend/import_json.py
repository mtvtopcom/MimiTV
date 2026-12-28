"""
从 data.json 导入数据到 SQLite 数据库。

用法：
    python3 import_json.py                       # 读取 data.json，写入 MIMITV_DB_PATH（默认 ./mimitv.db）
    python3 import_json.py --json my.json         # 指定 JSON 文件
    python3 import_json.py --db ./demo.db          # 指定数据库文件
    python3 import_json.py --clear                 # 导入前清空旧数据

data.json 格式见文件内的示例条目。
"""
import argparse
import json
import os
import sys
from datetime import datetime

from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker

from models import Article, Base


def load_json(json_path: str) -> list[dict]:
    """读取并校验 JSON 数据文件"""
    if not os.path.exists(json_path):
        print(f"错误: 找不到文件 {json_path}")
        sys.exit(1)

    with open(json_path, "r", encoding="utf-8") as f:
        data = json.load(f)

    if not isinstance(data, list):
        print("错误: data.json 顶层必须是数组 []")
        sys.exit(1)

    return data


def import_data(json_path: str, db_path: str, clear: bool = False) -> None:
    """
    将 JSON 数据导入数据库

    @param json_path - JSON 文件路径
    @param db_path - SQLite 数据库文件路径
    @param clear - 是否在导入前清空旧数据
    """
    items = load_json(json_path)
    if not items:
        print("JSON 文件为空，无数据可导入")
        return

    engine = create_engine(f"sqlite:///{db_path}")
    Base.metadata.create_all(engine)
    session = sessionmaker(bind=engine)()

    try:
        if clear:
            deleted = session.query(Article).delete()
            session.commit()
            print(f"已清空旧数据（{deleted} 条）")

        added = 0
        updated = 0
        skipped = 0
        now = datetime.now()

        for item in items:
            archive_id = str(item.get("id", "")).strip()
            if not archive_id:
                print(f"  跳过: 缺少 id 字段 -> {item.get('title', '(无标题)')}")
                skipped += 1
                continue

            # images 字段：接受数组或已序列化的 JSON 字符串
            images_raw = item.get("images", [])
            if isinstance(images_raw, list):
                images_json = json.dumps(images_raw, ensure_ascii=False)
            elif isinstance(images_raw, str):
                images_json = images_raw
            else:
                images_json = "[]"

            existing = session.query(Article).filter_by(archive_id=archive_id).first()

            if existing:
                existing.title = item.get("title", existing.title)
                existing.cover_image = item.get("cover_image", existing.cover_image)
                existing.author = item.get("author", existing.author)
                existing.publish_date = item.get("publish_date", existing.publish_date)
                existing.categories = item.get("categories", existing.categories)
                existing.description = item.get("description", existing.description)
                existing.images = images_json
                existing.video_url = item.get("video_url", existing.video_url)
                existing.video_type = item.get("video_type", existing.video_type)
                existing.is_crawled = True
                existing.updated_at = now
                updated += 1
            else:
                article = Article(
                    archive_id=archive_id,
                    title=item.get("title", "未命名"),
                    url=item.get("url", ""),
                    cover_image=item.get("cover_image", ""),
                    author=item.get("author", ""),
                    publish_date=item.get("publish_date", ""),
                    categories=item.get("categories", ""),
                    description=item.get("description", ""),
                    images=images_json,
                    video_url=item.get("video_url", ""),
                    video_type=item.get("video_type", "hls"),
                    is_crawled=True,
                    created_at=now,
                    updated_at=now,
                )
                session.add(article)
                added += 1

        session.commit()
        total = session.query(Article).count()
        print(f"导入完成: 新增 {added} 条，更新 {updated} 条，跳过 {skipped} 条 | 数据库共 {total} 条")

    finally:
        session.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="从 JSON 文件导入数据到 MimiTV 数据库")
    parser.add_argument("--json", default="data.json", help="JSON 数据文件路径（默认 data.json）")
    parser.add_argument("--db", default=os.getenv("MIMITV_DB_PATH", "./mimitv.db"), help="数据库文件路径")
    parser.add_argument("--clear", action="store_true", help="导入前清空旧数据")
    args = parser.parse_args()

    print(f"数据文件: {args.json}")
    print(f"数据库: {args.db}")
    import_data(args.json, args.db, args.clear)
