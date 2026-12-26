"""Review boards for LK-ART-01 (Pillow compositor; the agent cannot see the results).

All boards are assembled from staged exports in art/LK-ART-01/export/ plus labels.
They exist so the human owner can judge the art; numbers from qa_lk_art_01.py are
technical checks only.

Run:  D:\\GameDev\\Tools\\PythonAssetEnv\\Scripts\\python.exe art\\tools\\make_review_boards.py
"""
from __future__ import annotations

import json
import math
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
ART = ROOT / "art" / "LK-ART-01"
EXP = ART / "export"
REV = ART / "review"
QA = ART / "qa"

F_REG = r"C:\Windows\Fonts\segoeui.ttf"
F_BOLD = r"C:\Windows\Fonts\segoeuib.ttf"

INK = "#2E241C"
PARCH = "#F3E6C9"
PARCH_D = "#E7D7B4"
MUTED = "#6E5E48"
PANEL = "#33291F"
PANEL_EDGE = "#5B4631"
GRASS = "#A8C77B"
PATH = "#D9BB85"
BG = "#263B2D"
CTA = "#D6A36B"
CTA_EDGE = "#8E6236"
GOLD = "#E7B74B"
CREAM = "#FFF3D6"

SIZES = [128, 96, 64, 48, 40, 32]


@lru_cache(maxsize=None)
def font(size, bold=False):
    return ImageFont.truetype(F_BOLD if bold else F_REG, size)


def rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def rgba(h, a=255):
    return rgb(h) + (a,)


def canvas(w, h, fill):
    return Image.new("RGBA", (w, h), rgba(fill) if isinstance(fill, str) else fill)


def vgrad(w, h, top, bottom):
    t, b = np.array(rgb(top), np.float32), np.array(rgb(bottom), np.float32)
    ramp = np.linspace(0, 1, h, dtype=np.float32)[:, None, None]
    arr = (t[None, None, :] * (1 - ramp) + b[None, None, :] * ramp).repeat(w, axis=1)
    return Image.fromarray(np.uint8(np.clip(arr, 0, 255)), "RGB").convert("RGBA")


def load(rel):
    return Image.open(EXP / rel).convert("RGBA")


@lru_cache(maxsize=512)
def _fit_cached(rel, size):
    im = Image.open(EXP / rel).convert("RGBA")
    if im.size != (size, size):
        im = im.resize((size, size), Image.LANCZOS)
    return im


def fit(rel, size):
    return _fit_cached(rel, int(size)).copy()


def put(dst, im, x, y):
    x, y = int(round(x)), int(round(y))
    w, h = im.size
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(dst.width, x + w), min(dst.height, y + h)
    if x1 <= x0 or y1 <= y0:
        return
    dst.alpha_composite(im.crop((x0 - x, y0 - y, x1 - x, y1 - y)), (x0, y0))


def put_center(dst, im, cx, cy):
    put(dst, im, cx - im.width / 2, cy - im.height / 2)


def put_ground(dst, im, gx, gy):
    """Place a 256-canvas sprite so that its pivot (128, 218) of the source lands on (gx, gy)."""
    s = im.width / 256.0
    put(dst, im, gx - 128 * s, gy - 218 * s)


def txt(d, xy, s, size=18, fill=INK, bold=False, anchor="la", sw=0, stroke=None):
    d.text(xy, s, font=font(size, bold), fill=fill, anchor=anchor, stroke_width=sw, stroke_fill=stroke)


def rrect(d, box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle([int(v) for v in box], radius=int(r), fill=fill, outline=outline, width=int(width))


def chip(d, cx, cy, w, h, fill, r=14, outline=None, width=2):
    rrect(d, (cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), r, fill=fill, outline=outline, width=width)


def wrap_lines(s, size, max_w, bold=False):
    """Word-wrap by measured pixel width (Segoe UI)."""
    words, line, lines = s.split(), "", []
    for wd in words:
        t = (line + " " + wd).strip()
        if font(size, bold).getlength(t) > max_w and line:
            lines.append(line)
            line = wd
        else:
            line = t
    if line:
        lines.append(line)
    return lines


def header(c, title, subtitle, x=36, y=26, color=INK):
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (x, y), title, 34, color, True)
    txt(d, (x, y + 46), subtitle, 18, "#5C4D3A" if color == INK else "#CFC3A5")
    return d


# ============================================================================ previews
SLIME = "variant_B/slimes/slime_fire_lv01_idle.png"
SLIME2 = "variant_B/slimes/slime_fire_lv02_idle.png"
SLIME3 = "variant_B/slimes/slime_fire_lv03_idle.png"
ENEMY = "variant_B/enemies/enemy_ordinary_idle.png"
FLOWER = "variant_B/flowers/flower_nature_idle.png"
HEART = "variant_B/heart/heart_kingdom_idle.png"
ICON = "variant_B/icons/icon_ability_ignite.png"
PROJ = "variant_B/projectiles/projectile_fire.png"
IMPACT = "variant_B/vfx/vfx_impact_fire.png"

EFFECTS_RU = [
    ("ignite", "Поджог", "группа burn", "сплошное кольцо + 3 стрелки", "пламя"),
    ("critical", "Критический удар", "группа crit", "кольцо из 12 точек", "4-лучевая звезда"),
    ("chain", "Цепь", "группа secondary", "сплошное кольцо + стрелки", "молния"),
    ("explosion", "Взрыв", "группа secondary", "сплошное кольцо + стрелки", "10-лучевая вспышка"),
    ("vampirism", "Исцеление", "группа heal", "пунктирное кольцо", "сердце"),
    ("gold_vein", "Золотая жила", "группа gold", "пунктирное кольцо", "кристалл"),
    ("pure_resonance", "Чистый резонанс", "группа affinity", "пунктирное кольцо", "кольца"),
]

