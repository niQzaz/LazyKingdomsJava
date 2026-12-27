"""Board tiles, road ribbon and board fragments (Storybook garden).

Geometry follows the real game data: grid 8x4 (Grid.java), cells are drawn as
rounded squares with a narrow gap over a deep-green ground, the road is a
rounded ribbon of width ~0.66 cell with chevrons (BoardRenderer.java).
Layouts come from assets/levels/*.json (quiet_path for the fragment/preview).
"""
from __future__ import annotations

import math
import random

from .palette import T, RAMPS
from .style import Style
from .svgkit import Svg, circle, ellipse, path, polygon, polyline, rect

# Real layout: assets/levels/quiet_path.json (8x4)
QUIET_PATH = dict(
    width=8, height=4,
    route=[(0, 1), (1, 1), (2, 1), (3, 1), (3, 2), (4, 2), (5, 2), (6, 2), (7, 2)],
    blocked=[],
)
# 4x3 fragment cropped from quiet_path, columns 2..5, rows 0..2 (local coords)
FRAGMENT = dict(
    width=4, height=3,
    route=[(-1, 1), (1, 1), (1, 2), (4, 2)],   # extended beyond the crop so the road exits the edges
    route_cells=[(0, 1), (1, 1), (1, 2), (2, 2), (3, 2)],
    blocked=[],
)


def _tuft(svg: Svg, st: Style, x, y, s, flip=1):
    """Small grass tuft: three blades."""
    blades = [(-0.055, -0.085, -0.030, -0.030), (0.0, -0.125, 0.006, -0.040), (0.050, -0.095, 0.034, -0.030)]
    out = ""
    for i, (dx, dy, bx, by) in enumerate(blades):
        c = "#7C9D5C" if (i + (0 if flip > 0 else 1)) % 2 == 0 else "#CBE39E"
        if not st.use_gradients:
            c = "#86A862" if i % 2 == 0 else "#93B56B"
        out += f'<path d="M {x + bx * s * flip:.1f},{y + by * s:.1f} Q {x + dx * 0.6 * s * flip:.1f},{y + dy * 0.6 * s:.1f} {x + dx * s * flip:.1f},{y + dy * s - 2:.1f}" fill="none" stroke="{c}" stroke-width="{max(1.6, 0.022 * s):.2f}" stroke-linecap="round"/>'
    return out


def _tiny_flower(svg: Svg, st: Style, x, y, s, petal="#FFF3D0", center="#E7B74B"):
    r = 0.030 * s
    out = ""
    for a in range(0, 360, 72):
        ar = math.radians(a)
        out += circle(x + r * 1.15 * math.cos(ar), y + r * 1.15 * math.sin(ar), r * 0.85, petal)
    out += circle(x, y, r * 0.75, center)
    return out


