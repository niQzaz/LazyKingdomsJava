package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Outcome.*;

public class FieldMergeTest {
    private static final Cell A=new Cell(0,1), B=new Cell(1,1), C=new Cell(2,1), D=new Cell(3,1);
    private PreparationBoard board(int rank) {
        var grid=new Grid(4,3,List.of(new Cell(0,0),new Cell(1,0),new Cell(2,0),new Cell(3,0)),Set.of());
        return new PreparationBoard(grid,200,Set.of(FIRE_SLIME,WATER_SLIME,NATURE_FLOWER),Map.of(FIRE_SLIME,rank));
    }
    private long fire(PreparationBoard b,Cell c){
        assertEquals(OK,b.place(FIRE_SLIME,c));
        return b.at(c).id();
    }
    @Test public void noFreeMoveOrRefundLoop(){
        var b=board(10);long id=fire(b,A);var before=b.snapshot();
        assertEquals(MOVE_LOCKED,b.move(id,B));
        assertEquals(MOVE_LOCKED,b.drop(id,B));
        assertEquals(before,b.snapshot());
        assertEquals(20,b.refund(id));assertEquals(OK,b.remove(id));assertEquals(180,b.mana());
        assertEquals(NOT_FOUND,b.remove(id));
    }
    @Test public void lockedFormPreservesBothUnitsAndPrice(){
        var b=board(4);long a=fire(b,A),c=fire(b,C);var before=b.snapshot();
        assertEquals(FORM_LOCKED,b.place(FIRE_SLIME,A));
        assertEquals(FORM_LOCKED,b.combine(a,c));assertEquals(before,b.snapshot());
    }
    @Test public void higherFormNeedsTwoEqualsAndRankTen(){
        for(int rank:new int[]{5,9,10}){
            var b=board(rank);long a=fire(b,A);fire(b,A);
            assertEquals(DIFFERENT_FORM,b.place(FIRE_SLIME,A));
            long c=fire(b,C);assertEquals(DIFFERENT_FORM,b.combine(c,a));fire(b,C);
            var before=b.snapshot();long rev=b.boardRevision(),layout=b.layoutRevision();
            if(rank<10){
                assertEquals(FORM_LOCKED,b.combine(a,c));assertEquals(before,b.snapshot());
                assertEquals(rev,b.boardRevision());continue;
            }
            assertEquals(OK,b.combine(a,c));assertEquals(rev+1,b.boardRevision());assertEquals(layout+1,b.layoutRevision());
            assertNull(b.at(A));assertEquals(c,b.at(C).id());assertEquals(3,b.at(C).battleLevel());
            assertEquals(160,b.at(C).paidMana());assertEquals(40,b.mana());assertEquals(80,b.refund(c));
            assertEquals(NOT_FOUND,b.combine(a,c));assertEquals(MAX_LEVEL,b.place(FIRE_SLIME,C));
        }
    }
    @Test public void tapAgainCancelsThenTwoTapsMerge(){
        var b=board(5);fire(b,A);long target=fire(b,B);var s=new PlacementSelection(b);
        s.tap(A);s.tap(A);assertEquals(PlacementSelection.Mode.IDLE,s.mode());
        s.tap(A);assertEquals(OK,s.tap(B));assertNull(b.at(A));assertEquals(target,b.at(B).id());
        assertEquals(2,b.at(B).battleLevel());assertEquals(120,b.mana());
    }
    @Test public void dragPreviewIsAtomicAndWorksBetweenWaves(){
        var b=board(5);fire(b,A);fire(b,B);assertTrue(b.beginWave());assertTrue(b.finishNonFinalWave());
        var s=new PlacementSelection(b);var g=new PlacementGesture(b,s);var before=b.snapshot();
        assertTrue(g.down(0,A,0,0,0,5));g.drag(0,20,0,B);assertEquals(before,b.snapshot());
        assertEquals(PlacementGesture.Event.DRAG_COMMIT,g.up(0,B,20,0,50).event());
        assertEquals(2,b.at(B).battleLevel());assertEquals(before.mana(),b.mana());
    }
    @Test public void rejectedStaleOrCancelledDropNeverConsumesSource(){
        var b=board(10);long a=fire(b,A);fire(b,B);var s=new PlacementSelection(b);
        var g=new PlacementGesture(b,s);
        g.down(0,A,0,0,0,4);g.drag(0,40,0,B);fire(b,C);var before=b.snapshot();
        assertEquals(NOT_FOUND,g.up(0,B,40,0,80).outcome());assertEquals(before,b.snapshot());
        g.down(0,A,0,0,90,4);g.drag(0,40,0,B);g.touchCancelled(0);assertEquals(before,b.snapshot());
        assertEquals(a,b.at(A).id());
    }
    @Test public void replacedTargetOnFinalPointerMoveCannotConsumeSource(){
        var b=board(10);fire(b,A);var target=fire(b,B);
        var g=new PlacementGesture(b,new PlacementSelection(b));
        g.down(0,A,0,0,0,4);g.drag(0,40,0,C);
        b.remove(target);fire(b,B);var before=b.snapshot();
        assertEquals(NOT_FOUND,g.up(0,B,20,0,80).outcome());
        assertEquals(before,b.snapshot());
    }
    @Test public void rejectFlowersWrongTypeSelfAndRunning(){
        var b=board(10);long a=fire(b,A);
        b.place(WATER_SLIME,B);b.place(NATURE_FLOWER,C);b.place(NATURE_FLOWER,D);
        var before=b.snapshot();assertEquals(DIFFERENT_TYPE,b.combine(a,b.at(B).id()));
        assertEquals(DIFFERENT_TYPE,b.combine(b.at(C).id(),b.at(D).id()));
        assertEquals(NOT_FOUND,b.combine(a,a));assertEquals(before,b.snapshot());
        b.beginWave();assertEquals(NOT_PREP,b.combine(a,b.at(B).id()));
        b.pause();assertEquals(NOT_PREP,b.combine(a,b.at(B).id()));
    }
}
