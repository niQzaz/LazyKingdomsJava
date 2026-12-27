"""Projectile, impact VFX, ability icon, synergy medallions/indicators, heart.

Effect metadata mirrors assets/content/synergies-v2.json + Synergies.Effect
(0.11.0-dev): 7 effects / 6 groups. Colours are additive art-ramp values.
"""
from __future__ import annotations

import math

from .chars import _flame_d, _flame_fill
from .palette import RAMPS, T, mix
from .style import Style
from .svgkit import Svg, circle, ellipse, group, path, polygon, polyline, rect, star4

# group colours follow Synergies.Effect.group and BoardRenderer.effectColor intent
EFFECTS = {
    "ignite":         dict(light="#FFE08A", base="#F7B55D", deep="#D96A3A", dark="#8E3A2A", line="#3A1D18", pattern="solid",   ru="Поджог",            group="burn",      glyph="flame"),
    "critical":       dict(light="#FFF1B0", base="#E7B74B", deep="#B57F2A", dark="#7A5220", line="#3A2A12", pattern="dot",     ru="Критический удар", group="crit",      glyph="star"),
    "chain":          dict(light="#D9F4FF", base="#7FD3F2", deep="#4FA8D8", dark="#2C6E9E", line="#16283C", pattern="solid",   ru="Цепь",              group="secondary", glyph="bolt"),
    "explosion":      dict(light="#FFD0A6", base="#FF8A4C", deep="#D9572E", dark="#8E3220", line="#3A1A12", pattern="chevron", ru="Взрыв",             group="secondary", glyph="burst"),
    "vampirism":      dict(light="#FFD3DC", base="#F08AA0", deep="#C95A78", dark="#82344C", line="#3A1824", pattern="pulse",   ru="Исцеление",         group="heal",      glyph="heart"),
    "gold_vein":      dict(light="#FFF3C4", base="#F0CB62", deep="#C9922E", dark="#7E5A1C", line="#3A2C12", pattern="diamond", ru="Золотая жила",      group="gold",      glyph="gem"),
    "pure_resonance": dict(light="#FFFFFF", base="#F3E6C9", deep="#C9B58C", dark="#7E6E52", line="#3A2E20", pattern="ring",    ru="Чистый резонанс",   group="affinity",  glyph="rings"),
}


def _star(cx, cy, r_out, r_in, n, rot=0.0):
    pts = []
    for i in range(2 * n):
        a = math.radians(rot + i * 180.0 / n - 90)
        rr = r_out if i % 2 == 0 else r_in
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return pts