# LK-ART-01.1: no persistent arcs, no dormant socket. The ground ring under a linked slime is the main
# indicator; compact badges sit beside the base of the unit (front-left / front-right of the ring).
STATE_SCENES = {
    "normal": dict(
        slime=SLIME, ring=None, badges=[], flower=FLOWER,
        title="Обычная (normal)", sub="Связей нет",
        note="Кольца синергии нет — остаётся только обычная клетка поля. Бейджей нет. Цветок обычный: лепестки без акцента, ауры нет.",
    ),
    "active": dict(
        slime=SLIME, ring="variant_B/synergy/ring_aura_ignite.png", badges=["variant_B/synergy/badge_ignite.png"],
        flower="variant_B/synergy/flower_nature_active_ignite.png",
        title="Активная (active)", sub="Одна связь: Огонь + Природа → Поджог",
        note="Одно кольцо под слизнем (сплошное, со стрелкой) и один компактный бейдж у основания. Дуги над слизнем нет. Цветок: тёплый акцент кромки лепестков и мягкая аура, форма не меняется.",
    ),
    "combined": dict(
        slime=SLIME, ring="variant_B/synergy/ring_combined_ignite_critical.png",
        badges=["variant_B/synergy/badge_ignite.png", "variant_B/synergy/badge_critical.png"],
        flower="variant_B/synergy/flower_nature_combined_ignite_critical.png",
        title="Комбинированная (combined)", sub="Две связи: Поджог + Критический удар",
        note="Два кольца под слизнем: внешнее сплошное со стрелкой (Поджог) и внутреннее из точек (Критический удар). Два компактных бейджа у основания. Дуги нет. У цветка двойной тёплый акцент.",
    ),
}

RING_RX = 102.0 / 256.0   # ground-ring semi-axes in sprite-canvas units (lkart/fx.py RING_RADII[0])
RING_RY = 27.0 / 256.0
BADGE_GAP = 0.42          # badge centre sits this many badge sizes outside the ring ellipse
BADGE_SCALE_BOARD = 0.14  # board scene: 28 px at S=200 (was 0.26 = 52 px)
BADGE_SCALE_FIELD = 24 / 128  # field preview: 24 px on a 128 px unit (was 34 px)


def badge_centers(gx, gy, S, n, bs):
    """Compact synergy badges flank the FRONT of the ground ring at the unit's base, never over the head.
    n=1 -> right-front; n=2 -> first (outer ring) right-front, second (inner ring) left-front. Returns centres."""
    rx, ry = RING_RX * S, RING_RY * S
    a = math.radians(58.0)
    out = []
    for i in range(n):
        side = 1 if (n == 1 or i == 0) else -1
        out.append((gx + side * (rx * math.cos(a) + bs * BADGE_GAP), gy + ry * math.sin(a) + bs * BADGE_GAP))
    return out


def place_unit(c, sprite_rel, ring_rel, badge_rels, gx, gy, S, badge_scale=BADGE_SCALE_BOARD):
    """Field unit: ground ring (only when linked) -> sprite -> compact badges beside the base."""
    left, top = gx - S / 2, gy - 218 / 256 * S
    if ring_rel:
        put(c, fit(ring_rel, S), left, top)
    put(c, fit(sprite_rel, S), left, top)
    bs = max(18, int(round(S * badge_scale)))
    for (cx, cy), b in zip(badge_centers(gx, gy, S, len(badge_rels), bs), badge_rels):
        put_center(c, fit(b, bs), cx, cy)



# ============================================================================ 01 contact sheet (variants A/B/C)
def board_variants():
    W, H = 1720, 1210
    c = canvas(W, H, PARCH)
    d = header(c, "LK-ART-01 · Три исполнения в направлении Storybook Fantasy",
               "Один и тот же набор (слайм-защитник Огня ур. 1, враг ORDINARY, цветок Природы, фрагмент поля 4×3) в трёх манерах. "
               "Отличается манера исполнения, не персонаж и не палитра.")
    cols = [("Слайм-защитник (Огонь), ур. 1", 256), ("Враг ORDINARY", 256), ("Цветок синергии (Природа)", 256), ("Фрагмент поля 4×3", 392)]
    x0, y0 = 36, 112
    col_x = [x0 + 320, x0 + 320 + 290, x0 + 320 + 290 + 290, x0 + 320 + 290 + 290 + 290]
    for (label, _), xx in zip(cols, col_x):
        txt(d, (xx, y0), label, 19, INK, True)
    rows = [
        ("A", "Перо и заливка", "Ink & Wash", "detail = 1",
         ["Плоские заливки без градиентов", "Жёсткая тень-полутень", "Единый чернильный контур", "Без зерна и свечения"]),
        ("B", "Гуашь и перо", "Gouache Storybook", "detail = 2 · рекомендую",
         ["Гуашевые градиенты и rim-light", "Мягкий контур цвета элемента", "Свечение ядра и блики", "Лёгкое зерно бумаги"]),
        ("C", "Иллюминированный пергамент", "Illuminated Vellum", "detail = 3",
         ["Плотная детализация и штриховка", "Золото, филигрань, звёзды", "Двойной контур с позолотой", "Риск визуального шума на 48 px"]),
    ]
    row_h = 336
    for i, (key, ru, en, spec, bullets) in enumerate(rows):
        yy = y0 + 34 + i * row_h
        band = canvas(W - 72, row_h - 16, "#F7EDD8" if i % 2 == 0 else "#EFE2C6")
        put(c, band, 36, yy)
        d = ImageDraw.Draw(c, "RGBA")
        # row header
        rrect(d, (50, yy + 14, 104, yy + 68), 12, fill=rgba(INK), outline=rgba(PANEL_EDGE), width=3)
        txt(d, (77, yy + 41), key, 28, PARCH, True, "mm")
        txt(d, (118, yy + 16), ru, 23, INK, True)
        txt(d, (118, yy + 48), en, 17, MUTED)
        txt(d, (118, yy + 72), spec, 15, "#8A6A3A" if key == "B" else MUTED, key == "B")
        for j, b in enumerate(bullets):
            txt(d, (60, yy + 132 + j * 30), "•  " + b, 16, INK)
        if key == "B":
            rrect(d, (50, yy + 104, 296, yy + 126), 10, fill=rgba(CTA, 220), outline=rgba(CTA_EDGE), width=2)
            txt(d, (173, yy + 115), "рекомендуемый эталон", 14, INK, True, "mm")
        # assets
        base = f"variant_{key}"
        put(c, fit(f"{base}/slimes/slime_fire_lv01_idle.png", 256), col_x[0], yy + 22)
        put(c, fit(f"{base}/enemies/enemy_ordinary_idle.png", 256), col_x[1], yy + 22)
        put(c, fit(f"{base}/flowers/flower_nature_idle.png", 256), col_x[2], yy + 22)
        frag = load(f"{base}/terrain/board_fragment_quiet_path_{key}.png").resize((392, 294), Image.LANCZOS)
        put(c, frag, col_x[3], yy + 12)
    txt(d, (36, H - 44), "Эталон LK-ART-01 · 256×256, пивот (128, 218), прозрачный фон · фрагмент 4×3 = 640×480 (cols 2–5, rows 0–2 из quiet_path) · "
                         "файлы: art/LK-ART-01/export/variant_A|B|C/", 15, MUTED)
    out = REV / "01_variants_contact_sheet.png"
    c.convert("RGB").save(out, "PNG", optimize=True)
    return out


