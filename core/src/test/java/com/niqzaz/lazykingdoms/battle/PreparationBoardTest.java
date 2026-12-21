package com.niqzaz.lazykingdoms.battle;

import org.junit.Test;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Outcome.*;

public class PreparationBoardTest {
    private static final Cell A=new Cell(0,0), B=new Cell(1,0), C=new Cell(2,0),
            ROAD_CELL=new Cell(0,1), BLOCKED_CELL=new Cell(3,0), OUTSIDE_CELL=new Cell(-1,0);
    private PreparationBoard board(int mana) {
        var grid=new Grid(4,3,List.of(ROAD_CELL,new Cell(1,1),new Cell(2,1),new Cell(3,1)),Set.of(BLOCKED_CELL));
        return new PreparationBoard(grid,mana,Set.of(FIRE_SLIME,NATURE_FLOWER));
    }
    @Test public void chargesOnceOnlyAndPreservesPaidPrice() {
        var b=board(140);assertEquals(OK,b.place(FIRE_SLIME,A));assertEquals(100,b.mana());
        var old=b.snapshot();assertEquals(OCCUPIED,b.place(FIRE_SLIME,A));assertEquals(old,b.snapshot());
        assertEquals(40,b.at(A).paidMana());assertEquals(OK,b.place(NATURE_FLOWER,B));assertEquals(75,b.mana());
        assertNotEquals(b.at(A).id(),b.at(B).id());
    }
    @Test public void invalidAndLockedAndOutsideDoNotMutate() {
        var b=board(140);var original=b.snapshot();
        assertEquals(ROAD,b.place(FIRE_SLIME,ROAD_CELL));assertEquals(BLOCKED,b.place(FIRE_SLIME,BLOCKED_CELL));
        assertEquals(OUTSIDE,b.place(FIRE_SLIME,OUTSIDE_CELL));assertEquals(LOCKED,b.place(WATER_SLIME,A));
        assertEquals(original,b.snapshot());
    }
    @Test public void exactPriceVersusOneShort() {
        var poor=board(39);assertEquals(NOT_ENOUGH_MANA,poor.place(FIRE_SLIME,A));assertEquals(39,poor.mana());
        var exact=board(40);assertEquals(OK,exact.place(FIRE_SLIME,A));assertEquals(0,exact.mana());
    }
    @Test public void moveIsAtomicAndFree() {
        var b=board(140);b.place(FIRE_SLIME,A);b.place(NATURE_FLOWER,B);
        long id=b.at(A).id();var old=b.snapshot();
        assertEquals(OCCUPIED,b.move(id,B));assertEquals(ROAD,b.move(id,ROAD_CELL));assertEquals(old,b.snapshot());
        assertEquals(OK,b.move(id,C));assertNull(b.at(A));assertEquals(id,b.at(C).id());assertEquals(75,b.mana());
    }
    @Test public void refundFullBeforeFirstWaveAndDuplicateRemoveRejected() {
        var b=board(140);b.place(FIRE_SLIME,A);long id=b.at(A).id();
        assertEquals(40,b.refund(id));assertEquals(OK,b.remove(id));assertEquals(140,b.mana());
        assertEquals(NOT_FOUND,b.remove(id));assertEquals(140,b.mana());
    }
    @Test public void phasesRejectEditsAndRefundHalfAfterWave() {
        var b=board(140);b.place(NATURE_FLOWER,A);long id=b.at(A).id();
        assertTrue(b.beginWave());assertFalse(b.beginWave());var state=b.snapshot();
        assertEquals(NOT_PREP,b.place(FIRE_SLIME,B));assertEquals(NOT_PREP,b.move(id,C));
        assertEquals(NOT_PREP,b.remove(id));assertEquals(state,b.snapshot());
        assertTrue(b.pause());assertEquals(NOT_PREP,b.remove(id));assertFalse(b.finishNonFinalWave());
        assertTrue(b.resume());assertTrue(b.finishNonFinalWave());assertFalse(b.finishNonFinalWave());
        assertEquals(150,b.mana());var after=b.snapshot();assertEquals(MOVE_LOCKED,b.move(id,C));assertEquals(after,b.snapshot());
        var selection=new PlacementSelection(b);selection.tap(A);assertFalse(selection.moveSelected());
        assertEquals(12,b.refund(id));assertEquals(OK,b.remove(id));assertEquals(162,b.mana());
    }
    @Test public void capsManaAndRefundAt999() {
        var b=board(999);b.place(FIRE_SLIME,A);b.beginWave();b.finishNonFinalWave();assertEquals(994,b.mana());
        long id=b.at(A).id();assertEquals(5,b.refund(id));b.remove(id);assertEquals(999,b.mana());
    }
    @Test public void selectionCanSwitchCancelAndRejectWithoutDebit() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);s.select(NATURE_FLOWER);assertEquals(140,b.mana());
        assertEquals(ROAD,s.tap(ROAD_CELL));assertEquals(PlacementSelection.Mode.SELECTED,s.mode());
        s.cancel();assertEquals(PlacementSelection.Mode.IDLE,s.mode());assertEquals(140,b.mana());
        s.select(FIRE_SLIME);assertEquals(OK,s.tap(A));assertEquals(140,b.mana());assertEquals(OK,s.tap(A));assertEquals(140,b.mana());assertEquals(OK,s.confirm());assertEquals(PlacementSelection.Mode.IDLE,s.mode());assertEquals(100,b.mana());assertEquals(NOT_FOUND,s.confirm());
        s.tap(A);assertTrue(s.moveSelected());assertEquals(ROAD,s.tap(ROAD_CELL));
        assertEquals(PlacementSelection.Mode.MOVING,s.mode());s.cancel();assertNotNull(b.at(A));assertEquals(100,b.mana());
    }
    @Test public void previewCancellationAndChangedStateCannotSpend() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.tap(A));s.cancel();
        assertEquals(NOT_FOUND,s.confirm());assertEquals(140,b.mana());
        s.select(FIRE_SLIME);assertEquals(OK,s.tap(A));b.place(NATURE_FLOWER,B);
        assertEquals(NOT_FOUND,s.confirm());assertEquals(115,b.mana());assertNull(b.at(A));
        assertEquals(OK,s.tap(A));assertTrue(b.beginWave());
        assertEquals(NOT_FOUND,s.confirm());assertEquals(115,b.mana());
    }
    @Test public void previewsMoveWithoutChangingBoardUntilConfirmed() {
        var b=board(140);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);
        s.tap(A);assertTrue(s.moveSelected());assertEquals(OK,s.tap(B));
        assertNotNull(b.at(A));assertNull(b.at(B));assertEquals(OK,s.confirm());
        assertNull(b.at(A));assertNotNull(b.at(B));assertEquals(100,b.mana());
    }
    @Test public void snapshotImmutableAndIndependent() {
        var b=board(140);b.place(FIRE_SLIME,A);var snapshot=b.snapshot();b.place(NATURE_FLOWER,B);
        assertEquals(1,snapshot.units().size());assertEquals(100,snapshot.mana());
        assertThrows(UnsupportedOperationException.class,()->snapshot.units().clear());
    }
}

