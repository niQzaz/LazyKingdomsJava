package com.niqzaz.lazykingdoms.presentation;

import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/** Pure geometry/layout checks for the art path (no GL context needed). */
public class BoardRendererGeometryTest {
    private static final List<Cell> QUIET = List.of(new Cell(0, 1), new Cell(1, 1), new Cell(2, 1), new Cell(3, 1),
            new Cell(3, 2), new Cell(4, 2), new Cell(5, 2), new Cell(6, 2), new Cell(7, 2));

    @Test public void artBackgroundOnlyFitsQuietPathLayout() {
        assertTrue(BoardRenderer.supportsArtBackground(new Grid(8, 4, QUIET, Set.of())));
        assertFalse("blocked cells need the procedural background", BoardRenderer.supportsArtBackground(new Grid(8, 4, QUIET, Set.of(new Cell(0, 0)))));
        List<Cell> straightTop = new ArrayList<>();
        for (int col = 0; col < 8; col++) straightTop.add(new Cell(col, 0));
        assertFalse("different route needs the procedural background", BoardRenderer.supportsArtBackground(new Grid(8, 4, straightTop, Set.of())));
        List<Cell> lowerDetour = List.of(new Cell(0, 1), new Cell(1, 1), new Cell(2, 1), new Cell(2, 2), new Cell(2, 3),
                new Cell(3, 3), new Cell(4, 3), new Cell(5, 3), new Cell(6, 3), new Cell(7, 3));
        assertFalse("same size but another route", BoardRenderer.supportsArtBackground(new Grid(8, 4, lowerDetour, Set.of())));
        assertFalse(BoardRenderer.supportsArtBackground(null));
    }

    @Test public void badgeCentresFlankTheFrontOfTheRingAt58Degrees() {
        float gx = 3f, gy = 1.5f;
        float bs = BoardRenderer.SPRITE_SIZE * SynergyVisual.BADGE_TO_SPRITE;
        assertEquals(0.234375f, bs, 1e-6f); // 24 px in the 128 px field preview, 1.25-cell canvas
        double angle = Math.toRadians(58);
        double dx = BoardRenderer.RING_OUTER_RX * Math.cos(angle) + bs * SynergyVisual.BADGE_GAP;
        double dy = BoardRenderer.RING_OUTER_RY * Math.sin(angle) + bs * SynergyVisual.BADGE_GAP;
        float[] one = BoardRenderer.badgeCentre(gx, gy, 0, 1, bs);
        assertEquals(gx + dx, one[0], 1e-5f);              // n=1: right-front only
        assertEquals(gy - dy, one[1], 1e-5f);
        float[] first = BoardRenderer.badgeCentre(gx, gy, 0, 2, bs);
        float[] second = BoardRenderer.badgeCentre(gx, gy, 1, 2, bs);
        assertEquals(gx + dx, first[0], 1e-5f); assertEquals(gy - dy, first[1], 1e-5f);   // first (outer) right-front
        assertEquals(gx - dx, second[0], 1e-5f); assertEquals(gy - dy, second[1], 1e-5f); // second (inner) left-front
        // Badges sit at the base, below the cell centre, never over the head.
        assertTrue(one[1] < gy);
        // Ring contour constants match the approved 102×27 outer and 66×17 inner ellipses (256 px canvas).
        assertEquals(102f / 256f * 1.25f, BoardRenderer.RING_OUTER_RX, 1e-6f);
        assertEquals(27f / 256f * 1.25f, BoardRenderer.RING_OUTER_RY, 1e-6f);
        assertEquals(66f / 256f * 1.25f, BoardRenderer.RING_INNER_RX, 1e-6f);
        assertEquals(17f / 256f * 1.25f, BoardRenderer.RING_INNER_RY, 1e-6f);
        // Ground pivot: [128,218] on a 256 canvas = 38/256 from the bottom; 1.25 cells tall.
        assertEquals(38f / 256f, BoardRenderer.PIVOT_Y, 1e-6f);
    }
}