# ============================================================================ 02 cast of variant B
def board_cast():
    W, H = 1720, 1130
    c = canvas(W, H, PARCH)
    d = header(c, "LK-ART-01 · Вариант B «Гуашь и перо» — эталонный набор",
               "Персонажи, фрагмент поля и элементы интерфейса. Уровни 1–3 различаются силуэтом, деталями, материалом, магией и выражением — не только размером и цветом.")
    x0, y = 36, 112
    xs = [x0 + 24, x0 + 300, x0 + 576, x0 + 852, x0 + 1128]
    caps = [
        (SLIME, "Слайм Огня · ур. 1", "Капля, 1 язык пламени, улыбка. Пропорции 0.71."),
        (SLIME2, "Слайм Огня · ур. 2", "+2 боковых языка, мантия-воротник, светящиеся трещины, решительные брови."),
        (SLIME3, "Слайм Огня · ур. 3", "+корона из 5 языков, расплавленное ядро с жилами, обсидиановые наплечники, ореол, самоцвет."),
        (ENEMY, "Враг ORDINARY — «Колючка»", "Рога, зубчатая корона, наклонные брови, клыки, светящиеся щелевидные глаза."),
        (FLOWER, "Цветок Природы · покой", "6 лепестков, кремово-золотая середина со спиралью семян, стебель и 2 листа."),
    ]
    for xx, (rel, t1, t2) in zip(xs, caps):
        patch = canvas(256, 300, "#F7EDD8")
        put(patch, fit(rel, 256), 0, 8)
        put(c, patch, xx, y)
        d = ImageDraw.Draw(c, "RGBA")
        txt(d, (xx, y + 276), t1, 19, INK, True)
        # wrap t2 at ~34 chars
        words, line, lines = t2.split(), "", []
        for w_ in words:
            if len(line) + len(w_) + 1 > 36:
                lines.append(line); line = w_
            else:
                line = (line + " " + w_).strip()
        lines.append(line)
        for k, ln in enumerate(lines[:4]):
            txt(d, (xx, y + 302 + k * 20), ln, 14, MUTED)

    # second row: fragment + small items
    y2 = y + 400
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (x0, y2 - 6), "Фрагмент поля «Тихая тропа» 4×3 (640×480): цветок (2,1), слайм (3,1), враг на тропе; клетка 160 px, спрайт = 1.25 клетки, пивот на земле", 17, INK, True)
    put(c, load("variant_B/terrain/board_fragment_quiet_path_B.png"), x0, y2 + 26)
    # right side items
    rx = x0 + 672
    txt(d, (rx, y2 + 22), "Сердце королевства, снаряд, эффект попадания, иконка способности", 17, INK, True)
    items = [(HEART, "Сердце королевства", 150), (PROJ, "Снаряд Огня", 150), (IMPACT, "Попадание (пик, кадр 2)", 150), (ICON, "Иконка «Поджог»", 150)]
    for i, (rel, lab, sz) in enumerate(items):
        xx = rx + i * 164
        chip(d, xx + sz / 2, y2 + 30 + 20 + 80, sz + 6, sz + 6, "#F7EDD8", 16)
        put(c, fit(rel, sz), xx, y2 + 50)
        txt(d, (xx, y2 + 50 + sz + 4), lab, 14, INK, True)
    # badges row
    by = y2 + 50 + 150 + 34
    txt(d, (rx, by), "Компактные бейджи 7 эффектов синергии (256 px в экспорте, медальон 184 px; здесь 62 px)", 16, MUTED)
    for i, (eff, ru, grp, pat, glyph) in enumerate(EFFECTS_RU):
        xx = rx + i * 94
        chip(d, xx + 32, by + 58, 68, 68, "#2E3F31", 16, outline=rgba("#1C2A20"), width=2)
        put(c, fit(f"variant_B/synergy/badge_{eff}.png", 62), xx + 1, by + 27)
        txt(d, (xx + 32, by + 96), ru.split()[0], 13, INK, True, "ma")
    # footer strip
    fy = H - 92
    rrect(d, (x0, fy, W - 36, fy + 62), 14, fill=rgba("#E7D7B4"), outline=rgba("#C9B58C"), width=2)
    txt(d, (x0 + 18, fy + 10), "Что проверять владельцу: 1) силуэт и характер на 48–64 px; 2) отличие ур. 1/2/3 без подписи; 3) отличие союзника от врага без цвета; "
                                "4) совместимость с трассой #D9BB85 и травой #A8C77B.", 16, INK)
    txt(d, (x0 + 18, fy + 34), "Числовые проверки (альфа, пивот, IoU силуэтов, контраст) — в art/LK-ART-01/qa/qa_report.md; они не заменяют визуальную оценку.", 15, MUTED)
    out = REV / "02_variant_B_cast.png"
    c.convert("RGB").save(out, "PNG", optimize=True)
    return out


# ============================================================================ 03 silhouettes
def board_silhouettes():
    W, H = 1600, 470
    c = canvas(W, H, PARCH)
    d = header(c, "Проверка силуэта: плоская заливка цветом INK #2E241C по альфа-каналу",
               "Один цвет, без деталей и света. Слайм узнаётся как капля с пламенем, враг — как приземистая зубчатая фигура с рогами, цветок — как чаша из лепестков на стебле.")
    items = [(SLIME, "Слайм ур. 1", "доля сторон 0.71 · изломов кромки 3"),
             (SLIME2, "Слайм ур. 2", "доля сторон 0.72 · изломов 6"),
             (SLIME3, "Слайм ур. 3", "доля сторон 0.79 · изломов 8"),
             (ENEMY, "Враг ORDINARY", "доля сторон 1.07 · изломов 9"),
             (FLOWER, "Цветок Природы", "доля сторон 0.87 · изломов 9")]
    for i, (rel, name, note) in enumerate(items):
        arr = np.asarray(fit(rel, 180))
        a = arr[..., 3]
        out = np.zeros_like(arr)
        out[..., 0], out[..., 1], out[..., 2] = 0x2E, 0x24, 0x1C
        out[..., 3] = a
        sil = Image.fromarray(out, "RGBA")
        xx = 60 + i * 306
        chip(d, xx + 90, 128 + 20 + 90, 190, 214, "#F7EDD8", 16)
        put(c, sil, xx, 128 + 40)
        txt(d, (xx + 90, 352), name, 19, INK, True, "ma")
        txt(d, (xx + 90, 378), note, 14, MUTED, False, "ma")
    txt(d, (36, H - 34), "Метрика «изломов кромки» — число разворотов направления верхней кромки силуэта (QA, art/tools/qa_lk_art_01.py); "
                         "это описание формы, а не оценка качества.", 14, MUTED)
    out = REV / "03_silhouettes.png"
    c.convert("RGB").save(out, "PNG", optimize=True)
    return out


