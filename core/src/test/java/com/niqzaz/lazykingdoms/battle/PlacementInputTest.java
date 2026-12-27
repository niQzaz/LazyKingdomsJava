package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.LevelLayout;
import com.niqzaz.lazykingdoms.ui.Motion;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import org.junit.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Outcome.*;
import static com.niqzaz.lazykingdoms.battle.PlacementSelection.Mode.*;

/** 22+ input forecasts for the reversed decision: two taps place, hold previews, cancel is free. */
public class PlacementInputTest {
    private static final Cell A=new Cell(0,0), B=new Cell(1,0), C=new Cell(2,0), D=new Cell(2,2),
            ROAD_CELL=new Cell(0,1), BLOCKED_CELL=new Cell(3,0), OUT=new Cell(-1,0);
    private PreparationBoard board(int mana){
        var grid=new Grid(4,3,List.of(ROAD_CELL,new Cell(1,1),new Cell(2,1),new Cell(3,1)),Set.of(BLOCKED_CELL));
        return new PreparationBoard(grid,mana,Set.of(FIRE_SLIME,WATER_SLIME,NATURE_SLIME,NATURE_FLOWER,WATER_FLOWER));
    }
    private PreparationBoard all(int mana){
        var grid=new Grid(4,3,List.of(ROAD_CELL,new Cell(1,1),new Cell(2,1),new Cell(3,1)),Set.of(BLOCKED_CELL));
        return new PreparationBoard(grid,mana,Set.of(DefenderType.values()));
    }
    private Grid levelGrid() throws Exception {
        return LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json"))).grid();
    }