# ============================================================================ projectile
def projectile_fire(st: Style, phase_deg: float = 0.0) -> Svg:
    """Fire Slime projectile: radial ember bloom (reads from any flight direction)."""
    r = RAMPS["fire"]
    svg = Svg(256, 256)
    lc = st.line or r["line"]
    cx = cy = 128.0
    ow, iw = st.outer, st.inner

    # soft outer glow
    g = svg.rad([(0, "#FFD36B", 0.62), (0.48, "#F7B55D", 0.34), (1.0, "#D96A3A", 0.0)])
    svg.add(circle(cx, cy, 118, g))

    # swirling flame petals (drawn behind the orb)
    if st.glow:
        fg = svg.lin([(0, "#FFE08A"), (0.45, r["light"]), (0.8, r["base"]), (1, r["shadow"])], 0.5, 0.0, 0.5, 1.0)
    else:
        fg = r["light"]
    n = 6
    for i in range(n):
        a = phase_deg + i * 360.0 / n
        hw = 23 if i % 2 == 0 else 18
        tip = 30 if i % 2 == 0 else 40
        d = _flame_d(128, tip, 132, hw, 16)
        inner_d = _flame_d(128 + 3, tip + 22, 128, hw * 0.44, 5)
        svg.add(group(path(d, fg) + path(inner_d, "#FFF3C4" if st.use_gradients else "#FFE9A6", extra='opacity="0.9"') +
                      path(d, "none", lc, ow * 0.8), transform=f"rotate({a:.1f} {cx} {cy})"))

    # orb body
    if st.use_gradients:
        bf = svg.rad([(0, "#FFF6D0"), (0.30, r["glow"]), (0.62, r["base"]), (0.9, r["shadow"]), (1.0, r["deep"])], cx=0.40, cy=0.34, r=0.72, fx=0.34, fy=0.28)
    else:
        bf = r["base"]
    svg.add(circle(cx, cy, 46, bf))
    # swirl band
    if st.use_gradients:
        svg.add(path("M 92,144 C 106,164 140,170 160,150", "none", r["glow"], 4.5, 'opacity="0.75"'))
        svg.add(path("M 164,112 C 152,94 128,90 110,102", "none", "#FFFBE6", 3.2, 'opacity="0.6"'))
    svg.add(circle(cx, cy, 46, "none", lc, ow))
    # inner core
    ic = svg.rad([(0, "#FFFDF2"), (0.5, "#FFF3C4"), (1.0, r["glow"], 0.0)]) if st.use_gradients else "#FFE9A6"
    svg.add(circle(cx - 2, cy - 2, 27, ic))
    svg.add(circle(cx - 2, cy - 2, 12, "#FFFDF2" if st.use_gradients else r["hi"]))
    # specular
    svg.add(ellipse(cx - 19, cy - 20, 9, 5.5, "#FFFFFF", extra='opacity="0.75" transform="rotate(-35 107 108)"'))
    if st.gold:
        for sx, sy, sr in ((60, 84, 7), (200, 92, 6), (196, 176, 5), (62, 176, 5.5)):
            svg.add(star4(sx, sy, sr, 0.3, 12, "#FFF6D0", lc, 1.6))
        svg.add(circle(cx, cy, 58, "none", "#F6D77A", 2.0, 'opacity="0.8" stroke-dasharray="3 9"'))
    return svg


