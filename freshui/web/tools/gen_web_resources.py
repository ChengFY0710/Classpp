#!/usr/bin/env python3
"""生成 :freshui:web 子模块的 Web 资源兼容文件（R / 文案表 / 字体字节）。

:app 与 :freshui 是 Android 模块，靠 AGP 把 res/ 编译成 `com.fangyi.freshui.R`；
wasmJs 侧没有 Android 资源管线，这里把 `freshui/src/main/res` 的库文案（中英各一份）
与展示衬线字体子集导出为 Kotlin 常量：

- `R.kt`：`R.string.*` 与 `R.font.*` 的数字 id，签名与 Android 侧一致（Int 资源 id）；
- `WebResources.kt`：id → 文案（zh / en）与字体的 base64。

用法（仓库根目录）：
    python freshui/web/tools/gen_web_resources.py
改动 `freshui/src/main/res` 的文案或字体后重跑本脚本；输出文件不要手改。
"""

from __future__ import annotations

import base64
import xml.etree.ElementTree as ET
from pathlib import Path

# 脚本位于 <repo>/freshui/web/tools/：parents[3] = 仓库根
ROOT = Path(__file__).resolve().parents[3]
RES = ROOT / "freshui" / "src" / "main" / "res"
OUT = ROOT / "freshui" / "web" / "src" / "wasmJsMain" / "kotlin" / "generated"

ANDROID_ESCAPES = {
    "\\n": "\n",
    "\\t": "\t",
    "\\'": "'",
    '\\"': '"',
    "\\\\": "\\",
}


def unescape_android(text: str) -> str:
    out = []
    i = 0
    while i < len(text):
        two = text[i : i + 2]
        if two in ANDROID_ESCAPES:
            out.append(ANDROID_ESCAPES[two])
            i += 2
        else:
            out.append(text[i])
            i += 1
    return "".join(out)


def read_strings(path: Path) -> dict[str, str]:
    tree = ET.parse(path)
    result: dict[str, str] = {}
    for node in tree.getroot().findall("string"):
        name = node.attrib["name"]
        result[name] = unescape_android(node.text or "")
    return result


def kotlin_string(text: str) -> str:
    escaped = (
        text.replace("\\", "\\\\")
        .replace('"', '\\"')
        .replace("$", "\\$")
        .replace("\n", "\\n")
        .replace("\t", "\\t")
    )
    return f'"{escaped}"'


def main() -> None:
    zh = read_strings(RES / "values" / "strings.xml")
    en = read_strings(RES / "values-en" / "strings.xml")
    if set(zh) != set(en):
        missing_en = sorted(set(zh) - set(en))
        missing_zh = sorted(set(en) - set(zh))
        raise SystemExit(f"中英文案键不一致：缺英文 {missing_en}，缺中文 {missing_zh}")

    keys = sorted(zh)
    ids = {key: index + 1 for index, key in enumerate(keys)}

    generated = OUT / "com" / "fangyi" / "freshui"
    (generated / "web").mkdir(parents=True, exist_ok=True)

    r_lines = [
        "package com.fangyi.freshui",
        "",
        "/**",
        " * 由 `freshui/web/tools/gen_web_resources.py` 从 `freshui/src/main/res` 生成，不要手改。",
        " *",
        " * wasmJs 侧没有 AGP 资源管线，这里只复刻 freshui 源码会引用到的 `R.string` / `R.font` 常量，",
        " * 让同一份 `freshui/src/main/java` 源码不经改动即可在 Web 编译；文案正文见 [com.fangyi.freshui.web.WebResources]。",
        " */",
        "object R {",
        "    object string {",
    ]
    for key in keys:
        r_lines.append(f"        const val {key}: Int = {ids[key]}")
    r_lines += [
        "    }",
        "",
        "    object font {",
        "        const val source_han_serif_heavy_subset: Int = 1",
        "    }",
        "}",
        "",
    ]
    (generated / "R.kt").write_text("\n".join(r_lines), encoding="utf-8")

    font_bytes = (RES / "font" / "source_han_serif_heavy_subset.otf").read_bytes()
    font_base64 = base64.b64encode(font_bytes).decode("ascii")

    web = [
        "package com.fangyi.freshui.web",
        "",
        "import androidx.compose.runtime.getValue",
        "import androidx.compose.runtime.mutableStateOf",
        "import androidx.compose.runtime.setValue",
        "",
        "/**",
        " * 由 `freshui/web/tools/gen_web_resources.py` 从 `freshui/src/main/res` 生成，不要手改。",
        " *",
        " * Web 端文案表：与 Android 侧 `R.string.*` 一一对应（中英各 "
        f"{len(keys)} 键），`language` 为 `zh` / `en`。",
        " * 读取 [text] 会订阅语言状态，切换语言时所有 `stringResource(...)` 调用点自动重组。",
        " */",
        "object WebResources {",
        '    var language: String by mutableStateOf("zh")',
        "        private set",
        "",
        "    fun setLanguage(tag: String) {",
        '        language = if (tag == "en") "en" else "zh"',
        "    }",
        "",
        "    private val zh: Map<Int, String> = mapOf(",
    ]
    for key in keys:
        web.append(f"        {ids[key]} to {kotlin_string(zh[key])},")
    web += [
        "    )",
        "",
        "    private val en: Map<Int, String> = mapOf(",
    ]
    for key in keys:
        web.append(f"        {ids[key]} to {kotlin_string(en[key])},")
    web += [
        "    )",
        "",
        "    fun text(id: Int): String = (if (language == \"en\") en else zh)[id].orEmpty()",
        "}",
        "",
        "/** 展示衬线字体子集（思源宋体 Heavy，SIL OFL）：base64 编码，解码见 `androidx.compose.ui.text.font` 的 Web 字体垫片。 */",
        "object WebFontData {",
        f"    const val serifSubsetBase64: String = \"{font_base64}\"",
        "}",
        "",
    ]
    (generated / "web" / "WebResources.kt").write_text("\n".join(web), encoding="utf-8")
    print(f"generated {len(keys)} string keys, font {len(font_bytes)} bytes")


if __name__ == "__main__":
    main()
