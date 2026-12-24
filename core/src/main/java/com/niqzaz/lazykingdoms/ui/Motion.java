package com.niqzaz.lazykingdoms.ui;

/** Lightweight presentation-only motion preferences shared by screens. */
public final class Motion {
    private static volatile boolean reduced;
    private Motion(){}
    public static boolean reduced(){return reduced||Boolean.getBoolean("lk.reducedMotion");}
    public static void setReduced(boolean value){reduced=value;}
    /** Feedback highlight duration in milliseconds; shorter when motion is reduced. */
    public static long feedbackMillis(){return reduced()?DesignTokens.ANIM_NORMAL_REDUCED_MS:DesignTokens.ANIM_NORMAL_MS;}
    /** Hold duration before the forecast appears (250–350 ms by default, configurable for tests). */
    public static long holdPreviewMillis(){
        long value=Long.getLong("lk.holdPreviewMs",DesignTokens.HOLD_PREVIEW_MS);
        return Math.max(120L,Math.min(800L,value));
    }
}
