"""Characters of the LK-ART-01 reference set, on the agreed 256x256 canvas.

Shared contract (docs/ART_BIBLE.md):
  * canvas 256x256, transparent, pivot / ground contact at (128, 218);
  * key light from upper-left, soft cool rim from lower-right, contact shadow
    ellipse at y=218,5;
  * Fire Slime (defender), ORDINARY enemy slime ("Thornling"), Nature Flower.

Each generator returns a complete Svg. Variant parameters come from style.py.
"""
from __future__ import annotations

import math
from dataclasses import dataclass

from .palette import RAMPS
from .style import Style
from .svgkit import Svg, circle, ellipse, group, path, polygon, polyline, rect, star4


# ============================================================================ shared helpers
def _body_fill(svg: Svg, st: Style, r):
    if not st.use_gradients:
        return r["base"]
    return svg.rad([(0, r["light"]), (0.28, r["mid"]), (0.60, r["base"]), (0.86, r["shadow"]), (1.0, r["dark"])],
                   cx=0.42, cy=0.30, r=0.90, fx=0.30, fy=0.20)


def _flame_fill(svg: Svg, st: Style, r):
    if not st.use_gradients:
        return r["light"]
    return svg.lin([(0, r["hi"]), (0.26, r["light"]), (0.58, r["base"]), (0.88, r["shadow"]), (1.0, r["deep"])],
                   0.5, 0.0, 0.5, 1.0)


def _inner_flame_fill(svg: Svg, st: Style, r):
    if not st.use_gradients:
        return r["hi"]
    return svg.lin([(0, "#FFFBE6"), (0.45, r["glow"]), (1.0, r["light"])], 0.5, 0.0, 0.5, 1.0)


def _shadow(svg: Svg, st: Style, rx=58.0, ry=9.5, cy=218.5):
    if st.use_gradients:
        sh = svg.rad([(0, "#120D0A", 0.46), (0.55, "#120D0A", 0.30), (1.0, "#120D0A", 0.0)])
        return ellipse(128, cy, rx, ry, sh)
    return ellipse(128, cy, rx * 0.94, ry * 0.86, "#2E241C", extra='opacity="0.24"')


def _flame_d(cx, tip, base, hw, lean=0.0):
    H = base - tip
    tx = cx + lean
    return (
        f"M {tx:.1f},{tip:.1f} "
        f"C {tx + 0.44 * hw:.1f},{tip + 0.25 * H:.1f} {cx + hw:.1f},{tip + 0.50 * H:.1f} {cx + hw:.1f},{tip + 0.76 * H:.1f} "
        f"C {cx + hw:.1f},{tip + 0.95 * H:.1f} {cx + 0.55 * hw:.1f},{base:.1f} {cx:.1f},{base:.1f} "
        f"C {cx - 0.55 * hw:.1f},{base:.1f} {cx - hw:.1f},{tip + 0.95 * H:.1f} {cx - hw:.1f},{tip + 0.76 * H:.1f} "
        f"C {cx - hw:.1f},{tip + 0.50 * H:.1f} {tx - 0.44 * hw:.1f},{tip + 0.25 * H:.1f} {tx:.1f},{tip:.1f} Z"
    )


def _flame(svg: Svg, st: Style, r, cx, tip, base, hw, lean=0.0, inner=True, outline=True, glow=1.0):
    out = ""
    fo = _flame_fill(svg, st, r)
    if st.glow and st.use_gradients and glow > 0:
        # soft emissive halo (no filter: radial gradient ellipse behind the tongue)
        g = svg.rad([(0, r["glow"], min(1.0, 0.55 * glow)), (0.6, r["glow"], min(1.0, 0.20 * glow)), (1, r["glow"], 0.0)])
        mid = (tip + base) / 2
        out += ellipse(cx, mid, hw * 1.75, (base - tip) * 0.62, g)
    out += path(_flame_d(cx, tip, base, hw, lean), fo)
    if inner:
        ih = (base - (tip + 0.30 * (base - tip)))
        out += path(_flame_d(cx + lean * 0.18, tip + 0.30 * (base - tip), base - 0.04 * ih, hw * 0.46, lean * 0.22),
                    _inner_flame_fill(svg, st, r))
        # bright core
        out += ellipse(cx + lean * 0.1, base - 0.30 * ih, hw * 0.20, ih * 0.24, "#FFFDF0", extra='opacity="0.85"')
    if outline:
        lc = st.line or r["line"]
        out += path(_flame_d(cx, tip, base, hw, lean), "none", lc, st.outer * 0.86)
    return out


# ============================================================================ FIRE SLIME
BODY_D = {
    1: "M 72,204 C 62,170 86,126 128,112 C 170,126 194,170 184,204 C 180,217 76,217 72,204 Z",
    2: "M 66,204 C 56,166 82,122 128,106 C 174,122 200,166 190,204 C 186,218 70,218 66,204 Z",
    3: "M 62,202 C 52,162 80,118 128,100 C 176,118 204,162 194,202 C 190,218 66,218 62,202 Z",
}


