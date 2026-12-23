package com.niqzaz.lazykingdoms.ui;

/** Lightweight presentation-only motion preferences shared by screens. */
public final class Motion {
    private static volatile boolean reduced;
    private Motion(){}
    public static boolean reduced(){return reduced||Boolean.getBoolean("lk.reducedMotion");}
    public static void setReduced(boolean value){reduced=value;}
    /** Feedback highlight duration in milliseconds; shorter when motion is reduced. */
    public static long feedbackMillis(){return reduced()?90L:220L;}
    /** Hold duration before the forecast appears (250–350 ms by default, configurable for tests). */
    public static long holdPreviewMillis(){
        long value=Long.getLong("lk.holdPreviewMs",280L);
        return Math.max(120L,Math.min(800L,value));
    }
}
