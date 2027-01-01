#!/usr/bin/env python3
"""Regenerates the bundled font subsets in app/src/main/assets/fonts.

Usage:
    python3 tools/subset_font.py [path/to/NotoSansCJK-Regular.ttc] [path/to/NotoSansCJK-Bold.ttc]

Requires fonttools (+ pyftsubset on PATH). Defaults point at Debian/Ubuntu's
fonts-noto-cjk package. The SC face (index 2) is used.
Run this again whenever UI text adds characters that are not in the existing subset.
"""
import glob
import os
import subprocess
import sys
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REGULAR = sys.argv[1] if len(sys.argv) > 1 else "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
BOLD = sys.argv[2] if len(sys.argv) > 2 else "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
SC_FACE_INDEX = "2"
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "fonts")

# Printable ASCII + common CJK punctuation/symbols used by the UI.
EXTRA = "·—…→←↑↓×÷∞≤≥％°•「」『』【】《》、。，；：？！（）～＋－＝０１２３４５６７８９"


def collect_chars() -> str:
    chars = {chr(c) for c in range(32, 127)}
    pattern = os.path.join(ROOT, "app", "src", "main", "java", "**", "*.kt")
    for path in glob.glob(pattern, recursive=True):
        with open(path, encoding="utf-8") as fh:
            for ch in fh.read():
                if ord(ch) >= 32:
                    chars.add(ch)
    chars.update(EXTRA)
    return "".join(sorted(chars))


def subset(src: str, out_name: str, text_file: str) -> None:
    out_path = os.path.join(OUT_DIR, out_name)
    subprocess.run(
        [
            "pyftsubset", src,
            "--font-number=" + SC_FACE_INDEX,
            "--text-file=" + text_file,
            "--output-file=" + out_path,
            "--no-subset-tables+=DSIG",
        ],
        check=True,
    )
    print(f"{out_name}: {os.path.getsize(out_path)} bytes")


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    text = collect_chars()
    with tempfile.NamedTemporaryFile("w", suffix=".txt", encoding="utf-8", delete=False) as fh:
        fh.write(text)
        text_file = fh.name
    try:
        print(f"chars: {len(text)}")
        subset(REGULAR, "NotoSansSC-Regular.otf", text_file)
        subset(BOLD, "NotoSansSC-Bold.otf", text_file)
    finally:
        os.unlink(text_file)


if __name__ == "__main__":
    main()