# ============================================================================ impact VFX
def impact_fire(st: Style, frame: int = 1) -> Svg:
    """6-frame fire impact, 256x256, centre (128,128). Frame 1 is the hero/peak frame."""
    r = RAMPS["fire"]
    svg = Svg(256, 256)
    lc = st.line or r["line"]
    cx = cy = 128.0
    t = frame / 5.0
    e = 1 - (1 - t) ** 2          # ease-out
    fade = max(0.0, 1 - t) ** 1.15

    # flash glow
    if frame <= 3:
        gr = 104 - 44 * t
        g = svg.rad([(0, "#FFFBE6", 0.95 * fade + 0.05), (0.35, "#FFE08A", 0.75 * fade), (0.7, r["base"], 0.35 * fade), (1, r["base"], 0.0)])
        svg.add(circle(cx, cy, gr, g))

    # expanding ring with ink backing (readable on light path and dark slime)
    if frame <= 4:
        rr = 22 + 70 * e
        rw = max(2.0, 11 * (1 - t) + 1.5)
        svg.add(circle(cx, cy, rr, "none", "#3A1D18", rw + 5.0, f'opacity="{0.42 * (1 - t) + 0.08:.3f}"'))
        svg.add(circle(cx, cy, rr, "none", r["glow"], rw, f'opacity="{0.95 * fade + 0.05:.3f}"'))
        svg.add(circle(cx, cy, rr - rw * 0.18, "none", "#FFFBE6", rw * 0.38, f'opacity="{0.8 * fade:.3f}"'))

    # radial flame tongues
    n_t = 9 if st.detail >= 2 else 6
    if frame <= 4:
        for i in range(n_t):
            a = i * 360.0 / n_t + (17 if i % 2 else 0)
            dist = 16 + 46 * e if i % 2 == 0 else 12 + 34 * e
            size = (26 if i % 2 == 0 else 19) * (1 - 0.55 * t) * (0.75 + 0.25 * st.detail / 2)
            if size < 3:
                continue
            d = _flame_d(128 - dist, 128 - size, 130, size * 0.72, 0.0)
            # rotate so that "up" (tip toward smaller y) points outward: tip is at outer radius
            fill = r["light"] if i % 2 == 0 else r["base"]
            if st.use_gradients:
                fill = svg.lin([(0, "#FFF3C4"), (0.5, r["light"]), (1, r["base"])], 0.5, 0.0, 0.5, 1.0)
            tg = group(path(d, fill, lc, max(1.6, 3.6 * (1 - t))) + path(_flame_d(128 - dist - 2, 128 - size * 0.62, 129, size * 0.30, 0), "#FFFBE6", extra='opacity="0.8"'),
                       transform=f"rotate({a:.1f} 128 128)")
            svg.add(group(tg, extra=f'opacity="{min(1.0, 0.35 + fade * 1.4):.3f}"'))

    # central burst star (frames 0-2)
    if frame <= 2:
        sr = 46 + 22 * e
        svg.add(polygon(_star(cx, cy, sr, sr * 0.42, 8, 22.5), "#FFF6D0", lc, 4.0))
        svg.add(polygon(_star(cx, cy, sr * 0.62, sr * 0.26, 8, 0), "#FFE08A"))
        svg.add(circle(cx, cy, sr * 0.28, "#FFFFFF", extra='opacity="0.95"'))

    # embers: deterministic directions, ease-out flight
    rng_n = 12 if st.detail >= 2 else 8
    for i in range(rng_n):
        ang = math.radians(i * 360.0 / rng_n + 11 + (i * 37) % 13)
        speed = 0.55 + 0.45 * (((i * 53) % 17) / 16.0)
        dist = 20 + 78 * speed * (1 - (1 - t) ** 1.7)
        size = (5.2 if i % 2 == 0 else 3.8) * (1 - 0.62 * t)
        if size < 0.9 or frame >= 5:
            continue
        px, py = cx + dist * math.cos(ang), cy + dist * math.sin(ang) - 8 * t * t
        svg.add(circle(px + 1.2, py + 1.6, size + 2.2, "#3A1D18", extra=f'opacity="{0.35 * fade:.3f}"'))
        svg.add(circle(px, py, size, r["glow"] if i % 2 == 0 else r["light"], lc, 1.4, extra=f'opacity="{0.5 + 0.5 * fade:.3f}"'))
        svg.add(circle(px - size * 0.25, py - size * 0.25, size * 0.36, "#FFFBE6", extra=f'opacity="{0.7 * fade:.3f}"'))

    # smoke puffs drift up (frames 3-5)
    if frame >= 3:
        for i, (dx, dy, rad, op) in enumerate(((-16, -6, 20, 0.30), (14, -14, 24, 0.26), (2, -28, 28, 0.22), (-30, -22, 16, 0.18))):
            k = (frame - 3) / 2.0
            px, py = cx + dx * (1 + 0.4 * k), cy + dy * (1 + 0.7 * k) - 6 * k
            smoke = svg.rad([(0, "#7A6754", op * (0.6 + 0.4 * k)), (0.6, "#6B5A4A", op * 0.5), (1, "#5A4A3E", 0.0)])
            svg.add(circle(px, py, rad * (1 + 0.35 * k), smoke))
        if frame == 5:
            for sx, sy in ((-18, -14), (10, -24), (24, -4)):
                svg.add(circle(cx + sx, cy + sy, 2.0, r["glow"], extra='opacity="0.55"'))
    return svg


