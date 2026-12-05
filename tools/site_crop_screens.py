#!/usr/bin/env python3
"""把 .materials 的四联拼版裁成单屏 WebP，并派生小组件图、背景图与品牌图标。

产物全部写入 site/assets/，不改动 app/、freshui/、.materials/。
同时把思源宋体 Heavy 子集与其 OFL 授权复制到 site/assets/fonts/。

裁切框已按「框外扩 8px 必须纯白 + 宽高比 0.449–0.451」实测确定，可直接硬编码。

用法（从仓库根运行）：
  python tools/site_crop_screens.py            # 校验 + 写盘
  python tools/site_crop_screens.py --check    # 只校验，不写盘
"""

from __future__ import annotations

import argparse
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MATERIALS = ROOT / ".materials"
OUT_IMG = ROOT / "site/assets/img"
OUT_FAVICON = ROOT / "site/assets/favicon"
OUT_FONTS = ROOT / "site/assets/fonts"

# 两张拼版均为 3840x2160、纯白底、四屏横排、直角无圆角无阴影
Y0, Y1 = 228, 1931
RATIO_RANGE = (0.449, 0.451)

# (源拼版, 输出名, x0, x1)
SCREENS = [
    ("介绍1.png", "shot-day.webp", 200, 966),
    ("介绍1.png", "shot-todo.webp", 1092, 1857),
    ("介绍1.png", "shot-schedule-week.webp", 1982, 2749),
    ("介绍1.png", "shot-schedule-alt.webp", 2874, 3639),
    ("介绍2.png", "shot-xmu-sync.webp", 200, 965),
    ("介绍2.png", "shot-import-list.webp", 1092, 1857),
    ("介绍2.png", "shot-web-import.webp", 1982, 2749),
    ("介绍2.png", "shot-ai-recognize.webp", 2874, 3639),
]

# 首行整行为纯白的白底屏（介绍1 第 4 屏为白底页），不参与「框内首行非空」断言
WHITE_TOP_SCREENS = {"shot-schedule-alt.webp"}

WIDGET_SRC = ROOT / "app/src/main/res/drawable-xxxhdpi/widget_preview_image.png"
BG_SRC = ROOT / "app/src/main/res/drawable-nodpi/bg_day_default.jpg"
ICON_SRC = MATERIALS / "图标.png"
FONT_SRC = ROOT / "freshui/src/main/res/font/source_han_serif_heavy_subset.otf"
FONT_LICENSE_SRC = ROOT / "tools/fonts/LICENSE-SourceHanSerif.txt"

FAVICON_SIZES = (512, 192, 180, 64, 32, 16)


class CheckError(Exception):
    pass


def content_mask(rgb: np.ndarray) -> np.ndarray:
    """任何通道非 255 即视为内容（拼版沟槽恒为纯白）。"""
    return (rgb < 255).any(axis=2)


def check_box(rgb: np.ndarray, mask: np.ndarray, name: str, x0: int, x1: int) -> None:
    if x0 <= 8 or x1 + 8 >= rgb.shape[1]:
        raise CheckError(f"{name}: 裁切框离图像左右边缘不足 8px，无法校验外环")
    if Y0 <= 8 or Y1 + 8 >= rgb.shape[0]:
        raise CheckError(f"{name}: 裁切框离图像上下边缘不足 8px，无法校验外环")

    ring = np.concatenate(
        [
            mask[Y0 - 8 : Y0, x0 : x1 + 1].ravel(),
            mask[Y1 + 1 : Y1 + 9, x0 : x1 + 1].ravel(),
            mask[Y0 : Y1 + 1, x0 - 8 : x0].ravel(),
            mask[Y0 : Y1 + 1, x1 + 1 : x1 + 9].ravel(),
        ]
    )
    if ring.any():
        raise CheckError(f"{name}: 裁切框外扩 8px 的环带不是纯白，边界有误")

    width, height = x1 - x0 + 1, Y1 - Y0 + 1
    ratio = width / height
    if not RATIO_RANGE[0] <= ratio <= RATIO_RANGE[1]:
        raise CheckError(f"{name}: 宽高比 {ratio:.4f} 不在 {RATIO_RANGE} 内")

    edges = {
        "末行": mask[Y1, x0 : x1 + 1].any(),
        "首列": mask[Y0 : Y1 + 1, x0].any(),
        "末列": mask[Y0 : Y1 + 1, x1].any(),
    }
    if name not in WHITE_TOP_SCREENS:
        edges["首行"] = mask[Y0, x0 : x1 + 1].any()
    missing = [key for key, ok in edges.items() if not ok]
    if missing:
        raise CheckError(f"{name}: 框内{'、'.join(missing)}整条为纯白，疑似切到内容")