def _grass_tile(svg: Svg, st: Style, x, y, s, alt, seed, grad, grad_hi):
    inset = 0.030 * s
    r = 0.13 * s
    tx, ty, ts = x + inset, y + inset, s - 2 * inset
    rng = random.Random(seed)
    out = ""
    if st.use_gradients:
        out += rect(tx, ty, ts, ts, rx=r, fill=grad if not alt else grad_hi)
        # soft top glass highlight + inner edge
        out += rect(tx + 0.035 * s, ty + 0.030 * s, ts - 0.070 * s, ts * 0.42, rx=r * 0.8, fill="#E4F2C2", extra='opacity="0.22"')
        out += rect(tx + 0.016 * s, ty + 0.016 * s, ts - 0.032 * s, ts - 0.032 * s, rx=r * 0.9, fill="none", stroke=T["GRASS_EDGE"], sw=0.022 * s, extra='opacity="0.55"')
        if st.gold:
            out += rect(tx + 0.055 * s, ty + 0.055 * s, ts - 0.110 * s, ts - 0.110 * s, rx=r * 0.7, fill="none", stroke="#F3D98A", sw=0.010 * s, extra='opacity="0.55"')
            # corner dots
            for cx_, cy_ in ((tx + 0.085 * s, ty + 0.085 * s), (tx + ts - 0.085 * s, ty + 0.085 * s), (tx + 0.085 * s, ty + ts - 0.085 * s), (tx + ts - 0.085 * s, ty + ts - 0.085 * s)):
                out += circle(cx_, cy_, 0.013 * s, "#F3D98A", extra='opacity="0.85"')
    else:
        out += rect(tx, ty, ts, ts, rx=r, fill=T["GRASS_ALT"] if alt else T["GRASS"])
        out += rect(tx + 0.02 * s, ty + 0.02 * s, ts - 0.04 * s, ts - 0.04 * s, rx=r * 0.9, fill="none", stroke=T["GRASS_EDGE"], sw=0.024 * s)

    # tufts (fixed random positions, seeded per tile)
    n = 2 if st.detail == 1 else (4 if st.detail == 2 else 5)
    for i in range(n):
        gx = tx + (0.18 + 0.64 * rng.random()) * ts
        gy = ty + (0.30 + 0.55 * rng.random()) * ts
        out += _tuft(svg, st, gx, gy, s, 1 if rng.random() > 0.5 else -1)
    if st.detail == 2:
        for i in range(2):
            gx = tx + (0.2 + 0.6 * rng.random()) * ts
            gy = ty + (0.25 + 0.5 * rng.random()) * ts
            out += circle(gx, gy, 0.016 * s, "#D8ECA9", extra='opacity="0.85"')
        if rng.random() < 0.35:
            out += _tiny_flower(svg, st, tx + (0.25 + 0.5 * rng.random()) * ts, ty + (0.25 + 0.5 * rng.random()) * ts, s, "#FFF3D0", "#E7B74B")
    if st.detail == 3:
        for i in range(2):
            out += _tiny_flower(svg, st, tx + (0.2 + 0.6 * rng.random()) * ts, ty + (0.22 + 0.56 * rng.random()) * ts, s, "#FFF6DC", "#E7B74B")
        # little gilded curl in one corner
        cx_, cy_ = tx + ts - 0.12 * s, ty + ts - 0.12 * s
        out += path(f"M {cx_ - 0.07 * s:.1f},{cy_ + 0.02 * s:.1f} q 0.04,-0.08 0.09,-0.03 q 0.03,0.05 -0.03,0.06", "none", "#F3D98A", 0.011 * s, 'opacity="0.8"')
    return out


def _blocked_tile(svg: Svg, st: Style, x, y, s):
    inset = 0.05 * s
    r = 0.16 * s
    out = rect(x + inset, y + inset, s - 2 * inset, s - 2 * inset, rx=r, fill="#5B5148" if not st.use_gradients else "#665A4E", stroke="#2E241C", sw=0.03 * s)
    out += rect(x + inset * 1.5, y + inset * 1.3, s - 3 * inset, s * 0.34, rx=r * 0.8, fill="#A7977F", extra='opacity="0.30"')
    cx_, cy_ = x + s / 2, y + s / 2
    out += polyline([(cx_ - 0.16 * s, cy_ - 0.10 * s), (cx_ - 0.03 * s, cy_ - 0.02 * s), (cx_ - 0.08 * s, cy_ + 0.10 * s), (cx_ + 0.06 * s, cy_ + 0.18 * s)], "#2E241C", 0.028 * s, 'opacity="0.75"')
    out += polyline([(cx_ + 0.03 * s, cy_ - 0.02 * s), (cx_ + 0.15 * s, cy_ - 0.09 * s)], "#2E241C", 0.024 * s, 'opacity="0.75"')
    return out


def is_short_end(x1, y1, x2, y2, W, H):
    """True when the segment extends outside the canvas (crop edge) - skip one chevron there."""
    return x1 < -1 or y1 < -1 or x2 > W + 1 or y2 > H + 1