# ============================================================================ ability icon (medallion)
def _glyph(svg: Svg, e: dict, det: int) -> str:
    g = e["glyph"]
    cream = "#FFF6DC"
    accent = e["base"]
    shadow = "#3A1D18"
    if g == "flame":
        outer = _flame_d(128, 66, 188, 50, 0)
        inner = _flame_d(128, 112, 178, 23, 0)
        return (path(outer, shadow, extra='opacity="0.5" transform="translate(0 4)"') +
                path(outer, svg.lin([(0, "#FFFDF0"), (0.45, "#FFE9A6"), (1, "#F7B55D")], 0.5, 0.0, 0.5, 1.0), "#3A1D18", 6.0) +
                path(inner, svg.lin([(0, "#F58A3C"), (1, "#B84A2A")], 0.5, 0.0, 0.5, 1.0), "#3A1D18", 3.4))
    if g == "star":
        return (polygon(_star(128, 128, 54, 17, 4, 0), shadow, extra='opacity="0.5" transform="translate(0 4)"') +
                polygon(_star(128, 128, 54, 17, 4, 0), cream, "#3A1D18", 5.5) +
                polygon(_star(128, 128, 26, 9, 4, 45), accent, "#3A1D18", 3.0))
    if g == "bolt":
        pts = [(144, 68), (92, 132), (122, 132), (106, 190), (168, 116), (136, 116), (152, 68)]
        return (polygon([(x + 2, y + 4) for x, y in pts], shadow, extra='opacity="0.5"') + polygon(pts, cream, "#3A1D18", 5.5) +
                polyline([(128, 92), (118, 124), (128, 146), (122, 166)], accent, 5.0))
    if g == "burst":
        return (polygon(_star(128, 128, 56, 24, 10, 0), shadow, extra='opacity="0.5" transform="translate(0 4)"') +
                polygon(_star(128, 128, 56, 24, 10, 0), cream, "#3A1D18", 5.5) +
                polygon(_star(128, 128, 27, 12, 10, 18), accent, "#3A1D18", 2.6) + circle(128, 128, 8, "#FFFDF0"))
    if g == "heart":
        d = "M 128,186 C 76,152 62,116 82,92 C 98,74 122,82 128,102 C 134,82 158,74 174,92 C 194,116 180,152 128,186 Z"
        d2 = "M 128,164 C 98,144 90,122 102,108 C 111,98 123,104 128,116 C 133,104 145,98 154,108 C 166,122 158,144 128,164 Z"
        return (path(d, shadow, extra='opacity="0.5" transform="translate(0 4)"') + path(d, cream, "#3A1D18", 5.5) + path(d2, accent))
    if g == "gem":
        hexa = [(128, 72), (178, 102), (178, 154), (128, 186), (78, 154), (78, 102)]
        return (polygon([(x, y + 4) for x, y in hexa], shadow, extra='opacity="0.5"') + polygon(hexa, cream, "#3A1D18", 5.5) +
                polygon([(128, 92), (160, 112), (160, 148), (128, 166), (96, 148), (96, 112)], accent, "#3A1D18", 3.0) +
                polyline([(96, 112), (128, 128), (160, 112)], "#3A1D18", 2.6) + polyline([(128, 128), (128, 166)], "#3A1D18", 2.6) +
                polygon([(128, 100), (143, 115), (128, 138), (113, 115)], "#FFF6DC", extra='opacity="0.8"'))
    # rings (pure resonance)
    return (circle(128, 132, 46, "none", shadow, 14, 'opacity="0.5"') + circle(128, 128, 46, "none", cream, 9, 'stroke="#3A1D18"')
            if False else
            circle(128, 128, 48, "none", "#3A1D18", 16) + circle(128, 128, 48, "none", cream, 8) +
            circle(128, 128, 25, "none", "#3A1D18", 12) + circle(128, 128, 25, "none", accent, 5.5) +
            polygon(_star(128, 128, 13, 5, 4, 0), cream, "#3A1D18", 2.4))


# Badge geometry (LK-ART-01.1: compact medallion; displayed at 24-32 px near the unit's base).
# Before: rim 100 / colour ring 92 / inner disc 74 / glyph 0.86 (visible diameter 200 of 256 = 78 %).
BADGE_R_RIM = 92.0
BADGE_R_RING = 86.0
BADGE_R_DISC = 73.0
BADGE_GLYPH_SCALE = 0.90


