"""从桌面组件截图里抠出组件卡片，生成组件选择器缩略图（`android:previewImage`）。

用法：`python tools/gen_widget_preview.py <截图路径>`

截图要求：只含组件本体 + 周围一小圈壁纸（组件卡片必须是浅色低饱和、壁纸是彩色）。
脚本自动定位卡片矩形、反解圆角半径，抠成透明背景，并按 xhdpi / xxhdpi / xxxhdpi
三档输出到 `app/src/main/res/drawable-*`。改组件外观后换一张截图重跑即可。
"""

import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

# 卡片底色阈值：浅色低饱和（卡片 #F2F4F6 / 行卡 #FFFFFF）vs 彩色壁纸
LUM_MIN = 225
SAT_MAX = 26
# 投影判定：一行/列里至少这么多像素属于卡片才算卡片区
MIN_RUN = 50

DENSITIES = {"xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
OUT_DIR = Path(__file__).resolve().parent.parent / "app/src/main/res"


def locate_card(rgb: np.ndarray) -> tuple[int, int, int, int, float]:
    lum = rgb.mean(axis=2)
    sat = rgb.max(axis=2) - rgb.min(axis=2)
    mask = (lum > LUM_MIN) & (sat < SAT_MAX)

    rows = np.where(mask.sum(axis=1) > MIN_RUN)[0]
    cols = np.where(mask.sum(axis=0) > MIN_RUN)[0]
    left, right = int(cols.min()), int(cols.max()) + 1
    top, bottom = int(rows.min()), int(rows.max()) + 1

    # 反解圆角半径：卡片左边界内 1px 处的可见高度 h = H - 2*(r - sqrt(2r-1))
    height = bottom - top
    column = mask[top:bottom, left + 1].sum()
    k = (height - column) / 2
    radius = ((2 * k + 2) + np.sqrt((2 * k + 2) ** 2 - 4 * (k * k + 1))) / 2
    return left, top, right, bottom, float(radius)


def main() -> None:
    if len(sys.argv) < 2:
        raise SystemExit("用法：python tools/gen_widget_preview.py <截图路径>")
    source = Image.open(sys.argv[1]).convert("RGB")
    rgb = np.asarray(source).astype(int)

    left, top, right, bottom, radius = locate_card(rgb)
    print(f"卡片区域 {left},{top} - {right},{bottom}  圆角半径≈{radius:.1f}px")

    card = source.crop((left, top, right, bottom))
    width, height = card.size
    print(f"卡片尺寸 {width}x{height}")

    # 内缩 1px 再羽化：去掉边界上与壁纸混色的抗锯齿像素（不内缩会留一圈彩色描边）
    inset = 1
    mask = Image.new("L", (width, height), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        [inset, inset, width - 1 - inset, height - 1 - inset],
        radius=max(0, int(round(radius)) - inset),
        fill=255,
    )
    mask = mask.filter(ImageFilter.GaussianBlur(0.7))

    card = card.convert("RGBA")
    card.putalpha(mask)

    for density, scale in DENSITIES.items():
        # 截图天然约 2x（4 格宽 ≈ 320dp 对应 666px），其余密度按比例插值
        target = (round(width * scale / 2), round(height * scale / 2))
        scaled = card if density == "xhdpi" else card.resize(target, Image.LANCZOS)
        out = OUT_DIR / f"drawable-{density}" / "widget_preview_image.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        scaled.save(out)
        print(f"{density}: {target[0]}x{target[1]} -> {out.relative_to(OUT_DIR.parent.parent)}")


if __name__ == "__main__":
    main()
