package com.niqzaz.lazykingdoms.world;

import org.junit.Test;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.*;

public class GridTest {
    private static Grid grid() {return new Grid(4,3,List.of(new Cell(0,1),new Cell(1,1),new Cell(1,2)),Set.of(new Cell(3,0)));}
    @Test public void acceptsDifferentDimensionsAndObstacle() {
        Grid g=grid();assertEquals(4,g.width());assertEquals(3,g.height());
        assertTrue(g.buildable(new Cell(0,0)));assertFalse(g.buildable(new Cell(3,0)));
        assertFalse(g.buildable(new Cell(1,1)));assertFalse(g.buildable(new Cell(4,0)));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsDiagonalRoute() {
        new Grid(3,3,List.of(new Cell(0,0),new Cell(1,1),new Cell(2,2)),Set.of());
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsRepeatedCell() {
        new Grid(3,3,List.of(new Cell(0,0),new Cell(1,0),new Cell(0,0)),Set.of());
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsInteriorEndpoint() {
        new Grid(3,3,List.of(new Cell(0,1),new Cell(1,1)),Set.of());
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsOutsideRoute() {
        new Grid(3,3,List.of(new Cell(0,0),new Cell(-1,0),new Cell(0,0)),Set.of());
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsOverlappingObstacle() {
        new Grid(3,3,List.of(new Cell(0,0),new Cell(1,0)),Set.of(new Cell(1,0)));
    }
    @Test public void interpolatesStraightAndTurnAndClampsFinish() {
        Grid g=grid();assertEquals(2,g.routeLength(),0);
        assertEquals(new Grid.RoutePoint(.5,1.5),g.positionAt(-5));
        assertEquals(new Grid.RoutePoint(1,1.5),g.positionAt(.5));
        assertEquals(new Grid.RoutePoint(1.5,2),g.positionAt(1.5));
        assertEquals(new Grid.RoutePoint(1.5,2.5),g.positionAt(99));
    }
    @Test public void mapsTopAndBottomAndRejectsEdges() {
        Grid g=grid();
        assertEquals(new Cell(0,0),BoardCoordinates.cellAt(.5,2.5,g));
        assertEquals(new Cell(3,2),BoardCoordinates.cellAt(3.99,.01,g));
        assertNull(BoardCoordinates.cellAt(4,.5,g));assertNull(BoardCoordinates.cellAt(.5,3,g));
        assertNull(BoardCoordinates.cellAt(-.01,.5,g));assertNull(BoardCoordinates.cellAt(Double.NaN,.5,g));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsNonfiniteDistance() { grid().positionAt(Double.NaN); }
}