# ============================================================================ 04 scale check
def board_scale():
    rows = [("Слайм Огня, ур. 1", SLIME), ("Слайм Огня, ур. 2", SLIME2), ("Слайм Огня, ур. 3", SLIME3),
            ("Враг ORDINARY", ENEMY), ("Цветок Природы", FLOWER), ("Снаряд Огня", PROJ),
            ("Иконка способности", ICON), ("Бейдж «Поджог»", "variant_B/synergy/badge_ignite.png")]
    W = 1370
    row_h = 146
    H = 118 + 40 + len(rows) * row_h + 70
    c = canvas(W, H, PARCH)
    d = header(c, "Масштабная проверка: один и тот же экспорт 256×256 на траве и на тропе",
               "Нативные размеры без сглаживания экрана (Lanczos). На 1280×720 канвас юнита ≈ 128 px; на 640×360 ≈ 64 px; на телефоне 1080p (2×) ≈ 256 px.")
    label_w = 214
    panel_w = 536
    px0 = [label_w + 16, label_w + 16 + panel_w + 14]
    py = 112
    titles = ["на траве (#A8C77B)", "на тропе (#D9BB85)"]
    bgs = [GRASS, PATH]
    for pi in range(2):
        rrect(d, (px0[pi], py, px0[pi] + panel_w, py + 34), 10, fill=rgba("#E7D7B4"), outline=rgba("#C9B58C"), width=2)
        txt(d, (px0[pi] + 14, py + 6), titles[pi], 17, INK, True)
        xx = px0[pi] + 16
        for sz in SIZES:
            txt(d, (xx + sz / 2, py + 44), f"{sz} px", 14, MUTED, True, "ma")
            xx += sz + 16
    y0 = py + 64
    for ri, (name, rel) in enumerate(rows):
        yy = y0 + ri * row_h
        if ri % 2 == 0:
            rrect(d, (24, yy - 4, W - 24, yy + row_h - 8), 12, fill=rgba("#F7EDD8"))
        txt(d, (36, yy + row_h / 2 - 24), name, 18, INK, True)
        spec = load(rel).size[0]
        txt(d, (36, yy + row_h / 2 + 4), f"экспорт {spec}×{spec} RGBA", 14, MUTED)
        for pi in range(2):
            xx = px0[pi] + 16
            for sz in SIZES:
                cy = yy + row_h / 2 - 6
                cw = sz + 10
                # chip drawn on a temp layer so the sprite sits on a clean flat token colour
                chip(d, xx + sz / 2, cy, min(cw, panel_w - 8), cw, bgs[pi], 12 if sz >= 48 else 8,
                     outline=rgba("#000000", 34), width=1)
                put(c, fit(rel, sz), xx, cy - sz / 2)
                xx += sz + 16
    txt(d, (36, H - 46), "Смотреть: читается ли на 48–40 px, кто это и какого уровня; не сливается ли с травой/тропой; не исчезают ли рога, зубы, языки пламени, спираль семян.",
        15, INK)
    out = REV / "04_scale_check.png"
    c.convert("RGB").save(out, "PNG", optimize=True)
    return out


# ============================================================================ 05 animations
def _strip(c, d, frames, x, y, size, bg, cols=None, labels=None, gap=10, label_size=14):
    cols = cols or len(frames)
    cw = size + 10
    max_row = math.ceil(len(frames) / cols)
    for i, im in enumerate(frames):
        r, k = divmod(i, cols)
        xx = x + k * (cw + gap)
        yy = y + r * (cw + 26)
        chip(d, xx + size / 2, yy + size / 2, cw, cw, bg, 16)
        put(c, im, xx, yy)
        if labels:
            txt(d, (xx + size / 2, yy + size + 4), labels[i], label_size, MUTED, True, "ma")
    return y + max_row * (cw + 26)


def board_animations():
    idle = [f"variant_B/anim/idle_frames/slime_fire_lv01_idle_0{i}.png" for i in range(1, 7)]
    atk = [f"variant_B/anim/attack_frames/slime_fire_lv01_attack_0{i}.png" for i in range(1, 8)]
    proj = [f"variant_B/anim/projectile_frames/projectile_fire_0{i}.png" for i in range(1, 5)]
    imp = [f"variant_B/anim/impact_frames/vfx_impact_fire_0{i}.png" for i in range(1, 7)]
    W, H = 1720, 1180
    c = canvas(W, H, PARCH)
    d = header(c, "LK-ART-01 · Анимации варианта B (полосы кадров)",
               "Кадры — отдельные PNG 256×256 в export/variant_B/anim/; листы *_sheet.png собраны из них. Пивот слайма (128, 218) неподвижен, деформация идёт от точки опоры.")
    x0 = 36
    y = 112
    txt(d, (x0, y), "Idle · 6 кадров · 8 fps · 125 мс/кадр · 750 мс цикл · loop", 20, INK, True)
    txt(d, (W - 36, y + 4), "Фазы: вдох/выдох капли, покачивание пламени, моргание (кадр 4), лёгкое сжатие-растяжение относительно низа", 15, MUTED, False, "ra")
    _strip(c, d, [fit(r, 190) for r in idle], x0, y + 32, 190, GRASS, labels=[f"idle {i + 1}" for i in range(6)])
    y += 32 + 190 + 26 + 22
    txt(d, (x0, y), "Attack · 7 кадров · 12.5 fps · 80 мс/кадр · 560 мс · без цикла", 20, INK, True)
    txt(d, (W - 36, y + 4), "1–2 заряд (брови, сжатие, втягивание пламени) · 3–4 выброс (событие выстрела на кадре 3, языки врозь, искры) · 5 затухание · 6–7 возврат", 15, MUTED, False, "ra")
    _strip(c, d, [fit(r, 180) for r in atk], x0, y + 32, 180, GRASS,
           labels=["1 заряд", "2 заряд", "3 выстрел", "4 пик", "5 спад", "6 возврат", "7 покой"], gap=14, label_size=14)
    y += 32 + 180 + 26 + 22
    txt(d, (x0, y), "Снаряд (Огонь) · 4 кадра · 10 fps · 100 мс/кадр · 400 мс цикл (вращение лепестков на −15°)", 20, INK, True)
    _strip(c, d, [fit(r, 150) for r in proj], x0, y + 32, 150, "#3D5641", labels=[f"proj {i + 1}" for i in range(4)])
    # right of projectile: hero impact on dark and on tan
    hx = x0 + 4 * (160 + 10) + 24
    txt(d, (hx, y + 4), "Пик попадания (кадр 2) на тропе и на тёмном фоне", 16, INK, True)
    chip(d, hx + 84, y + 32 + 84, 170, 170, PATH, 16)
    put(c, fit(imp[1], 160), hx + 4, y + 36)
    chip(d, hx + 264, y + 32 + 84, 170, 170, "#243829", 16)
    put(c, fit(imp[1], 160), hx + 184, y + 36)
    y += 32 + 170 + 22
    txt(d, (x0, y), "Impact (попадание Огня) · 6 кадров · 16.7 fps · 60 мс/кадр · 360 мс · без цикла · герой-кадр 2 = статичный vfx_impact_fire.png", 20, INK, True)
    _strip(c, d, [fit(r, 176) for r in imp], x0, y + 32, 176, PATH, cols=6, labels=[f"impact {i + 1}" for i in range(6)], gap=46, label_size=14)
    txt(d, (x0, H - 40), "GIF-превью на траве: review/10_idle_preview.gif, 11_attack_preview.gif, 12_impact_preview.gif, 13_projectile_preview.gif (частота кадров примерная, темп — предложение для LK-ART-02).", 15, MUTED)
    out = REV / "05_animations.png"
    c.convert("RGB").save(out, "PNG", optimize=True)
    return out