def crop_screens(check_only: bool) -> None:
    cache: dict[str, tuple[np.ndarray, np.ndarray]] = {}
    for source, name, x0, x1 in SCREENS:
        if source not in cache:
            rgb = np.asarray(Image.open(MATERIALS / source).convert("RGB"))
            cache[source] = (rgb, content_mask(rgb))
        rgb, mask = cache[source]
        check_box(rgb, mask, name, x0, x1)
        width, height = x1 - x0 + 1, Y1 - Y0 + 1
        print(f"  {name:<28} {source} x={x0}-{x1} y={Y0}-{Y1} {width}x{height}")
        if check_only:
            continue
        Image.fromarray(rgb[Y0 : Y1 + 1, x0 : x1 + 1]).save(
            OUT_IMG / name, "WEBP", quality=92, method=6
        )


def derive_images(check_only: bool) -> None:
    widget = Image.open(WIDGET_SRC)
    if widget.size != (1332, 610) or widget.mode != "RGBA":
        raise CheckError(f"小组件预览图尺寸/模式变化：{widget.size} {widget.mode}")
    bg = Image.open(BG_SRC)
    if bg.size != (1280, 1920):
        raise CheckError(f"默认背景图尺寸变化：{bg.size}")
    icon = Image.open(ICON_SRC)
    if icon.size != (1287, 1287):
        raise CheckError(f"品牌图标尺寸变化：{icon.size}")
    print(f"  widget-today-1332.webp     {widget.size} RGBA")
    print(f"  bg-leaf-1280.webp          {bg.size}")
    print(f"  icon-{'/'.join(map(str, FAVICON_SIZES))}.png")
    if check_only:
        return

    widget.save(OUT_IMG / "widget-today-1332.webp", "WEBP", quality=90, method=6)
    widget.resize((666, 305), Image.LANCZOS).save(
        OUT_IMG / "widget-today-666.webp", "WEBP", quality=90, method=6
    )
    bg.convert("RGB").save(OUT_IMG / "bg-leaf-1280.webp", "WEBP", quality=82, method=6)
    bg.convert("RGB").resize((960, 1440), Image.LANCZOS).save(
        OUT_IMG / "bg-leaf-960.webp", "WEBP", quality=82, method=6
    )
    for size in FAVICON_SIZES:
        icon.resize((size, size), Image.LANCZOS).save(
            OUT_FAVICON / f"icon-{size}.png", "PNG", optimize=True
        )


def copy_fonts(check_only: bool) -> None:
    if not FONT_SRC.exists():
        raise CheckError(f"缺少字体源文件：{FONT_SRC}")
    if not FONT_LICENSE_SRC.exists():
        raise CheckError(f"缺少字体授权文件：{FONT_LICENSE_SRC}")
    print(f"  {FONT_SRC.name} → assets/fonts/")
    if check_only:
        return
    shutil.copy2(FONT_SRC, OUT_FONTS / FONT_SRC.name)
    shutil.copy2(FONT_LICENSE_SRC, OUT_FONTS / FONT_LICENSE_SRC.name)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="只校验，不写盘")
    args = parser.parse_args()

    try:
        if not args.check:
            for directory in (OUT_IMG, OUT_FAVICON, OUT_FONTS):
                directory.mkdir(parents=True, exist_ok=True)
        print("crop screens:")
        crop_screens(args.check)
        print("derive images:")
        derive_images(args.check)
        print("copy fonts:")
        copy_fonts(args.check)
    except CheckError as error:
        print(f"check failed: {error}", file=sys.stderr)
        return 1

    if not args.check:
        for directory in (OUT_IMG, OUT_FAVICON, OUT_FONTS):
            print(f"wrote {directory.relative_to(ROOT)}")
    print("check passed")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