def effect_badge(st: Style, effect: str) -> Svg:
    """Compact circular medallion: ring in effect colour + cream glyph on dark disc. 256x256, centre (128,128).

    LK-ART-01.1: thinner rim, smaller footprint inside the canvas (visible diameter 184 px = 72 % of the
    canvas vs 78 % before) and a larger glyph share so the symbol survives at 24-32 px on the field.
    """
    e = EFFECTS[effect]
    svg = Svg(256, 256)
    cx = cy = 128.0
    # drop shadow
    svg.add(circle(cx, cy + 4, BADGE_R_RIM, svg.rad([(0, "#120D0A", 0.46), (0.7, "#120D0A", 0.26), (1, "#120D0A", 0.0)])))
    # outer ink rim + colour ring
    svg.add(circle(cx, cy, BADGE_R_RIM, "#2E241C"))
    ring_g = svg.rad([(0, e["light"]), (0.45, e["base"]), (0.85, e["deep"]), (1, e["dark"])], cx=0.36, cy=0.30, r=0.8)
    svg.add(circle(cx, cy, BADGE_R_RING, ring_g))
    # rivets on the ring
    for i in range(8):
        a = math.radians(i * 45 + 22.5)
        svg.add(circle(cx + 78.5 * math.cos(a), cy + 78.5 * math.sin(a), 2.5, e["light"], "#2E241C", 1.1))
    if st.gold:
        svg.add(circle(cx, cy, 89.5, "none", "#FFF3C4", 1.4, 'opacity="0.8"'))
    # inner disc
    inner_g = svg.rad([(0, "#41342A"), (0.6, "#2F251D"), (1, "#1F1712")], cx=0.5, cy=0.42, r=0.62)
    svg.add(circle(cx, cy, BADGE_R_DISC, inner_g))
    svg.add(circle(cx, cy, BADGE_R_DISC, "none", "#2E241C", 3.2))
    svg.add(circle(cx, cy, 68.5, "none", e["base"], 1.5, 'opacity="0.55"'))
    # glyph (scaled to fit the inner disc)
    svg.add(group(_glyph(svg, e, st.detail), transform=f"translate(128 128) scale({BADGE_GLYPH_SCALE}) translate(-128 -128)"))
    return svg


def ability_icon(st: Style, effect: str = "ignite") -> Svg:
    """Ability icon: big medallion (same language as badges) with effect-coloured field."""
    e = EFFECTS[effect]
    svg = Svg(256, 256)
    cx = cy = 128.0
    svg.add(circle(cx, cy + 6, 108, svg.rad([(0, "#120D0A", 0.5), (0.72, "#120D0A", 0.28), (1, "#120D0A", 0.0)])))
    # wood/ink outer rim + gilded inner rim
    svg.add(circle(cx, cy, 106, "#2E241C"))
    rim = svg.lin([(0, "#8A5A2C"), (0.5, "#5B4631"), (1, "#33291F")], 0.1, 0.0, 0.9, 1.0)
    svg.add(circle(cx, cy, 98, rim))
    gold = svg.lin([(0, "#FFF3C4"), (0.45, "#F6D77A"), (0.8, "#D29A3A"), (1, "#9A6A2A")], 0.0, 0.0, 1.0, 1.0)
    svg.add(circle(cx, cy, 88, gold))
    svg.add(circle(cx, cy, 82, "#2E241C"))
    for i in range(12):
        a = math.radians(i * 30 + 15)
        svg.add(circle(cx + 93 * math.cos(a), cy + 93 * math.sin(a), 2.6, "#FFF3C4", "#2E241C", 1.1))
    # coloured field
    field = svg.rad([(0, "#FFF4C8"), (0.26, e["light"]), (0.52, e["base"]), (0.80, e["deep"]), (1, e["dark"])], cx=0.40, cy=0.34, r=0.82, fx=0.34, fy=0.28)
    svg.add(circle(cx, cy, 80, field))
    svg.add(circle(cx, cy, 80, "none", "#2E241C", 4.0))
    # radial rays behind the glyph
    if st.detail >= 2:
        for i in range(12):
            a = math.radians(i * 30)
            x1_, y1_ = cx + 34 * math.cos(a), cy + 34 * math.sin(a)
            x2_, y2_ = cx + 74 * math.cos(a), cy + 74 * math.sin(a)
            svg.add(f'<line x1="{x1_:.1f}" y1="{y1_:.1f}" x2="{x2_:.1f}" y2="{y2_:.1f}" stroke="{e["light"]}" stroke-width="{3.2 if i % 2 == 0 else 2.0}" stroke-linecap="round" opacity="0.42"/>')
        svg.add(circle(cx, cy, 64, "none", "#FFF6DC", 1.8, 'stroke-dasharray="2 8" opacity="0.7"'))
    # glyph with dark outline for separation on bright field
    glyph = _glyph(svg, e, st.detail)
    # draw a dark soft silhouette underneath, then the normal glyph
    svg.add(group(glyph, transform="translate(128 130) scale(0.80) translate(-128 -128) translate(0 4)", extra='opacity="0.35"'))
    svg.add(group(glyph, transform="translate(128 128) scale(0.80) translate(-128 -128)"))
    if st.gold:
        for sx, sy, sr in ((54, 66, 8), (204, 78, 6.5), (198, 186, 5.5)):
            svg.add(star4(sx, sy, sr, 0.3, 12, "#FFF6DC", "#2E241C", 1.6))
    return svg


