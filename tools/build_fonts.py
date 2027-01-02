#!/usr/bin/env python3
"""按源码里出现的全部字符生成中文字体子集；--check 只校验现有字体是否缺字。

需要 fontTools。用法：
  python3 tools/build_fonts.py --check
  python3 tools/build_fonts.py --source-dir /usr/share/fonts/opentype/noto
"""
import argparse
import pathlib
import sys

from fontTools import subset
from fontTools.ttLib import TTFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
FONTS = {"starfall-regular.otf": "NotoSansCJK-Regular.ttc", "starfall-bold.otf": "NotoSansCJK-Bold.ttc"}


def needed():
    chars = {chr(c) for c in range(32, 127)}
    for base in ("core/src/main", "app/src/main/java"):
        for path in (ROOT / base).rglob("*.java"):
            chars |= {c for c in path.read_text(encoding="utf-8") if c.isprintable()}
    return chars


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--source-dir", default="/usr/share/fonts/opentype/noto")
    args = parser.parse_args()
    chars = needed()
    failed = False
    for name, source in FONTS.items():
        target = ROOT / "assets" / "fonts" / name
        if not args.check:
            options = subset.Options()
            options.font_number = 2  # TTC 内的 SC 字面
            options.name_IDs = ["*"]
            options.layout_features = ["*"]
            font = subset.load_font(str(pathlib.Path(args.source_dir) / source), options)
            worker = subset.Subsetter(options)
            worker.populate(text="".join(sorted(chars)))
            worker.subset(font)
            subset.save_font(font, str(target), options)
        cmap = TTFont(target).getBestCmap()
        missing = sorted(c for c in chars if ord(c) not in cmap and not c.isspace())
        print(f"{name}: {len(cmap)} 个码位，缺字 {len(missing)} {''.join(missing)}")
        failed |= bool(missing)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
