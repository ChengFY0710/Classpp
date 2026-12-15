#!/usr/bin/env python3
"""下载 Compose Web 中文回退字体的 Noto Sans SC 分片到站内资源目录（自托管）。

Compose Multiplatform Web 在默认字族缺字时会按 `ComposeViewportConfiguration.fontFallbackUrl`
拼出相对路径（`notosanssc/v40/<hash>.<index>.woff2`）去下载 Noto 回退字体；默认指向
`https://fonts.gstatic.com/s/`。页面改为 `fontFallbackUrl = "fonts/"` 后从本站同源读取，
不依赖 Google Fonts（离线与受限网络都能正常显示中文），也避免首屏等待远端分片。

字体：Noto Sans SC（SIL Open Font License 1.1，许可正文见 `resources/fonts/LICENSE-NotoSansSC.txt`）。
该版本可用分片为 97 片（索引 0-3、7-20、92-96 在源站即不存在，按缺失跳过），合计约 2.4 MB。

用法（仓库根目录，需能访问 fonts.gstatic.com）：
    python freshui/web/tools/fetch_fallback_fonts.py
"""

from __future__ import annotations

import sys
import urllib.error
import urllib.request
from pathlib import Path

BASE_URL = (
    "https://fonts.gstatic.com/s/notosanssc/v40/"
    "k3kCo84MPvpLmixcA63oeAL7Iqp5IZJF9bmaG9_FnYkldv7JjxkkgFsFSSOPMOkySAZ73y9ViAt3acb8NexQ2w"
)
SLICE_COUNT = 120

# 脚本位于 <repo>/freshui/web/tools/：parents[3] = 仓库根
ROOT = Path(__file__).resolve().parents[3]
OUT_DIR = ROOT / "freshui" / "web" / "src" / "wasmJsMain" / "resources" / "fonts" / "notosanssc" / "v40"


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    present = 0
    absent = 0
    total = 0
    errors: list[str] = []
    for index in range(SLICE_COUNT):
        name = f"{BASE_URL.rsplit('/', 1)[-1]}.{index}.woff2"
        target = OUT_DIR / name
        if target.is_file() and target.stat().st_size > 0:
            present += 1
            total += target.stat().st_size
            continue
        try:
            with urllib.request.urlopen(f"{BASE_URL}.{index}.woff2", timeout=60) as response:
                data = response.read()
            target.write_bytes(data)
            present += 1
            total += len(data)
        except urllib.error.HTTPError as error:
            if error.code == 404:
                absent += 1
            else:
                errors.append(f"{index}: HTTP {error.code}")
        except Exception as error:  # noqa: BLE001 - 逐片报告，末尾统一失败退出
            errors.append(f"{index}: {error}")
    print(f"fonts: {present} slices present, {absent} absent at source, {total} bytes -> {OUT_DIR}")
    if errors:
        print("errors:\n  " + "\n  ".join(errors))
        sys.exit(1)


if __name__ == "__main__":
    main()