@dataclass
class Pose:
    sx: float = 1.0
    sy: float = 1.0
    sway: float = 0.0
    blink: float = 0.0
    narrow: float = 0.0
    mouth: int | None = None
    charge: float = 0.0
    burst: float = 0.0
    glow: float = 1.0
    attack_fx: bool = False


def slime_fire(st: Style, tier: int = 1, pose: Pose | None = None) -> Svg:
    """Defender: Fire Slime (FIRE_SLIME), battle level 1..3."""
    p = pose or Pose()
    r = RAMPS["fire"]
    svg = Svg(256, 256)
    body = BODY_D[tier]
    lc = st.line or r["line"]
    ow, iw = st.outer, st.inner
    det = st.detail

    svg.add(_shadow(svg, st, rx=56 + (tier - 1) * 4))

    inner_parts = []
    # --- halo behind the crown (tier 3, gouache/illuminated)
    if tier == 3:
        if st.use_gradients:
            gold_g = svg.lin([(0, "#FFF6D0"), (0.45, "#F6D77A"), (1.0, "#D29A3A")], 0.0, 0.0, 1.0, 1.0)
            inner_parts.append(group(ellipse(128, 86, 64, 16, "none", lc, ow * 1.55) + ellipse(128, 86, 64, 16, "none", gold_g, ow * 0.95),
                                     transform="rotate(-7 128 86)"))
            inner_parts.append(star4(66, 80, 6.5, 0.30, 12, "#FFF6D0", lc, 2.0))
            inner_parts.append(star4(192, 92, 5.5, 0.30, 12, "#FFF6D0", lc, 2.0))
        else:
            inner_parts.append(group(ellipse(128, 86, 64, 16, "none", "#2E241C", ow * 1.3) + ellipse(128, 86, 64, 16, "none", "#F7B55D", ow * 0.7),
                                     transform="rotate(-7 128 86)"))

    # --- crest flames (drawn behind the body, bases hidden by the dome)
    shrink = p.charge * 14.0
    grow = p.burst * 12.0
    wide = p.burst * 9.0
    if tier == 1:
        inner_parts.append(_flame(svg, st, r, 128, 56 + shrink - grow, 132, 27 + wide, p.sway * 7, glow=p.glow))
    elif tier == 2:
        inner_parts.append(_flame(svg, st, r, 98, 70 + shrink * 0.6 - grow * 0.6, 128, 17 + wide * 0.5, p.sway * 5 - 5, glow=p.glow))
        inner_parts.append(_flame(svg, st, r, 158, 70 + shrink * 0.6 - grow * 0.6, 128, 17 + wide * 0.5, p.sway * 5 + 5, glow=p.glow))
        inner_parts.append(_flame(svg, st, r, 128, 40 + shrink - grow, 132, 29 + wide, p.sway * 7, glow=p.glow))
    else:
        inner_parts.append(_flame(svg, st, r, 82, 66 + shrink * 0.5 - grow * 0.5, 126, 15 + wide * 0.4, p.sway * 4 - 7, glow=p.glow))
        inner_parts.append(_flame(svg, st, r, 174, 66 + shrink * 0.5 - grow * 0.5, 126, 15 + wide * 0.4, p.sway * 4 + 7, glow=p.glow))
        inner_parts.append(_flame(svg, st, r, 104, 46 + shrink * 0.7 - grow * 0.7, 128, 21 + wide * 0.6, p.sway * 6 - 4, glow=p.glow))
        inner_parts.append(_flame(svg, st, r, 152, 46 + shrink * 0.7 - grow * 0.7, 128, 21 + wide * 0.6, p.sway * 6 + 4, glow=p.glow))
        inner_parts.append(_flame(svg, st, r, 128, 26 + shrink - grow, 132, 30 + wide, p.sway * 7, glow=p.glow))

    if p.attack_fx and p.burst > 0.25:
        # release tongues flying outward behind the body
        b = p.burst
        inner_parts.append(_flame(svg, st, r, 74, 100 - 16 * b, 138, 14 + 8 * b, -16 * b, inner=False, glow=1.2 * b))
        inner_parts.append(_flame(svg, st, r, 182, 100 - 16 * b, 138, 14 + 8 * b, 16 * b, inner=False, glow=1.2 * b))
        inner_parts.append(_flame(svg, st, r, 60, 150 - 8 * b, 190, 10 + 5 * b, -12 * b, inner=False, glow=1.0 * b))
        inner_parts.append(_flame(svg, st, r, 196, 150 - 8 * b, 190, 10 + 5 * b, 12 * b, inner=False, glow=1.0 * b))

    # --- body
    inner_parts.append(path(body, _body_fill(svg, st, r)))
    clip = svg.clip(path(body, "#000"))
    inner = []

    # form shadow (lower right crescent)
    if st.use_gradients:
        inner.append(path("M 196,208 C 186,176 162,148 130,128 C 158,152 176,180 170,218 L 196,218 Z", r["shadow"], extra='opacity="0.50"'))
        inner.append(path("M 192,210 C 186,192 176,176 164,164 C 176,182 182,198 182,218 L 192,218 Z", r["deep"], extra='opacity="0.38"'))
    else:
        inner.append(path("M 190,212 C 182,180 162,150 134,128 C 158,152 172,182 170,218 L 196,218 Z", r["shadow"], extra='opacity="0.85"'))

    # belly / molten under-glow
    if tier >= 2:
        g = svg.rad([(0, "#FFF3C4", 0.95), (0.38, r["glow"], 0.80), (0.75, r["base"], 0.35), (1, r["base"], 0.0)])
        inner.append(ellipse(128, 190 + (tier - 2) * 4, 38 + (tier - 2) * 4, 22, g))
    else:
        g = svg.rad([(0, "#FFE9A6", 0.80 if st.glow else 0.55), (0.55, r["light"], 0.42 if st.glow else 0.35), (1, r["base"], 0.0)])
        inner.append(ellipse(128, 196, 32, 15, g))

    # tier-specific material / ornament
    if tier == 2:
        # cinder mantle: cooled magma band around the base with ember seam
        band = "M 54,190 C 76,182 96,192 118,188 C 142,184 160,190 178,184 C 186,182 194,184 202,188 L 202,222 L 54,222 Z"
        if st.use_gradients:
            bf = svg.lin([(0, r["dark"]), (0.55, r["shadow"]), (1.0, r["deep"])], 0.0, 0.0, 0.0, 1.0)
        else:
            bf = r["shadow"]
        inner.append(path(band, bf))
        inner.append(path("M 54,190 C 76,182 96,192 118,188 C 142,184 160,190 178,184 C 186,182 194,184 202,188", "none", r["glow"], 2.6 if det >= 2 else 2.0))
        for sx in (94, 128, 162):
            inner.append(polygon([(sx, 196), (sx + 5, 202), (sx, 208), (sx - 5, 202)], r["glow"], lc, 1.6))
        # lava cracks (glowing veins)
        for seg in ([(104, 142), (96, 151), (102, 159), (94, 168)], [(152, 144), (159, 151), (154, 159)]):
            inner.append(polyline(seg, r["base"], 5.2, 'opacity="0.75"'))
            inner.append(polyline(seg, r["glow"], 2.8))
            inner.append(polyline(seg, "#FFFBE6", 1.1, 'opacity="0.9"'))
    elif tier == 3:
        # obsidian shoulder mantle plates
        for sgn, dplate in ((1, "M 52,186 C 66,166 86,158 106,160 C 100,172 96,186 98,206 L 52,212 Z"),
                            (-1, "M 204,186 C 190,166 170,158 150,160 C 156,172 160,186 158,206 L 204,212 Z")):
            if st.use_gradients:
                pf = svg.lin([(0, "#7A3028"), (0.5, "#5A2420"), (1.0, "#38161A")], 0.0, 0.0, 0.6, 1.0)
            else:
                pf = "#5A2420"
            inner.append(path(dplate, pf))
            inner.append(path(dplate, "none", r["glow"], 2.6))
            for rx_, ry_ in ((80, 176), (90, 192), (172, 176), (162, 192)):
                inner.append(circle(rx_ if sgn == 1 else 256 - rx_, ry_, 2.6, r["glow"], lc, 1.2))
        # molten core orb + radiating veins
        cg = svg.rad([(0, "#FFFCEB", 1.0), (0.35, "#FFE08A", 0.98), (0.72, r["base"], 0.75), (1.0, r["base"], 0.0)])
        inner.append(ellipse(128, 192, 30, 22, cg))
        inner.append(circle(128, 192, 13, "none", "#FFF6D0", 2.0, 'opacity="0.85"'))
        veins = ([((128, 178), (120, 168), (126, 160), (116, 152)), ((128, 178), (138, 168), (132, 160), (142, 151)),
                  ((140, 194), (152, 190), (158, 180)), ((116, 194), (104, 190), (98, 180)), ((128, 206), (128, 197))]
                 if det >= 2 else [((128, 180), (120, 166)), ((136, 190), (152, 182))])
        for seg in veins:
            inner.append(polyline(seg, r["base"], 5.0, 'opacity="0.65"'))
            inner.append(polyline(seg, r["glow"], 2.8))
            inner.append(polyline(seg, "#FFFBE6", 1.1, 'opacity="0.92"'))
        # ornate ember belt
        inner.append(path("M 54,208 C 80,202 104,212 128,207 C 152,202 176,212 202,206 L 202,224 L 54,224 Z", "#4E1F1C"))
        inner.append(path("M 54,208 C 80,202 104,212 128,207 C 152,202 176,212 202,206", "none", r["glow"], 2.6))
        for sx in (84, 106, 128, 150, 172):
            inner.append(polygon([(sx, 211), (sx + 4.2, 215.5), (sx, 220), (sx - 4.2, 215.5)], r["glow"], lc, 1.3))

    # warm bounce light at bottom edge
    if st.use_gradients:
        bl = svg.rad([(0, r["light"], 0.50), (1, r["light"], 0.0)])
        inner.append(ellipse(128, 218, 62, 12, bl))

    # auxiliary shapes for variant C: stipple + wash + gold
    if st.gold:
        # stippled shadow along lower-right
        for i in range(16):
            t = i / 15.0
            ang = math.radians(18 + t * 58)
            rr = 52 - (t * 6)
            inner.append(circle(128 + rr * math.cos(ang), 162 + rr * 0.78 * math.sin(ang), 1.5, r["deep"], extra='opacity="0.55"'))

    inner_parts.append(group("".join(inner), extra=f'clip-path="{clip}"'))

    # ink contour on top of fills
    inner_parts.append(path(body, "none", lc, ow))

    # variant C: inner gold contour following the upper-left dome
    if st.gold:
        gold_g = svg.lin([(0, "#FFF6D0"), (0.5, "#F6D77A"), (1.0, "#D29A3A")], 0.0, 0.0, 1.0, 1.0)
        if tier == 1:
            arc = "M 86,170 C 90,144 104,126 126,118"
        elif tier == 2:
            arc = "M 82,168 C 86,140 102,122 126,113"
        else:
            arc = "M 78,166 C 82,136 100,116 126,107"
        inner_parts.append(path(arc, "none", "#FFF6D0", 3.4, 'opacity="0.55"'))
        inner_parts.append(path(arc, "none", gold_g, 1.9, 'opacity="0.95"'))
    # specular blooms (top-left key light)
    if st.use_gradients:
        inner_parts.append(ellipse(98, 142, 8.5, 21, "#FFF6DC", extra='opacity="0.72" transform="rotate(-32 98 142)"'))
        inner_parts.append(ellipse(92, 166, 3.6, 6.5, "#FFF6DC", extra='opacity="0.62" transform="rotate(-20 92 166)"'))
        inner_parts.append(circle(110, 127, 3.4, "#FFFBE6", extra='opacity="0.85"'))
        # cool rim light, lower-right
        inner_parts.append(path("M 178,190 C 172,200 160,208 148,212", "none", "#BFE3E6", 3.2, 'opacity="0.55"'))
    else:
        inner_parts.append(ellipse(98, 144, 7.5, 19, r["hi"], extra='opacity="0.92" transform="rotate(-32 98 144)"'))
        inner_parts.append(circle(110, 127, 3.2, r["hi"]))

    # ------------------------------------------------------------------ face
    eye_y = {1: 166, 2: 166, 3: 163}[tier]
    eye_dx = {1: 25, 2: 24, 3: 24}[tier]
    ex_l, ex_r = 128 - eye_dx, 128 + eye_dx
    erx, ery = (7.6, 10.2) if tier == 1 else (7.4, 9.8)
    if p.narrow > 0:
        ery *= (1.0 - 0.30 * p.narrow)

    # cheeks (blush)
    if st.use_gradients:
        cg2 = svg.rad([(0, "#FF9A73", 0.55), (1, "#FF9A73", 0.0)])
        inner_parts.append(ellipse(ex_l - 12, eye_y + 16, 11, 8, cg2))
        inner_parts.append(ellipse(ex_r + 12, eye_y + 16, 11, 8, cg2))
    else:
        inner_parts.append(ellipse(ex_l - 12, eye_y + 16, 8, 5.5, r["base"], extra='opacity="0.55"'))
        inner_parts.append(ellipse(ex_r + 12, eye_y + 16, 8, 5.5, r["base"], extra='opacity="0.55"'))

    # brows (tier 2/3 or when attacking)
    brow = {1: 0.0, 2: 0.55, 3: 0.65}[tier] + p.narrow * 0.35 + (0.35 if p.charge > 0.4 else 0.0)
    if brow > 0.05:
        lift = {1: 19, 2: 18, 3: 17.5}[tier]
        inner_parts.append(polyline([(ex_l - 10, eye_y - lift - 3 * brow), (ex_l + 9, eye_y - lift + 4 * brow)], lc, iw + 1.2))
        inner_parts.append(polyline([(ex_r + 10, eye_y - lift - 3 * brow), (ex_r - 9, eye_y - lift + 4 * brow)], lc, iw + 1.2))

    # eyes
    if p.blink > 0.85:
        inner_parts.append(path(f"M {ex_l - 9},{eye_y + 1} Q {ex_l},{eye_y + 8} {ex_l + 9},{eye_y + 1}", "none", lc, iw + 1.0))
        inner_parts.append(path(f"M {ex_r - 9},{eye_y + 1} Q {ex_r},{eye_y + 8} {ex_r + 9},{eye_y + 1}", "none", lc, iw + 1.0))
    else:
        for ex in (ex_l, ex_r):
            inner_parts.append(ellipse(ex, eye_y, erx, ery, lc))
            inner_parts.append(circle(ex - erx * 0.34, eye_y - ery * 0.38, 2.7, "#FFF9E8", extra='opacity="0.96"'))
            inner_parts.append(circle(ex + erx * 0.30, eye_y + ery * 0.36, 1.3, "#FFF9E8", extra='opacity="0.55"'))
            if det >= 3:
                # tiny ember spark in the eye
                inner_parts.append(circle(ex + erx * 0.18, eye_y - ery * 0.10, 1.0, r["glow"], extra='opacity="0.9"'))

    # mouth
    mouth = p.mouth if p.mouth is not None else {1: 0, 2: 2, 3: 3}[tier]
    if p.burst > 0.45:
        mouth = 1
    my = eye_y + 16
    if mouth == 0:      # gentle smile
        inner_parts.append(path(f"M {128 - 10},{my} Q 128,{my + 12} {128 + 10},{my}", "none", lc, iw))
    elif mouth == 1:    # open cast / regal open
        inner_parts.append(path(f"M {128 - 12},{my - 2} Q 128,{my + 2} {128 + 12},{my - 2} Q 128,{my + 18} {128 - 12},{my - 2} Z", "#3A1614", lc, iw * 0.8))
        inner_parts.append(ellipse(128, my + 9, 6, 3.2, "#F58A5E", extra='opacity="0.9"'))
    elif mouth == 2:    # confident smirk with corner
        inner_parts.append(path(f"M {128 - 13},{my - 1} Q 128,{my + 11} {128 + 14},{my - 3}", "none", lc, iw))
        inner_parts.append(path(f"M {128 + 14},{my - 3} l 4,-3", "none", lc, iw * 0.9))
    else:               # regal open smile
        inner_parts.append(path(f"M {128 - 14},{my - 2} Q 128,{my + 1} {128 + 14},{my - 2} Q 128,{my + 17} {128 - 14},{my - 2} Z", "#3A1614", lc, iw * 0.8))
        inner_parts.append(ellipse(128, my + 8, 7, 3.4, "#F58A5E", extra='opacity="0.9"'))

    # forehead gem (tier 3)
    if tier == 3:
        gy = eye_y - 24
        inner_parts.append(polygon([(128, gy - 7), (134, gy), (128, gy + 7), (122, gy)], "#FFF3C4", lc, 2.2))
        inner_parts.append(polygon([(128, gy - 3), (131, gy), (128, gy + 3), (125, gy)], r["base"]))

    # floating embers / motes (in front of the body base)
    motes = {1: [], 2: [(72, 118, 3.2, 0.7), (188, 134, 2.8, 0.65), (182, 92, 2.2, 0.6)],
             3: [(62, 112, 4.0, 0.8), (198, 122, 3.6, 0.75), (190, 78, 2.8, 0.7), (68, 84, 2.4, 0.65), (206, 172, 2.6, 0.7)]}[tier]
    t = p.sway
    for i, (mx, my_, mr, ma) in enumerate(motes):
        yy = my_ + (t * 4.0) * (1 if i % 2 == 0 else -1)
        if st.use_gradients:
            mg = svg.rad([(0, "#FFF3C4", 0.95), (0.45, r["glow"], 0.85), (1.0, r["base"], 0.0)])
            inner_parts.append(circle(mx, yy, mr * 2.6, mg))
        inner_parts.append(circle(mx, yy, mr, r["glow"], lc if not st.uniform_ink else lc, 1.6 if det >= 2 else 1.2))
        inner_parts.append(circle(mx - mr * 0.25, yy - mr * 0.25, mr * 0.36, "#FFFBE6"))

    # attack sparks
    if p.attack_fx and p.burst > 0.35:
        for sx, sy, rr in ((58, 118, 4), (200, 104, 3.6), (48, 168, 3), (210, 160, 3.2), (100, 52, 3.2), (164, 44, 3.0)):
            inner_parts.append(star4(sx, sy, rr * (0.7 + 0.5 * p.burst), 0.28, 15, "#FFF6D0", lc, 1.3))

    svg.add(group("".join(inner_parts), transform=f"translate(128 218) scale({p.sx:.4f} {p.sy:.4f}) translate(-128 -218)"))
    return svg


