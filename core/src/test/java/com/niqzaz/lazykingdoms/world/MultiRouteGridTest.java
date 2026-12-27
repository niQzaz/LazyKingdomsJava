package com.niqzaz.lazykingdoms.world;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class MultiRouteGridTest {
    private static Cell c(int x,int y){return new Cell(x,y);}
    private static final List<Cell> A=List.of(c(0,0),c(1,0),c(1,1),c(2,1),c(3,1));
    private static final List<Cell> B=List.of(c(0,2),c(1,2),c(1,1),c(2,1),c(3,1));
    @Test public void sharedSuffixAndRoadUnionAreImmutable(){
        var draft=new ArrayList<>(B);
        var g=Grid.withRoutes(4,3,List.of(A,draft),Set.of(c(3,2)));
        draft.clear();assertEquals(B,g.route(1));
        assertEquals(2,g.routeCount());assertEquals(c(3,1),g.goal());
        assertEquals(List.of(c(0,0),c(0,2)),g.entries());
        assertEquals(7,g.roadCells().size());assertEquals(6,g.roadEdges().size());
        for(var path:g.routes())for(var c:path){assertTrue(g.road(c));assertFalse(g.buildable(c));}
        assertFalse(g.buildable(c(3,2)));assertTrue(g.buildable(c(0,1)));
        assertThrows(UnsupportedOperationException.class,()->g.routes().clear());
        assertThrows(UnsupportedOperationException.class,()->g.route(1).clear());
        assertThrows(UnsupportedOperationException.class,()->g.roadEdges().clear());
    }
    @Test public void interpolatesEachEntranceAndCommonGoal(){
        var g=Grid.withRoutes(4,3,List.of(A,B),Set.of());
        assertEquals(new Grid.RoutePoint(.5,.5),g.positionAt(0,0));
        assertEquals(new Grid.RoutePoint(.5,2.5),g.positionAt(1,-5));
        assertEquals(new Grid.RoutePoint(1.5,2),g.positionAt(1,1.5));
        assertEquals(new Grid.RoutePoint(1.5,1),g.positionAt(0,1.5));
        assertEquals(new Grid.RoutePoint(3.5,1.5),g.positionAt(0,100));
        assertEquals(g.positionAt(0,100),g.positionAt(1,100));
    }
    @Test public void rejectsInvalidRoutesAndSharedEntryOrGoal(){
        assertThrows(IllegalArgumentException.class,()->Grid.withRoutes(4,3,List.of(),Set.of()));
        assertThrows(IllegalArgumentException.class,()->Grid.withRoutes(4,3,List.of(A,B,A,B),Set.of()));
        assertThrows(IllegalArgumentException.class,()->Grid.withRoutes(4,3,List.of(A,A),Set.of()));
        assertThrows(IllegalArgumentException.class,()->Grid.withRoutes(4,3,List.of(A,List.of(c(0,2),c(1,2))),Set.of()));
        assertThrows(IllegalArgumentException.class,()->Grid.withRoutes(4,3,List.of(A,List.of(c(0,2),c(1,1),c(2,1),c(3,1))),Set.of()));
        assertThrows(IllegalArgumentException.class,()->Grid.withRoutes(4,3,List.of(A,List.of(c(0,2),c(0,1),c(0,0),c(1,0),c(1,1),c(2,1),c(3,1))),Set.of()));
        assertThrows(IllegalArgumentException.class,()->Grid.withRoutes(4,3,List.of(A,B),Set.of(c(1,2))));
    }
    @Test public void routesMaySplitAfterJoining(){
        var a=List.of(c(0,0),c(1,0),c(1,1),c(2,1),c(3,1),c(4,1));
        var b=List.of(c(0,2),c(1,2),c(1,1),c(2,1),c(2,2),c(3,2),c(4,2),c(4,1));
        var g=Grid.withRoutes(5,3,List.of(a,b),Set.of());
        assertEquals(5,g.routeLength(0),0);assertEquals(7,g.routeLength(1),0);
        assertEquals(g.positionAt(0,3),g.positionAt(1,3));
        assertNotEquals(g.positionAt(0,4),g.positionAt(1,4));
        assertEquals(g.positionAt(0,5),g.positionAt(1,7));
    }
}
