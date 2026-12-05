import os
from PIL import Image, ImageDraw, ImageFont

S = 192
img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

# rounded dark background
d.rounded_rectangle([0, 0, S - 1, S - 1], radius=40, fill=(18, 18, 22, 255))
# subtle top highlight
d.rounded_rectangle([8, 8, S - 9, S // 2], radius=32, fill=(34, 34, 40, 255))


def card(x0, y0, x1, y1, digit):
    d.rounded_rectangle([x0, y0, x1, y1], radius=12, fill=(245, 245, 247, 255))
    mid = (y0 + y1) // 2
    d.rectangle([x0, mid - 2, x1, mid + 2], fill=(24, 24, 28, 255))
    try:
        f = ImageFont.truetype(r"C:\Windows\Fonts\segoeuib.ttf", int((y1 - y0) * 0.74))
    except Exception:
        f = ImageFont.load_default()
    bb = d.textbbox((0, 0), digit, font=f)
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    cx = (x0 + x1) / 2 - tw / 2 - bb[0]
    cy = (y0 + y1) / 2 - th / 2 - bb[1]
    d.text((cx, cy), digit, font=f, fill=(22, 22, 26, 255))


cw, ch = 70, 96
gap = 14
x = (S - (2 * cw + gap)) // 2
top = 44
card(x, top, x + cw, top + ch, "1")
card(x + cw + gap, top, x + cw + gap + cw, top + ch, "2")

os.makedirs("app/res/drawable", exist_ok=True)
img.save("app/res/drawable/ic_launcher.png")
print("wrote", os.path.getsize("app/res/drawable/ic_launcher.png"), "bytes")
