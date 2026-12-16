#!/usr/bin/env python3
"""Joins the four quarters StoreScreenshotTest renders into 1080 x 1920 Play Store screenshots.
Usage: scripts/store-screenshots.py [quarters dir] [output dir]"""
import re, sys
from collections import defaultdict
from pathlib import Path
from PIL import Image

src = Path(sys.argv[1] if len(sys.argv) > 1 else "app/build/store-screenshots/quarters")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "app/build/store-screenshots")
out.mkdir(parents=True, exist_ok=True)
parts = defaultdict(dict)
for f in src.glob("*.png"):
    m = re.fullmatch(r"(.+)\[(\d)\]", f.stem)
    if m:
        parts[m.group(1)][int(m.group(2))] = f
for name, q in sorted(parts.items()):
    if len(q) != 4:
        continue
    tiles = [Image.open(q[i]).convert("RGB") for i in range(4)]
    w, h = tiles[0].size
    img = Image.new("RGB", (w * 2, h * 2))
    for i, t in enumerate(tiles):
        img.paste(t, ((i % 2) * w, (i // 2) * h))
    img.save(out / f"{name}.png")
    print(name, img.size)
