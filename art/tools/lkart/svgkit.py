"""Minimal deterministic SVG builder + Inkscape render + raster post-process.

Only gradients / clipPaths / plain shapes are used (no SVG filters), so the
Inkscape 1.4.x render is predictable. Anti-aliasing is gained by exporting at
`hi`x and downsampling with Lanczos in Pillow.
"""
from __future__ import annotations

import math
import subprocess
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

INKSCAPE = r"D:\GameDev\Tools\Inkscape\bin\inkscape.com"


# ----------------------------------------------------------------------------- SVG helpers
class Svg:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.defs: list[str] = []
        self.parts: list[str] = []
        self._n = 0

    def uid(self, prefix="d"):
        self._n += 1
        return f"{prefix}{self._n}"

    # ---- paint servers
    def lin(self, stops, x1=0.0, y1=0.0, x2=0.0, y2=1.0, units="objectBoundingBox"):
        i = self.uid("lg")
        s = "".join(
            f'<stop offset="{o}" stop-color="{c}"' + (f' stop-opacity="{a}"' if a is not None and a < 1 else "") + "/>"
            for o, c, a in _norm(stops)
        )
        self.defs.append(
            f'<linearGradient id="{i}" gradientUnits="{units}" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}">{s}</linearGradient>'
        )
        return f"url(#{i})"

    def rad(self, stops, cx=0.5, cy=0.5, r=0.5, fx=None, fy=None, units="objectBoundingBox"):
        i = self.uid("rg")
        s = "".join(
            f'<stop offset="{o}" stop-color="{c}"' + (f' stop-opacity="{a}"' if a is not None and a < 1 else "") + "/>"
            for o, c, a in _norm(stops)
        )
        f = (f' fx="{fx}"' if fx is not None else "") + (f' fy="{fy}"' if fy is not None else "")
        self.defs.append(
            f'<radialGradient id="{i}" gradientUnits="{units}" cx="{cx}" cy="{cy}" r="{r}"{f}>{s}</radialGradient>'
        )
        return f"url(#{i})"

    def clip(self, inner_svg):
        i = self.uid("cp")
        self.defs.append(f'<clipPath id="{i}">{inner_svg}</clipPath>')
        return f"url(#{i})"

    def raw(self, s):
        self.parts.append(s)
        return self

    def add(self, s):
        self.parts.append(s)
        return self

    def tostring(self):
        return (
            f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" '
            f'width="{self.w}" height="{self.h}" viewBox="0 0 {self.w} {self.h}">'
            f'<defs>{"".join(self.defs)}</defs>{"".join(self.parts)}</svg>'
        )


def _norm(stops):
    out = []
    for st in stops:
        if len(st) == 2:
            out.append((st[0], st[1], None))
        else:
            out.append((st[0], st[1], st[2]))
    return out


# ----------------------------------------------------------------------------- shape sugar
def path(d, fill="none", stroke=None, sw=None, extra=""):
    s = f'<path d="{d}" fill="{fill}"'
    if stroke:
        s += f' stroke="{stroke}" stroke-width="{sw}" stroke-linejoin="round" stroke-linecap="round"'
    if extra:
        s += " " + extra
    return s + "/>"


def ellipse(cx, cy, rx, ry, fill, stroke=None, sw=None, extra=""):
    s = f'<ellipse cx="{cx:.2f}" cy="{cy:.2f}" rx="{rx:.2f}" ry="{ry:.2f}" fill="{fill}"'
    if stroke:
        s += f' stroke="{stroke}" stroke-width="{sw}"'
    if extra:
        s += " " + extra
    return s + "/>"


def circle(cx, cy, r, fill, stroke=None, sw=None, extra=""):
    s = f'<circle cx="{cx:.2f}" cy="{cy:.2f}" r="{r:.2f}" fill="{fill}"'
    if stroke:
        s += f' stroke="{stroke}" stroke-width="{sw}"'
    if extra:
        s += " " + extra
    return s + "/>"


def rect(x, y, w, h, rx=0, fill="none", stroke=None, sw=None, extra=""):
    s = f'<rect x="{x:.2f}" y="{y:.2f}" width="{w:.2f}" height="{h:.2f}" rx="{rx:.2f}" fill="{fill}"'
    if stroke:
        s += f' stroke="{stroke}" stroke-width="{sw}"'
    if extra:
        s += " " + extra
    return s + "/>"


def line(x1, y1, x2, y2, stroke, sw, extra=""):
    return (
        f'<line x1="{x1:.2f}" y1="{y1:.2f}" x2="{x2:.2f}" y2="{y2:.2f}" stroke="{stroke}" '
        f'stroke-width="{sw}" stroke-linecap="round" {extra}/>'
    )