# ============================================================================ 06 synergy board (LK-ART-01.1)
ACT_IGNITE = [f"variant_B/anim/synergy_activation_ignite_frames/synergy_activation_ignite_0{i}.png" for i in range(1, 7)]
ACT_COMBINED = [f"variant_B/anim/synergy_activation_combined_ignite_critical_frames/"
                f"synergy_activation_combined_ignite_critical_0{i}.png" for i in range(1, 7)]
RING_IGNITE = "variant_B/synergy/ring_aura_ignite.png"
RING_CRITICAL = "variant_B/synergy/ring_aura_critical.png"
RING_COMBINED = "variant_B/synergy/ring_combined_ignite_critical.png"


def _scene_pair(c, d, bx, fy, bw, key, mode="new"):
    """Two-tile showcase scene (slime + synergy flower, cells 160 px, sprites 200 px).
    mode='new'  -> LK-ART-01.1: ring only when linked, compact badges at the base, no arc, flower accent only.
    mode='old'  -> LK-ART-01 layout for board 14: persistent halo arc over the slime, 52-px badge near the head,
                   ring under the flower as well."""
    st = STATE_SCENES[key]
    cell, S = 160, 200
    fx = bx + 18 + (bw - 36 - 2 * cell) / 2
    rrect(d, (bx + 18, fy, bx + bw - 18, fy + 194), 14, fill=rgba("#2E4636"))
    for k in range(2):
        chip(d, fx + (k + 0.5) * cell, fy + cell / 2, cell - 8, cell - 8, GRASS, 18, outline=rgba("#739453"), width=2)
    gxm = (fx + 0.5 * cell, fy + 0.5 * cell + 0.16 * cell)
    gxf = (fx + 1.5 * cell, fy + 0.5 * cell + 0.16 * cell)
    if key != "normal":
        d.line([(gxm[0] + 30, gxm[1] - 6), (gxf[0] - 30, gxf[1] - 6)], fill=rgba(INK, 150), width=8)
        d.line([(gxm[0] + 30, gxm[1] - 6), (gxf[0] - 30, gxf[1] - 6)], fill=rgba("#F7B55D"), width=4)
        if key == "combined":
            d.line([(gxm[0] + 34, gxm[1] + 8), (gxf[0] - 34, gxf[1] + 8)], fill=rgba(INK, 150), width=7)
            for t in np.linspace(0.12, 0.88, 7):
                px_ = gxm[0] + 34 + (gxf[0] - 34 - gxm[0] - 34) * t
                d.ellipse([px_ - 2.6, gxm[1] + 8 - 2.6, px_ + 2.6, gxm[1] + 8 + 2.6], fill=rgba("#E7B74B"))
    if mode == "old":
        halo = {"active": "halo_active_ignite.png", "combined": "halo_combined_ignite_critical.png"}.get(key)
        place_unit_legacy(c, st["slime"], st["ring"], halo, st["badges"], gxm[0], gxm[1], S)
        place_unit(c, st["flower"], st["ring"], [], gxf[0], gxf[1], S)
    else:
        place_unit(c, st["slime"], st["ring"], st["badges"], gxm[0], gxm[1], S)
        place_unit(c, st["flower"], st["flower"], [], gxf[0], gxf[1], S)
    d = ImageDraw.Draw(c, "RGBA")
    txt(d, (gxm[0], fy + cell + 4), "слизень-защитник", 13, "#DCE7C9", True, "ma")
    txt(d, (gxf[0], fy + cell + 4), "цветок синергии", 13, "#DCE7C9", True, "ma")
    return d


