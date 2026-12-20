"""Rasterize a locally supplied, unmodified Nunito font into a libGDX bitmap atlas.
Usage: python3 scripts/generate_font.py /path/to/Nunito_700Bold.ttf
Requires Pillow. Runtime has no dependency on Python or FreeType.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

size = 52
width = height = 1024
font = ImageFont.truetype(sys.argv[1], size)
ascent, descent = font.getmetrics()
atlas = Image.new("RGBA", (width, height), (255, 255, 255, 0))
draw = ImageDraw.Draw(atlas)
codes = sorted(set(range(32, 127)) | set(range(0x410, 0x450)) |
               {0x401, 0x451, 0x2013, 0x2014, 0x2026, 0x00AB, 0x00BB, 0x00D7})
x = y = 2
row_height = 0
lines = []
for code in codes:
    char = chr(code)
    left, top, right, bottom = font.getbbox(char, anchor="ls")
    w, h = right-left, bottom-top
    if x + w + 2 > width:
        x, y, row_height = 2, y + row_height + 4, 0
    if y + h + 2 > height:
        raise ValueError("Atlas overflow")
    if w and h:
        draw.text((x-left, y-top), char, font=font, fill=(255, 255, 255, 255), anchor="ls")
    advance = round(font.getlength(char))
    lines.append(f"char id={code} x={x} y={y} width={w} height={h} xoffset={left} yoffset={ascent+top} xadvance={advance} page=0 chnl=15")
    x += max(w, 1) + 4
    row_height = max(row_height, h)
out = Path(__file__).resolve().parents[1] / "assets" / "ui"
out.mkdir(parents=True, exist_ok=True)
atlas.save(out / "nunito.png", optimize=True)
(out / "nunito.fnt").write_text(
    f'info face="Nunito" size={size} bold=1 italic=0 charset="" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=1,1\n'
    f'common lineHeight={ascent+descent} base={ascent} scaleW={width} scaleH={height} pages=1 packed=0\n'
    f'page id=0 file="nunito.png"\nchars count={len(lines)}\n' + "\n".join(lines) + "\n", encoding="utf-8")