# ============================================================================ synergy ground rings & activation
RING_C = (128.0, 216.0)                      # centre of the perspective ground ring (canvas px)
RING_RADII = [(102.0, 27.0), (66.0, 17.0)]   # outer, inner (rx, ry); same 3.85:1 perspective, 2 px above the pivot y=218
                                             # LK-ART-01.1: inner ring 79x20.5 -> 66x17 so the two rings stay separate at the front
                                             # (at 79x20.5 the inner ring and its dots collided with the outer ring under the foot)
ACTIVATE_FRAMES = 6                          # transient activation pulse: 6 x 60 ms = 360 ms, one-shot


def ring_overlay(st: Style, layers) -> Svg:
    """Perspective ground ring(s) under a linked slime. layers = [(effect, pattern)], outer first.

    LK-ART-01.1: the ring under the slime is the primary synergy indicator. There is no dormant
    socket: a unit without an active link gets no synergy ring at all. Everything here lives in
    the lower half of the canvas (centre y=216); nothing is drawn above the unit.
    """
    svg = Svg(256, 256)
    cx, cy = RING_C
    for i, (eff, _pat) in enumerate(layers[:2]):
        rx, ry = RING_RADII[i]
        e = EFFECTS[eff]
        pat = _pat if _pat else e["pattern"]
        # coloured glow wash
        gw = svg.rad([(0, e["base"], 0.0), (0.62, e["base"], 0.0), (0.82, e["base"], 0.30), (0.94, e["light"], 0.40), (1, e["base"], 0.0)])
        svg.add(ellipse(cx, cy, rx + 10, ry + 8, gw))
        # ink backing for readability on light sand
        svg.add(ellipse(cx, cy, rx, ry, "none", "#1C140F", 12.0 if i == 0 else 9.0, 'opacity="0.55"'))
        if pat in ("solid", "chevron"):
            svg.add(ellipse(cx, cy, rx, ry, "none", e["base"], 7.0))
            svg.add(ellipse(cx, cy, rx, ry, "none", e["light"], 2.4, 'opacity="0.9" stroke-dasharray="46 30"'))
            # arrowheads on the ground ring; outer ring: bottom-centre + upper sides (clear of the base badges)
            for k in range(3):
                a = math.radians(k * 120 + (90 if i == 0 else 150))
                px, py = cx + rx * math.cos(a), cy + ry * math.sin(a)
                tx, ty = -rx * math.sin(a), ry * math.cos(a)
                L = math.hypot(tx, ty)
                tx, ty = tx / L, ty / L
                nx, ny = -ty, tx
                pts = [(px + tx * 12, py + ty * 12), (px - tx * 6 + nx * 7, py - ty * 6 + ny * 7), (px - tx * 6 - nx * 7, py - ty * 6 - ny * 7)]
                svg.add(polygon(pts, e["light"], "#1C140F", 2.2))
        elif pat == "dot":
            svg.add(ellipse(cx, cy, rx, ry, "none", e["base"], 2.6, 'opacity="0.55"'))
            for k in range(12):
                a = math.radians(k * 30 + 15)
                px, py = cx + rx * math.cos(a), cy + ry * math.sin(a)
                rad = 8.2 if i == 0 else 5.4
                svg.add(circle(px, py, rad + 2.2, "#1C140F", extra='opacity="0.55"'))
                svg.add(circle(px, py, rad, e["base"]))
                svg.add(circle(px - rad * 0.28, py - rad * 0.3, rad * 0.36, e["light"]))
            svg.add(ellipse(cx, cy, rx, ry, "none", e["base"], 2.2, 'opacity="0.7"'))
        else:
            svg.add(ellipse(cx, cy, rx, ry, "none", e["base"], 6.0, 'stroke-dasharray="8 12" stroke-linecap="round"'))
    return svg


