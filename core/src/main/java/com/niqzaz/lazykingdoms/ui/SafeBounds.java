package com.niqzaz.lazykingdoms.ui;

/** Graphics-independent calculation of the usable screen, in logical pixels. */
public record SafeBounds(int x, int y, int width, int height) {
    public static SafeBounds of(int width, int height, int left, int top, int right, int bottom) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Empty display");
        left = Math.max(0, Math.min(left, width - 1));
        right = Math.max(0, Math.min(right, width - left - 1));
        bottom = Math.max(0, Math.min(bottom, height - 1));
        top = Math.max(0, Math.min(top, height - bottom - 1));
        return new SafeBounds(left, bottom, width-left-right, height-top-bottom);
    }
}
