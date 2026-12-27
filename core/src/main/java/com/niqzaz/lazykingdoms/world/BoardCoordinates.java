package com.niqzaz.lazykingdoms.world;

/** Converts bottom-origin board world coordinates into top-origin grid cells. */
public final class BoardCoordinates {
    private BoardCoordinates() {}
    public static Cell cellAt(double x, double y, Grid grid) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || x < 0 || y < 0
                || x >= grid.width() || y >= grid.height()) return null;
        return new Cell((int)Math.floor(x), grid.height()-1-(int)Math.floor(y));
    }
    public static float centerX(Cell cell) { return cell.col()+0.5f; }
    public static float centerY(Cell cell, Grid grid) { return grid.height()-cell.row()-0.5f; }
}
