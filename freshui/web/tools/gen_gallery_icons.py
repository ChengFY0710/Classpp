#!/usr/bin/env python3
"""生成画廊「图标」页用的 FreshIcons 目录（`web/GalleryIcons.kt`）。

FreshIcons 的 114 个图标是逐个 `val X: ImageVector by lazy` 声明的常量，wasm 侧无法反射枚举，
这里从 `freshui/src/main/java/com/fangyi/freshui/icon/FreshIcons.kt` 提取全部图标名，
导出成 `List<Pair<String, ImageVector>>` 供图标页按首字母分组展示。

用法（仓库根目录）：
    python freshui/web/tools/gen_gallery_icons.py
`FreshIcons` 增删图标后重跑本脚本；输出文件不要手改。
"""

from __future__ import annotations

import re
from pathlib import Path

# 脚本位于 <repo>/freshui/web/tools/：parents[3] = 仓库根
ROOT = Path(__file__).resolve().parents[3]
SRC = ROOT / "freshui" / "src" / "main" / "java" / "com" / "fangyi" / "freshui" / "icon" / "FreshIcons.kt"
OUT = ROOT / "freshui" / "web" / "src" / "wasmJsMain" / "kotlin" / "web" / "GalleryIcons.kt"

ICON_PATTERN = re.compile(r"^\s{4}val (\w+): ImageVector by lazy\s*\{", re.MULTILINE)


def main() -> None:
    source = SRC.read_text(encoding="utf-8")
    names = ICON_PATTERN.findall(source)
    if not names:
        raise SystemExit(f"no icons found in {SRC}")

    lines = [
        "package com.fangyi.freshui.web",
        "",
        "import androidx.compose.ui.graphics.vector.ImageVector",
        "import com.fangyi.freshui.icon.FreshIcons",
        "",
        "/** 由 `freshui/web/tools/gen_gallery_icons.py` 从 FreshIcons.kt 生成，不要手改。 */",
        "internal val galleryIcons: List<Pair<String, ImageVector>> = listOf(",
    ]
    lines += [f'    "{name}" to FreshIcons.{name},' for name in names]
    lines += [")", ""]

    OUT.write_text("\n".join(lines), encoding="utf-8")
    print(f"wrote {len(names)} icons -> {OUT}")


if __name__ == "__main__":
    main()
