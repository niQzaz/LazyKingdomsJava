package com.niqzaz.lazykingdoms.ui;

import com.badlogic.gdx.graphics.Color;

/**
 * Storybook Fantasy visual foundation tokens (LK-07A.3a.1).
 *
 * <p>Baseline palette, interaction states, spacing, radii, typography scale and motion timings
 * live here so screens and renderers refer to a single vocabulary. The values are tuned for the
 * procedural fallback graphics that ship in 0.11.0-dev; final Figma colours must be reconciled
 * with the Art Bible variables when the Storybook Fantasy assets are exported (LK-07A.3a.2).
 * Tokens are read-only by convention: never mutate the shared {@link Color} instances.</p>
 */
public final class DesignTokens {
    private DesignTokens() {}

    // ---- Surfaces & text -------------------------------------------------------------------
    public static final Color BACKGROUND=Color.valueOf("0B232B");
    public static final Color INK=Color.valueOf("382012");
    public static final Color PARCHMENT=Color.valueOf("FFF1CE");
    public static final Color MUTED_TEXT=Color.valueOf("D3DCCF");
    /** Dark stained-wood panel behind HUD and bottom bars. */
    public static final Color PANEL=Color.valueOf("102E35");
    public static final Color PANEL_EDGE=Color.valueOf("A18252");

    // ---- Buttons & cards -------------------------------------------------------------------
    /** Warm ochre primary call to action (Start wave, Move, Continue). */
    public static final Color CTA=Color.valueOf("F3B951"), CTA_PRESSED=Color.valueOf("D99739"), CTA_HOVER=Color.valueOf("FAD783");
    public static final Color CTA_EDGE=Color.valueOf("FFE199");
    /** Calm forest secondary action (Back, Sell, Cancel). */
    public static final Color SECONDARY=Color.valueOf("20484A"), SECONDARY_PRESSED=Color.valueOf("123339"), SECONDARY_HOVER=Color.valueOf("326062");
    public static final Color SECONDARY_EDGE=Color.valueOf("B2925A");
    /** Selected card: soft teal fill + cream edge + caption; never colour alone. */
    public static final Color CARD_SELECTED=Color.valueOf("83BDC2"), CARD_SELECTED_PRESSED=Color.valueOf("69A2A8"), CARD_SELECTED_HOVER=Color.valueOf("9BCDD1");
    public static final Color CARD_SELECTED_EDGE=Color.valueOf("E7F4EE");
    /** Locked or unaffordable card/button: muted wood with readable warm-grey text. */
    public static final Color DISABLED=Color.valueOf("253C40"), DISABLED_EDGE=Color.valueOf("65736B");
    public static final Color DISABLED_TEXT=Color.valueOf("C1C5B3");
    /** Board interaction highlight (outline/range/focus). */
    public static final Color SELECTED=Color.valueOf("548BBD"), SELECTED_PRESSED=Color.valueOf("3F739F"), SELECTED_HOVER=Color.valueOf("68A0D2");
    public static final Color WARNING=Color.valueOf("B34F46");
    public static final Color OK=Color.valueOf("72B77A");

    // ---- Map cells, defenders & elements ---------------------------------------------------
    public static final Color GRASS=Color.valueOf("A8C77B"), GRASS_ALT=Color.valueOf("B3CD86"), GRASS_EDGE=Color.valueOf("66816A");
    public static final Color PATH=Color.valueOf("D9BB85"), PATH_EDGE=Color.valueOf("A98B5B");
    public static final Color AVAILABLE=Color.valueOf("D5E5AE"), INVALID=Color.valueOf("C9584B");
    public static final Color FIRE=Color.valueOf("D96A3A"), FIRE_LIGHT=Color.valueOf("F7B55D"), FLOWER=Color.valueOf("F8E7AB");
    public static final Color STEM=Color.valueOf("597A4B"), CORE=Color.valueOf("D47773"), GOLD=Color.valueOf("E7B74B");
    public static final Color WATER=Color.valueOf("548BBD"), NATURE=Color.valueOf("72B77A"), ELECTRIC=Color.valueOf("EACA54"), DARK=Color.valueOf("987AC6");
    public static final Color SOFT_TEAL=Color.valueOf("83BDC2"), MUTED_VIOLET=Color.valueOf("A49ABB");

    // ---- Translucent feedback (used with GL blending enabled by the renderer) --------------
    public static final Color SHADOW=new Color(0.07f,0.05f,0.04f,0.34f);
    public static final Color VALID_TINT=new Color(0.96f,0.98f,0.86f,0.22f);
    public static final Color INVALID_TINT=new Color(0.79f,0.35f,0.29f,0.42f);

    // ---- Spacing, radii, borders, touch targets (virtual units at 720 logical height) ------
    public static final float SPACE_1=4, SPACE_2=8, SPACE_3=12, SPACE_4=16, SPACE_5=24;
    public static final float RADIUS_SMALL=12, RADIUS_LARGE=20;
    public static final float MIN_TOUCH_DP=48;
    public static final float BORDER_THIN=2f, BORDER_STRONG=3f;

    // ---- Typography scale (font scale applied to the bundled Nunito face) ------------------
    public static final float FONT_TITLE=0.68f, FONT_HUD=0.58f, FONT_BODY=0.49f, FONT_BUTTON=0.58f,
            FONT_CARD=0.42f, FONT_CARD_COMPACT=0.36f, FONT_SMALL=0.34f, FONT_FEEDBACK=0.49f;

    // ---- Motion timings in milliseconds ----------------------------------------------------
    public static final long ANIM_FAST_MS=90, ANIM_NORMAL_MS=220, HOLD_PREVIEW_MS=280;
    public static final long ANIM_FAST_REDUCED_MS=40, ANIM_NORMAL_REDUCED_MS=90;
}
