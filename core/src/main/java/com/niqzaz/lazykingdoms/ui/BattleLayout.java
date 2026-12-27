package com.niqzaz.lazykingdoms.ui;

/**
 * Pure-Java layout metrics for the battle screen, extracted from PreparationScreen so the
 * wide/compact decision and the board margins are unit-testable without a GL context.
 *
 * <p>The logical UI height is always 720; the logical width follows the safe-area aspect ratio
 * and is clamped to [960, 1760]. "Wide" (left slimes column + right flowers column) requires
 * both at least 1279 logical units and at least 640 dp of physical width, so small phones use
 * the tabbed compact layout even when their aspect ratio is 16:9.</p>
 */
public final class BattleLayout {
    private BattleLayout(){}
    public static final float HEIGHT=720f, MIN_WIDTH=960f, MAX_WIDTH=1760f;
    public static final float WIDE_MIN_WIDTH=1279f, WIDE_MIN_WIDTH_DP=640f;
    public static final float WIDE_SIDE_MARGIN=230f, COMPACT_SIDE_MARGIN=24f;
    public static final float WIDE_BOARD_FLOOR=164f, COMPACT_BOARD_FLOOR=204f;
    public static final float BOARD_CEILING=606f;
    public record Metrics(float width,boolean wide,float sideMargin,float boardFloor) {
        public float boardTop(){return BOARD_CEILING;}
        public float boardHeight(){return BOARD_CEILING-boardFloor;}
        public float boardLeft(){return sideMargin;}
        public float boardRight(){return width-sideMargin;}
    }
    public static Metrics of(int safeWidth,int safeHeight,float density){
        if(safeWidth<=0||safeHeight<=0)throw new IllegalArgumentException("Positive safe area required");
        float aspect=safeWidth/(float)safeHeight;
        float width=Math.max(MIN_WIDTH,Math.min(MAX_WIDTH,HEIGHT*aspect));
        boolean wide=width>=WIDE_MIN_WIDTH&&safeWidth/Math.max(1f,density)>=WIDE_MIN_WIDTH_DP;
        return new Metrics(width,wide,wide?WIDE_SIDE_MARGIN:COMPACT_SIDE_MARGIN,wide?WIDE_BOARD_FLOOR:COMPACT_BOARD_FLOOR);
    }
}
