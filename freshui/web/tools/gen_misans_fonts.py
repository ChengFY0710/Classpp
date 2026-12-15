#!/usr/bin/env python3
"""生成展示画廊默认字体 MiSans 的站点子集（Regular / Medium / Semibold）。

Compose Multiplatform Web 用 Skia 画布自绘文字，读不到浏览器本地字体，因此默认字族
必须随站点自托管。MiSans 官方完整 TTF 单个约 8MB，这里按画廊实际用字做子集后打包到
`freshui/web/src/wasmJsMain/resources/fonts/misans/`（每个字重约 150KB，原始字体不入库）。

字表来源（自动扫描，改动画廊文案后重跑本脚本即可补齐新字）：
- `freshui/src/main/res/values{,-en}/strings.xml` 的库文案；
- `freshui/src/main/java`、`freshui/src/debug/java` 与 `freshui/web/src/wasmJsMain/kotlin/web`
  下 Kotlin 源码里的字符串字面量（含陈列示例文案）；
- `freshui/web/src/wasmJsMain/resources/index.html` 的加载占位文案；
- 基础字符集：ASCII 可见字符、Latin-1、常用标点 / 箭头、CJK 标点与全角字符。

子集之外的生僻字与用户输入仍由页面既有的 Noto Sans SC 回退字体兜底（见 fetch_fallback_fonts.py）。

用法（仓库根目录，传入小米官方 MiSans 字体目录，需含 MiSans-Regular.ttf /
MiSans-Medium.ttf / MiSans-Semibold.ttf；官网 https://hyperos.mi.com/font 下载）：
    python freshui/web/tools/gen_misans_fonts.py <MiSans 字体目录>

依赖：pip install fonttools
"""

from __future__ import annotations

import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path
import subprocess
import sys

# 脚本位于 <repo>/freshui/web/tools/：parents[3] = 仓库根
ROOT = Path(__file__).resolve().parents[3]
OUT_DIR = ROOT / "freshui" / "web" / "src" / "wasmJsMain" / "resources" / "fonts" / "misans"
WEB_RES = ROOT / "freshui" / "web" / "src" / "wasmJsMain" / "resources"

WEIGHT_FILES = (
    "MiSans-Regular.ttf",
    "MiSans-Medium.ttf",
    "MiSans-Semibold.ttf",
)

BASE_RANGES = (
    (0x0020, 0x007E),  # ASCII 可见字符
    (0x00A0, 0x00FF),  # Latin-1（° × ÷ 等）
    (0x2000, 0x206F),  # 常用标点（· — … ‘’ “” 等）
    (0x2190, 0x21FF),  # 箭头
    (0x3000, 0x303F),  # CJK 标点
    (0xFF00, 0xFFEF),  # 全角字符
)


def collect_from_xml(chars: set[str]) -> None:
    for rel in ("freshui/src/main/res/values/strings.xml", "freshui/src/main/res/values-en/strings.xml"):
        tree = ET.parse(ROOT / rel)
        for node in tree.getroot().findall("string"):
            chars.update(node.text or "")


def kotlin_string_literals(source: str) -> list[str]:
    """粗略提取 Kotlin 字符串字面量（普通与三引号），足够用于收集展示用字。"""
    literals: list[str] = []
    i = 0
    n = len(source)
    while i < n:
        if source[i] != '"':
            i += 1
            continue
        if source.startswith('"""', i):
            end = source.find('"""', i + 3)
            if end < 0:
                break
            literals.append(source[i + 3 : end])
            i = end + 3
            continue
        j = i + 1
        buf: list[str] = []
        while j < n and source[j] != '"' and source[j] != "\n":
            if source[j] == "\\" and j + 1 < n:
                nxt = source[j + 1]
                if nxt == "u" and j + 5 < n:
                    try:
                        buf.append(chr(int(source[j + 2 : j + 6], 16)))
                        j += 6
                        continue
                    except ValueError:
                        pass
                buf.append({"n": "\n", "t": "\t", "r": "\r"}.get(nxt, nxt))
                j += 2
                continue
            buf.append(source[j])
            j += 1
        literals.append("".join(buf))
        i = j + 1
    return literals


def collect_from_kotlin(chars: set[str]) -> None:
    patterns = (
        "freshui/src/main/java/**/*.kt",
        "freshui/src/debug/java/**/*.kt",
        "freshui/web/src/wasmJsMain/kotlin/web/*.kt",
    )
    for pattern in patterns:
        for path in sorted(ROOT.glob(pattern)):
            source = path.read_text(encoding="utf-8")
            for literal in kotlin_string_literals(source):
                chars.update(literal)


def collect_from_html(chars: set[str]) -> None:
    # 加载占位的可见文案与 meta 文案都在 HTML 里，直接整体收集
    chars.update((WEB_RES / "index.html").read_text(encoding="utf-8"))


def build_charset() -> str:
    chars: set[str] = set()
    for start, end in BASE_RANGES:
        chars.update(chr(code) for code in range(start, end + 1))
    collect_from_xml(chars)
    collect_from_kotlin(chars)
    collect_from_html(chars)
    return "".join(sorted(c for c in chars if ord(c) >= 0x20 and c not in "\r\n\t"))


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    source_dir = Path(sys.argv[1])
    for name in WEIGHT_FILES:
        if not (source_dir / name).is_file():
            raise SystemExit(f"缺少原始字体：{source_dir / name}")

    charset = build_charset()
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(
        "w", encoding="utf-8", suffix=".txt", delete=False
    ) as handle:
        handle.write(charset)
        chars_file = Path(handle.name)
    try:
        for name in WEIGHT_FILES:
            output = OUT_DIR / name
            subprocess.run(
                [
                    sys.executable, "-m", "fontTools.subset",
                    str(source_dir / name),
                    f"--text-file={chars_file}",
                    f"--output-file={output}",
                    "--layout-features=*",
                ],
                check=True,
            )
            print(f"{output.relative_to(ROOT)}  {output.stat().st_size} bytes")
    finally:
        chars_file.unlink(missing_ok=True)
    print(f"charset: {len(charset)} chars")


if __name__ == "__main__":
    main()
