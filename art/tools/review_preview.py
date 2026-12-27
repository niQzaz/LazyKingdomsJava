"""Static battle-screen preview (1280x720) + 640x360 readability downscale for LK-ART-01.

NOT a game screenshot: this is a Pillow mock that places variant-B exports on the real
quiet_path layout inside the BattleLayout wide metrics (720 logical height, side margins
230, board floor 164 / ceiling 606 in libGDX y-up -> y 114..556 from the top).
Elements outside LK-ART-01 (other element cards, the Light Flower) are drawn as
schematic fallbacks and tagged as such.

Run:  D:\\GameDev\\Tools\\PythonAssetEnv\\Scripts\\python.exe art\\tools\\make_review_boards.py --preview
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from make_review_boards import (BADGE_SCALE_FIELD, BG, CTA, CTA_EDGE, EFFECTS_RU, ENEMY, FLOWER, GRASS, HEART, ICON,  # noqa: E402
                        IMPACT, INK, MUTED, PARCH, PANEL, PANEL_EDGE, PATH, PROJ, REV, SLIME, SLIME2, SLIME3,
                        badge_centers, canvas, chip, fit, put, put_center, put_ground, rgb, rgba, rrect, txt)

W, H = 1280, 720
BX, BY, CELL = 230, 130, 102.5          # board background image origin and cell size
S_UNIT = 128                            # 256-canvas sprite displayed at 1.25 * cell (1.25 * 102.5 = 128.1)
GROUND = 0.16 * CELL

TOK = {"fire": "#D96A3A", "water": "#548BBD", "nature": "#72B77A", "electric": "#EACA54", "light": "#F3E6C9", "dark": "#987AC6"}
FLOWER_PETAL = {"fire": "#F7B55D", "water": "#8FC3E6", "nature": "#F8E7AB", "electric": "#F3DA6C", "light": "#FFF7DE", "dark": "#B79BE0"}
ELEM_RU = {"fire": "Огонь", "water": "Вода", "nature": "Природа", "electric": "Электричество", "light": "Свет", "dark": "Тьма"}


def cc(col, row):
    """Cell centre in screen pixels (board image top-left at BX, BY)."""
    return BX + (col + 0.5) * CELL, BY + (row + 0.5) * CELL


def g(col, row):
    x, y = cc(col, row)
    return x, y + GROUND


# ----------------------------------------------------------------------------- schematic fallbacks (not LK-ART-01 art)
def fallback_unit_icon(d, cx, cy, elem, flower=False, r=16):
    if not flower:
        d.ellipse([cx - r - 3, cy - r - 1, cx + r + 3, cy + r + 5], fill=rgba(INK))
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=rgba(TOK[elem]))
        d.ellipse([cx - r + 4, cy - r + 3, cx - r + 10, cy - r + 9], fill=rgba("#FFFFFF", 110))
        d.ellipse([cx - 7, cy - 3, cx - 3, cy + 2], fill=rgba(INK))
        d.ellipse([cx + 3, cy - 3, cx + 7, cy + 2], fill=rgba(INK))
    else:
        d.rectangle([cx - 2.5, cy - 2, cx + 2.5, cy + r + 2], fill=rgba("#597A4B"))
        for k in range(6):
            import math
            a = k * math.pi / 3 + 0.3
            px_, py_ = cx + 9 * math.cos(a), cy - 5 + 9 * math.sin(a)
            d.ellipse([px_ - 8, py_ - 8, px_ + 8, py_ + 8], fill=rgba(FLOWER_PETAL[elem]), outline=rgba(INK), width=2)
        d.ellipse([cx - 7, cy - 12, cx + 7, cy + 2], fill=rgba("#F8E7AB"), outline=rgba(INK), width=2)


def draw_light_flower_fallback(c, gx, gy):
    """Schematic game-fallback Light Flower (art outside LK-ART-01) + 'заглушка' tag."""
    d = ImageDraw.Draw(c, "RGBA")
    # shadow
    d.ellipse([gx - 26, gy - 6, gx + 26, gy + 8], fill=rgba("#120D0A", 70))
    # stem
    d.rectangle([gx - 3.5, gy - 44, gx + 3.5, gy - 2], fill=rgba("#597A4B"), outline=rgba(INK), width=2)
    # 6 petals
    import math
    for k in range(6):
        a = k * math.pi / 3
        px_, py_ = gx + 15 * math.cos(a), gy - 50 + 15 * math.sin(a)
        d.ellipse([px_ - 11, py_ - 11, px_ + 11, py_ + 11], fill=rgba("#FFF7DE"), outline=rgba(INK), width=2)
    d.ellipse([gx - 10, gy - 60, gx + 10, gy - 40], fill=rgba("#F7B55D"), outline=rgba(INK), width=2)
    # tag
    rrect(d, [gx - 31, gy - 96, gx + 31, gy - 78], 8, fill=rgba("#1F1712", 225), outline=rgba("#C9B58C", 200), width=1)
    txt(d, (gx, gy - 87), "заглушка", 11, "#E9D8B8", True, "mm")


# ----------------------------------------------------------------------------- UI pieces
def top_bar(c):
    d = ImageDraw.Draw(c, "RGBA")
    rrect(d, [16, 12, W - 16, 76], 20, fill=rgba(PANEL), outline=rgba(PANEL_EDGE), width=3)
    txt(d, (38, 20), "Тихая тропа", 24, PARCH, True)
    txt(d, (38, 48), "Волна 2 из 3 · Первый сад", 14, "#CFC3A5")
    # kingdom hearts
    put(c, fit(HEART, 40), 322, 23)
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (366, 25), "20 / 20", 21, PARCH, True)
    txt(d, (366, 50), "сердце", 12, "#A99E8A")
    # mana droplet
    mx, my = 498, 44
    d.ellipse([mx - 13, my - 13, mx + 13, my + 13], fill=rgba("#548BBD"), outline=rgba(INK), width=3)
    d.ellipse([mx - 6, my - 7, mx - 1, my - 2], fill=rgba("#EAF9FF", 200))
    txt(d, (524, 25), "96", 21, PARCH, True)
    txt(d, (524, 50), "мана в бою", 12, "#A99E8A")
    # gold
    gx_ = 654
    d.ellipse([gx_ - 13, my - 13, gx_ + 13, my + 13], fill=rgba("#E7B74B"), outline=rgba(INK), width=3)
    d.ellipse([gx_ - 6, my - 6, gx_ + 6, my + 6], outline=rgba("#8E6236"), width=2)
    txt(d, (gx_ + 26, 25), "120", 21, PARCH, True)
    txt(d, (gx_ + 26, 50), "золото", 12, "#A99E8A")
    # buttons
    for (x0, x1, label, fill_, edge) in ((1004, 1110, "Меню", "#405F42", "#2A3D2A"), (1122, 1250, "Пауза", "#405F42", "#2A3D2A")):
        rrect(d, [x0, 24, x1, 64], 14, fill=rgba(fill_), outline=rgba(edge), width=3)
        txt(d, ((x0 + x1) / 2, 44), label, 17, PARCH, True, "mm")


def card(c, x, y, w, h, name, cost, elem, flower=False, art=None, selected=False):
    d = ImageDraw.Draw(c, "RGBA")
    rrect(d, [x, y, x + w, y + h], 16, fill=rgba("#40352A" if selected else "#2B221A"),
          outline=rgba("#83BDC2" if selected else "#4A3B2C"), width=3 if selected else 2)
    icx, icy = x + 36, y + h / 2
    if art:
        put_center(c, fit(art, 52), icx, icy + 1)
        d = ImageDraw.Draw(c, "RGBA")
    else:
        fallback_unit_icon(d, icx, icy, elem, flower=flower, r=15 if flower else 16)
    nm_size = 17 if len(name) <= 7 else 13
    txt(d, (x + 66, y + 12), name, nm_size, PARCH, True)
    txt(d, (x + 66, y + 36), f"{cost} маны", 13, "#CFC3A5")
    # mini mana marker on the right
    mx, my = x + w - 22, y + h / 2
    d.ellipse([mx - 8, my - 8, mx + 8, my + 8], fill=rgba("#548BBD"), outline=rgba(INK), width=2)
    d.ellipse([mx - 4, my - 4, mx - 1, my - 1], fill=rgba("#EAF9FF", 200))


def side_columns(c):
    d = ImageDraw.Draw(c, "RGBA")
    # left: defenders
    txt(d, (22, 88), "Защитники", 16, PARCH, True)
    defs = [("Огонь", 40, "fire", SLIME, True), ("Вода", 40, "water", None, False), ("Природа", 40, "nature", None, False),
            ("Электричество", 45, "electric", None, False), ("Свет", 45, "light", None, False), ("Тьма", 55, "dark", None, False)]
    y = 116
    for name, cost, elem, art, sel in defs:
        card(c, 16, y, 198, 68, name, cost, elem, flower=False, art=art, selected=sel)
        y += 76
    # right: flowers
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (1072, 88), "Цветы синергии", 16, PARCH, True)
    fls = [("Природа", 25, "nature", FLOWER, False), ("Огонь", 25, "fire", None, True), ("Вода", 25, "water", None, True),
           ("Электричество", 25, "electric", None, True), ("Свет", 25, "light", None, True), ("Тьма", 25, "dark", None, True)]
    y = 116
    for name, cost, elem, art, _ in fls:
        card(c, 1066, y, 198, 68, name, cost, elem, flower=True, art=art, selected=False)
        y += 76
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (1072, 574), "Арт: Огонь, Природа — LK-ART-01;", 11, "#A99E8A")
    txt(d, (1072, 588), "прочие карточки — заглушки", 11, "#A99E8A")


def bottom_bar(c):
    d = ImageDraw.Draw(c, "RGBA")
    rrect(d, [16, 582, W - 16, 708], 20, fill=rgba(PANEL), outline=rgba(PANEL_EDGE), width=3)
    txt(d, (40, 594), "Волна 2 из 3", 19, PARCH, True)
    rrect(d, [40, 628, 300, 646], 9, fill=rgba("#1F1712"), outline=rgba("#4A3B2C"), width=2)
    rrect(d, [43, 631, 43 + 254 * 0.62, 643], 6, fill=rgba(CTA))
    txt(d, (40, 656), "осталось 4 врага · мана 96", 13, "#CFC3A5")
    # active synergies
    sx = 336
    txt(d, (sx, 594), "Активные синергии", 13, "#A99E8A", True)
    put(c, fit("variant_B/synergy/badge_ignite.png", 38), sx, 616)
    txt(d, (sx + 46, 622), "Поджог ×2", 17, PARCH, True)
    put(c, fit("variant_B/synergy/badge_critical.png", 38), sx + 190, 616)
    txt(d, (sx + 236, 622), "Критический удар ×1", 17, PARCH, True)
    txt(d, (sx, 660), "Связей: 3 · комбинированных: 1 · обычных: 1 (ур. 3 без цветка)", 13, "#CFC3A5")
    # buttons
    rrect(d, [846, 610, 980, 682], 16, fill=rgba("#405F42"), outline=rgba("#2A3D2A"), width=3)
    txt(d, (913, 646), "Автопауза", 17, PARCH, True, "mm")
    rrect(d, [994, 606, 1244, 686], 18, fill=rgba(CTA), outline=rgba(CTA_EDGE), width=3)
    txt(d, (1119, 636), "Начать волну", 23, INK, True, "mm")
    txt(d, (1119, 664), "пробел · старт боя", 13, "#5B4631", False, "mm")


# ----------------------------------------------------------------------------- board units
def link(d, a, b, color, dotted=False):
    if not dotted:
        d.line([a, b], fill=rgba(INK, 150), width=8)
        d.line([a, b], fill=rgba(color, 235), width=4)
    else:
        import numpy as np
        d.line([a, b], fill=rgba(INK, 120), width=2)
        for t in np.linspace(0.0, 1.0, 9):
            px_, py_ = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
            d.ellipse([px_ - 3, py_ - 3, px_ + 3, py_ + 3], fill=rgba(color, 240))


def hp_bar(d, cx, y, frac, burning=False):
    rrect(d, [cx - 22, y - 3, cx + 22, y + 8], 4, fill=rgba(INK))
    if frac > 0.02:
        rrect(d, [cx - 19, y, cx - 19 + 38 * frac, y + 5], 3, fill=rgba("#D47773"))
    if burning:
        d.ellipse([cx + 28, y - 2, cx + 38, y + 8], fill=rgba("#F7B55D"), outline=rgba(INK), width=2)


def enemy_at(c, col, row, hp, burning=False, offset=(0.0, 0.0)):
    x, y = cc(col, row)
    gx, gy = x + offset[0], y + GROUND + offset[1]
    put_ground(c, fit(ENEMY, S_UNIT), gx, gy)
    d = ImageDraw.Draw(c, "RGBA")
    hp_bar(d, gx, gy - 70, hp, burning)


def slime_at(c, sprite, col, row, ring=None, badges=()):
    """LK-ART-01.1: ring only when the slime has an active link (ring=None -> plain cell, no synergy marker);
    no arc; compact 24-px badges beside the base of the unit."""
    gx, gy = g(col, row)
    left, top = gx - S_UNIT / 2, gy - 218 / 256 * S_UNIT
    if ring:
        put(c, fit(ring, S_UNIT), left, top)
    put(c, fit(sprite, S_UNIT), left, top)
    bs = int(round(S_UNIT * BADGE_SCALE_FIELD))          # 24 px
    for (cx, cy), b in zip(badge_centers(gx, gy, S_UNIT, len(badges), bs), badges):
        put_center(c, fit(b, bs), cx, cy)


def flower_at(c, sprite, col, row, flip=False):
    """Synergy flower: appearance accent only; no ground ring under the flower."""
    gx, gy = g(col, row)
    left, top = gx - S_UNIT / 2, gy - 218 / 256 * S_UNIT
    im = fit(sprite, S_UNIT)
    if flip:
        im = im.transpose(Image.FLIP_LEFT_RIGHT)
    put(c, im, left, top)


def build_preview():
    c = canvas(W, H, BG)
    # subtle vertical gradient background
    import numpy as np
    arr = np.zeros((H, W, 4), np.uint8)
    top, bot = np.array(rgb("#2E4636"), np.float32), np.array(rgb("#1D2F24"), np.float32)
    ramp = np.linspace(0, 1, H, dtype=np.float32)[:, None, None]
    arr[..., :3] = np.uint8(top[None, None, :] * (1 - ramp) + bot[None, None, :] * ramp)
    arr[..., 3] = 255
    c = Image.fromarray(arr, "RGBA")
    d = ImageDraw.Draw(c, "RGBA")

    # field frame + board
    rrect(d, [218, 100, 1062, 570], 20, fill=rgba("#1B2A20"), outline=rgba(PANEL_EDGE), width=3)
    put(c, fit_board_bg(), BX, BY)
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (236, 110), "Статическое превью LK-ART-01.1 · вариант B · не скриншот игры · клетка 102.5 px · кольцо только при активной связи · "
                        "бейджи 24 px у основания, дуг нет", 12, "#9FB59A")

    # ---- synergy links (under units)
    link(d, g(4, 1), g(5, 1), "#F7B55D")                  # fire slime (4,1) <-> Nature flower (5,1): ignite
    link(d, g(4, 1), g(5, 0), "#E7B74B", dotted=True)     # fire slime (4,1) <-> Light flower fallback (5,0): critical
    link(d, g(1, 2), g(2, 2), "#F7B55D")                  # fire slime (1,2) <-> Nature flower (2,2): ignite

    # ---- heart at the end of the route (7,2)
    hx, hy = cc(7, 2)
    put_center(c, fit(HEART, 84), hx, hy + 6)
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (hx, hy + 36), "сердце", 12, "#F3E6C9", True, "ma")

    # ---- back row (row 0)
    slime_at(c, SLIME3, 1, 0)                                                               # no link -> no synergy ring, no badges
    draw_light_flower_fallback(c, *g(5, 0))
    # ---- row 1
    enemy_at(c, 1, 1, 0.85)
    slime_at(c, SLIME, 4, 1, "variant_B/synergy/ring_combined_ignite_critical.png",
             badges=("variant_B/synergy/badge_ignite.png", "variant_B/synergy/badge_critical.png"))
    flower_at(c, "variant_B/synergy/flower_nature_active_ignite.png", 5, 1, flip=True)
    # ---- row 2
    slime_at(c, SLIME2, 1, 2, "variant_B/synergy/ring_aura_ignite.png",
             badges=("variant_B/synergy/badge_ignite.png",))
    flower_at(c, "variant_B/synergy/flower_nature_active_ignite.png", 2, 2)
    enemy_at(c, 4, 2, 0.45, burning=True)
    enemy_at(c, 6, 2, 1.0)
    # ---- projectile + impact + damage number on enemy (4,2)
    ax, ay = g(4, 1)
    ex, ey = cc(4, 2)
    d = ImageDraw.Draw(c, "RGBA")
    # dotted trajectory hint (very faint)
    d.line([(ax, ay - 52), (ex, ey - 10)], fill=rgba("#FFF3D6", 60), width=2)
    px_, py_ = ax + (ex - ax) * 0.60, (ay - 52) + ((ey - 10) - (ay - 52)) * 0.60
    put_center(c, fit(PROJ, 46), px_, py_)
    put_center(c, fit(IMPACT, 118), ex, ey - 6)
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (ex + 30, ey - 70), "24", 30, "#FFF3C4", True, "la", sw=4, stroke=INK)
    txt(d, (ex + 34, ey - 42), "поджог", 13, "#F7B55D", True, "la", sw=3, stroke=INK)

    # ---- UI around the field
    top_bar(c)
    side_columns(c)
    bottom_bar(c)
    return c


_BG = None


def fit_board_bg():
    global _BG
    if _BG is None:
        _BG = Image.open(REV.parent / "export" / "variant_B" / "terrain" / "board_quiet_path_B_bg.png").convert("RGBA")
    return _BG


def main():
    REV.mkdir(parents=True, exist_ok=True)
    im = build_preview()
    p1 = REV / "07_field_preview_1280x720.png"
    im.convert("RGB").save(p1, "PNG", optimize=True)
    small = im.resize((640, 360), Image.LANCZOS)
    p2 = REV / "08_field_preview_640x360.png"
    small.convert("RGB").save(p2, "PNG", optimize=True)
    print("OK", p1.relative_to(REV.parent).as_posix(), p1.stat().st_size)
    print("OK", p2.relative_to(REV.parent).as_posix(), p2.stat().st_size)


if __name__ == "__main__":
    main()
