#!/usr/bin/env python3
"""搬迁辅助：①旧包 import 前缀替换；②按编译器报的未解析符号补 import。

用法：
    python tools/fix_imports.py rewrite     # 只做旧包 -> 新包的前缀替换
    python tools/fix_imports.py add         # 读 build/compile_errors.txt 补 import
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIB_COMPONENT = ROOT / "freshui/src/main/java/com/fangyi/classpp/ui/component"
OLD_PKG = "com.fangyi.classpp.ui.components"
NEW_PKG = "com.fangyi.classpp.ui.component"

DECL = re.compile(
    r"^(?:internal |public )?(?:@\w+(?:\([^)]*\))?\s*)*"
    r"(?:fun|val|var|class|object|interface|data class|sealed interface|enum class|typealias)"
    r"\s+(?:<[^>]+>\s+)?(?:[\w.]+\.)?(\w+)",
    re.M,
)


def lib_symbols() -> set[str]:
    names = set()
    for f in LIB_COMPONENT.glob("*.kt"):
        for m in DECL.finditer(f.read_text(encoding="utf-8")):
            names.add(m.group(1))
    names.discard("Composable")
    return names


def rewrite() -> None:
    names = lib_symbols()
    pattern = re.compile(r"^import " + re.escape(OLD_PKG) + r"\.(\w+)$", re.M)
    total = 0
    for path in (ROOT / "app/src").rglob("*.kt"):
        text = path.read_text(encoding="utf-8")
        new = pattern.sub(
            lambda m: f"import {NEW_PKG}.{m.group(1)}" if m.group(1) in names else m.group(0),
            text,
        )
        if new != text:
            path.write_text(new, encoding="utf-8")
            total += 1
    print(f"rewrote {total} files")


def add() -> None:
    names = lib_symbols()
    errors = (ROOT / "build/compile_errors.txt").read_text(encoding="utf-8").splitlines()
    todo: dict[Path, set[str]] = {}
    for line in errors:
        norm = line.replace("file:///E:/VibeCoding/Classpp/", "")
        m = re.match(r"^e: (app/src/\S+\.kt):(\d+):\d+ Unresolved reference '(\w+)'", norm)
        if not m:
            continue
        path, sym = ROOT / m.group(1), m.group(3)
        if sym not in names:
            continue
        todo.setdefault(path, set()).add(sym)
    for path, syms in todo.items():
        text = path.read_text(encoding="utf-8")
        lines = text.split("\n")
        idx = max(i for i, l in enumerate(lines) if l.startswith("import "))
        for sym in sorted(syms):
            line = f"import {NEW_PKG}.{sym}"
            if line in lines:
                continue
            lines.insert(idx + 1, line)
            idx += 1
        path.write_text("\n".join(lines), encoding="utf-8")
        print(path.relative_to(ROOT), "->", ",".join(sorted(syms)))


if __name__ == "__main__":
    {"rewrite": rewrite, "add": add}[sys.argv[1]]()
