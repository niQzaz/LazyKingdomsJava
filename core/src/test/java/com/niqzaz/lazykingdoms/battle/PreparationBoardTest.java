package com.niqzaz.lazykingdoms.battle;

import org.junit.Test;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.DevelopmentRules;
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
    private PreparationBoard boardAll(int mana) {
        var grid=new Grid(4,3,List.of(ROAD_CELL,new Cell(1,1),new Cell(2,1),new Cell(3,1)),Set.of(BLOCKED_CELL));
        return new PreparationBoard(grid,mana,Set.of(DefenderType.values()));
    }

    @Test public void mergeChargesEachCopyOnceAndPreservesIdentity() {
        var b=boardAll(300);
        assertEquals(OK,b.place(FIRE_SLIME,A));
        long id=b.at(A).id();
        assertEquals(1,b.at(A).battleLevel());assertEquals(40,b.at(A).paidMana());assertEquals(260,b.mana());
        assertEquals(OK,b.place(FIRE_SLIME,A));
        assertEquals(id,b.at(A).id());assertEquals(2,b.at(A).battleLevel());assertEquals(80,b.at(A).paidMana());assertEquals(220,b.mana());
        assertEquals(OK,b.place(FIRE_SLIME,A));
        assertEquals(id,b.at(A).id());assertEquals(3,b.at(A).battleLevel());assertEquals(120,b.at(A).paidMana());assertEquals(180,b.mana());
        var full=b.snapshot();
        assertEquals(MAX_LEVEL,b.place(FIRE_SLIME,A));assertEquals(full,b.snapshot());assertEquals(180,b.mana());
        // A rejected merge never consumes the next stable defender id.
        assertEquals(OK,b.place(FIRE_SLIME,B));assertEquals(2,b.at(B).id());assertEquals(1,b.at(B).battleLevel());
        assertEquals(140,b.mana());
    }

    @Test public void occupiedCellOnlyAcceptsSameTypeSlimeBelowMax() {
        var b=boardAll(300);assertEquals(OK,b.place(FIRE_SLIME,A));var old=b.snapshot();
        assertEquals(DIFFERENT_TYPE,b.place(WATER_SLIME,A));
        assertEquals(OCCUPIED,b.place(NATURE_FLOWER,A));
        assertEquals(old,b.snapshot());
        assertEquals(OK,b.place(FIRE_SLIME,A));assertEquals(OK,b.place(FIRE_SLIME,A));
        var max=b.snapshot();
        assertEquals(MAX_LEVEL,b.place(FIRE_SLIME,A));assertEquals(max,b.snapshot());
    }

    @Test public void mergeNeedsFullCopyPriceAndDoesNotMutateOnFailure() {
        var b=boardAll(70);assertEquals(OK,b.place(FIRE_SLIME,A));var old=b.snapshot();
        assertEquals(NOT_ENOUGH_MANA,b.place(FIRE_SLIME,A));assertEquals(old,b.snapshot());
        assertEquals(30,b.mana());assertEquals(1,b.at(A).battleLevel());assertEquals(40,b.at(A).paidMana());
    }

    @Test public void cumulativeRefundIsFullBeforeWaveAndFlooredHalfAfter() {
        var b=boardAll(300);
        assertEquals(OK,b.place(ELECTRIC_SLIME,A));
        assertEquals(OK,b.place(ELECTRIC_SLIME,A));
        assertEquals(OK,b.place(ELECTRIC_SLIME,A));
        long id=b.at(A).id();
        assertEquals(3,b.at(A).battleLevel());assertEquals(135,b.at(A).paidMana());assertEquals(165,b.mana());
        assertEquals(135,b.refund(id));
        assertTrue(b.beginWave());
        assertEquals(NOT_PREP,b.place(ELECTRIC_SLIME,A));
        assertTrue(b.finishNonFinalWave(35));
        assertEquals(67,b.refund(id));
        assertEquals(OK,b.remove(id));assertEquals(267,b.mana());
    }

    @Test public void canMergeReflectsTypeLevelAndPhase() {
        var b=boardAll(300);b.place(FIRE_SLIME,A);long id=b.at(A).id();assertTrue(b.canMerge(id));
        b.place(FIRE_SLIME,A);b.place(FIRE_SLIME,A);assertFalse(b.canMerge(id));
        b.place(NATURE_FLOWER,B);assertFalse(b.canMerge(b.at(B).id()));
        var fresh=boardAll(300);fresh.place(FIRE_SLIME,A);long freshId=fresh.at(A).id();
        assertTrue(fresh.canMerge(freshId));assertTrue(fresh.beginWave());assertFalse(fresh.canMerge(freshId));
    }

    @Test public void moveKeepsLevelPaidManaAndId() {
        var b=boardAll(300);b.place(FIRE_SLIME,A);b.place(FIRE_SLIME,A);
        long id=b.at(A).id();
        assertEquals(OK,b.move(id,C));assertEquals(id,b.at(C).id());
        assertEquals(2,b.at(C).battleLevel());assertEquals(80,b.at(C).paidMana());assertEquals(220,b.mana());
    }

    @Test public void mergePreviewIsSideEffectFreeUntilCommitAndTapIsImmediate() {
        var b=boardAll(300);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);
        // Hold-to-preview: explicit forecast, no charge, no ID or level change until commit.
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));
        var quote=s.quote();assertTrue(quote.merge());
        assertEquals(1,quote.fromLevel());assertEquals(2,quote.toLevel());
        assertEquals(40,quote.price());assertEquals(220,quote.manaAfter());
        assertEquals(260,b.mana());assertEquals(1,b.at(A).battleLevel());assertTrue(s.hasPreview());
        assertEquals(OK,s.commitPreview());assertEquals(220,b.mana());assertEquals(2,b.at(A).battleLevel());
        assertEquals(PlacementSelection.Mode.IDLE,s.mode());
        // Stale or repeated commit cannot charge twice.
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(220,b.mana());assertEquals(2,b.at(A).battleLevel());
        // Two-tap: selecting a card and releasing on a valid cell commits immediately on the first tap.
        s.select(FIRE_SLIME);assertEquals(OK,s.tap(A));
        assertEquals(180,b.mana());assertEquals(3,b.at(A).battleLevel());assertEquals(PlacementSelection.Mode.IDLE,s.mode());
        // No selection left after success: the next tap only inspects, never buys.
        assertEquals(OK,s.tap(A));assertEquals(PlacementSelection.Mode.INSPECT,s.mode());assertEquals(180,b.mana());
    }

    @Test public void cancellingMergePreviewNeverCharges() {
        var b=boardAll(300);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));assertEquals(1,b.at(A).battleLevel());
        s.cancel();
        assertEquals(260,b.mana());assertEquals(1,b.at(A).battleLevel());assertFalse(s.hasPreview());
        assertEquals(NOT_FOUND,s.commitPreview());
    }

    @Test public void staleMergeForecastCannotChargeOrOverwrite() {
        var b=boardAll(300);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));
        // Another layout change invalidates the snapshot the forecast was built from.
        assertEquals(OK,b.place(FIRE_SLIME,A));
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(220,b.mana());assertEquals(2,b.at(A).battleLevel());
        assertEquals(OK,s.preview(A));assertTrue(b.beginWave());
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(220,b.mana());assertEquals(2,b.at(A).battleLevel());
        // A stale double pointer-up cannot commit a second time after a successful commit.
        var fresh=boardAll(300);fresh.place(FIRE_SLIME,A);var doubleTap=new PlacementSelection(fresh);
        doubleTap.select(FIRE_SLIME);assertEquals(OK,doubleTap.preview(B));
        assertEquals(OK,doubleTap.commitPreview());assertEquals(220,fresh.mana());
        assertEquals(NOT_FOUND,doubleTap.commitPreview());assertEquals(220,fresh.mana());assertEquals(1,fresh.at(B).battleLevel());
        assertEquals(1,fresh.at(A).battleLevel());
    }

    @Test public void quoteDoesNotAllocateIdOrMutateBoard() {
        var b=boardAll(300);var original=b.snapshot();
        var quote=b.quote(FIRE_SLIME,A);assertEquals(OK,quote.outcome());assertEquals(0,quote.targetId());
        assertEquals(original,b.snapshot());
        assertEquals(OK,b.place(FIRE_SLIME,A));assertEquals(1,b.at(A).id());
    }

    @Test public void flowersStayLevelOneAndCannotMerge() {
        var b=boardAll(300);assertEquals(OK,b.place(NATURE_FLOWER,A));long id=b.at(A).id();
        assertEquals(1,b.at(A).battleLevel());assertFalse(b.canMerge(id));
        assertEquals(OCCUPIED,b.place(NATURE_FLOWER,A));assertEquals(1,b.at(A).battleLevel());
    }

    @Test public void legacyUnitConstructorDefaultsToLevelOne() {
        var unit=new PreparationBoard.Unit(7,FIRE_SLIME,A,80);
        assertEquals(1,unit.battleLevel());assertEquals(80,unit.paidMana());
        assertThrows(IllegalArgumentException.class,()->new PreparationBoard.Unit(8,NATURE_FLOWER,A,25,2));
    }

    @Test public void mergePreviewReusesExistingSlimeAndKeepsSynergyLink() throws Exception {
        var b=boardAll(300);b.place(FIRE_SLIME,A);b.place(NATURE_FLOWER,B);long id=b.at(A).id();
        var synergies=BattleSimulationTest.catalog();
        var units=b.snapshot().units();
        var before=synergies.resolve(units);
        assertEquals(id,before.get(id).links().get(0).slime().id());
        assertEquals(1,before.get(id).links().size());
        var preview=synergies.preview(units,FIRE_SLIME,A,-1);
        assertEquals(1,preview.size());assertEquals(id,preview.get(0).slime().id());
        var projected=synergies.hypothetical(units,FIRE_SLIME,A,-1);
        assertEquals(1,projected.size());assertEquals(id,projected.get(id).links().get(0).slime().id());
        assertEquals(2,projected.get(id).links().get(0).slime().battleLevel());
        assertTrue(synergies.changes(units,FIRE_SLIME,A,-1).isEmpty());
        assertEquals(OK,b.place(FIRE_SLIME,A));
        var after=synergies.resolve(b.snapshot().units());
        assertEquals(id,after.get(id).links().get(0).slime().id());assertEquals(2,after.get(id).links().get(0).slime().battleLevel());
    }

    @Test public void movePreviewPreservesLocalLevelAndInvestment() throws Exception {
        var b=boardAll(300);b.place(FIRE_SLIME,A);b.place(FIRE_SLIME,A);b.place(NATURE_FLOWER,B);
        long id=b.at(A).id();
        var synergies=BattleSimulationTest.catalog();
        var moved=synergies.hypothetical(b.snapshot().units(),FIRE_SLIME,C,id);
        assertEquals(1,moved.size());
        assertEquals(2,moved.get(id).links().get(0).slime().battleLevel());
        assertEquals(80,moved.get(id).links().get(0).slime().paidMana());
        assertEquals(C,moved.get(id).links().get(0).slime().cell());
    }

    @Test public void chargesOnceOnlyAndPreservesPaidPrice() {
        var b=boardAll(140);assertEquals(OK,b.place(FIRE_SLIME,A));assertEquals(100,b.mana());
        var old=b.snapshot();assertEquals(DIFFERENT_TYPE,b.place(WATER_SLIME,A));assertEquals(old,b.snapshot());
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
        // Two taps: card, then cell release. A successful placement clears selection at once.
        s.select(FIRE_SLIME);assertEquals(OK,s.tap(A));assertEquals(PlacementSelection.Mode.IDLE,s.mode());
        assertEquals(100,b.mana());assertEquals(1,b.at(A).battleLevel());
        assertEquals(OK,s.tap(A));assertEquals(PlacementSelection.Mode.INSPECT,s.mode());assertEquals(100,b.mana());
        assertEquals(OK,s.tap(A));assertEquals(100,b.mana());
        assertTrue(s.moveSelected());assertEquals(ROAD,s.tap(ROAD_CELL));
        assertEquals(PlacementSelection.Mode.MOVING,s.mode());s.cancel();assertNotNull(b.at(A));assertEquals(100,b.mana());
        // Tapping the selected card again cancels it; another card switches immediately.
        s.select(FIRE_SLIME);s.select(FIRE_SLIME);assertEquals(PlacementSelection.Mode.IDLE,s.mode());
        s.select(FIRE_SLIME);s.select(NATURE_FLOWER);assertEquals(NATURE_FLOWER,s.type());assertEquals(100,b.mana());
    }
    @Test public void previewCancellationAndChangedStateCannotSpend() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));s.cancel();
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(140,b.mana());
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));b.place(NATURE_FLOWER,B);
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(115,b.mana());assertNull(b.at(A));
        assertEquals(OK,s.preview(A));assertTrue(b.beginWave());
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(115,b.mana());
    }
    @Test public void previewsMoveWithoutChangingBoardUntilConfirmed() {
        var b=board(140);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);
        s.tap(A);assertTrue(s.moveSelected());assertEquals(OK,s.preview(B));
        assertNotNull(b.at(A));assertNull(b.at(B));assertEquals(OK,s.commitPreview());
        assertNull(b.at(A));assertNotNull(b.at(B));assertEquals(100,b.mana());
        assertEquals(PlacementSelection.Mode.IDLE,s.mode());
    }
    @Test public void snapshotImmutableAndIndependent() {
        var b=board(140);b.place(FIRE_SLIME,A);var snapshot=b.snapshot();b.place(NATURE_FLOWER,B);
        assertEquals(1,snapshot.units().size());assertEquals(100,snapshot.mana());
        assertThrows(UnsupportedOperationException.class,()->snapshot.units().clear());
    }
}
