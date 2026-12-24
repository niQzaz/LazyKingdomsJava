package com.niqzaz.lazykingdoms.ui;

import org.junit.Test;
import static org.junit.Assert.*;

/** Pure-Java wide/compact battle layout thresholds and board margins (LK-07A.3a.1). */
public class BattleLayoutTest {
    @Test public void wideLayoutAt1280x720() {
        var m=BattleLayout.of(1280,720,1f);
        assertEquals(1280f,m.width(),1e-3f);
        assertTrue(m.wide());
        assertEquals(230f,m.sideMargin(),0f);
        assertEquals(164f,m.boardFloor(),0f);
        assertEquals(606f,m.boardTop(),0f);
        assertEquals(442f,m.boardHeight(),0f);
        assertEquals(230f,m.boardLeft(),0f);
        assertEquals(1050f,m.boardRight(),0f);
    }

    @Test public void logicalHeightStays720AndWidthFollowsAspectWithinClamp() {
        assertEquals(720f,BattleLayout.HEIGHT,0f);
        // 16:9 at a large physical resolution still yields 1280 logical units.
        assertEquals(1280f,BattleLayout.of(1920,1080,1f).width(),1e-3f);
        assertEquals(1280f,BattleLayout.of(2560,1440,1f).width(),1e-3f);
        // Very narrow: clamped up to the 960 minimum, compact with the higher board floor.
        var narrow=BattleLayout.of(800,600,1f);
        assertEquals(960f,narrow.width(),1e-3f);assertFalse(narrow.wide());
        assertEquals(24f,narrow.sideMargin(),0f);assertEquals(204f,narrow.boardFloor(),0f);
        assertEquals(402f,narrow.boardHeight(),0f);
        // Ultra-wide: clamped to 1760 and still wide.
        var ultrawide=BattleLayout.of(3440,720,1f);
        assertEquals(1760f,ultrawide.width(),1e-3f);assertTrue(ultrawide.wide());
        assertEquals(442f,ultrawide.boardHeight(),1e-3f);
        assertEquals(1760f-230f,ultrawide.boardRight(),0f);
    }

    @Test public void compactAt1000x650AndPhoneClassDensityForcesCompact() {
        var m=BattleLayout.of(1000,650,1f);
        assertEquals(720f*1000f/650f,m.width(),1e-3f);
        assertFalse(m.wide());
        assertEquals(24f,m.sideMargin(),0f);
        assertEquals(204f,m.boardFloor(),0f);
        assertEquals(402f,m.boardHeight(),0f);

        // 1280 logical width, but only 610dp physical width: must use the compact tabs.
        assertFalse(BattleLayout.of(1280,720,2.1f).wide());
        assertEquals(24f,BattleLayout.of(1280,720,2.1f).sideMargin(),0f);
        // Exactly 640dp is enough for the wide two-column layout.
        assertTrue(BattleLayout.of(1280,720,2.0f).wide());
        assertEquals(230f,BattleLayout.of(1280,720,2.0f).sideMargin(),0f);
        // Variable density/zero safety: never divides by zero.
        assertTrue(BattleLayout.of(1920,1080,0f).wide());
    }

    @Test public void wideRequiresBothLogicalWidthAndDpWidth() {
        // 1200x720 logical width is below 1279: compact even at density 1.
        var m=BattleLayout.of(1200,720,1f);
        assertEquals(1200f,m.width(),1e-3f);assertFalse(m.wide());
        assertEquals(24f,m.sideMargin(),0f);
        // 4:3 at 960x720 is compact.
        assertFalse(BattleLayout.of(960,720,1f).wide());
        // Invalid safe areas are programming errors.
        for(int[] bad:new int[][]{{0,720},{-1,720},{1280,0},{1280,-1}}){
            try{BattleLayout.of(bad[0],bad[1],1f);fail("Expected rejection for "+bad[0]+"x"+bad[1]);}
            catch(IllegalArgumentException expected){}
        }
    }
}