def activate_overlay(st: Style, effects, frame: int = 0, frames: int = ACTIVATE_FRAMES) -> Svg:
    """Transient synergy activation pulse at the ground ring (one-shot, frames 0..frames-1).

    Replaces the retired persistent upper arcs (LK-ART-01.1): a short burst that starts at the
    ground ring, expands a few pixels beyond it, throws a handful of sparks up from the base and
    fades out. After it finishes only the steady ground ring remains. `effects` is a list of
    1-2 effect keys, outer ring first (combined = two layers). The content stays at the base:
    nothing is drawn in the upper half of the canvas (y < 128).
    """
    svg = Svg(256, 256)
    cx, cy = RING_C
    t = frame / float(frames - 1)
    e = 1.0 - (1.0 - t) ** 2                  # ease-out expansion
    live = [eff for eff in effects[:2]]
    prim = EFFECTS[live[0]]

    # brief flash on the turf under the ring (first frames only)
    if frame <= 2:
        fl = 0.50 * (1.0 - t) ** 1.6 + 0.04
        g = svg.rad([(0, prim["light"], fl), (0.55, prim["base"], fl * 0.55), (1, prim["base"], 0.0)])
        svg.add(ellipse(cx, cy, 113, 31, g))

    # expanding pulses: one per effect layer, following the steady ring's pattern language
    for i, eff in enumerate(live):
        ex = EFFECTS[eff]
        rx0, ry0 = RING_RADII[i]
        grow = (18.0 - 5.0 * i) * e
        rx, ry = rx0 + grow, ry0 + grow * (ry0 / rx0)
        w = max(1.6, (7.0 - 1.6 * i) * (1.0 - 0.78 * t))     # stroke thins while expanding
        op = max(0.06, (1.0 - t) ** 0.9)                      # faint residue on the last frame
        pat = ex["pattern"]
        svg.add(ellipse(cx, cy, rx, ry, "none", "#1C140F", w + 4.5, f'opacity="{0.50 * op:.3f}"'))
        if pat in ("solid", "chevron"):
            svg.add(ellipse(cx, cy, rx, ry, "none", ex["base"], w, f'opacity="{op:.3f}"'))
            svg.add(ellipse(cx, cy, rx, ry, "none", ex["light"], max(1.2, w * 0.34),
                            f'opacity="{0.9 * op:.3f}" stroke-dasharray="46 30"'))
            if t < 0.75:
                for n in range(3):
                    a = math.radians(n * 120 + (20 if i == 0 else 60) + 40 * t)
                    px, py = cx + rx * math.cos(a), cy + ry * math.sin(a)
                    tx, ty = -rx * math.sin(a), ry * math.cos(a)
                    L = math.hypot(tx, ty)
                    tx, ty = tx / L, ty / L
                    nx, ny = -ty, tx
                    s = 0.85 + 0.25 * e
                    pts = [(px + tx * 12 * s, py + ty * 12 * s),
                           (px - tx * 6 * s + nx * 7 * s, py - ty * 6 * s + ny * 7 * s),
                           (px - tx * 6 * s - nx * 7 * s, py - ty * 6 * s - ny * 7 * s)]
                    svg.add(polygon(pts, ex["light"], "#1C140F", 2.0, extra=f'opacity="{op:.3f}"'))
        elif pat == "dot":
            n = 12 if i == 0 else 10
            for k in range(n):
                a = math.radians(k * 360.0 / n + 15 + 30 * t)
                px, py = cx + rx * math.cos(a), cy + ry * math.sin(a)
                rad = (8.2 - 3.6 * t) * (1.0 if i == 0 else 0.85)
                svg.add(circle(px, py, rad + 2.0, "#1C140F", extra=f'opacity="{0.50 * op:.3f}"'))
                svg.add(circle(px, py, rad, ex["base"], extra=f'opacity="{op:.3f}"'))
                svg.add(circle(px - rad * 0.28, py - rad * 0.3, rad * 0.36, ex["light"], extra=f'opacity="{0.9 * op:.3f}"'))
            svg.add(ellipse(cx, cy, rx, ry, "none", ex["base"], 2.2, f'opacity="{0.6 * op:.3f}"'))
        else:
            svg.add(ellipse(cx, cy, rx, ry, "none", ex["base"], w, f'opacity="{op:.3f}" stroke-dasharray="8 12" stroke-linecap="round"'))

    # a handful of sparks thrown up from the base ring; gone before the last frame
    if frame < frames - 1:
        f1 = max(0.0, 1.0 - (t + 0.14) / 0.86) ** 1.1
        for j in range(12):
            a = math.radians(j * 30 + 8 + (j * 17) % 11)
            sp = 0.5 + 0.5 * (((j * 29) % 13) / 12.0)
            px = cx + 100.0 * math.cos(a) * (1.0 + 0.12 * e)
            py = cy + 26.5 * math.sin(a) - (6.0 + 26.0 * sp) * (1.0 - (1.0 - t) ** 1.6)
            ex = EFFECTS[live[j % len(live)]]
            size = (5.2 if j % 3 == 0 else 3.6) * (1.0 - 0.5 * t)
            op = min(1.0, 0.35 + f1)
            svg.add(circle(px + 1.0, py + 1.4, size + 1.8, "#1C140F", extra=f'opacity="{0.30 * f1:.3f}"'))
            if j % 3 == 0:
                svg.add(star4(px, py, size + 1.6, 0.34, 0, ex["light"], "#1C140F", 1.4, extra=f'opacity="{op:.3f}"'))
            else:
                svg.add(circle(px, py, size, ex["light"] if j % 2 else ex["base"], "#1C140F", 1.3, extra=f'opacity="{op:.3f}"'))
    return svg


