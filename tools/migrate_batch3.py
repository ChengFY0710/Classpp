#!/usr/bin/env python3
"""Phase 2 批次 3：把 10 个组件从 app 的 ui.components 迁到 freshui 的 ui.component。

只做机械搬运：git mv / 包名 / 跨包 import 前缀 / R 类切换。
API 可见性与同名冲突留给编译器与人工处理。
"""
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/fangyi/classpp/ui/components"
LIB = ROOT / "freshui/src/main/java/com/fangyi/classpp/ui/component"

# 源文件名 -> 目标文件名（None 表示同名）
FILES = {
    "ImeScrollIntoView.kt": None,
    "PinnedSheetSearchField.kt": None,
    "SheetSearchField.kt": None,
    "SheetTextField.kt": None,
    "SheetTextArea.kt": None,
    "SettingsCard.kt": None,
    "SettingsCardwithIcon.kt": None,
    "PopupMenuCard.kt": None,
    "TodoInboxCard.kt": "ChecklistCard.kt",
    "NoteCardSwipe.kt": None,
}

SYMBOLS = [
    "PinnedSheetSearchField", "SheetSearchFieldDefaultHeight", "SheetSearchSectionSpacing",
    "SheetSearchField", "SheetTextField", "SheetTextFieldItem", "SheetTextFieldGroup",
    "SheetTextArea", "SettingsCard", "SettingsCardItem", "SettingsRowText", "Chevron",
    "SettingsCardwithIcon", "SettingsCardwithIconItem", "PopupMenuItem", "PopupMenuSection",
    "PopupMenuCard", "PopupMenuContent", "ChecklistCard", "ChecklistItem",
    "SwipeAction", "NoteCardSwipe", "SwipeCoordinator", "NoteCardSwipeLayer",
    "ImeRestoreGate", "LocalImeRestoreGate", "imeFieldTracking", "rememberImeTargetInsetPx",
    "rememberTailReservePx", "TailReserveSpacer", "SheetScrollHost", "LazyImeScrollHost",
    "ImeScrollTracker", "targetScrollForIme", "imeScrollDelta", "sheetSearchPinOffsetPx",
    "sheetTextFieldKeyboardActions",
]

SELF_IMPORT = re.compile(r"^import com\.fangyi\.classpp\.ui\.component\.(\w+)\s*$", re.M)


def sh(*args):
    subprocess.run(args, cwd=ROOT, check=True)


def main():
    for src_name, dst_name in FILES.items():
        dst_name = dst_name or src_name
        src = APP / src_name
        dst = LIB / dst_name
        if not src.exists():
            print(f"skip (missing): {src}")
            continue
        sh("git", "mv", str(src), str(dst))
        text = dst.read_text(encoding="utf-8")
        text = text.replace(
            "package com.fangyi.classpp.ui.components",
            "package com.fangyi.classpp.ui.component",
            1,
        )
        text = text.replace(
            "import com.fangyi.classpp.ui.components.",
            "import com.fangyi.classpp.ui.component.",
        )
        text = text.replace(
            "import com.fangyi.classpp.R\n", "import com.fangyi.freshui.R\n"
        )
        # 同包自引用 import 去掉（原为跨包，搬后冗余）
        text = SELF_IMPORT.sub(lambda m: "" if m.group(1) in SYMBOLS else m.group(0), text)
        text = re.sub(r"\n{3,}(?=import )", "\n\n", text)
        dst.write_text(text, encoding="utf-8")
        print(f"moved {src_name} -> {dst_name}")

    # app 侧：把对这些符号的 import 指到新包
    pattern = re.compile(
        r"import com\.fangyi\.classpp\.ui\.components\.(" + "|".join(SYMBOLS) + r")\b"
    )
    changed = 0
    for path in (ROOT / "app/src").rglob("*.kt"):
        text = path.read_text(encoding="utf-8")
        new = pattern.sub(
            lambda m: f"import com.fangyi.classpp.ui.component.{m.group(1)}", text
        )
        if new != text:
            path.write_text(new, encoding="utf-8")
            changed += 1
    print(f"rewrote imports in {changed} app files")


if __name__ == "__main__":
    sys.exit(main())
