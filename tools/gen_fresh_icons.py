#!/usr/bin/env python3
"""Generate freshui/src/main/java/com/fangyi/freshui/icon/FreshIcons.kt.

Source of truth for the FreshIcons ImageVector constants: reads the 26 vector
drawables owned by :freshui plus the 33 host-owned vectors used by migrated
icon parameters, and emits Kotlin code that copies every pathData verbatim.

Run from the repository root:  python tools/gen_fresh_icons.py
"""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIB_DIR = ROOT / "freshui/src/main/res/drawable"
APP_DIR = ROOT / "app/src/main/res/drawable"
OUT = ROOT / "freshui/src/main/java/com/fangyi/freshui/icon/FreshIcons.kt"

ANDROID = "{http://schemas.android.com/apk/res/android}"

# Host-owned icons that must join the set. Shared names and the app_logo
# bitmap are intentionally absent: shared icons come from LIB_DIR, the logo
# stays a drawable behind SettingsInfoHeaderCard's iconSlot.
APP_ICONS = [
    "ic_add_circle",
    "ic_add_circle_regular",
    "ic_ai",
    "ic_alert",
    "ic_app_folder",
    "ic_archive",
    "ic_arrow_circle_left",
    "ic_arrow_circle_up_filled",
    "ic_arrow_download",
    "ic_arrow_export_up",
    "ic_arrow_sync_circle",
    "ic_book_database",
    "ic_calendar_arrow_down",
    "ic_calendar_arrow_repeat_all",
    "ic_calendar_regular",
    "ic_clipboard_paste",
    "ic_clipboard_task",
    "ic_copy",
    "ic_delete_filled",
    "ic_document",
    "ic_document_image",
    "ic_document_pdf",
    "ic_document_word",
    "ic_edit",
    "ic_folder",
    "ic_folder_hint",
    "ic_hat_graduation",
    "ic_heart",
    "ic_hourglass_half",
    "ic_image",
    "ic_info",
    "ic_note_regular",
    "ic_paint_brush",
    "ic_pin_off",
    "ic_rename",
    "ic_table_cell_center_arrow_repeat_all",
]

EXPECTED_TOTAL = 62


def parse_vector(path: Path) -> dict:
    root = ET.parse(path).getroot()
    assert root.tag == "vector", f"{path.name}: not a <vector>"
    for banned in ("clip-path", "gradient", "animated-vector"):
        assert root.find(banned) is None, f"{path.name}: <{banned}> not supported"
    assert root.get(f"{ANDROID}tint") is None, f"{path.name}: android:tint not supported"
    assert root.get(f"{ANDROID}autoMirrored") in (None, "false"), (
        f"{path.name}: autoMirrored not supported"
    )

    def dp(name: str) -> float:
        raw = root.get(f"{ANDROID}{name}")
        assert raw and raw.endswith("dp"), f"{path.name}: bad android:{name}"
        return float(raw[:-2])

    width, height = dp("width"), dp("height")
    viewport_w = float(root.get(f"{ANDROID}viewportWidth"))
    viewport_h = float(root.get(f"{ANDROID}viewportHeight"))

    # 允许单个纯平移的 <group>（ic_edit 的左右留白实现）；旋转/缩放/裁剪不支持
    translate_x = translate_y = 0.0
    path_parent = root
    groups = root.findall("group")
    if groups:
        assert len(groups) == 1, f"{path.name}: multiple <group> not supported"
        group = groups[0]
        for banned in ("rotate", "scaleX", "scaleY", "pivotX", "pivotY"):
            assert group.get(f"{ANDROID}{banned}") is None, f"{path.name}: group {banned} not supported"
        assert group.find("clip-path") is None, f"{path.name}: group clip-path not supported"
        assert not root.findall("path"), f"{path.name}: paths both inside and outside <group>"
        translate_x = float(group.get(f"{ANDROID}translateX", "0"))
        translate_y = float(group.get(f"{ANDROID}translateY", "0"))
        path_parent = group

    paths = []
    for el in path_parent.findall("path"):
        for attr in ("strokeColor", "trimPathStart", "trimPathEnd"):
            assert el.get(f"{ANDROID}{attr}") is None, f"{path.name}: {attr} not supported"
        path_data = el.get(f"{ANDROID}pathData")
        assert path_data, f"{path.name}: empty pathData"
        fill_alpha = float(el.get(f"{ANDROID}fillAlpha", "1"))
        fill_type = el.get(f"{ANDROID}fillType", "nonZero")
        assert fill_type in ("nonZero", "evenOdd"), f"{path.name}: bad fillType {fill_type}"
        paths.append((path_data, fill_alpha, fill_type))
    assert paths, f"{path.name}: no <path>"

    return {
        "name": path.stem,
        "width": width,
        "height": height,
        "viewport": (viewport_w, viewport_h),
        "translate": (translate_x, translate_y),
        "paths": paths,
    }


def member_name(drawable: str) -> str:
    assert drawable.startswith("ic_"), f"{drawable}: expected ic_ prefix"
    return "".join(part[:1].upper() + part[1:] for part in drawable[3:].split("_"))


def kotlin_string(raw: str) -> str:
    assert '"' not in raw and "\\" not in raw and "$" not in raw, raw[:60]
    return f'"{raw}"'


def float_literal(value: float) -> str:
    return f"{int(value)}f" if value.is_integer() else f"{value}f"


