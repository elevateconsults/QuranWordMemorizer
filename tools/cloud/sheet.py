"""Puts screenshots side by side: $W/py/bin/python tools/cloud/sheet.py out.png today learn-dark"""
import sys
from PIL import Image

out, *names = sys.argv[1:]
ims = [Image.open(f"app/build/screenshots/{n}.png").convert("RGB") for n in names]
ims = [i.resize((i.width * 900 // i.height, 900)) if i.height > 900 else i for i in ims]
sheet, x = Image.new("RGB", (sum(i.width + 12 for i in ims), 900), "gray"), 0
for i in ims:
    sheet.paste(i, (x, 0))
    x += i.width + 12
sheet.save(out)
