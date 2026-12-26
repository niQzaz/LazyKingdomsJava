"""Three storybook execution variants (A/B/C) as parameter sets.

They share one drawing skeleton (same subject, palette family, silhouette
language, pivot and canvas) and differ in detail level, material treatment,
lighting and finish. Variant B is the recommended reference.
"""
from dataclasses import dataclass


@dataclass(frozen=True)
class Style:
    key: str
    name_ru: str
    name_en: str
    detail: int          # 1 = ink & wash, 2 = gouache, 3 = illuminated vellum
    outer: float         # outer contour width @256 canvas
    inner: float         # interior line width
    use_gradients: bool
    glow: bool           # soft glows / rim light
    gold: bool           # gold-leaf accents, filigree, stipple
    grain: float         # per-pixel grain amplitude (post-process)
    lowfreq: float       # coarse wash amplitude (post-process)
    edge: float          # pigment pooling along inner alpha edge (post-process)
    uniform_ink: bool    # True -> single INK colour contour (variant A)
    seed: int

    @property
    def line(self):
        return "#2E241C" if self.uniform_ink else None


STYLES = {
    "A": Style("A", "Перо и заливка", "Ink & Wash", 1, 4.8, 3.6, False, False, False, 0.0, 0.0, 0.0, True, 101),
    "B": Style("B", "Гуашь и перо", "Gouache Storybook", 2, 5.6, 4.0, True, True, False, 3.2, 3.0, 0.14, False, 202),
    "C": Style("C", "Иллюминированный пергамент", "Illuminated Vellum", 3, 6.0, 4.2, True, True, True, 4.0, 4.0, 0.18, False, 303),
}
