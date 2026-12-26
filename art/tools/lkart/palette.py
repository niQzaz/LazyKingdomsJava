"""Single source of colour truth for the LK-ART reference art.

Base tokens mirror core/src/main/java/com/niqzaz/lazykingdoms/ui/DesignTokens.java
(0.11.0-dev). Extended "art ramps" are additive shades used only by illustrations;
they are recorded in docs/ART_BIBLE.md. If DesignTokens change, update TOKENS here.
"""

# ---- DesignTokens (verbatim from DesignTokens.java) -----------------------------------------
TOKENS = {
    "BACKGROUND": "#263B2D", "INK": "#2E241C", "PARCHMENT": "#F3E6C9", "MUTED_TEXT": "#CFC3A5",
    "PANEL": "#33291F", "PANEL_EDGE": "#5B4631",
    "CTA": "#D6A36B", "CTA_PRESSED": "#B88550", "CTA_HOVER": "#E3B782", "CTA_EDGE": "#8E6236",
    "SECONDARY": "#405F42", "SECONDARY_PRESSED": "#304B33", "SECONDARY_HOVER": "#52754C", "SECONDARY_EDGE": "#2A3D2A",
    "CARD_SELECTED": "#83BDC2", "CARD_SELECTED_PRESSED": "#69A2A8", "CARD_SELECTED_HOVER": "#9BCDD1", "CARD_SELECTED_EDGE": "#E7F4EE",
    "DISABLED": "#4B4339", "DISABLED_EDGE": "#3A332B", "DISABLED_TEXT": "#A99E8A",
    "SELECTED": "#548BBD", "SELECTED_PRESSED": "#3F739F", "SELECTED_HOVER": "#68A0D2",
    "WARNING": "#B34F46", "OK": "#72B77A",
    "GRASS": "#A8C77B", "GRASS_ALT": "#B3CD86", "GRASS_EDGE": "#739453",
    "PATH": "#D9BB85", "PATH_EDGE": "#A98B5B", "AVAILABLE": "#D5E5AE", "INVALID": "#C9584B",
    "FIRE": "#D96A3A", "FIRE_LIGHT": "#F7B55D", "FLOWER": "#F8E7AB",
    "STEM": "#597A4B", "CORE": "#D47773", "GOLD": "#E7B74B",
    "WATER": "#548BBD", "NATURE": "#72B77A", "ELECTRIC": "#EACA54", "DARK": "#987AC6",
    "SOFT_TEAL": "#83BDC2", "MUTED_VIOLET": "#A49ABB",
}
T = TOKENS


def hex_to_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def rgba(h, a):
    r, g, b = hex_to_rgb(h)
    return f"rgba({r},{g},{b},{a})"


def mix(h1, h2, t):
    """Linear mix of two hex colours, t=0 -> h1, t=1 -> h2."""
    a, b = hex_to_rgb(h1), hex_to_rgb(h2)
    return "#%02X%02X%02X" % tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def luminance(h):
    r, g, b = [c / 255.0 for c in hex_to_rgb(h)]
    f = lambda c: c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4
    return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b)


def contrast(h1, h2):
    l1, l2 = luminance(h1), luminance(h2)
    hi, lo = max(l1, l2), min(l1, l2)
    return (hi + 0.05) / (lo + 0.05)


# ---- Extended art ramps (additive; documented in ART_BIBLE.md) ------------------------------
# ramp keys: light (lit face), base (token), shadow (lower right), deep (ambient occlusion),
# line (ink contour tinted per element), glow (emission), hi (specular)
RAMPS = {
    "fire":     dict(hi="#FFF3C4", light="#FBC177", base=T["FIRE"], shadow="#A8432B", deep="#6E2A22", line="#3A1D18", glow="#FFD36B", dark="#8E3A2A", mid="#EA8B4C"),
    "water":    dict(hi="#EAF9FF", light="#9AD4EE", base=T["WATER"], shadow="#35638F", deep="#223F63", line="#16283C", glow="#8FE3FF", dark="#2C5078", mid="#6FAED8"),
    "nature":   dict(hi="#F1FAD9", light="#B4E096", base=T["NATURE"], shadow="#4A8A5C", deep="#2C5741", line="#18301F", glow="#D8F59A", dark="#3E7450", mid="#8FCB86"),
    "electric": dict(hi="#FFFBDD", light="#FBE98F", base=T["ELECTRIC"], shadow="#C4922C", deep="#7E5A1C", line="#3A2C12", glow="#FFF29A", dark="#B58226", mid="#F3DA6C"),
    "light":    dict(hi="#FFFFFF", light="#FFF7DE", base=T["PARCHMENT"], shadow="#D7B984", deep="#9C7B4E", line="#4A3826", glow="#FFE9A6", dark="#C9A96E", mid="#F8EBD2"),
    "dark":     dict(hi="#F0E6FF", light="#C3ABE8", base=T["DARK"], shadow="#6A4F99", deep="#3E2C63", line="#1E1633", glow="#C9A2FF", dark="#4B3575", mid="#AC90D6"),
    "enemy":    dict(hi="#EBC9CF", light="#B98597", base="#8C5A6E", shadow="#643B50", deep="#3F2434", line="#24141D", glow="#FFD166", dark="#4E2C3F", mid="#A26F84"),
    "nature_flower": dict(hi="#F1FAD9", light="#C4EBA0", base="#8FD08A", shadow="#5FA873", deep="#3E7450", line="#18301F", glow="#FFE9A6", dark="#4E8A5C", mid="#A9DD95"),
}