# ============================================================================ heart
def heart_kingdom(st: Style) -> Svg:
    """Kingdom Heart in storybook style, 256x256, centre (128,128), reads at ~40 px."""
    r = RAMPS["fire"]
    svg = Svg(256, 256)
    lc = "#2E241C"
    d = "M 128,212 C 62,168 38,128 46,92 C 54,58 96,46 128,82 C 160,46 202,58 210,92 C 218,128 194,168 128,212 Z"
    svg.add(ellipse(128, 226, 84, 12, svg.rad([(0, "#120D0A", 0.42), (1, "#120D0A", 0.0)])))
    fill = svg.rad([(0, "#FFC2B4"), (0.32, "#E88C86"), (0.66, T["CORE"]), (0.9, "#A9504F"), (1, "#7E3A3E")], cx=0.38, cy=0.30, r=0.86, fx=0.32, fy=0.24) if st.use_gradients else T["CORE"]
    svg.add(path(d, fill))
    svg.add(path(d, "none", lc, st.outer + 1.0))
    svg.add(path("M 128,94 C 134,118 148,132 152,150", "none", r["glow"], 5.0, 'opacity="0.85"'))
    svg.add(path("M 152,150 C 154,160 142,168 130,172", "none", r["glow"], 4.0, 'opacity="0.7"'))
    svg.add(star4(128, 132, 20, 0.36, 0, "#FFF6D0", lc, 2.6))
    svg.add(ellipse(86, 96, 11, 22, "#FFF3E0", extra='opacity="0.62" transform="rotate(-38 86 96)"'))
    # little crown
    crown = [(88, 66), (96, 44), (112, 58), (128, 36), (144, 58), (160, 44), (168, 66), (128, 76)]
    gold = svg.lin([(0, "#FFF3C4"), (0.45, "#F0CB62"), (1, "#C9922E")], 0.0, 0.0, 0.0, 1.0) if st.use_gradients else T["GOLD"]
    svg.add(polygon(crown, gold, lc, 5.0))
    svg.add(circle(128, 56, 4.2, "#D96A3A", lc, 1.6))
    svg.add(circle(96, 58, 3.2, "#D96A3A", lc, 1.4)); svg.add(circle(160, 58, 3.2, "#D96A3A", lc, 1.4))
    if st.gold:
        svg.add(star4(60, 150, 7, 0.3, 12, "#FFF6D0", lc, 1.6)); svg.add(star4(202, 140, 6, 0.3, 12, "#FFF6D0", lc, 1.5))
    return svg