def board_synergy():
    W = 1720
    notes = [
        "Состояния: normal — кольца синергии нет, бейджей нет; active — 1 кольцо (узор эффекта) + 1 компактный бейдж у основания + акцент цветка; "
        "combined — 2 кольца (внешнее сплошное со стрелкой + внутреннее из точек) + 2 компактных бейджа у основания + двойной акцент цветка.",
        "Дуги над слизнем убраны полностью: постоянный верхний ореол не рисуется ни в active, ни в combined. При активации связи проигрывается одна "
        "короткая вспышка у основания (6 кадров, 360 мс, без цикла), после неё остаётся только кольцо.",
        "Почему не только цвет: у каждого эффекта свой глиф на бейдже и свой узор кольца; одиночная и комбинированная синергии различаются числом колец "
        "(1 против 2) и числом бейджей. Дальтонизм: формы читаются без оттенка.",
        "Цветок: обычный (лепестки без акцента) → активный (тёплый акцент кромки лепестков, мягкая аура, подсвет середины) → комбинированный (двойной тёплый акцент). "
        "Форма и геометрия цветка не меняются, кольца под цветком нет.",
        "Ограничения движка (не менялись): максимум 2 активные синергии на цель; chain и explosion взаимоисключающие (обе группа secondary), поэтому двойное кольцо "
        "для них не рисуется; комбинированными показываются только совместимые пары (напр. ignite + critical).",
    ]
    wrapped_notes = [wrap_lines(n, 14, 1600) for n in notes]
    note_lines = sum(len(w) for w in wrapped_notes)

    # vertical layout
    sy, panel_h = 108, 420
    ly = sy + panel_h + 16
    ey = ly + 38
    card_h = 356
    ay0 = ey + card_h + 26
    strip_h = 176
    ay1 = ay0 + 38
    ay2 = ay1 + strip_h + 6
    ny = ay2 + strip_h + 14
    box_h = 14 + note_lines * 22 + 8
    H = ny + box_h + 54

    c = canvas(W, H, PARCH)
    d = header(c, "LK-ART-01.1 · Язык синергий: обычная, активная и комбинированная",
               "Упрощённая визуализация: состояние читается по кольцу под слизнем, его узору и числу колец, компактным бейджам у основания. "
               "Постоянных дуг нет; активация — короткая вспышка.")
    # ------------------------------------------------ state panels
    bw = 540
    sx0 = 36
    for i, key in enumerate(["normal", "active", "combined"]):
        st = STATE_SCENES[key]
        bx = sx0 + i * (bw + 14)
        rrect(d, (bx, sy, bx + bw, sy + panel_h), 18, fill=rgba("#F7EDD8"), outline=rgba("#C9B58C"), width=2)
        txt(d, (bx + 18, sy + 12), st["title"], 22, INK, True)
        txt(d, (bx + 18, sy + 42), st["sub"], 15, MUTED)
        d = _scene_pair(c, d, bx, sy + 68, bw, key)
        for k, ln in enumerate(wrap_lines(st["note"], 16, 504)):
            txt(d, (bx + 18, sy + 276 + k * 22), ln, 16, INK)
        lx, ly_ = bx + 18, sy + 372
        txt(d, (lx, ly_), "Различители:", 14, MUTED, True)
        txt(d, (lx + 106, ly_), "кольцо · узор и число колец · бейджи у основания", 14, MUTED)
        txt(d, (lx + 106, ly_ + 20), "цветок: акцент кромки и аура, без смены формы", 14, MUTED)

    # ------------------------------------------------ effect legend
    txt(d, (36, ly), "Семь эффектов синергии (Synergies.Effect, 0.11.0-dev): компактный бейдж, подпись и узор кольца", 21, INK, True)
    txt(d, (W - 36, ly + 5), "Кольца ignite, critical и combined — в экспорте; остальные — LK-ART-02.", 15, MUTED, False, "ra")
    cw = (W - 72) / 7
    for i, (eff, ru, grp, pat, glyph) in enumerate(EFFECTS_RU):
        ex = 36 + i * cw
        rrect(d, (ex + 4, ey, ex + cw - 8, ey + card_h), 16, fill=rgba("#F7EDD8"), outline=rgba("#C9B58C"), width=2)
        put_center(c, fit(f"variant_B/synergy/badge_{eff}.png", 108), ex + cw / 2, ey + 64)
        d = ImageDraw.Draw(c, "RGBA")
        txt(d, (ex + cw / 2, ey + 126), ru, 17, INK, True, "ma")
        txt(d, (ex + cw / 2, ey + 148), grp, 13, MUTED, False, "ma")
        cxm, cym = ex + cw / 2, ey + 208
        chip(d, cxm, cym, 124, 84, GRASS, 14, outline=rgba("#739453"), width=2)
        if eff in ("ignite", "critical"):
            # ring placed by its ground anchor so the ellipse sits inside the chip
            put_ground(c, fit(f"variant_B/synergy/{'ring_aura_ignite' if eff == 'ignite' else 'ring_aura_critical'}.png", 116), cxm, cym + 1)
        else:
            txt(d, (cxm, cym - 17), "узор кольца:", 12, MUTED, False, "ma")
            txt(d, (cxm, cym + 1), "в LK-ART-02", 13, INK, True, "ma")
        d = ImageDraw.Draw(c, "RGBA")
        txt(d, (ex + cw / 2, ey + 264), "кольцо:", 12, MUTED, False, "ma")
        txt(d, (ex + cw / 2, ey + 280), pat, 13, INK, True, "ma")
        txt(d, (ex + cw / 2, ey + 304), f"глиф: {glyph}", 13, INK, False, "ma")

    # ------------------------------------------------ transient activation strip (no persistent arc)
    txt(d, (36, ay0), "Активация синергии — кратковременная вспышка у основания: 6 кадров × 60 мс = 360 мс, без цикла", 21, INK, True)
    txt(d, (W - 36, ay0 + 5), "После вспышки остаётся только кольцо (справа); в покое частиц и дуг нет.", 15, MUTED, False, "ra")
    strips = [
        (ay1, "active · Поджог", "1 кольцо + 1 бейдж", ACT_IGNITE, RING_IGNITE, ["variant_B/synergy/badge_ignite.png"]),
        (ay2, "combined · Поджог + Крит. удар", "2 кольца + 2 бейджа", ACT_COMBINED, RING_COMBINED,
         ["variant_B/synergy/badge_ignite.png", "variant_B/synergy/badge_critical.png"]),
    ]
    for (row_y, lab1, lab2, frames, ring_rel, badges) in strips:
        rrect(d, (36, row_y, W - 36, row_y + strip_h - 6), 16, fill=rgba("#F7EDD8"), outline=rgba("#C9B58C"), width=2)
        txt(d, (54, row_y + 14), lab1, 18, INK, True)
        txt(d, (54, row_y + 42), lab2, 14, MUTED)
        txt(d, (54, row_y + 62), "старт: кольцо + вспышка →", 14, MUTED)
        txt(d, (54, row_y + 84), "конец: только кольцо", 14, INK, True)
        for k, rel in enumerate(frames):
            fx_ = 420 + k * 122
            chip(d, fx_ + 55, row_y + 8 + 55, 118, 118, GRASS, 14, outline=rgba("#739453"), width=2)
            put_ground(c, fit(rel, 110), fx_ + 55, row_y + 8 + 55 + 1)
            d = ImageDraw.Draw(c, "RGBA")
            txt(d, (fx_ + 55, row_y + 126), f"кадр {k + 1}", 13, MUTED, True, "ma")
            txt(d, (fx_ + 55, row_y + 144), f"{k * 60}–{(k + 1) * 60} мс", 12, MUTED, False, "ma")
        # arrow + steady final state (ring + slime + compact badges)
        ax_ = 420 + 6 * 122 + 6
        txt(d, (ax_ + 12, row_y + 70), "→", 30, INK, True, "ma")
        tx0, ty0 = ax_ + 40, row_y - 2
        chip(d, tx0 + 84, ty0 + 82, 168, 164, GRASS, 16, outline=rgba("#739453"), width=3)
        place_unit(c, SLIME, ring_rel, badges, tx0 + 84, ty0 + 114, 128, badge_scale=BADGE_SCALE_FIELD)
        d = ImageDraw.Draw(c, "RGBA")
        txt(d, (tx0 + 84, row_y + 146), "после вспышки (в игре ≈ 24 px бейджи)", 12, MUTED, True, "ma")

    # ------------------------------------------------ notes
    rrect(d, (36, ny, W - 36, ny + box_h), 16, fill=rgba("#E7D7B4"), outline=rgba("#C9B58C"), width=2)
    yy = ny + 10
    for wl in wrapped_notes:
        for k, ln in enumerate(wl):
            txt(d, (52, yy), ("•  " if k == 0 else "    ") + ln, 14, INK)
            yy += 22
    txt(d, (36, H - 32), "Кольца chain/explosion/vampirism/gold_vein/pure_resonance в эталоне не экспортировались — показаны их бейджи и описание узоров; "
                         "экспорт остальных колец входит в LK-ART-02. Машинные проверки — art/LK-ART-01/qa/qa_report.md.", 14, MUTED)
    out = REV / "06_synergy_board.png"
    c.convert("RGB").save(out, "PNG", optimize=True)
    return out