def member_code(icon: dict) -> str:
    width, height = icon["width"], icon["height"]
    vw, vh = icon["viewport"]
    shape = (
        f"{int(width)}dp / {int(vw)} viewport"
        if width == height and vw == vh
        else f"{int(width)}×{int(height)}dp / {int(vw)}×{int(vh)} viewport"
    )
    count = "单 path" if len(icon["paths"]) == 1 else f"{len(icon['paths'])} path"
    args = [f'FreshPath({kotlin_string(p)})' for p, _, _ in icon["paths"]]
    extra = []
    if (vw, vh) != (24.0, 24.0):
        extra.append(f"viewportWidth = {float_literal(vw)}")
        extra.append(f"viewportHeight = {float_literal(vh)}")
    if width != 24.0:
        extra.append(f"defaultWidth = {float_literal(width)}.dp")
    if height != 24.0:
        extra.append(f"defaultHeight = {float_literal(height)}.dp")
    translate_x, translate_y = icon["translate"]
    if translate_x != 0.0:
        extra.append(f"translateX = {float_literal(translate_x)}")
    if translate_y != 0.0:
        extra.append(f"translateY = {float_literal(translate_y)}")
    call_args = ",\n                ".join(args + extra)
    return (
        f"    /** `{icon['name']}`（{shape}，{count}）。 */\n"
        f"    val {member_name(icon['name'])}: ImageVector by lazy {{\n"
        f'        freshIcon("FreshIcons.{member_name(icon["name"])}", {call_args})\n'
        f"    }}\n"
    )


HEADER = '''\
package com.fangyi.freshui.icon

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * FreshUI 图标集：{total} 个矢量图标（库内 {lib_count} + 宿主自有 {app_count}），全部由原 drawable XML 转制。
 *
 * - 填充色只是占位（SolidColor(Color.Black)），实际配色一律由 Icon(tint=) 决定，
 *   GradientTintedIcon 只取 alpha 作遮罩，fill 不参与渲染；
 * - 由 `python tools/gen_fresh_icons.py` 生成，pathData 不得手改；
 * - 常量集不是 @Composable，不配 showcase 预览（API 规范规则 7 只约束 public @Composable）。
 */
object FreshIcons {{
'''


FOOTER = '''\
}

/** 单条 path 的占位描述：pathData 原样取自 drawable XML。 */
private class FreshPath(
    val pathData: String,
    val fillAlpha: Float = 1f,
    val fillType: PathFillType = PathFillType.NonZero,
)

/**
 * 构造 ImageVector：路径按 XML 原样经 PathParser 解析，tintColor 采用 materialIcon
 * 同款（Black + SrcIn），默认渲染即纯色；[translateX] / [translateY] 对应 XML 的
 * 单个纯平移 group（如 ic_edit 的左右留白）。
 */
private fun freshIcon(
    name: String,
    vararg paths: FreshPath,
    viewportWidth: Float = 24f,
    viewportHeight: Float = 24f,
    defaultWidth: Dp = 24.dp,
    defaultHeight: Dp = defaultWidth,
    translateX: Float = 0f,
    translateY: Float = 0f,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = defaultWidth,
    defaultHeight = defaultHeight,
    viewportWidth = viewportWidth,
    viewportHeight = viewportHeight,
    tintColor = Color.Black,
    tintBlendMode = BlendMode.SrcIn,
).apply {
    val addPaths: ImageVector.Builder.() -> Unit = {
        paths.forEach { path ->
            addPath(
                pathData = PathParser().parsePathString(path.pathData).toNodes(),
                pathFillType = path.fillType,
                fill = SolidColor(Color.Black),
                fillAlpha = path.fillAlpha,
            )
        }
    }
    if (translateX != 0f || translateY != 0f) {
        group(translationX = translateX, translationY = translateY) { addPaths() }
    } else {
        addPaths()
    }
}.build()
'''


def main() -> None:
    lib_files = sorted(LIB_DIR.glob("ic_*.xml"))
    assert len(lib_files) == 26, f"expected 26 library icons, found {len(lib_files)}"

    app_files = [APP_DIR / f"{name}.xml" for name in APP_ICONS]
    missing = [str(p) for p in app_files if not p.is_file()]
    assert not missing, f"missing host icons: {missing}"
    assert len(APP_ICONS) == 36, "expected 36 host icons"

    shared = {p.stem for p in lib_files} & set(APP_ICONS)
    assert not shared, f"host icon list overlaps library icons: {sorted(shared)}"
    logo = ROOT / "app/src/main/res/drawable-nodpi/app_logo.png"
    assert logo.is_file(), "app_logo.png missing (bitmap stays out)"

    icons = [parse_vector(p) for p in lib_files] + [parse_vector(p) for p in app_files]
    assert len(icons) == EXPECTED_TOTAL, f"expected {EXPECTED_TOTAL}, got {len(icons)}"

    names = [member_name(icon["name"]) for icon in icons]
    duplicates = {n for n in names if names.count(n) > 1}
    assert not duplicates, f"duplicate members: {duplicates}"

    body = "\n".join(member_code(icon) for icon in icons)
    text = HEADER.format(
        total=EXPECTED_TOTAL,
        lib_count=len(lib_files),
        app_count=len(app_files),
    ) + "\n" + body + "\n" + FOOTER

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(text, encoding="utf-8", newline="\n")

    generated = re.findall(r"val (\w+): ImageVector by lazy", text)
    assert len(generated) == EXPECTED_TOTAL, f"emitted {len(generated)} members"
    assert len(set(generated)) == len(generated), "duplicate member names in output"

    print(f"generated {OUT.relative_to(ROOT)} with {len(generated)} icons "
          f"(library {len(lib_files)} + host {len(app_files)})")


if __name__ == "__main__":
    main()
