"""Makes the launcher's scene.jpg from the website's scene-sunset.jpg.

Highlights are compressed (knee 175, x0.25) and tinted warm in proportion to how bright they
were, so the sun stays a warm glow after the blur instead of turning grey. Then a 16 px blur,
brightness 0.78 and colour 0.92, saved at quality 82.

    python launcher/scripts/make-scene.py website/assets/scene-sunset.jpg launcher/src/renderer/assets/scene.jpg
"""
import sys

from PIL import Image, ImageEnhance, ImageFilter

KNEE = 175
ABOVE = 0.25
WARM = (1.0, 0.80, 0.55)  # multiplier for the brightest pixels


def process(src: Image.Image) -> Image.Image:
    px = src.convert('RGB').load()
    out = Image.new('RGB', src.size)
    po = out.load()
    w, h = src.size
    for y in range(h):
        for x in range(w):
            r, g, b = px[x, y]
            lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
            # 0 below 150, 1 from 230 up: how much of the warm tint this pixel gets.
            t = min(1.0, max(0.0, (lum - 150) / 80))
            vals = []
            for v, warm in zip((r, g, b), WARM):
                v = v if v <= KNEE else KNEE + (v - KNEE) * ABOVE
                v *= 1 - t + t * warm
                vals.append(int(round(min(255, v))))
            po[x, y] = tuple(vals)
    out = out.filter(ImageFilter.GaussianBlur(16))
    out = ImageEnhance.Brightness(out).enhance(0.78)
    out = ImageEnhance.Color(out).enhance(0.92)
    return out


if __name__ == '__main__':
    result = process(Image.open(sys.argv[1]))
    result.save(sys.argv[2], 'JPEG', quality=82, optimize=True)
    if len(sys.argv) > 3:
        result.resize((960, 540)).save(sys.argv[3])
    # The sun's centre and the sky beside it, to compare their colour.
    for name, (x, y) in {'sun': (960, 390), 'sky beside': (760, 390)}.items():
        print(name, result.getpixel((x, y)))
