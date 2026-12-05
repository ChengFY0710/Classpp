#!/usr/bin/env python3
"""把 tools/icons 的 VectorDrawable 转成 SVG，并生成 index.html 用的内联 sprite。

页面必须内联 sprite：Chrome 在 file:// 下会拦截外部 SVG <use href="x.svg#id">。
本脚本复用 gen_fresh_icons.parse_vector 的解析与断言，pathData 原样保留。

用法（从仓库根运行）：
  python tools/site_icons_to_svg.py                 # 写 site/assets/icons/*.svg 并打印 sprite
  python tools/site_icons_to_svg.py --inject        # 同上，并把 sprite 写进 site/index.html 的标记区间
  python tools/site_icons_to_svg.py --check         # 只校验，不写盘
"""

from __future__ import annotations

import argparse
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS_DIR))

from gen_fresh_icons import ANDROID, parse_vector  # noqa: E402

ROOT = TOOLS_DIR.parent
ICON_DIR = ROOT / "tools/icons"
OUT_DIR = ROOT / "site/assets/icons"
INDEX = ROOT / "site/index.html"

SPRITE_START = "<!-- sprite:start -->"
SPRITE_END = "<!-- sprite:end -->"

ICONS = [
    "ic_calendar",
    "ic_note",
    "ic_ai",
    "ic_bot_sparkle",
    "ic_arrow_download",
    "ic_lock_closed",
    "ic_image",
    "ic_globe",
    "ic_document",
    "ic_clipboard_paste",
    "ic_arrow_sync_circle",
    "ic_hat_graduation",
    "ic_calendar_liveupdates",
    "ic_clock_alarm",
    "ic_paint_brush",
    "ic_layout_cell_four",
    "ic_database_person",
    "ic_checkmark_circle",
]


class CheckError(Exception):
    pass


def symbol_id(icon_name: str) -> str:
    return "i-" + icon_name.removeprefix("ic_")


def num(value: float) -> str:
    return str(int(value)) if float(value).is_integer() else str(value)


def path_elements(icon: dict) -> str:
    parts = []
    for path_data, fill_alpha, fill_type in icon["paths"]:
        attrs = [f'd="{path_data}"', 'fill="currentColor"']
        if fill_alpha != 1:
            attrs.append(f'fill-opacity="{num(fill_alpha)}"')
        if fill_type == "evenOdd":
            attrs.append('fill-rule="evenodd"')
        parts.append(f"<path {' '.join(attrs)}/>")
    return "".join(parts)


def body(icon: dict) -> str:
    paths = path_elements(icon)
    tx, ty = icon["translate"]
    if tx or ty:
        return f'<g transform="translate({num(tx)} {num(ty)})">{paths}</g>'
    return paths


def view_box(icon: dict) -> str:
    vw, vh = icon["viewport"]
    return f"0 0 {num(vw)} {num(vh)}"


def standalone_svg(icon: dict) -> str:
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{view_box(icon)}" '
        f'aria-hidden="true" focusable="false">{body(icon)}</svg>\n'
    )


def sprite_symbol(icon: dict) -> str:
    return f'<symbol id="{symbol_id(icon["name"])}" viewBox="{view_box(icon)}">{body(icon)}</symbol>'


def source_path_data(icon_name: str) -> list[str]:
    root = ET.parse(ICON_DIR / f"{icon_name}.xml").getroot()
    return [el.get(f"{ANDROID}pathData") for el in root.iter("path")]


def build_icons() -> list[dict]:
    icons = []
    for name in ICONS:
        source = ICON_DIR / f"{name}.xml"
        if not source.exists():
            raise CheckError(f"缺少图标源文件：{source}")
        icon = parse_vector(source)
        if icon["name"] != name:
            raise CheckError(f"{name}: 解析出的名字不一致 {icon['name']}")
        parsed = [path_data for path_data, _, _ in icon["paths"]]
        if parsed != source_path_data(name):
            raise CheckError(f"{name}: pathData 与源 XML 不一致")
        icons.append(icon)
    return icons


def inject(index_path: Path, sprite: str) -> None:
    html = index_path.read_text(encoding="utf-8")
    if SPRITE_START not in html or SPRITE_END not in html:
        raise CheckError(f"{index_path} 缺少 {SPRITE_START} / {SPRITE_END} 标记")
    head, rest = html.split(SPRITE_START, 1)
    _, tail = rest.split(SPRITE_END, 1)
    block = f'{SPRITE_START}\n<svg class="sprite" aria-hidden="true" focusable="false">{sprite}</svg>\n'
    index_path.write_text(f"{head}{block}{SPRITE_END}{tail}", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="只校验，不写盘")
    parser.add_argument("--inject", action="store_true", help="把 sprite 写进 site/index.html")
    args = parser.parse_args()

    try:
        icons = build_icons()
    except (CheckError, AssertionError) as error:
        print(f"check failed: {error}", file=sys.stderr)
        return 1

    for icon in icons:
        print(f"  {icon['name']:<28} viewBox={view_box(icon)} paths={len(icon['paths'])}")

    sprite = "".join(sprite_symbol(icon) for icon in icons)
    if args.check:
        print(f"check passed: {len(icons)} icons, sprite {len(sprite)} chars")
        return 0

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for icon in icons:
        (OUT_DIR / f"{icon['name']}.svg").write_text(standalone_svg(icon), encoding="utf-8")
    print(f"wrote {OUT_DIR.relative_to(ROOT)} ({len(icons)} files)")

    if args.inject:
        try:
            inject(INDEX, sprite)
        except CheckError as error:
            print(f"check failed: {error}", file=sys.stderr)
            return 1
        print(f"injected sprite into {INDEX.relative_to(ROOT)}")
    else:
        print(sprite)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
