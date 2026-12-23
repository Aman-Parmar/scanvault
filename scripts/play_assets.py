#!/usr/bin/env python3
"""Finalize FolioVault Play assets from Roborazzi raw renders.

Raw phone renders: docs/play/screenshots/raw/*.png (1080x1920 from CI)
Raw wear renders:  docs/play/screenshots/raw-wear/*.png (384x384 from CI)
Outputs: phone/ + wear/ (RGB, exact spec), headline-variant/ (experiment),
icon-512.png (RGBA), feature-graphic-1024x500.png (RGB, no alpha).
"""
import math
import pathlib
import textwrap

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
PLAY = ROOT / "docs" / "play"
INK_BROWN = (42, 33, 20)       # #2A2114 — lifted from near-black
BRASS = (196, 154, 68)         # #C49A44
IVORY = (243, 237, 223)        # #F3EDDF
SERIF = "/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf"
SERIF_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"
SANS_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"

PHONE = ["01-scan", "02-archive", "03-search", "04-redact",
         "05-expiry", "06-lock", "07-backup", "08-sign-share"]
WEAR = ["01-watch-expiry", "02-watch-tile"]
# Exact headline copy for the frames they describe.
HEADLINES = {
    "01-scan": "Paper in. Searchable vault out.",
    "03-search": "Find it by what's inside.",
    "04-redact": "Cover what's private.",
}


def finalize(src: pathlib.Path, dst: pathlib.Path, size: tuple[int, int]) -> Image.Image:
    im = Image.open(src).convert("RGB")
    if im.size != size:  # center-crop to aspect, then resize — never distort
        target = size[0] / size[1]
        w, h = im.size
        if w / h > target:
            nw = int(h * target); x = (w - nw) // 2; im = im.crop((x, 0, x + nw, h))
        else:
            nh = int(w / target); y = (h - nh) // 2; im = im.crop((0, y, w, y + nh))
        im = im.resize(size, Image.LANCZOS)
    dst.parent.mkdir(parents=True, exist_ok=True)
    im.save(dst, optimize=True)
    print(dst.relative_to(ROOT), im.size, im.mode)
    return im


def headline_variant(name: str, headline: str) -> None:
    """3-5 word band (<=15% of frame) over the raw control screenshot."""
    shot = Image.open(PLAY / "screenshots" / "phone" / f"{name}.png").convert("RGB")
    canvas = Image.new("RGB", (1080, 1920), INK_BROWN)
    band = 260  # 13.5% of frame height
    fitted = shot.resize((round(1080 * (1920 - band) / 1920), 1920 - band), Image.LANCZOS)
    canvas.paste(fitted, ((1080 - fitted.width) // 2, band))
    d = ImageDraw.Draw(canvas)
    font = ImageFont.truetype(SERIF_BOLD, 64)
    lines = textwrap.wrap(headline, width=24)
    y = (band - len(lines) * 78) // 2
    for line in lines:
        tw = d.textlength(line, font=font)
        d.text(((1080 - tw) / 2, y), line, font=font, fill=IVORY)
        y += 78
    d.rectangle([0, band - 4, 1080, band], fill=BRASS)
    dst = PLAY / "screenshots" / "headline-variant" / f"{name}.png"
    dst.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(dst, optimize=True)
    print(dst.relative_to(ROOT), canvas.size, canvas.mode)


def icon() -> None:
    """Brass vault dial + keyhole on ink-brown. No document. RGBA, full square."""
    s = 512
    im = Image.new("RGBA", (s, s), INK_BROWN + (255,))
    d = ImageDraw.Draw(im)
    c = s / 2
    d.ellipse([c - 168, c - 168, c + 168, c + 168], outline=BRASS, width=34)
    for i in range(12):
        a = math.radians(i * 30)
        d.line([c + 104 * math.cos(a), c + 104 * math.sin(a),
                c + 132 * math.cos(a), c + 132 * math.sin(a)], fill=BRASS, width=20)
    d.ellipse([c - 78, c - 78, c + 78, c + 78], fill=BRASS)
    d.ellipse([c - 30, c - 46, c + 30, c + 14], fill=INK_BROWN)
    d.polygon([(c - 16, c - 2), (c + 16, c - 2), (c + 30, c + 62), (c - 30, c + 62)],
              fill=INK_BROWN)
    dst = PLAY / "icon-512.png"
    im.save(dst, optimize=True)
    print(dst.relative_to(ROOT), im.size, im.mode)


def feature_graphic() -> None:
    """Benefit line + archive UI crop on ink-brown. No icon repeat, no alpha."""
    im = Image.new("RGB", (1024, 500), INK_BROWN)
    d = ImageDraw.Draw(im)
    # UI crop right: top of the archive screenshot, framed in brass
    shot = Image.open(PLAY / "screenshots" / "phone" / "02-archive.png").convert("RGB")
    crop = shot.crop((0, 0, 1080, 1250)).resize((346, 400), Image.LANCZOS)
    x, y = 1024 - 346 - 56, 50
    d.rectangle([x - 3, y - 3, x + 346 + 3, y + 400 + 3], outline=BRASS, width=3)
    im.paste(crop, (x, y))
    eyebrow = ImageFont.truetype(SANS_BOLD, 25)
    d.text((64, 108), "F O L I O V A U L T", font=eyebrow, fill=BRASS)
    title = ImageFont.truetype(SERIF_BOLD, 84)
    for i, line in enumerate(["Scan.", "Search.", "Locked."]):
        d.text((64, 152 + i * 96), line, font=title, fill=IVORY)
    dst = PLAY / "feature-graphic-1024x500.png"
    im.save(dst, optimize=True)
    print(dst.relative_to(ROOT), im.size, im.mode)


def main() -> None:
    for name in PHONE:
        finalize(PLAY / "screenshots" / "raw" / f"{name}.png",
                 PLAY / "screenshots" / "phone" / f"{name}.png", (1080, 1920))
    for name in WEAR:
        finalize(PLAY / "screenshots" / "raw-wear" / f"{name}.png",
                 PLAY / "screenshots" / "wear" / f"{name}.png", (384, 384))
    for name, headline in HEADLINES.items():
        headline_variant(name, headline)
    icon()
    feature_graphic()


if __name__ == "__main__":
    main()
