#!/usr/bin/env python3
"""生成 site/css/tokens.css：把 freshUI 的设计 token 落成 CSS 自定义属性。

事实源：
  freshui/src/main/java/com/fangyi/freshui/theme/{Color,ThemeAccent,Shape,Spacing,TextTokens}.kt
  freshui/src/main/java/com/fangyi/freshui/motion/Motion.kt
  freshui/src/main/java/com/fangyi/freshui/effect/HazeBlurStyles.kt
  app/src/main/java/com/fangyi/classpp/ui/schedule/CourseCard.kt（课程 18 色）

主题色九档的派生色（background / 深色 surface / outline / secondaryText /
secondaryGrey / onSurfaceCard）在此按 ThemeAccent.kt 的 HSL 常量与特判预计算，
不在浏览器里派生，避免首帧闪烁与舍入漂移。

产物结构：每个颜色 token 拆成 --x-light / --x-dark 成对变量，再由
--x: light-dark(var(--x-light), var(--x-dark)) 映射；主题色块只覆盖成对变量，
所以九档只需 8 个覆盖块（默认蓝写在 :root）。

用法（从仓库根运行）：
  python tools/site_tokens.py            # 校验 golden 后写盘
  python tools/site_tokens.py --check    # 只校验，不写盘
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "site/css/tokens.css"

f32 = np.float32

# ===== ThemeAccent.kt 的 HSL 固定端（分数原样照抄，不约简）=====
BACKGROUND_S_LIGHT = (f32(1) / f32(11), f32(244) / f32(255))
BACKGROUND_S_DARK = (f32(1) / f32(14), f32(17.5) / f32(255))
SECONDARY_TEXT_S_LIGHT = (f32(9) / f32(159), f32(175.5) / f32(255))
SECONDARY_TEXT_S_DARK = (f32(15) / f32(243), f32(133.5) / f32(255))
SURFACE_S_DARK = f32(9) / f32(91)
SURFACE_S_DARK_SOFT = f32(0.06)
SURFACE_L_DARK = f32(45.5) / f32(255)
OUTLINE_S_LIGHT = (f32(11) / f32(59), f32(225.5) / f32(255))
OUTLINE_S_DARK = (f32(1) / f32(8), f32(48) / f32(255))
SECONDARY_GREY_S_LIGHT = (f32(12) / f32(204), f32(102) / f32(255))
SECONDARY_GREY_S_DARK = (f32(7) / f32(113), f32(198.5) / f32(255))
ON_SURFACE_CARD_S_LIGHT = (f32(11) / f32(59), f32(225.5) / f32(255))
ON_SURFACE_CARD_S_DARK = (f32(10) / f32(164), f32(82) / f32(255))

# ===== 半透明槽位（ThemeAccent.kt 的 alpha 常量）=====
PRIMARY_CONTAINER_ALPHA = (0x1F / 255, 0x45 / 255)
INVERSE_PRIMARY_ALPHA = (0x4D / 255, 0x99 / 255)

# ===== 默认蓝档常量（Color.kt）=====
BLUE = {
    "light_primary": "#006FEF",
    "light_on_primary": "#FFFFFF",
    "light_container_solid": "#E2EDFB",
    "light_scrim": "#2A333C33",
    "dark_primary": "#479CFF",
    "dark_on_primary": "#003062",
    "dark_container_solid": "#394C67",
    "dark_scrim": "#000000BF",
    "dark_surface_saturation": SURFACE_S_DARK,
}
BLUE_OUTLINE = ("#DCE2E7", "#2A2F36")
BLUE_SECONDARY_GREY = ("#60656C", "#C3C7CA")
BLUE_ON_SURFACE_CARD = ("#DCE2E7", "#4D5157")

# ===== 其余八档（ThemeAccent.kt 逐档常量）=====
ACCENTS = {
    "hyperos": {
        "light_primary": "#4B80F7",
        "light_on_primary": "#FFFFFF",
        "light_container_solid": "#E9F0FE",
        "light_scrim": "#2D313933",
        "dark_primary": "#4077EF",
        "dark_on_primary": "#FFFFFF",
        "dark_container_solid": "#344260",
        "dark_scrim": "#0A0C10BF",
        "dark_surface_saturation": SURFACE_S_DARK,
        "light_background": "#F3F3F3",
        "dark_background": "#0F1114",
        "dark_surface": "#242424",
        "light_secondary_text": "#999999",
        "dark_secondary_text": "#959595",
    },
    "xmu": {
        "light_primary": "#204586",
        "light_on_primary": "#FFFFFF",
        "light_container_solid": "#E4E9F4",
        "light_scrim": "#2D313933",
        "dark_primary": "#8FB2FF",
        "dark_on_primary": "#0A1A40",
        "dark_container_solid": "#303C5C",
        "dark_scrim": "#0C0E13BF",
        "dark_surface_saturation": SURFACE_S_DARK,
    },
    "teal": {
        "light_primary": "#007C8C",
        "light_on_primary": "#FFFFFF",
        "light_container_solid": "#E0F1F3",
        "light_scrim": "#2D393A33",
        "dark_primary": "#4FC8D4",
        "dark_on_primary": "#003A40",
        "dark_container_solid": "#2E464B",
        "dark_scrim": "#080F0FBF",
        "dark_surface_saturation": SURFACE_S_DARK_SOFT,
    },
    "green": {
        "light_primary": "#0C7F38",
        "light_on_primary": "#FFFFFF",
        "light_container_solid": "#E1F3E7",
        "light_scrim": "#2E3A3333",
        "dark_primary": "#55CC7C",
        "dark_on_primary": "#00391A",
        "dark_container_solid": "#2F4437",
        "dark_scrim": "#080F0ABF",
        "dark_surface_saturation": SURFACE_S_DARK_SOFT,
    },
    "purple": {
        "light_primary": "#6B4BE0",
        "light_on_primary": "#FFFFFF",
        "light_container_solid": "#EDE8FB",
        "light_scrim": "#302D3933",
        "dark_primary": "#A98BFF",
        "dark_on_primary": "#2A1060",
        "dark_container_solid": "#3B3556",
        "dark_scrim": "#0E0C13BF",
        "dark_surface_saturation": SURFACE_S_DARK_SOFT,
    },
    "orange": {
        "light_primary": "#B85600",
        "light_on_primary": "#FFFFFF",
        "light_container_solid": "#F8EBDE",
        "light_scrim": "#39332D33",
        "dark_primary": "#F2933D",
        "dark_on_primary": "#4A2600",
        "dark_container_solid": "#4C3B2A",
        "dark_scrim": "#110C07BF",
        "dark_surface_saturation": SURFACE_S_DARK_SOFT,
    },
    "pink": {
        "light_primary": "#D6336C",
        "light_on_primary": "#FFFFFF",
        "light_container_solid": "#FAE6ED",
        "light_scrim": "#392D3333",
        "dark_primary": "#FF7DA0",
        "dark_on_primary": "#4D0A20",
        "dark_container_solid": "#4C2F3B",
        "dark_scrim": "#130B0EBF",
        "dark_surface_saturation": SURFACE_S_DARK_SOFT,
    },
    "sdu": {
        "light_primary": "#86201D",
        "light_on_primary": "#FFFFFF",
        "light_container_solid": "#F6E5E3",
        "light_scrim": "#392D2D33",
        "dark_primary": "#FF8A80",
        "dark_on_primary": "#450B08",
        "dark_container_solid": "#4A2B29",
        "dark_scrim": "#130C0BBF",
        "dark_surface_saturation": SURFACE_S_DARK_SOFT,
    },
}

ACCENT_LABELS = {
    "blue": ("蓝", "Blue"),
    "hyperos": ("澎湃", "HyperOS Blue"),
    "xmu": ("厦大蓝", "XMU Blue"),
    "teal": ("青", "Teal"),
    "green": ("绿", "Green"),
    "purple": ("紫", "Purple"),
    "orange": ("橙", "Orange"),
    "pink": ("粉", "Pink"),
    "sdu": ("山大红", "SDU Red"),
}

# ===== golden：docs/颜色使用规范.md 附录 A.3 与 Color.kt 的实测值 =====
GOLDEN = {
    "blue": {
        "background": ("#F3F4F5", "#101113"),
        "surface": ("#FFFFFF", "#292D32"),
        "secondary-text": ("#ABAFB4", "#7E858D"),
        "secondary-grey": ("#60656C", "#C3C7CA"),
        "on-surface-card": ("#DCE2E7", "#4D5157"),
        "outline": ("#DCE2E7", "#2A2F36"),
    },
    "hyperos": {
        "background": ("#F3F3F3", "#0F1114"),
        "surface": ("#FFFFFF", "#242424"),
        "secondary-text": ("#999999", "#959595"),
        "secondary-grey": ("#60646C", "#C3C5CA"),
        "on-surface-card": ("#DCDFE7", "#4D5057"),
        "outline": ("#DCDFE7", "#2A2E36"),
    },
    "xmu": {
        "surface": ("#FFFFFF", "#292C32"),
        "outline": ("#DCE0E7", "#2A2E36"),
        "secondary-grey": ("#60646C", "#C3C5CA"),
        "on-surface-card": ("#DCE0E7", "#4D5057"),
    },
    "teal": {
        "surface": ("#FFFFFF", "#2B3030"),
        "outline": ("#DCE6E7", "#2A3536"),
        "secondary-grey": ("#606B6C", "#C3C9CA"),
        "on-surface-card": ("#DCE6E7", "#4D5657"),
    },
    "green": {
        "surface": ("#FFFFFF", "#2B302D"),
        "outline": ("#DCE7E0", "#2A362E"),
        "secondary-grey": ("#606C65", "#C3CAC5"),
        "on-surface-card": ("#DCE7E0", "#4D5750"),
    },
    "purple": {
        "surface": ("#FFFFFF", "#2C2B30"),
        "outline": ("#DEDCE7", "#2D2A36"),
        "secondary-grey": ("#63606C", "#C5C3CA"),
        "on-surface-card": ("#DEDCE7", "#504D57"),
    },
    "orange": {
        "surface": ("#FFFFFF", "#302D2B"),
        "outline": ("#E7E1DC", "#36302A"),
        "secondary-grey": ("#6C6660", "#CAC6C3"),
        "on-surface-card": ("#E7E1DC", "#57524D"),
    },
    "pink": {
        "surface": ("#FFFFFF", "#302B2C"),
        "outline": ("#E7DCE0", "#362A2D"),
        "secondary-grey": ("#6C6064", "#CAC3C5"),
        "on-surface-card": ("#E7DCE0", "#574D50"),
    },
    "sdu": {
        "surface": ("#FFFFFF", "#302B2B"),
        "outline": ("#E7DCDC", "#362B2A"),
        "secondary-grey": ("#6C6060", "#CAC4C3"),
        "on-surface-card": ("#E7DCDC", "#574E4D"),
    },
}

# ===== 固定层（不随主题色）=====
FIXED_COLORS = [
    ("on-primary-glass", "#FFFFFF", "#E4E7EA"),
    ("on-primary-container", "#0000001A", "#9AA2AC33"),
    ("on-surface", "#000000", "#E4E7EA"),
    ("on-surface-variant", "#444746", "#9BA2AB"),
    ("surface-container-high", "#EAEDF1", "#1E2227"),
    ("bottom-sheet-color", "#FFFFFF", "#0B0C0F"),
    ("negative", "#CBCBCB", "#666666"),
    ("haze-tint", "#FFFFFF", "#000000"),
    ("switch-disabled", "#EEEEEE", "#1F1F1F"),
    ("error", "#F44336", "#FF5449"),
    ("on-error", "#FFFFFF", "#7A0700"),
    ("error-container", "#F9DEDC", "#4A1C18"),
    ("on-error-container", "#410E0B", "#FFD9D4"),
    ("urgent-orange", "#F2921B", "#F6A94C"),
    ("urgent-yellow", "#F2C11C", "#F6CE52"),
    ("urgent-green", "#3BC222", "#67D257"),
    ("storage-app", "#006FEF", "#479CFF"),
    ("storage-user", "#F2B93E", "#F6CE52"),
    ("storage-cache", "#4CC38A", "#67D257"),
]

# 课程 18 色（CourseCard.kt 的 barColorLight / barColorDark）
COURSE_COLORS = [
    ("pink", "#F5A6C1", "#D86C91"),
    ("lilac", "#E8A9F3", "#C16FD1"),
    ("purple", "#C6AFF9", "#9676E0"),
    ("blue", "#A2BCF6", "#6A8BD9"),
    ("skyblue", "#8DC7F3", "#5B9AC9"),
    ("steelblue", "#9ABDE6", "#6B96C6"),
    ("iceblue", "#83D4EF", "#4EA6C3"),
    ("aqua", "#6CDFDF", "#44ABAB"),
    ("teal", "#69D2C5", "#47ACA1"),
    ("green", "#72D880", "#49B257"),
    ("brightgreen", "#6EDD5D", "#4DB13E"),
    ("mint", "#6EDD5D", "#4DB13E"),
    ("greentwo", "#9CE04F", "#75A939"),
    ("olive", "#BBD55E", "#8EA443"),
    ("lemon", "#E2D51C", "#B5AC29"),
    ("yellow", "#EEC453", "#BC9734"),
    ("orange", "#F5AF87", "#CC865D"),
    ("coral", "#F6A49E", "#D5736C"),
]

# 标签 8 色（NewTodoSheet.kt，深浅同值）
TAG_COLORS = [
    ("coral", "#E5645C"),
    ("orange", "#EF8A3C"),
    ("mango", "#E3B23E"),
    ("grass", "#66BB6A"),
    ("lake", "#26A69A"),
    ("sky", "#5C9CE6"),
    ("violet", "#9575CD"),
    ("peach", "#F06292"),
]

# AI 思考光场（Color.kt，全库唯一允许多色渐变）
AURORA = [
    ("bluegreen", ["#5AA6FF", "#5BD8F5", "#5FE4CC", "#9DEFD6"], ["#2E6FB8", "#2A7E8C", "#2C7A6B", "#498F78"]),
    ("violet", ["#93A6FF", "#AC9BFF", "#C6B2FF", "#DAC8FF"], ["#3D55A8", "#544D9C", "#665B9A", "#5E5890"]),
    ("rose", ["#FFA6C0", "#FFB7C9", "#FFC6BD", "#FFD6B8"], ["#A34862", "#994F63", "#95604F", "#8A6B49"]),
    ("amber", ["#FFB866", "#FFC984", "#FFD9A0", "#FFE6A8"], ["#A26629", "#9C7134", "#8F7B38", "#7F7D3A"]),
]

FONT_SIZES = {
    11: 0.6875, 12: 0.75, 14: 0.875, 16: 1.0, 17: 1.0625,
    20: 1.25, 23: 1.4375, 24: 1.5, 32: 2.0, 40: 2.5, 52: 3.25, 64: 4.0,
}
LINE_HEIGHTS = {13: 0.8125, 16: 1.0, 20: 1.25, 24: 1.5, 28: 1.75}

RADII = [
    ("sheet", 36), ("dialog", 32), ("card", 20), ("menu", 16),
    ("row", 12), ("edit-action", 10), ("now-chip", 8), ("tag", 6),
]

SPACING = [2, 3, 4, 5, 6, 8, 10, 12, 14, 15, 16, 18, 20, 24, 32]

EASINGS = [
    ("standard", "cubic-bezier(.4, 0, .2, 1)"),
    ("decelerate", "cubic-bezier(0, 0, .2, 1)"),
    ("accelerate", "cubic-bezier(.4, 0, 1, 1)"),
    ("overlay", "cubic-bezier(.32, .72, 0, 1)"),
    ("expo-out", "cubic-bezier(.16, 1, .3, 1)"),
]

DURATIONS = [
    ("fast", 150), ("press", 200), ("tab", 520), ("page-in", 520), ("page-out", 380),
    ("edit", 450), ("sheet-in", 400), ("sheet-out", 360), ("half-in", 240), ("half-out", 200),
    ("bottom-in", 400), ("bottom-out", 340), ("dialog", 200), ("menu-in", 120), ("menu-out", 120),
    ("expand", 300), ("todo-in", 260), ("todo-out", 220), ("todo-place", 220),
    ("blur-in", 260), ("blur-out", 200), ("text-fade", 320), ("text-attack", 140),
    ("text-release", 180), ("aurora-in", 600), ("aurora-out", 900), ("schedule-tex", 450),
]


class CheckError(Exception):
    pass


def hex_to_rgb(value: str) -> tuple[np.float32, np.float32, np.float32]:
    raw = value.lstrip("#")
    return tuple(f32(int(raw[i : i + 2], 16) / 255) for i in (0, 2, 4))  # type: ignore[return-value]


def rgb_to_hex(red: np.float32, green: np.float32, blue: np.float32) -> str:
    def channel(value: np.float32) -> int:
        return int(np.clip(value, 0, 1) * 255 + 0.5)

    return "#%02X%02X%02X" % (channel(red), channel(green), channel(blue))


def hue_degrees(hex_color: str) -> np.float32:
    """ThemeAccent.kt 的 Color.hueDegrees()：sRGB 色相 0..360。"""
    red, green, blue = hex_to_rgb(hex_color)
    top = max(red, green, blue)
    delta = top - min(red, green, blue)
    if delta == 0:
        return f32(0)
    if top == red:
        raw = f32(60) * (((green - blue) / delta) % f32(6))
    elif top == green:
        raw = f32(60) * ((blue - red) / delta + f32(2))
    else:
        raw = f32(60) * ((red - green) / delta + f32(4))
    return raw + f32(360) if raw < 0 else raw


def color_hsl(hue: np.float32, saturation: np.float32, lightness: np.float32) -> str:
    """Compose Color.hsl()：HSL → sRGB，量化用 int(v * 255 + 0.5)。"""
    chroma = (f32(1) - abs(f32(2) * lightness - f32(1))) * saturation
    prime = hue / f32(60)
    x = chroma * (f32(1) - abs(prime % f32(2) - f32(1)))
    if prime < 1:
        rgb = (chroma, x, f32(0))
    elif prime < 2:
        rgb = (x, chroma, f32(0))
    elif prime < 3:
        rgb = (f32(0), chroma, x)
    elif prime < 4:
        rgb = (f32(0), x, chroma)
    elif prime < 5:
        rgb = (x, f32(0), chroma)
    else:
        rgb = (chroma, f32(0), x)
    offset = lightness - chroma / f32(2)
    return rgb_to_hex(rgb[0] + offset, rgb[1] + offset, rgb[2] + offset)


def derive(accent: dict, key: str, is_blue: bool) -> tuple[str, str]:
    """返回某个派生 token 的（浅, 深）值。"""
    light_hue = hue_degrees(accent["light_primary"])
    dark_hue = hue_degrees(accent["dark_primary"])
    if key == "background":
        return (
            accent.get("light_background") or color_hsl(light_hue, *BACKGROUND_S_LIGHT),
            accent.get("dark_background") or color_hsl(dark_hue, *BACKGROUND_S_DARK),
        )
    if key == "surface":
        return (
            accent.get("light_surface", "#FFFFFF"),
            accent.get("dark_surface") or color_hsl(dark_hue, accent["dark_surface_saturation"], SURFACE_L_DARK),
        )
    if key == "secondary-text":
        return (
            accent.get("light_secondary_text") or color_hsl(light_hue, *SECONDARY_TEXT_S_LIGHT),
            accent.get("dark_secondary_text") or color_hsl(dark_hue, *SECONDARY_TEXT_S_DARK),
        )
    if key == "secondary-grey":
        if is_blue:
            return BLUE_SECONDARY_GREY
        return (
            color_hsl(light_hue, *SECONDARY_GREY_S_LIGHT),
            color_hsl(dark_hue, *SECONDARY_GREY_S_DARK),
        )
    if key == "on-surface-card":
        if is_blue:
            return BLUE_ON_SURFACE_CARD
        return (
            color_hsl(light_hue, *ON_SURFACE_CARD_S_LIGHT),
            color_hsl(dark_hue, *ON_SURFACE_CARD_S_DARK),
        )
    if key == "outline":
        if is_blue:
            return BLUE_OUTLINE
        return (
            color_hsl(light_hue, *OUTLINE_S_LIGHT),
            color_hsl(dark_hue, *OUTLINE_S_DARK),
        )
    raise KeyError(key)


def accent_tokens(name: str, accent: dict, is_blue: bool) -> dict[str, tuple[str, str]]:
    tokens = {
        "primary": (accent["light_primary"], accent["dark_primary"]),
        "on-primary": (accent["light_on_primary"], accent["dark_on_primary"]),
        "primary-container-solid": (
            accent["light_container_solid"],
            accent["dark_container_solid"],
        ),
        "scrim": (accent["light_scrim"], accent["dark_scrim"]),
    }
    for key in (
        "background",
        "surface",
        "secondary-text",
        "secondary-grey",
        "on-surface-card",
        "outline",
    ):
        tokens[key] = derive(accent, key, is_blue)
    return tokens


def percent(alpha: float) -> str:
    return f"{alpha * 100:.3f}".rstrip("0").rstrip(".") + "%"


def mix_primary(alpha: float) -> str:
    return f"color-mix(in srgb, var(--primary) {percent(alpha)}, transparent)"


def build_root_tokens() -> list[tuple[str, str, str]]:
    """返回 [(token 名, 浅表达式, 深表达式)]，含固定层与课程 / 标签 / 光场。"""
    tokens: list[tuple[str, str, str]] = [
        ("primary-container", mix_primary(PRIMARY_CONTAINER_ALPHA[0]), mix_primary(PRIMARY_CONTAINER_ALPHA[1])),
        ("inverse-primary", mix_primary(INVERSE_PRIMARY_ALPHA[0]), mix_primary(INVERSE_PRIMARY_ALPHA[1])),
    ]
    tokens.extend(FIXED_COLORS)
    tokens.extend(
        (f"course-{name}", light, dark) for name, light, dark in COURSE_COLORS
    )
    tokens.extend((f"tag-{name}", value, value) for name, value in TAG_COLORS)
    for group, lights, darks in AURORA:
        for index, (light, dark) in enumerate(zip(lights, darks), start=1):
            tokens.append((f"aurora-{group}-{index}", light, dark))
    return tokens


ACCENT_DEPENDENT = [
    "primary",
    "on-primary",
    "primary-container-solid",
    "background",
    "surface",
    "secondary-text",
    "secondary-grey",
    "on-surface-card",
    "outline",
    "scrim",
]


def render() -> str:
    blue_tokens = accent_tokens("blue", BLUE, is_blue=True)
    root_tokens = build_root_tokens()
    all_tokens = list(blue_tokens.items()) + [(name, (light, dark)) for name, light, dark in root_tokens]

    lines: list[str] = []
    lines.append("/* 由 tools/site_tokens.py 生成，勿手改")
    lines.append("   事实源：freshui/theme/{Color,ThemeAccent,Shape,Spacing,TextTokens}.kt、")
    lines.append("   freshui/motion/Motion.kt、freshui/effect/HazeBlurStyles.kt、")
    lines.append("   app/ui/schedule/CourseCard.kt（课程 18 色） */")
    lines.append("")
    lines.append(":root {")
    lines.append("  color-scheme: light dark;")
    lines.append("")
    lines.append("  /* ===== 颜色：成对变量 + light-dark() 映射 ===== */")
    for name, (light, dark) in all_tokens:
        lines.append(f"  --{name}-light: {light};")
        lines.append(f"  --{name}-dark: {dark};")
    lines.append("")
    for name, _ in all_tokens:
        lines.append(f"  --{name}: light-dark(var(--{name}-light), var(--{name}-dark));")
    lines.append("")
    lines.append("  /* ===== 字体 ===== */")
    lines.append(
        '  --font-ui: "MiSans", "MiSans VF", system-ui, -apple-system, '
        '"Segoe UI Variable Text", "Segoe UI", "PingFang SC", "HarmonyOS Sans SC", '
        '"Noto Sans CJK SC", "Microsoft YaHei UI", "Noto Sans SC", sans-serif;'
    )
    lines.append(
        '  --font-mono: ui-monospace, "SF Mono", "Cascadia Mono", Consolas, '
        '"Noto Sans Mono", monospace;'
    )
    lines.append('  --font-display: "Source Han Serif Heavy Subset", "Songti SC", serif;')
    for size, rem in FONT_SIZES.items():
        lines.append(f"  --fs-{size}: {rem:g}rem;")
    for size, rem in LINE_HEIGHTS.items():
        lines.append(f"  --lh-{size}: {rem:g}rem;")
    lines.append("  --lh-display: 1.5rem;")
    lines.append("  --ls-title: -.3px;")
    lines.append("  --ls-action: .8px;")
    lines.append("  --ls-chat: .3px;")
    lines.append("  --fw-regular: 400;")
    lines.append("  --fw-medium: 500;")
    lines.append("  --fw-semibold: 600;")
    lines.append("  --fw-display: 900;")
    lines.append("")
    lines.append("  /* ===== 圆角（连续曲率在 CSS 侧以 border-radius 近似）===== */")
    for name, value in RADII:
        lines.append(f"  --r-{name}: {value}px;")
    lines.append("  --r-pill: 999px;")
    lines.append("  --r-course: 6px;")
    lines.append("")
    lines.append("  /* ===== 间距 ===== */")
    for value in SPACING:
        lines.append(f"  --sp-{value}: {value}px;")
    lines.extend(
        [
            "  --page-x: 12px;",
            "  --card-gap: 10px;",
            "  --title-gap: 8px;",
            "  --section-gap: 18px;",
            "  --topbar-row-x: 15px;",
            "  --row-min-h: 60px;",
            "  --row-pad-x: 16px;",
            "  --row-pad-y: 14px;",
            "  --action-icon: 30px;",
            "  --action-bar-h: 64px;",
            "  --action-label-gap: 5px;",
            "  --action-pad-x: 8px;",
            "  --shadow-pad: 16px;",
            "  --shadow-pad-bottom: 48px;",
            "  --edge-33: 33px;",
            "  --topbar-h-page: 56px;",
            "  --topbar-h-settings: 64px;",
            "  --topbar-h-sheet: 78px;",
            "  --topbar-fade: 58px;",
            "  --week-pill-h: 40px;",
            "  --sheet-pill-h: 46px;",
            "  --nav-pill-h: 56px;",
            "  --nav-bottom: 8px;",
            "  --nav-gap: 18px;",
        ]
    )
    lines.append("")
    lines.append("  /* ===== 动效 ===== */")
    for name, value in EASINGS:
        lines.append(f"  --ease-{name}: {value};")
    for name, value in DURATIONS:
        lines.append(f"  --dur-{name}: {value}ms;")
    lines.extend(
        [
            "  --blur-reveal-offset: 8px;",
            "  --blur-reveal-scale: .97;",
            "  --blur-reveal-blur: 12px;",
            "  --blur-text-radius: 8px;",
            "  --menu-enter-from: .3;",
            "  --menu-enter-peak: 1.05;",
            "  --press-scale: 1.04;",
            "  --press-plus-alpha: .15;",
            "  --tab-shrink: .9;",
        ]
    )
    lines.append("")
    lines.append("  /* ===== 磨砂与投影 ===== */")
    lines.extend(
        [
            "  --haze-topbar-blur: 18px;",
            "  --haze-topbar-tint: .3;",
            "  --haze-sched-topbar-blur: 25px;",
            "  --haze-sched-topbar-tint: .15;",
            "  --haze-card-blur: 12px;",
            "  --haze-card-tint: .6;",
            "  --haze-menu-blur: 16px;",
            "  --haze-menu-tint: .7;",
            "  --haze-sheet-blur: 20px;",
            "  --haze-sheet-tint: .6;",
            "  --haze-course-blur: 8px;",
            "  --haze-course-tint-simple: .18;",
            "  --haze-course-tint-fresh: .15;",
            "  --haze-course-base-alpha: .6;",
            "  --glass-nav-blur: 4px;",
            "  --glass-nav-tint: .7;",
            "  --glass-pill-blur: 4px;",
            "  --shadow-sheet: 0 32px 64px rgb(0 0 0 / .3);",
            "  --shadow-menu: 0 36px 72px rgb(0 0 0 / .15);",
            "  --shadow-pill: 0 45px 60px rgb(0 0 0 / .1);",
        ]
    )
    lines.append("}")
    lines.append("")

    lines.append("/* ===== 主题色：只覆盖成对变量，默认蓝写在 :root ===== */")
    for name, accent in ACCENTS.items():
        tokens = accent_tokens(name, accent, is_blue=False)
        lines.append(f':root[data-accent="{name}"] {{')
        for token in ACCENT_DEPENDENT:
            light, dark = tokens[token]
            lines.append(f"  --{token}-light: {light};")
            lines.append(f"  --{token}-dark: {dark};")
        lines.append("}")
    lines.append("")

    lines.append("/* ===== 手动深浅：不写 data-theme 即跟随系统 ===== */")
    lines.append(':root[data-theme="light"] { color-scheme: light; }')
    lines.append(':root[data-theme="dark"] { color-scheme: dark; }')
    lines.append("")

    lines.append("/* ===== 兜底：不支持 light-dark() 的浏览器 ===== */")
    lines.append("@supports not (color: light-dark(#000000, #FFFFFF)) {")
    lines.append("  :root,")
    lines.append('  :root[data-theme="light"] {')
    for name, _ in all_tokens:
        lines.append(f"    --{name}: var(--{name}-light);")
    lines.append("  }")
    lines.append("  @media (prefers-color-scheme: dark) {")
    lines.append("    :root,")
    lines.append('    :root[data-theme="dark"] {')
    for name, _ in all_tokens:
        lines.append(f"      --{name}: var(--{name}-dark);")
    lines.append("    }")
    lines.append("  }")
    lines.append('  :root[data-theme="dark"] {')
    for name, _ in all_tokens:
        lines.append(f"    --{name}: var(--{name}-dark);")
    lines.append("  }")
    lines.append("}")
    lines.append("")
    return "\n".join(lines)


def check_golden() -> None:
    for accent_name, accent, is_blue in [("blue", BLUE, True)] + [
        (name, value, False) for name, value in ACCENTS.items()
    ]:
        tokens = accent_tokens(accent_name, accent, is_blue)
        for key, expected in GOLDEN.get(accent_name, {}).items():
            actual = tokens[key]
            if actual != expected:
                raise CheckError(
                    f"{accent_name} 的 {key} 派生值 {actual} 与 golden {expected} 不一致"
                )
        print(f"  golden ok: {accent_name}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="只校验，不写盘")
    args = parser.parse_args()

    try:
        check_golden()
    except CheckError as error:
        print(f"check failed: {error}", file=sys.stderr)
        return 1

    css = render()
    if args.check:
        if not OUT.exists():
            print(f"check failed: 缺少 {OUT.relative_to(ROOT)}", file=sys.stderr)
            return 1
        if OUT.read_text(encoding="utf-8") != css:
            print("check failed: tokens.css 与生成结果不一致，请重新生成", file=sys.stderr)
            return 1
        print(f"check passed: {OUT.relative_to(ROOT)} 与生成结果一致")
        return 0

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(css, encoding="utf-8")
    print(f"wrote {OUT.relative_to(ROOT)} ({len(css)} chars)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
