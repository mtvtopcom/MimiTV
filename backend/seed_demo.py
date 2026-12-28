"""
演示数据生成脚本
使用公开的开源影片测试流与本机生成的占位图，写入独立的演示数据库，
用于在不依赖任何第三方站点的情况下验证 TV 端完整链路（列表 → 详情 → 播放）。

用法:
    python3 seed_demo.py --base-url http://192.168.1.215:8000
    MIMITV_DB_PATH=./demo.db uvicorn main:app --host 0.0.0.0 --port 8000
"""
import argparse
import colorsys
import json
import os
import struct
import zlib
from datetime import datetime, timedelta
from pathlib import Path

# 必须在导入 models 之前设置，避免演示数据误写入正式数据库
os.environ.setdefault("MIMITV_DB_PATH", "./demo.db")

from models import Article, init_sync_db  # noqa: E402

STATIC_DEMO_DIR = Path(__file__).parent / "static" / "demo"
DEMO_ID_BASE = 900000
DEMO_ARTICLE_COUNT = 24
DETAIL_IMAGE_COUNT = 5
COVER_SIZE = (480, 270)
LANDSCAPE_SIZE = (800, 450)
PORTRAIT_SIZE = (450, 800)
GLYPH_WIDTH = 5
GLYPH_HEIGHT = 7
GLYPH_SPACING = 1
TEXT_HEIGHT_RATIO = 0.5
WHITE_PIXEL = b"\xff\xff\xff"
PUBLISH_START = datetime(2026, 12, 4, 12, 0, 0)

# 5x7 点阵字体，仅包含数字与连字符
GLYPH_FONT = {
    "0": ["01110", "10001", "10011", "10101", "11001", "10001", "01110"],
    "1": ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    "2": ["01110", "10001", "00001", "00010", "00100", "01000", "11111"],
    "3": ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    "4": ["00010", "00110", "01010", "10010", "11111", "00010", "00010"],
    "5": ["11111", "10000", "11110", "00001", "00001", "10001", "01110"],
    "6": ["00110", "01000", "10000", "11110", "10001", "10001", "01110"],
    "7": ["11111", "00001", "00010", "00100", "01000", "01000", "01000"],
    "8": ["01110", "10001", "10001", "01110", "10001", "10001", "01110"],
    "9": ["01110", "10001", "10001", "01111", "00001", "00010", "01100"],
    "-": ["00000", "00000", "00000", "11111", "00000", "00000", "00000"],
}

# 公开的开源影片 / 测试流（均为官方提供的演示资源）
DEMO_SOURCES = [
    {
        "name": "大雄兔 Big Buck Bunny",
        "categories": "动画短片,开源影片",
        "author": "Blender Foundation",
        "video_url": "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
        "video_type": "hls",
        "description": "Blender 基金会出品的开源动画短片（CC BY 3.0），视频为 Mux 提供的 HLS 测试流。",
        "hue": 210,
    },
    {
        "name": "钢铁之泪 Tears of Steel",
        "categories": "科幻短片,开源影片",
        "author": "Blender Foundation",
        "video_url": "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/"
                     "tears-of-steel.ism/.m3u8",
        "video_type": "hls",
        "description": "Blender 基金会出品的开源科幻短片（CC BY 3.0），视频为 Unified Streaming 提供的 HLS 测试流。",
        "hue": 20,
    },
    {
        "name": "BipBop 测试卡",
        "categories": "测试信号",
        "author": "Apple",
        "video_url": "https://devstreaming-cdn.apple.com/videos/streaming/examples/"
                     "img_bipbop_adv_example_ts/master.m3u8",
        "video_type": "hls",
        "description": "Apple 官方提供的 HLS 多码率测试流，用于验证码率切换与播放控制。",
        "hue": 120,
    },
    {
        "name": "花朵 Flower",
        "categories": "自然风光",
        "author": "MDN Web Docs",
        "video_url": "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4",
        "video_type": "mp4",
        "description": "MDN 提供的 CC0 公共领域示例视频（MP4），用于验证非 HLS 的播放路径。",
        "hue": 320,
    },
]


def hsv_to_rgb(hue: int, saturation: float, value: float) -> tuple[int, int, int]:
    """
    HSV 转 8 位 RGB
    @param hue - 色相（任意整数，自动取模 360）
    @param saturation - 饱和度（0-1）
    @param value - 明度（0-1）
    @returns (R, G, B)
    """
    red, green, blue = colorsys.hsv_to_rgb((hue % 360) / 360, saturation, value)
    return int(red * 255), int(green * 255), int(blue * 255)