def polyline(pts, stroke, sw, extra=""):
    p = " ".join(f"{x:.2f},{y:.2f}" for x, y in pts)
    return (
        f'<polyline points="{p}" fill="none" stroke="{stroke}" stroke-width="{sw}" '
        f'stroke-linejoin="round" stroke-linecap="round" {extra}/>'
    )


def polygon(pts, fill, stroke=None, sw=None, extra=""):
    p = " ".join(f"{x:.2f},{y:.2f}" for x, y in pts)
    s = f'<polygon points="{p}" fill="{fill}"'
    if stroke:
        s += f' stroke="{stroke}" stroke-width="{sw}" stroke-linejoin="round"'
    if extra:
        s += " " + extra
    return s + "/>"


def group(inner, transform=None, extra=""):
    a = (f' transform="{transform}"' if transform else "") + ((" " + extra) if extra else "")
    return f"<g{a}>{inner}</g>"


def rotate(deg, cx, cy):
    return f"rotate({deg} {cx} {cy})"


def star4(cx, cy, r, inner=0.32, rot=0.0, fill="#FFF6D6", stroke=None, sw=None, extra=""):
    pts = []
    for i in range(8):
        a = math.radians(rot + i * 45 - 90)
        rr = r if i % 2 == 0 else r * inner
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return polygon(pts, fill, stroke, sw, extra)


# ----------------------------------------------------------------------------- rendering
def render_svg(svg_text: str, out_png: Path, w: int, h: int, keep_svg: Path | None = None):
    """Render SVG text to PNG via Inkscape argv list (never shell=True)."""
    out_png = Path(out_png)
    out_png.parent.mkdir(parents=True, exist_ok=True)
    if keep_svg is not None:
        keep_svg = Path(keep_svg)
        keep_svg.parent.mkdir(parents=True, exist_ok=True)
        keep_svg.write_text(svg_text, encoding="utf-8")
        src = keep_svg
        tmp = None
    else:
        tmp = tempfile.NamedTemporaryFile("w", suffix=".svg", delete=False, encoding="utf-8")
        tmp.write(svg_text)
        tmp.close()
        src = Path(tmp.name)
    cmd = [INKSCAPE, str(src), "--export-type=png", f"--export-filename={out_png}",
           f"--export-width={w}", f"--export-height={h}"]
    r = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if tmp is not None:
        try:
            Path(tmp.name).unlink()
        except OSError:
            pass
    if r.returncode != 0 or not out_png.exists() or out_png.stat().st_size == 0:
        raise RuntimeError(f"Inkscape failed ({r.returncode}) for {out_png}\n{r.stderr[-800:]}")
    return out_png


def postprocess(src_png: Path, dst_png: Path, size, grain=0.0, edge=0.0, seed=1, lowfreq=0.0):
    """Downsample to target size and apply deterministic painterly finishing.

    grain    : per-pixel RGB noise amplitude (0 = none)
    lowfreq  : coarse wash variation amplitude (0 = none)
    edge     : pigment pooling along the inner alpha edge (0..1, 0 = none)
    Alpha is never modified; RGB under alpha==0 is zeroed for clean atlases.
    """
    size = (size, size) if isinstance(size, int) else tuple(size)
    im = Image.open(src_png).convert("RGBA")
    if im.size != size:
        im = im.resize(size, Image.LANCZOS)
    arr = np.asarray(im).astype(np.float32)
    rgb, a = arr[..., :3], arr[..., 3]
    H, W = a.shape
    rng = np.random.default_rng(seed)

    if grain > 0:
        n = rng.normal(0.0, 1.0, (H, W)).astype(np.float32)
        rgb = rgb + (n * grain)[..., None]

    if lowfreq > 0:
        gh, gw = max(2, H // 24), max(2, W // 24)
        coarse = rng.normal(0.0, 1.0, (gh, gw)).astype(np.float32)
        cim = Image.fromarray(np.uint8(np.clip(coarse * 40 + 128, 0, 255)), "L").resize((W, H), Image.BICUBIC)
        wash = (np.asarray(cim).astype(np.float32) - 128.0) / 40.0
        rgb = rgb + (wash * lowfreq)[..., None]

    if edge > 0:
        am = Image.fromarray(np.uint8(np.clip(a, 0, 255)), "L")
        blurred = np.asarray(am.filter(ImageFilter.GaussianBlur(radius=max(1.0, W / 128.0)))).astype(np.float32)
        e = np.clip((a - blurred) / 255.0, 0.0, 1.0)
        e = np.clip(e * 3.2, 0.0, 1.0)
        rgb = rgb * (1.0 - edge * e)[..., None]

    rgb = np.clip(rgb, 0, 255)
    out = np.dstack([rgb, a]).astype(np.uint8)
    out[out[..., 3] == 0, :3] = 0
    dst_png = Path(dst_png)
    dst_png.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(out, "RGBA").save(dst_png, "PNG", optimize=True)
    return dst_png