# ============================================================================ ENEMY (ORDINARY)
def enemy_ordinary(st: Style) -> Svg:
    """Enemy slime, ORDINARY archetype: 'Thornling' — jagged crown, horns, glowing slit eyes."""
    r = RAMPS["enemy"]
    svg = Svg(256, 256)
    lc = st.line or r["line"]
    ow, iw = st.outer, st.inner
    det = st.detail
    horn = svg.lin([(0, "#8A5E5E"), (0.5, "#5E3E44"), (1, "#33201F")], 0.0, 0.0, 0.4, 1.0) if st.use_gradients else "#4A2E36"

    svg.add(_shadow(svg, st, rx=57, ry=9.5))

    body = ("M 70,205 C 62,180 68,154 86,141 L 97,121 L 111,131 L 124,111 L 138,127 L 152,116 L 167,139 "
            "C 187,154 195,180 187,205 C 183,218 74,218 70,205 Z")
    parts = []

    # horns / thorn feelers (behind body)
    horn_l = "M 88,152 C 70,142 60,122 64,100 C 74,114 86,124 102,130 Z"
    horn_r = "M 168,152 C 186,142 196,122 192,100 C 182,114 170,124 154,130 Z"
    for d in (horn_l, horn_r):
        parts.append(path(d, horn))
        parts.append(path(d, "none", lc, ow))
    # thorn tips in rust
    parts.append(circle(65, 103, 2.6, "#C96A4A", lc, 1.3))
    parts.append(circle(191, 103, 2.6, "#C96A4A", lc, 1.3))

    # body fill
    if st.use_gradients:
        bf = svg.rad([(0, r["light"]), (0.30, r["mid"]), (0.62, r["base"]), (0.86, r["shadow"]), (1.0, r["deep"])],
                     cx=0.40, cy=0.32, r=0.90, fx=0.30, fy=0.22)
    else:
        bf = r["base"]
    parts.append(path(body, bf))
    clip = svg.clip(path(body, "#000"))
    inner = []
    if st.use_gradients:
        inner.append(path("M 198,208 C 188,178 164,152 132,134 C 160,156 178,182 172,218 L 198,218 Z", r["shadow"], extra='opacity="0.55"'))
        inner.append(path("M 192,210 C 186,194 176,180 164,168 C 176,184 182,198 182,218 L 192,218 Z", r["deep"], extra='opacity="0.45"'))
    else:
        inner.append(path("M 190,212 C 182,182 162,152 134,134 C 158,156 172,182 170,218 L 196,218 Z", r["shadow"], extra='opacity="0.85"'))

    # thorny bramble band across the belly
    band = "M 66,199 C 86,188 104,200 126,194 C 148,188 166,198 190,190"
    inner.append(path(band, "none", "#2C1820", 8.0))
    inner.append(path(band, "none", "#5E3E44", 3.0, 'transform="translate(0 -1.6)"'))
    for tx, ty in ((84, 193), (110, 196), (140, 192), (168, 193)):
        inner.append(polygon([(tx - 4, ty), (tx, ty - 9), (tx + 4, ty)], "#C9704A", lc, 1.4))
    # cracks
    for seg in ([(160, 176), (168, 168), (164, 158), (172, 150)], [(104, 204), (112, 210)]):
        inner.append(polyline(seg, r["deep"], 2.8 if det >= 2 else 2.2))
    if st.gold:
        for i in range(12):
            t = i / 11.0
            ang = math.radians(20 + t * 55)
            inner.append(circle(128 + 53 * math.cos(ang), 160 + 44 * math.sin(ang), 1.5, r["deep"], extra='opacity="0.5"'))
    parts.append(group("".join(inner), extra=f'clip-path="{clip}"'))
    parts.append(path(body, "none", lc, ow))

    # specular
    if st.use_gradients:
        parts.append(ellipse(94, 150, 5.5, 14, r["hi"], extra='opacity="0.55" transform="rotate(-34 94 150)"'))
        parts.append(circle(104, 137, 2.6, r["hi"], extra='opacity="0.6"'))
        parts.append(path("M 178,188 C 172,200 160,208 148,212", "none", "#C7B3E0", 3.0, 'opacity="0.45"'))
    else:
        parts.append(ellipse(95, 150, 4.5, 13, r["hi"], extra='opacity="0.85" transform="rotate(-34 95 150)"'))

    # gold contour for C
    if st.gold:
        gold_g = svg.lin([(0, "#FFF6D0"), (0.5, "#E9C06A"), (1.0, "#B97F3A")], 0.0, 0.0, 1.0, 1.0)
        parts.append(path("M 90,168 C 94,150 106,136 122,128", "none", gold_g, 1.9, 'opacity="0.9"'))

    # glowing eyes (slanted, slit pupils) — shape + colour, never colour alone
    eye_fill = svg.lin([(0, "#FFF3B0"), (0.55, r["glow"]), (1.0, "#E08A2E")], 0.0, 0.0, 0.0, 1.0) if st.use_gradients else r["glow"]
    if st.glow:
        eg = svg.rad([(0, r["glow"], 0.55), (1, r["glow"], 0.0)])
        parts.append(ellipse(104, 165, 20, 15, eg))
        parts.append(ellipse(152, 165, 20, 15, eg))
    parts.append(path("M 90,161 Q 104,154 119,168 Q 103,175 90,161 Z", eye_fill))
    parts.append(path("M 166,161 Q 152,154 137,168 Q 153,175 166,161 Z", eye_fill))
    parts.append(path("M 90,161 Q 104,154 119,168 Q 103,175 90,161 Z", "none", lc, iw * 0.85))
    parts.append(path("M 166,161 Q 152,154 137,168 Q 153,175 166,161 Z", "none", lc, iw * 0.85))
    parts.append(ellipse(106, 165, 2.3, 5.6, "#24141D"))
    parts.append(ellipse(150, 165, 2.3, 5.6, "#24141D"))
    # heavy angry brows
    parts.append(polyline([(86, 150), (121, 165)], lc, iw + 2.6))
    parts.append(polyline([(170, 150), (135, 165)], lc, iw + 2.6))

    # jagged fanged mouth
    parts.append(path("M 107,186 Q 128,180 149,186 L 142,197 L 136,189 L 128,199 L 120,189 L 114,197 Z", "#2A1420", lc, iw * 0.8))
    parts.append(polygon([(109, 188), (114, 197), (118, 189)], "#FFF3D6"))
    parts.append(polygon([(147, 188), (142, 197), (138, 189)], "#FFF3D6"))

    if st.gold:
        parts.append(star4(196, 88, 5.0, 0.3, 10, "#F6D77A", lc, 1.5))
        parts.append(star4(60, 120, 4.0, 0.3, 10, "#F6D77A", lc, 1.4))

    svg.add("".join(parts))
    return svg