def board_svg(st: Style, layout: dict, cell: float, seed: int = 7, background=True, vignette=True) -> Svg:
    """Render board tiles + road ribbon for a layout (route points in cell-centre coords)."""
    W, H = layout["width"] * cell, layout["height"] * cell
    svg = Svg(W, H)
    rng = random.Random(seed)

    # gradients (objectBoundingBox where reusable)
    if st.use_gradients:
        g_grad = svg.lin([(0, "#C2DD97"), (0.45, T["GRASS"]), (1, "#8FAE69")], 0.0, 0.0, 1.0, 1.0)
        g_grad_hi = svg.lin([(0, "#CBE4A2"), (0.45, T["GRASS_ALT"]), (1, "#98B872")], 0.0, 0.0, 1.0, 1.0)
        road_fill = svg.lin([(0, "#E6CE9A"), (0.5, T["PATH"]), (1, "#CBA970")], 0.0, 0.0, 1.0, 1.0, units="userSpaceOnUse")
        bg = svg.lin([(0, "#2F4A39"), (0.5, T["BACKGROUND"]), (1, "#1C2E23")], 0.0, 0.0, 0.6, 1.0)
    else:
        g_grad, g_grad_hi, road_fill, bg = T["GRASS"], T["GRASS_ALT"], T["PATH"], T["BACKGROUND"]

    if background:
        svg.add(rect(0, 0, W, H, fill=bg))
        if vignette and st.use_gradients:
            vg = svg.rad([(0, "#0E1A13", 0.0), (0.62, "#0E1A13", 0.0), (1, "#0E1A13", 0.42)], cx=0.5, cy=0.5, r=0.78)
            svg.add(rect(0, 0, W, H, fill=vg))

    route_cells = set(layout.get("route_cells", [])) | set(layout["route"])
    blocked = set(layout.get("blocked", []))

    # --- tiles
    for row in range(layout["height"]):
        for col in range(layout["width"]):
            x, y = col * cell, row * cell
            if (col, row) in blocked:
                svg.add(_blocked_tile(svg, st, x, y, cell))
            else:
                svg.add(_grass_tile(svg, st, x, y, cell, (row + col) % 2 == 0, seed * 1009 + row * 131 + col * 17, g_grad, g_grad_hi))

    # --- road ribbon
    pts = [((c + 0.5) * cell, (r + 0.5) * cell) for c, r in layout["route"]]
    pstr = " ".join(f"{x:.2f},{y:.2f}" for x, y in pts)
    edge_w, fill_w = 0.80 * cell, 0.66 * cell
    svg.add(f'<polyline points="{pstr}" fill="none" stroke="{T["PATH_EDGE"]}" stroke-width="{edge_w:.2f}" stroke-linejoin="round" stroke-linecap="butt"/>')
    svg.add(f'<polyline points="{pstr}" fill="none" stroke="{road_fill}" stroke-width="{fill_w:.2f}" stroke-linejoin="round" stroke-linecap="butt"/>')
    if st.use_gradients:
        # inner soft shadow along the road border and a warm centre highlight
        svg.add(f'<polyline points="{pstr}" fill="none" stroke="#8F7347" stroke-width="{fill_w - 0.030 * cell:.2f}" stroke-linejoin="round" stroke-linecap="butt" opacity="0.35"/>')
        svg.add(f'<polyline points="{pstr}" fill="none" stroke="{road_fill}" stroke-width="{fill_w - 0.056 * cell:.2f}" stroke-linejoin="round" stroke-linecap="butt"/>')

    # --- pebbles, speckles, chevrons per straight segment
    def seg_iter():
        for i in range(len(pts) - 1):
            (x1, y1), (x2, y2) = pts[i], pts[i + 1]
            dx, dy = x2 - x1, y2 - y1
            L = math.hypot(dx, dy)
            yield x1, y1, x2, y2, dx / L, dy / L, L

    n_peb = {1: 2, 2: 4, 3: 4}[st.detail]
    n_speck = {1: 0, 2: 8, 3: 10}[st.detail]
    for x1, y1, x2, y2, ux, uy, L in seg_iter():
        nx, ny = -uy, ux
        for k in range(n_peb):
            t = (k + 0.5 + rng.uniform(-0.25, 0.25)) / n_peb
            if k == 0 and L < 1.2 * cell:
                continue
            off = rng.uniform(-0.20, 0.20) * cell
            px, py = x1 + ux * L * t + nx * off, y1 + uy * L * t + ny * off
            rx_, ry_ = rng.uniform(0.035, 0.060) * cell, rng.uniform(0.022, 0.034) * cell
            if st.use_gradients:
                svg.add(ellipse(px, py + 0.010 * cell, rx_, ry_, "#94774B", extra='opacity="0.55"'))
                svg.add(ellipse(px, py, rx_, ry_, "#D2B27C", "#A98B5B", max(1.2, 0.010 * cell)))
                svg.add(ellipse(px - rx_ * 0.28, py - ry_ * 0.30, rx_ * 0.45, ry_ * 0.40, "#F3E2BC", extra='opacity="0.85"'))
            else:
                svg.add(ellipse(px, py, rx_, ry_, "#EAD5A8", "#A98B5B", max(1.2, 0.010 * cell)))
        for k in range(n_speck):
            t = rng.random()
            off = rng.uniform(-0.27, 0.27) * cell
            px, py = x1 + ux * L * t + nx * off, y1 + uy * L * t + ny * off
            svg.add(circle(px, py, rng.uniform(0.006, 0.016) * cell, "#B59460" if k % 2 else "#EFDDB4", extra='opacity="0.8"'))
        # chevrons every full cell
        n_ch = int(round(L / cell)) if L >= 0.8 * cell else 0
        if is_short_end(x1, y1, x2, y2, W, H):
            n_ch = max(0, n_ch - 1)
        for k in range(n_ch):
            t = (k + 0.5) / n_ch
            px, py = x1 + ux * L * t, y1 + uy * L * t
            tip = (px + ux * 0.15 * cell, py + uy * 0.15 * cell)
            bl = (px - ux * 0.08 * cell + nx * 0.13 * cell, py - uy * 0.08 * cell + ny * 0.13 * cell)
            br = (px - ux * 0.08 * cell - nx * 0.13 * cell, py - uy * 0.08 * cell - ny * 0.13 * cell)
            if st.detail == 1:
                svg.add(polygon([tip, bl, br], T["PATH_EDGE"], extra='opacity="0.85"'))
            else:
                svg.add(polygon([tip, bl, br], T["PATH_EDGE"], "#8A6E45", max(1.4, 0.014 * cell), extra='opacity="0.9"'))
                svg.add(polygon([(px + ux * 0.05 * cell, py + uy * 0.05 * cell),
                                 (px - ux * 0.04 * cell + nx * 0.06 * cell, py - uy * 0.04 * cell + ny * 0.06 * cell),
                                 (px - ux * 0.04 * cell - nx * 0.06 * cell, py - uy * 0.04 * cell - ny * 0.06 * cell)], "#F3E2BC", extra='opacity="0.55"'))
        if st.gold:
            # gilded stitch dots along both road borders
            for k in range(int(L // (0.25 * cell))):
                t = (k + 0.5) * 0.25 * cell / L
                for sgn in (-1, 1):
                    px, py = x1 + ux * L * t + nx * sgn * 0.355 * cell, y1 + uy * L * t + ny * sgn * 0.355 * cell
                    svg.add(circle(px, py, 0.014 * cell, "#F3D98A", extra='opacity="0.9"'))
                    svg.add(circle(px, py, 0.022 * cell, "#3A2A1A", extra='opacity="0.25"'))
    return svg
