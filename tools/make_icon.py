"""Builds the launcher art from the logo: python tools/make_icon.py <logo.png>"""
import sys
from PIL import Image, ImageDraw, ImageFilter

art = Image.open(sys.argv[1]).convert("RGB")
w, h = art.size
# The logo comes as a rounded square on black; cut those corners away.
for corner in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]:
    ImageDraw.floodfill(art, corner, (255, 0, 255), thresh=60)
mask = Image.new("L", art.size, 255)
mask.putdata([0 if p == (255, 0, 255) else 255 for p in art.getdata()])
mask = mask.filter(ImageFilter.MinFilter(5)).filter(ImageFilter.GaussianBlur(1))

SIZE, INNER = 432, 324  # the 108 dp adaptive canvas, and the art on it (81 dp)
inside = art.crop((w // 10, h // 10, w * 9 // 10, h * 9 // 10))
canvas = inside.resize((SIZE, SIZE), Image.LANCZOS).filter(ImageFilter.GaussianBlur(18))
offset = (SIZE - INNER) // 2
canvas.paste(art.resize((INNER, INNER), Image.LANCZOS), (offset, offset), mask.resize((INNER, INNER), Image.LANCZOS))
canvas.save("app/src/main/res/drawable-nodpi/ic_launcher_art.png", optimize=True)

logo = art.convert("RGBA")
logo.putalpha(mask)
logo.resize((512, 512), Image.LANCZOS).save("docs/logo.png", optimize=True)

# How a round launcher shows it, for checking by eye.
view = canvas.crop((72, 72, 360, 360)).convert("RGBA")
circle = Image.new("L", view.size, 0)
ImageDraw.Draw(circle).ellipse((0, 0, 287, 287), fill=255)
view.putalpha(circle)
view.save("build/icon-preview.png")