def build_png(width: int, height: int, hue: int, label: str) -> bytes:
    """
    生成带数字标签的渐变占位图（纯标准库实现，无需 Pillow）
    @param width - 图片宽度
    @param height - 图片高度
    @param hue - 渐变主色相
    @param label - 居中显示的文字（仅支持数字与连字符）
    @returns PNG 二进制数据
    """
    top_color = hsv_to_rgb(hue, 0.55, 0.95)
    bottom_color = hsv_to_rgb(hue + 40, 0.85, 0.40)
    rows = []
    for y in range(height):
        ratio = y / max(height - 1, 1)
        row_color = bytes(int(top + (bottom - top) * ratio) for top, bottom in zip(top_color, bottom_color))
        rows.append(bytearray(row_color * width))

    scale = max(2, int(height * TEXT_HEIGHT_RATIO) // GLYPH_HEIGHT)
    text_width = (len(label) * (GLYPH_WIDTH + GLYPH_SPACING) - GLYPH_SPACING) * scale
    assert text_width <= width, f"标签 {label} 超出图片宽度"
    origin_x = (width - text_width) // 2
    origin_y = (height - GLYPH_HEIGHT * scale) // 2
    for glyph_index, char in enumerate(label):
        glyph_x = origin_x + glyph_index * (GLYPH_WIDTH + GLYPH_SPACING) * scale
        for glyph_row, bits in enumerate(GLYPH_FONT[char]):
            for glyph_col, bit in enumerate(bits):
                if bit != "1":
                    continue
                x_start = glyph_x + glyph_col * scale
                for offset_y in range(scale):
                    row = rows[origin_y + glyph_row * scale + offset_y]
                    row[x_start * 3:(x_start + scale) * 3] = WHITE_PIXEL * scale

    raw = b"".join(b"\x00" + bytes(row) for row in rows)

    def chunk(tag: bytes, data: bytes) -> bytes:
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", header)
        + chunk(b"IDAT", zlib.compress(raw, 6))
        + chunk(b"IEND", b"")
    )


def save_png(base_url: str, filename: str, size: tuple[int, int], hue: int, label: str) -> str:
    """
    生成并保存占位图到静态目录
    @param base_url - 后端对外地址
    @param filename - 文件名
    @param size - (宽, 高)
    @param hue - 渐变主色相
    @param label - 图片上显示的数字
    @returns 图片的完整访问 URL
    """
    (STATIC_DEMO_DIR / filename).write_bytes(build_png(size[0], size[1], hue, label))
    return f"{base_url}/static/demo/{filename}"


def seed(base_url: str) -> None:
    """
    生成占位图并写入（更新）演示文章
    @param base_url - 后端对电视可访问的地址
    """
    STATIC_DEMO_DIR.mkdir(parents=True, exist_ok=True)
    session = init_sync_db()()

    detail_urls_by_source = [
        [
            save_png(
                base_url,
                f"detail_{source_index + 1}_{number}.png",
                PORTRAIT_SIZE if number % 2 == 0 else LANDSCAPE_SIZE,
                source["hue"] + number * 12,
                str(number),
            )
            for number in range(1, DETAIL_IMAGE_COUNT + 1)
        ]
        for source_index, source in enumerate(DEMO_SOURCES)
    ]

    for index in range(1, DEMO_ARTICLE_COUNT + 1):
        source_index = (index - 1) % len(DEMO_SOURCES)
        source = DEMO_SOURCES[source_index]
        archive_id = str(DEMO_ID_BASE + index)
        cover_url = save_png(
            base_url,
            f"cover_{index:02d}.png",
            COVER_SIZE,
            source["hue"] + (index // len(DEMO_SOURCES)) * 10,
            str(index),
        )

        article = session.query(Article).filter_by(archive_id=archive_id).first() or Article(archive_id=archive_id)
        article.title = f"{source['name']} · 演示 {index:02d}"
        article.url = f"{base_url}/demo/{archive_id}"
        article.cover_image = cover_url
        article.author = source["author"]
        article.publish_date = (PUBLISH_START - timedelta(hours=index)).strftime("%Y-%m-%dT%H:%M:%S+08:00")
        article.categories = source["categories"]
        article.description = f"{source['description']}\n本条为第 {index} 号演示数据。"
        article.images = json.dumps([cover_url] + detail_urls_by_source[source_index], ensure_ascii=False)
        article.video_url = source["video_url"]
        article.video_type = source["video_type"]
        article.is_crawled = True
        session.add(article)

    session.commit()
    session.close()
    print(f"演示数据已写入 {os.environ['MIMITV_DB_PATH']}：{DEMO_ARTICLE_COUNT} 条，图片目录 {STATIC_DEMO_DIR}")


def main() -> None:
    """命令行入口"""
    parser = argparse.ArgumentParser(description="生成 MimiTV 演示数据")
    parser.add_argument(
        "--base-url",
        required=True,
        help="后端对电视可访问的地址，如 http://192.168.1.215:8000",
    )
    args = parser.parse_args()
    seed(args.base_url.rstrip("/"))


if __name__ == "__main__":
    main()