    @Test public void case01_twoTapsPlaceImmediatelyAndClearSelection() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(SELECTED,s.mode());assertEquals(140,b.mana());
        assertEquals(OK,s.tap(A));assertEquals(IDLE,s.mode());assertNull(s.type());
        assertEquals(1,b.at(A).battleLevel());assertEquals(100,b.mana());
        var snap=b.snapshot();s.tap(A);assertEquals(snap,b.snapshot());assertEquals(INSPECT,s.mode());
    }
    @Test public void case02_holdPreviewNeverChargesOrConsumesId() {
        var b=board(140);var s=new PlacementSelection(b);var before=b.snapshot();
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));assertTrue(s.hasPreview());
        assertEquals(before,b.snapshot());assertEquals(140,b.mana());assertTrue(b.snapshot().units().isEmpty());
        assertNotNull(s.quote());assertEquals(100,s.quote().manaAfter());
        assertEquals(OK,b.place(NATURE_FLOWER,B));assertEquals(1,b.at(B).id());
    }
    @Test public void case03_forecastShowsGhostLevelPriceManaAndMerge() {
        var b=all(200);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(B));
        var fresh=s.quote();assertFalse(fresh.merge());assertEquals(1,fresh.toLevel());assertEquals(40,fresh.price());assertEquals(120,fresh.manaAfter());
        assertEquals(OK,s.preview(A));var merge=s.quote();
        assertTrue(merge.merge());assertEquals(1,merge.fromLevel());assertEquals(2,merge.toLevel());
        assertEquals(40,merge.price());assertEquals(120,merge.manaAfter());assertEquals(1,b.at(A).battleLevel());assertEquals(160,b.mana());
    }
    @Test public void case04_validReleaseCommitsPreparedPreviewExactlyOnce() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));assertEquals(OK,s.commitPreview());
        assertEquals(IDLE,s.mode());assertEquals(100,b.mana());assertEquals(1,b.at(A).battleLevel());
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(100,b.mana());
    }
    @Test public void case05_releaseOutsideBoardDoesNotCharge() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));
        assertEquals(OUTSIDE,s.tap(null));assertEquals(140,b.mana());assertFalse(s.hasPreview());
        assertEquals(NOT_FOUND,s.commitPreview());assertNull(b.at(A));assertEquals(SELECTED,s.mode());
        assertEquals(OUTSIDE,s.preview(OUT));assertEquals(OUTSIDE,s.commitPreview());assertEquals(140,b.mana());
    }
    @Test public void case06_significantSwipeAwayCancelsPreparedPreview() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));
        // The screen's swipe gate calls clearPreview before releasing outside the origin cell.
        s.clearPreview();assertEquals(NOT_FOUND,s.commitPreview());
        assertEquals(140,b.mana());assertEquals(SELECTED,s.mode());assertTrue(b.snapshot().units().isEmpty());
    }
    @Test public void case07_cancelCardSelectionNeverCharges() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));s.cancel();
        assertEquals(IDLE,s.mode());assertNull(s.type());assertFalse(s.hasPreview());assertNull(s.quote());
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(140,b.mana());assertEquals(100,b.quote(FIRE_SLIME,A).manaAfter());
    }
    @Test public void case08_androidBackEquivalentCancelClearsSelectionAndPreview() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(WATER_SLIME);assertEquals(OK,s.preview(A));s.cancel();
        assertEquals(IDLE,s.mode());assertEquals(140,b.mana());assertNull(b.at(A));
        s.select(WATER_SLIME);s.select(WATER_SLIME);assertEquals(IDLE,s.mode());
        s.select(WATER_SLIME);s.select(FIRE_SLIME);assertEquals(SELECTED,s.mode());assertEquals(FIRE_SLIME,s.type());
    }
    @Test public void case09_noSelectionTapDefenderOpensInspectionWithoutPurchase() {
        var b=board(140);b.place(FIRE_SLIME,A);
        var s=new PlacementSelection(b);
        assertEquals(OK,s.tap(A));assertEquals(INSPECT,s.mode());assertEquals(FIRE_SLIME,s.type());
        assertEquals(b.at(A).id(),s.unitId());assertEquals(100,b.mana());
        assertEquals(OK,s.tap(B));assertEquals(IDLE,s.mode());assertNull(b.at(B));assertEquals(100,b.mana());
    }
    @Test public void case10_tapUpgradeMergesImmediatelyAtListedPrice() {
        var b=all(300);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);long id=b.at(A).id();
        s.select(FIRE_SLIME);var quote=s.quote();assertNull(quote);
        var expected=b.quote(FIRE_SLIME,A);assertTrue(expected.merge());
        assertEquals(OK,s.tap(A));assertEquals(IDLE,s.mode());assertEquals(220,b.mana());
        assertEquals(2,b.at(A).battleLevel());assertEquals(id,b.at(A).id());
    }
    @Test public void case11_maxLevelRejectsWithoutDebitAndKeepsSelection() {
        var b=all(300);b.place(FIRE_SLIME,A);b.place(FIRE_SLIME,A);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);var snap=b.snapshot();
        assertEquals(MAX_LEVEL,s.tap(A));assertEquals(snap,b.snapshot());assertEquals(SELECTED,s.mode());
        assertEquals(MAX_LEVEL,s.preview(A));assertEquals(MAX_LEVEL,s.commitPreview());assertEquals(snap,b.snapshot());
    }
    @Test public void case12_insufficientManaRejectsWithoutDebit() {
        var b=board(39);var s=new PlacementSelection(b);var snap=b.snapshot();
        s.select(FIRE_SLIME);assertEquals(NOT_ENOUGH_MANA,s.tap(A));assertEquals(snap,b.snapshot());
        assertEquals(SELECTED,s.mode());assertEquals(NOT_ENOUGH_MANA,s.preview(A));assertEquals(NOT_ENOUGH_MANA,s.commitPreview());
        assertEquals(39,b.mana());assertTrue(b.snapshot().units().isEmpty());
    }
    @Test public void case13_wrongTypeOnOccupiedCellRejected() {
        var b=board(200);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);var snap=b.snapshot();
        s.select(WATER_SLIME);assertEquals(DIFFERENT_TYPE,s.tap(A));assertEquals(snap,b.snapshot());assertEquals(SELECTED,s.mode());
        s.select(NATURE_FLOWER);assertEquals(OCCUPIED,s.tap(A));assertEquals(snap,b.snapshot());assertEquals(160,b.mana());
    }
    @Test public void case14_roadBlockedLockedAndOutsideRejectedWithoutDebit() {
        var b=board(200);var s=new PlacementSelection(b);var snap=b.snapshot();
        s.select(FIRE_SLIME);assertEquals(PreparationBoard.Outcome.ROAD,s.tap(ROAD_CELL));assertEquals(PreparationBoard.Outcome.BLOCKED,s.tap(BLOCKED_CELL));assertEquals(OUTSIDE,s.tap(OUT));
        s.select(DARK_SLIME);assertEquals(LOCKED,s.tap(A));assertEquals(OK,s.inspect(A));
        assertEquals(snap,b.snapshot());assertEquals(200,b.mana());
    }
    @Test public void case15_moveCompletesImmediatelyAndKeepsLevelAndInvestment() {
        var b=all(300);b.place(FIRE_SLIME,A);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);
        long id=b.at(A).id();s.tap(A);assertTrue(s.moveSelected());assertEquals(MOVING,s.mode());
        assertEquals(OK,s.tap(C));assertEquals(IDLE,s.mode());assertNull(b.at(A));assertEquals(id,b.at(C).id());
        assertEquals(2,b.at(C).battleLevel());assertEquals(80,b.at(C).paidMana());assertEquals(220,b.mana());
    }
    @Test public void case16_movePreviewShowsTargetAndIsSideEffectFree() {
        var b=all(300);b.place(FIRE_SLIME,A);var s=new PlacementSelection(b);long id=b.at(A).id();
        s.tap(A);assertTrue(s.moveSelected());assertEquals(OK,s.preview(C));
        assertEquals(C,s.target());assertEquals(1,b.at(A).battleLevel());assertNull(b.at(C));assertEquals(260,b.mana());
        assertEquals(OK,s.commitPreview());assertEquals(C,b.at(C).cell());assertEquals(id,b.at(C).id());
    }
    @Test public void case17_moveRejectsOccupiedRoadOrOutsideAndStaysMoving() {
        var b=all(300);b.place(FIRE_SLIME,A);b.place(NATURE_FLOWER,B);var s=new PlacementSelection(b);
        long id=b.at(A).id();s.tap(A);assertTrue(s.moveSelected());var snap=b.snapshot();
        assertEquals(OCCUPIED,s.tap(B));assertEquals(PreparationBoard.Outcome.ROAD,s.tap(ROAD_CELL));assertEquals(OUTSIDE,s.tap(OUT));
        assertEquals(MOVING,s.mode());assertEquals(snap,b.snapshot());
        assertEquals(OK,s.tap(C));assertEquals(C,b.at(C).cell());assertEquals(id,b.at(C).id());assertEquals(IDLE,s.mode());
    }
    @Test public void case18_moveLockedAfterFirstWave() {
        var b=board(140);b.place(FIRE_SLIME,A);long id=b.at(A).id();assertTrue(b.beginWave());assertTrue(b.finishNonFinalWave());
        var s=new PlacementSelection(b);assertEquals(OK,s.tap(A));assertEquals(INSPECT,s.mode());
        assertFalse(s.moveSelected());assertEquals(INSPECT,s.mode());assertEquals(OK,s.tap(B));assertEquals(IDLE,s.mode());assertEquals(MOVE_LOCKED,b.canMove(id,B));
    }
    @Test public void case19_sellFromInspectionRefundsAndClearsSelection() {
        var b=board(140);b.place(FIRE_SLIME,A);long id=b.at(A).id();var s=new PlacementSelection(b);
        s.tap(A);assertEquals(INSPECT,s.mode());assertEquals(OK,s.removeSelected());
        assertEquals(IDLE,s.mode());assertEquals(140,b.mana());assertNull(b.at(A));assertEquals(NOT_FOUND,s.removeSelected());
    }
    @Test public void case20_sellBetweenWavesUsesHalfRefundAndKeepsIdUnique() {
        var b=all(300);b.place(ELECTRIC_SLIME,A);b.place(ELECTRIC_SLIME,A);long id=b.at(A).id();
        assertTrue(b.beginWave());assertTrue(b.finishNonFinalWave(0));
        var s=new PlacementSelection(b);s.tap(A);long before=b.mana();assertEquals(OK,s.removeSelected());
        assertEquals(45,b.refund(id)+b.mana()-before);assertEquals(OK,b.place(FIRE_SLIME,B));
        assertNotEquals(id,b.at(B).id());
    }
    @Test public void case21_previewAndCancelDoNotMutateOnPhaseChange() {
        var b=board(140);var s=new PlacementSelection(b);
        s.select(FIRE_SLIME);assertEquals(OK,s.preview(A));
        b.place(FIRE_SLIME,B); // even a different placement invalidates an earlier forecast
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(100,b.mana());assertNull(b.at(A));
        assertEquals(OK,s.preview(A));assertTrue(b.beginWave());
        assertEquals(NOT_FOUND,s.commitPreview());assertEquals(100,b.mana());assertNull(b.at(A));
        assertEquals(NOT_PREP,s.tap(A));assertEquals(100,b.mana());
    }
    private static List<String> signatures(Map<Long,Synergies.ActiveAuras> active){
        var out=new ArrayList<String>();
        for(var a:active.values())for(var l:a.links())
            out.add(l.rule().id()+"@"+l.slime().cell().col()+","+l.slime().cell().row()+">"+l.flower().cell().col()+","+l.flower().cell().row());
        Collections.sort(out);return out;
    }
    @Test public void case22_forecastEqualsActualAurasForPlacementMergeAndMove() throws Exception {
        var grid=levelGrid();
        var b=new PreparationBoard(grid,500,Set.of(DefenderType.values()));
        b.place(FIRE_SLIME,new Cell(2,0));b.place(NATURE_FLOWER,new Cell(3,0));
        var synergies=BattleSimulationTest.catalog();
        var s=new PlacementSelection(b);
        record Case(DefenderType type,Cell cell) {}
        for(var c:List.of(new Case(FIRE_SLIME,new Cell(1,0)),new Case(ELECTRIC_FLOWER,new Cell(0,0)),
                new Case(FIRE_SLIME,new Cell(2,2)),new Case(NATURE_FLOWER,new Cell(6,0)),
                new Case(FIRE_SLIME,new Cell(2,0)))){
            s.select(c.type());assertEquals(OK,s.preview(c.cell()));
            // Hold forecast is built from the hypothetical board before the commit.
            var projected=synergies.hypothetical(b.snapshot().units(),c.type(),c.cell(),-1);
            assertEquals(OK,s.commitPreview());
            var actual=synergies.resolve(b.snapshot().units());
            assertEquals(signatures(projected),signatures(actual));
        }
        // Move forecast == actual too.
        Cell from=new Cell(3,0),to=new Cell(7,3);
        long flower=b.at(from).id();s.tap(from);assertTrue(s.moveSelected());
        assertEquals(OK,s.preview(to));
        var moved=synergies.hypothetical(b.snapshot().units(),NATURE_FLOWER,to,flower);
        assertEquals(OK,s.commitPreview());
        assertEquals(signatures(moved),signatures(synergies.resolve(b.snapshot().units())));
        assertEquals(to,b.at(to).cell());assertNull(b.at(from));
    }
    @Test public void case23_placementOrderDoesNotChangeSelectionOrOutcome() throws Exception {
        var grid=levelGrid();
        for(int order=0;order<2;order++){
            var b=new PreparationBoard(grid,500,Set.of(DefenderType.values()));var s=new PlacementSelection(b);
            var steps=List.of(Map.entry(FIRE_SLIME,new Cell(2,0)),Map.entry(ELECTRIC_FLOWER,new Cell(3,0)),
                    Map.entry(NATURE_FLOWER,new Cell(1,0)));
            if(order==1){steps=new ArrayList<>(steps);Collections.reverse(steps);}
            for(var step:steps){s.select(step.getKey());assertEquals(OK,s.tap(step.getValue()));assertEquals(IDLE,s.mode());}
            var resolved=BattleSimulationTest.catalog().resolve(b.snapshot().units());
            var slime=b.at(new Cell(2,0));
            assertEquals(2,resolved.get(slime.id()).links().size());
            assertEquals(Set.of("fire_electric","fire_nature"),
                    Set.copyOf(resolved.get(slime.id()).links().stream().map(l->l.rule().id()).toList()));
        }
    }
    @Test public void case24_revisionCacheReusesAndInvalidatesOnLayoutAndPhase() throws Exception {
        var grid=levelGrid();var b=new PreparationBoard(grid,500,Set.of(DefenderType.values()));
        b.place(FIRE_SLIME,new Cell(2,0));b.place(NATURE_FLOWER,new Cell(3,0));
        var cache=new Synergies.RevisionCache(BattleSimulationTest.catalog());
        var first=cache.resolve(b);assertSame(first,cache.resolve(b));
        long layout=b.layoutRevision(),revision=b.boardRevision();
        assertEquals(layout,cache.layoutRevision());assertEquals(revision,cache.boardRevision());
        b.place(FIRE_SLIME,new Cell(5,3));assertNotSame(first,cache.resolve(b));
        assertTrue(cache.layoutRevision()>layout);
        var second=cache.resolve(b);assertTrue(b.beginWave());assertNotSame(second,cache.resolve(b));
        assertTrue(b.pause());var paused=cache.resolve(b);b.resume();assertNotSame(paused,cache.resolve(b));
        cache.invalidate();assertEquals(Long.MIN_VALUE,cache.layoutRevision());
    }
    @Test public void case25_motionTimingsAreConfigurableAndReducedAnimationIsShorter() {
        boolean old=Boolean.getBoolean("lk.reducedMotion");String prop=System.getProperty("lk.holdPreviewMs");
        try{
            System.clearProperty("lk.holdPreviewMs");Motion.setReduced(false);
            assertEquals(280,Motion.holdPreviewMillis());assertEquals(220,Motion.feedbackMillis());
            assertTrue(Motion.holdPreviewMillis()>=250&&Motion.holdPreviewMillis()<=350);
            System.setProperty("lk.holdPreviewMs","200");assertEquals(200,Motion.holdPreviewMillis());
            System.setProperty("lk.holdPreviewMs","9999");assertEquals(800,Motion.holdPreviewMillis());
            System.setProperty("lk.holdPreviewMs","1");assertEquals(120,Motion.holdPreviewMillis());
            Motion.setReduced(true);assertEquals(90,Motion.feedbackMillis());assertTrue(Motion.reduced());
        }finally{
            Motion.setReduced(false);
            if(prop==null)System.clearProperty("lk.holdPreviewMs");else System.setProperty("lk.holdPreviewMs",prop);
        }
    }
    @Test public void case26_twoAuraHoldForecastShowsCapAndDuplicateRejections() throws Exception {
        var grid=levelGrid();var synergies=BattleSimulationTest.catalog();
        var hub=new Cell(2,3);
        // Cap: three distinct recipes around one central slime, only the two highest-priority links survive.
        var b=new PreparationBoard(grid,500,Set.of(DefenderType.values()));
        b.place(FIRE_SLIME,hub);b.place(NATURE_FLOWER,new Cell(1,2));
        b.place(ELECTRIC_FLOWER,new Cell(2,2));b.place(LIGHT_FLOWER,new Cell(3,3));
        var auras=synergies.resolve(b.snapshot().units()).get(b.at(hub).id());
        assertEquals(2,auras.links().size());
        assertEquals(Set.of("fire_nature","fire_electric"),Set.copyOf(auras.links().stream().map(l->l.rule().id()).toList()));
        assertTrue(auras.reasons().contains(Synergies.Reason.CAP_REACHED));
        assertEquals(1,auras.reasons().stream().filter(r->r==Synergies.Reason.CAP_REACHED).count());
        // Duplicate effect id: a second adjacent flower with the same effect is rejected, not repeated.
        var dup=new PreparationBoard(grid,500,Set.of(DefenderType.values()));
        dup.place(FIRE_SLIME,hub);dup.place(NATURE_FLOWER,new Cell(1,3));dup.place(NATURE_FLOWER,new Cell(1,2));
        var duplicate=synergies.resolve(dup.snapshot().units()).get(dup.at(hub).id());
        assertEquals(1,duplicate.links().size());
        assertTrue(duplicate.reasons().contains(Synergies.Reason.DUPLICATE_EFFECT));
        assertEquals(new Cell(1,3),duplicate.links().get(0).flower().cell());
        // Hold preview on an empty buildable cell never mutates the board.
        var s=new PlacementSelection(b);s.select(FIRE_SLIME);var snap=b.snapshot();
        assertEquals(OK,s.preview(new Cell(6,0)));assertEquals(snap,b.snapshot());s.cancel();
    }
}