# ============================================================================ 14 before / after (LK-ART-01 -> LK-ART-01.1)
def _legacy_put(c, name, x, y, size):
    im = Image.open(REV / "legacy" / name).convert("RGBA")
    if im.size != (size, size):
        im = im.resize((size, size), Image.LANCZOS)
    put(c, im, x, y)


def board_synergy_compare():
    W, H = 1720, 850
    c = canvas(W, H, PARCH)
    d = header(c, "LK-ART-01.1 · Сравнение визуализации синергий: было (LK-ART-01) → стало (LK-ART-01.1)",
               "Слева — старая визуализация: постоянная дуга над слизнем, крупный бейдж (52 px) у головы, кольцо и под цветком. "
               "Справа — новая: кольцо под слизнем, бейджи (28 px) у основания, дуг нет.")
    pw = (W - 72 - 16) / 2
    rows = [
        ("active", "active · одна связь (Поджог)",
         "было: кольцо + дуга + бейдж 52 px у головы",
         "стало: кольцо + бейдж 28 px у основания, без дуги"),
        ("combined", "combined · две связи (Поджог + Критический удар)",
         "было: 2 кольца + 2 дуги + 2 бейджа 52 px",
         "стало: 2 кольца + 2 бейджа 28 px у основания"),
    ]
    y0, rh = 108, 332
    for r, (key, title, lab_old, lab_new) in enumerate(rows):
        ry = y0 + r * rh
        for col, (mode, tag, tag_fill, lab) in enumerate((("old", "БЫЛО · LK-ART-01", "#8E3A2A", lab_old),
                                                          ("new", "СТАЛО · LK-ART-01.1", "#3F6B44", lab_new))):
            bx = 36 + col * (pw + 16)
            rrect(d, (bx, ry, bx + pw, ry + rh - 14), 18, fill=rgba("#F7EDD8" if mode == "new" else "#EFE2C6"),
                  outline=rgba("#8C6A45" if mode == "old" else "#739453"), width=3)
            rrect(d, (bx + 16, ry + 12, bx + 16 + 214, ry + 40), 10, fill=rgba(tag_fill), outline=rgba(INK), width=2)
            txt(d, (bx + 16 + 107, ry + 26), tag, 15, CREAM, True, "mm")
            txt(d, (bx + 244, ry + 14), title, 19, INK, True)
            txt(d, (bx + 244, ry + 40), lab, 14, MUTED)
            st = STATE_SCENES[key]
            cell, S = 160, 200
            fy = ry + 66
            fx = bx + 18 + (pw - 36 - 2 * cell) / 2
            rrect(d, (bx + 16, fy, bx + pw - 16, fy + 194), 14, fill=rgba("#2E4636"))
            for k in range(2):
                chip(d, fx + (k + 0.5) * cell, fy + cell / 2, cell - 8, cell - 8, GRASS, 18, outline=rgba("#739453"), width=2)
            gxm = (fx + 0.5 * cell, fy + 0.5 * cell + 0.16 * cell)
            gxf = (fx + 1.5 * cell, fy + 0.5 * cell + 0.16 * cell)
            d.line([(gxm[0] + 30, gxm[1] - 6), (gxf[0] - 30, gxf[1] - 6)], fill=rgba(INK, 150), width=8)
            d.line([(gxm[0] + 30, gxm[1] - 6), (gxf[0] - 30, gxf[1] - 6)], fill=rgba("#F7B55D"), width=4)
            if key == "combined":
                d.line([(gxm[0] + 34, gxm[1] + 8), (gxf[0] - 34, gxf[1] + 8)], fill=rgba(INK, 150), width=7)
                for t in np.linspace(0.12, 0.88, 7):
                    px_ = gxm[0] + 34 + (gxf[0] - 34 - gxm[0] - 34) * t
                    d.ellipse([px_ - 2.6, gxm[1] + 8 - 2.6, px_ + 2.6, gxm[1] + 8 + 2.6], fill=rgba("#E7B74B"))
            if mode == "old":
                halo = "halo_active_ignite.png" if key == "active" else "halo_combined_ignite_critical.png"
                left, top = gxm[0] - S / 2, gxm[1] - 218 / 256 * S
                put(c, fit(st["ring"], S), left, top)
                put(c, fit(st["slime"], S), left, top)
                _legacy_put(c, halo, left, top, S)
                bs = int(round(S * 0.26))
                for i, b in enumerate(st["badges"]):
                    put(c, fit(b, bs), left + S * 0.70 + i * (bs * 0.55), top + S * 0.17 - i * (bs * 0.12))
                place_unit(c, st["flower"], st["ring"], [], gxf[0], gxf[1], S)
            else:
                place_unit(c, st["slime"], st["ring"], st["badges"], gxm[0], gxm[1], S)
                place_unit(c, st["flower"], st["flower"], [], gxf[0], gxf[1], S)
            d = ImageDraw.Draw(c, "RGBA")
            txt(d, (gxm[0], fy + cell + 4), "слизень-защитник", 13, "#DCE7C9", True, "ma")
            txt(d, (gxf[0], fy + cell + 4), "цветок синергии", 13, "#DCE7C9", True, "ma")
    txt(d, (36, H - 70), "«Было» воспроизведено по раскладке LK-ART-01 из review/legacy/ (дуги halo_*.png, старые доски 06/07/08); кольца на обеих сторонах — текущий экспорт "
                          "(в комбинированном внутреннее кольцо 66×17 вместо 79×20,5).", 14, MUTED)
    txt(d, (36, H - 44), "Смотреть: исчезла ли перегрузка над слизнем; читается ли состояние по кольцу и бейджам у основания; не теряются ли глифы бейджей на 24–32 px; "
                         "не мешают ли бейджи кольцу, цветку и линии связи.", 15, INK)
    out = REV / "14_synergy_before_after.png"
    c.convert("RGB").save(out, "PNG", optimize=True)
    return out