# ============================================================================ NATURE FLOWER
def flower_nature(st: Style, accent: str | None = None, glow: float = 0.0) -> Svg:
    """Synergy flower: Nature Flower (NATURE_FLOWER). accent/glow are used for synergy states."""
    r = RAMPS["nature_flower"]
    g = RAMPS["nature"]
    svg = Svg(256, 256)
    lc = st.line or r["line"]
    ow, iw = st.outer, st.inner
    det = st.detail
    cx, cy = 128.0, 122.0

    svg.add(_shadow(svg, st, rx=42, ry=7.5, cy=220))

    parts = []
    # aura halo when awakened (synergy states)
    if accent and st.use_gradients and glow > 0:
        ag = svg.rad([(0, accent, 0.50 * glow), (0.55, accent, 0.22 * glow), (1, accent, 0.0)])
        parts.append(circle(cx, cy, 108, ag))

    # stem
    stem_d = "M 123,218 C 121,196 130,176 127,150 L 136,150 C 138,176 131,198 134,218 Z"
    stem_fill = svg.lin([(0, "#8DAE68"), (0.5, "#6A905A"), (1, "#476844")], 0.0, 0.0, 1.0, 0.0) if st.use_gradients else "#597A4B"
    parts.append(path(stem_d, stem_fill))
    parts.append(path(stem_d, "none", lc, ow * 0.82))

    # leaves
    leaf_l = "M 124,190 C 104,187 90,174 84,156 C 104,157 119,168 124,190 Z"
    leaf_r = "M 133,177 C 151,173 165,160 171,142 C 153,146 138,158 133,177 Z"
    if st.use_gradients:
        lf_l = svg.lin([(0, "#C9EEA0"), (0.55, "#8FD08A"), (1, "#4E8A5C")], 0.0, 0.0, 0.6, 1.0)
        lf_r = svg.lin([(0, "#A9DD95"), (0.55, "#6FB27C"), (1, "#3E7450")], 0.0, 0.0, 0.6, 1.0)
    else:
        lf_l, lf_r = "#8FD08A", "#5FA873"
    parts.append(path(leaf_l, lf_l)); parts.append(path(leaf_l, "none", lc, ow * 0.82))
    parts.append(path(leaf_r, lf_r)); parts.append(path(leaf_r, "none", lc, ow * 0.82))
    parts.append(polyline([(118, 185), (100, 170), (90, 160)], lc, iw * 0.7, 'opacity="0.65"'))
    parts.append(polyline([(139, 172), (155, 158), (165, 147)], lc, iw * 0.7, 'opacity="0.65"'))
    if det >= 3:
        for vx, vy in ((108, 176), (113, 168), (101, 176), (148, 166), (156, 157), (160, 151)):
            parts.append(circle(vx, vy, 2.0, "#F6D77A", extra='opacity="0.85"'))

    # petals: back layer (3) then front layer (3)
    petal_d = "M 128,122 C 110,106 108,80 128,62 C 148,80 146,106 128,122 Z"
    if st.use_gradients:
        back_fill = svg.rad([(0, "#7FC088"), (0.55, "#5FA873"), (1, "#3E7450")], cx=0.5, cy=0.85, r=0.85)
        front_fill = svg.lin([(0, "#E9F9C9"), (0.35, "#C4EBA0"), (0.72, "#8FD08A"), (1, "#5FA873")], 0.5, 0.0, 0.5, 1.0)
    else:
        back_fill, front_fill = "#5FA873", "#8FD08A"

    for ang in (120, 240, 0):
        parts.append(group(path(petal_d, back_fill, lc, ow * 0.86), transform=f"rotate({ang} {cx} {cy}) translate({cx} {cy}) scale(0.92) translate({-cx} {-cy})"))
    if det >= 3:
        for ang in (120, 240, 0):
            parts.append(group(path("M 128,74 C 122,86 122,100 128,112", "none", "#F6D77A", 1.6, 'opacity="0.7"'), transform=f"rotate({ang} {cx} {cy})"))
    for ang in (60, 180, 300):
        fill = front_fill
        if accent and st.use_gradients:
            # awakened petals take a tinted rim toward the accent colour
            fill = svg.lin([(0, "#F6FCDD"), (0.35, "#C4EBA0"), (0.72, "#8FD08A"), (1, accent)], 0.5, 0.0, 0.5, 1.0)
        parts.append(group(path(petal_d, fill, lc, ow * 0.9), transform=f"rotate({ang} {cx} {cy})"))
    # petal highlights
    if st.use_gradients:
        parts.append(group(ellipse(118, 88, 4.2, 12, "#FFFFFF", extra='opacity="0.45" transform="rotate(-18 118 88)"'), transform=f"rotate(0 {cx} {cy})"))
        parts.append(group(ellipse(118, 90, 3.6, 10, "#FFFFFF", extra='opacity="0.38" transform="rotate(-18 118 90)"'), transform=f"rotate(60 {cx} {cy})"))
    if st.gold:
        gold_g = svg.lin([(0, "#FFF6D0"), (0.5, "#F6D77A"), (1.0, "#D29A3A")], 0.0, 0.0, 1.0, 1.0)
        for ang in (60, 180, 300):
            parts.append(group(path("M 128,72 C 123,84 123,98 128,110", "none", gold_g, 1.7, 'opacity="0.8"'), transform=f"rotate({ang} {cx} {cy})"))

    # center disc
    parts.append(circle(cx, cy, 18.5, "#E7B74B"))
    cfill = svg.rad([(0, "#FFFBE6"), (0.45, "#F8E7AB"), (0.85, "#E7B74B"), (1, "#C8923A")], cx=0.42, cy=0.38, r=0.65) if st.use_gradients else "#F8E7AB"
    parts.append(circle(cx, cy, 17.5, cfill))
    parts.append(circle(cx, cy, 17.5, "none", lc, iw + 0.4))
    seed = "#8A5A22" if not accent else (accent or "#8A5A22")
    # seed spiral
    pts = []
    for i in range(22):
        t = i / 21.0
        a = t * math.pi * 3.4
        rr = 2.0 + 10.5 * t
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    parts.append(polyline(pts, seed, 2.2 if det >= 2 else 2.4, 'opacity="0.9"'))
    for a_deg in range(0, 360, 90):
        a = math.radians(a_deg + 45)
        parts.append(circle(cx + 13.2 * math.cos(a), cy + 13.2 * math.sin(a), 1.7, seed))
    if accent and st.use_gradients and glow > 0:
        parts.append(circle(cx, cy, 8.5, svg.rad([(0, "#FFFFFF", 0.95), (0.5, accent, 0.8), (1, accent, 0.0)])))

    # dew drop on the upper-left petal
    if st.use_gradients:
        parts.append(ellipse(113, 86, 3.6, 5.6, "#EAF9FF", extra='opacity="0.85" transform="rotate(-24 113 86)"'))
        parts.append(circle(112, 84, 1.4, "#FFFFFF"))
    # pollen motes
    motes = [(64, 88, 3.0), (196, 100, 2.6), (186, 70, 2.0)] if det >= 2 else [(68, 92, 2.6)]
    for mx, my, mr in motes:
        parts.append(circle(mx, my, mr, "#F8E7AB", lc, 1.4))
    if st.gold:
        parts.append(star4(190, 84, 6.0, 0.3, 12, "#FFF6D0", lc, 1.4))
        parts.append(star4(70, 110, 4.6, 0.3, 12, "#FFF6D0", lc, 1.3))

    svg.add("".join(parts))
    return svg