# ============================================================================ 09 icons & badges sizes
def board_icons():
    W, H = 1720, 850
    c = canvas(W, H, PARCH)
    d = header(c, "LK-ART-01 · Иконка способности, бейджи и сердце в разных размерах",
               "Один источник 256×256, уменьшение Lanczos. Иконка способности «Поджог» = большой медальон с тем же глифом-пламенем, что и бейдж.")
    y = 112
    x = 36
    txt(d, (x, y), "Иконка способности «Поджог» (icon_ability_ignite.png; в реестре — icon_element_fire)", 18, INK, True)
    chip(d, x + 132, y + 28 + 132, 270, 270, "#F7EDD8", 18)
    put(c, fit(ICON, 256), x + 4, y + 32)
    xx = x + 292
    for sz in (128, 96, 64, 48, 32):
        chip(d, xx + sz / 2, y + 28 + 132 - sz / 2, sz + 10, sz + 10, "#F7EDD8", 12)
        put(c, fit(ICON, sz), xx, y + 28 + 132 - sz)
        txt(d, (xx + sz / 2, y + 28 + 132 + 4), f"{sz}", 14, MUTED, True, "ma")
        xx += sz + 20
    # heart
    hx = xx + 20
    txt(d, (hx, y), "Сердце королевства", 18, INK, True)
    chip(d, hx + 76, y + 28 + 76, 162, 162, "#F7EDD8", 16)
    put(c, fit(HEART, 148), hx + 2, y + 28 + 4)
    hx2 = hx + 170
    for sz in (96, 64, 40, 28):
        chip(d, hx2 + sz / 2, y + 28 + 76, sz + 8, sz + 8, "#F7EDD8", 10)
        put(c, fit(HEART, sz), hx2, y + 28 + 76 - sz / 2)
        hx2 += sz + 16
    # badges row
    y2 = y + 336
    txt(d, (36, y2), "Компактные бейджи эффектов: 128 px, ниже — 44 / 32 / 24 px (у основания юнита на поле — 24–28 px, в HUD — 32–38 px)", 18, INK, True)
    cw = (W - 72) / 7
    for i, (eff, ru, grp, pat, glyph) in enumerate(EFFECTS_RU):
        ex = 36 + i * cw
        rrect(d, (ex + 4, y2 + 30, ex + cw - 8, y2 + 330), 16, fill=rgba("#F7EDD8"), outline=rgba("#C9B58C"), width=2)
        put_center(c, fit(f"variant_B/synergy/badge_{eff}.png", 128), ex + cw / 2, y2 + 30 + 72)
        d = ImageDraw.Draw(c, "RGBA")
        bx = ex + cw / 2 - 68
        for sz in (44, 32, 24):
            chip(d, bx + sz / 2, y2 + 30 + 172, sz + 8, sz + 8, GRASS if sz == 32 else "#3D5641", 10)
            put(c, fit(f"variant_B/synergy/badge_{eff}.png", sz), bx, y2 + 30 + 172 - sz / 2)
            bx += sz + 14
        txt(d, (ex + cw / 2, y2 + 30 + 214), ru, 16, INK, True, "ma")
        txt(d, (ex + cw / 2, y2 + 30 + 236), glyph, 13, MUTED, False, "ma")
        txt(d, (ex + cw / 2, y2 + 30 + 256), pat.split(" + ")[0], 12, MUTED, False, "ma")
    txt(d, (36, H - 36), "Смотреть: на 24–32 px должен оставаться узнаваемым глиф, а не ободок; свечение не должно «замыливать» диск. Цветовой тон кольца дублирует глиф, но не заменяет его.", 14, MUTED)
    out = REV / "09_icons_badges.png"
    c.convert("RGB").save(out, "PNG", optimize=True)
    return out


# ============================================================================ GIF previews
def _gif(frames, out, durations, bg=PATH):
    ims = []
    for f in frames:
        base = canvas(f.width, f.height, bg)
        put(base, f, 0, 0)
        ims.append(base.convert("RGB"))
    ims[0].save(out, "GIF", save_all=True, append_images=ims[1:], duration=durations, loop=0, disposal=2, optimize=False)
    return out


def make_gifs():
    out = []
    idle = [fit(f"variant_B/anim/idle_frames/slime_fire_lv01_idle_0{i}.png", 256) for i in range(1, 7)]
    out.append(_gif(idle, REV / "10_idle_preview.gif", [125] * 6, GRASS))
    atk = [fit(f"variant_B/anim/attack_frames/slime_fire_lv01_attack_0{i}.png", 256) for i in range(1, 8)]
    out.append(_gif(atk, REV / "11_attack_preview.gif", [80, 80, 80, 80, 80, 80, 600], GRASS))
    imp = [fit(f"variant_B/anim/impact_frames/vfx_impact_fire_0{i}.png", 256) for i in range(1, 7)]
    out.append(_gif(imp, REV / "12_impact_preview.gif", [60, 60, 60, 60, 60, 600], PATH))
    proj = [fit(f"variant_B/anim/projectile_frames/projectile_fire_0{i}.png", 256) for i in range(1, 5)]
    out.append(_gif(proj, REV / "13_projectile_preview.gif", [100] * 4, GRASS))
    return out


def main():
    REV.mkdir(parents=True, exist_ok=True)
    made = [board_variants(), board_cast(), board_silhouettes(), board_scale(), board_animations(), board_synergy(),
            board_icons(), board_synergy_compare()]
    made += make_gifs()
    for p in made:
        print("OK", p.relative_to(ART).as_posix(), p.stat().st_size)


if __name__ == "__main__":
    main()
