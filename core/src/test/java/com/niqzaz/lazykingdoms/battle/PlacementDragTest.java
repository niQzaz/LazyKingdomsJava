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
import static com.niqzaz.lazykingdoms.battle.PlacementGesture.Event.*;

/**
 * LK-07A.3a.1 direct drag & drop of placed defenders: the pure gesture state machine and the
 * authoritative board/selection. Every scenario asserts atomicity: no mana spend on cancel,
 * no loss, no duplication, stable id/level/paidMana/order, and no mutation while previewing.
 */
public class PlacementDragTest {
    private static final Cell A=new Cell(0,0), B=new Cell(1,0), C=new Cell(2,0), D=new Cell(2,2),
            ROAD_CELL=new Cell(0,1), BLOCKED_CELL=new Cell(3,0), OUT=new Cell(-1,0);
    private static final int SLOP=24;
    private static final long T0=1_000L;

    private PreparationBoard board(int mana){
        var grid=new Grid(4,3,List.of(ROAD_CELL,new Cell(1,1),new Cell(2,1),new Cell(3,1)),Set.of(BLOCKED_CELL));
        return new PreparationBoard(grid,mana,Set.of(FIRE_SLIME,WATER_SLIME,NATURE_SLIME,NATURE_FLOWER,WATER_FLOWER));
    }
    private PreparationBoard all(int mana){
        var grid=new Grid(4,3,List.of(ROAD_CELL,new Cell(1,1),new Cell(2,1),new Cell(3,1)),Set.of(BLOCKED_CELL));
        return new PreparationBoard(grid,mana,Set.of(DefenderType.values()));
    }
    private Grid garden() throws Exception {
        return LevelLayout.parse(Files.readString(Path.of("../assets/levels/synergy_garden.json"))).grid();
    }
    private static int px(Cell c){return c.col()*100+50;}
    private static int py(Cell c){return c.row()*100+50;}
    private record Sim(PreparationBoard board,PlacementSelection selection,PlacementGesture gesture){}
    private Sim sim(PreparationBoard b){var s=new PlacementSelection(b);return new Sim(b,s,new PlacementGesture(b,s));}
    private void down(Sim x,Cell cell){assertTrue(x.gesture.down(0,cell,px(cell),py(cell),T0,SLOP));}
    private PlacementGesture.Event drag(Sim x,Cell to){return x.gesture.drag(0,px(to),py(to),to);}
    private PlacementGesture.Release up(Sim x,Cell cell){return x.gesture.up(0,cell,px(cell),py(cell),T0+120);}

    @Test public void case01_slimeDragToFreeCellMovesAtomicallyWithoutManaChange() {
        var b=all(300);b.place(FIRE_SLIME,A);b.place(FIRE_SLIME,A);var x=sim(b);
        var before=b.snapshot();long id=b.at(A).id();int mana=b.mana();long revision=b.layoutRevision();
        assertEquals(1L,id);assertEquals(2,b.at(A).battleLevel());assertEquals(80,b.at(A).paidMana());
        down(x,A);assertEquals(PlacementGesture.State.PRESSED,x.gesture.state());
        assertEquals(DRAG_STARTED,drag(x,C));assertEquals(PlacementGesture.State.DRAGGING_UNIT,x.gesture.state());
        assertEquals(DRAGGING,x.selection.mode());assertEquals(C,x.selection.target());assertEquals(C,x.gesture.candidate());
        // Previewing a direct drag never mutates the authoritative board or spends mana.
        assertEquals(before,b.snapshot());assertEquals(mana,b.mana());assertEquals(revision,b.layoutRevision());
        var release=up(x,C);
        assertEquals(DRAG_COMMIT,release.event());assertEquals(OK,release.outcome());assertTrue(release.moving());
        assertEquals(PlacementGesture.State.IDLE,x.gesture.state());assertEquals(IDLE,x.selection.mode());
        assertNull(b.at(A));assertNotNull(b.at(C));
        assertEquals(id,b.at(C).id());assertEquals(2,b.at(C).battleLevel());assertEquals(80,b.at(C).paidMana());
        assertEquals(FIRE_SLIME,b.at(C).type());assertEquals(mana,b.mana());assertEquals(1,b.snapshot().units().size());
        assertTrue(b.layoutRevision()>revision);
    }

    @Test public void case02_flowerDragToFreeCellMovesKeepsIdAndCostsNothing() {
        var b=all(300);b.place(NATURE_FLOWER,B);var x=sim(b);
        long id=b.at(B).id();int mana=b.mana();var before=b.snapshot();
        down(x,B);assertEquals(DRAG_STARTED,drag(x,D));
        assertEquals(before,b.snapshot());assertEquals(mana,b.mana());
        var release=up(x,D);
        assertEquals(DRAG_COMMIT,release.event());assertEquals(OK,release.outcome());
        assertNull(b.at(B));assertEquals(id,b.at(D).id());assertEquals(NATURE_FLOWER,b.at(D).type());
        assertEquals(25,b.at(D).paidMana());assertEquals(1,b.at(D).battleLevel());assertEquals(mana,b.mana());
        assertEquals(1,b.snapshot().units().size());
    }

    @Test public void case03_invalidTargetsRejectDropWithoutDebtLossOrDuplication() {
        for(Cell target:List.of(ROAD_CELL,BLOCKED_CELL,B,OUT)){
            var b=all(300);b.place(FIRE_SLIME,A);b.place(WATER_SLIME,B);var x=sim(b);
            long id=b.at(A).id();var before=b.snapshot();long revision=b.layoutRevision();
            down(x,A);assertEquals(DRAG_STARTED,drag(x,target));
            assertEquals(before,b.snapshot());
            var release=up(x,target);
            assertEquals(DRAG_REJECTED,release.event());
            var expected=target.equals(ROAD_CELL)?ROAD:target.equals(BLOCKED_CELL)?BLOCKED:target.equals(B)?OCCUPIED:OUTSIDE;
            assertEquals(expected,release.outcome());
            assertEquals(IDLE,x.selection.mode());assertEquals(PlacementGesture.State.IDLE,x.gesture.state());
            assertEquals(before,b.snapshot());assertEquals(revision,b.layoutRevision());
            assertEquals(id,b.at(A).id());assertEquals(1,b.at(A).battleLevel());assertEquals(40,b.at(A).paidMana());
            assertEquals(2,b.snapshot().units().size());assertEquals(220,b.mana());
            // Failed drags do not consume ids: the next purchase continues the sequence.
            assertEquals(OK,b.place(FIRE_SLIME,C));assertEquals(3,b.at(C).id());
        }
    }

    @Test public void case04_leavingBoardMidDragCancelsImmediatelyAndAtomically() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);
        var before=b.snapshot();
        down(x,A);assertEquals(DRAG_STARTED,drag(x,C));
        // Pointer dragged outside the board: screenCell() returns null.
        assertEquals(DRAG_CANCELLED,x.gesture.drag(0,5,5,null));
        assertEquals(PlacementGesture.State.IDLE,x.gesture.state());assertEquals(IDLE,x.selection.mode());assertFalse(x.selection.hasPreview());
        assertEquals(before,b.snapshot());assertEquals(260,b.mana());assertNull(b.at(C));
        // The following touchUp is not a second commit.
        assertEquals(PlacementGesture.Event.NONE,x.gesture.up(0,null,-4,-4,T0+200).event());
        assertEquals(before,b.snapshot());
    }

    @Test public void case05_releaseAtOriginCancelsDrag() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);
        var before=b.snapshot();
        down(x,A);assertEquals(DRAG_STARTED,drag(x,C));assertEquals(C,x.gesture.candidate());
        assertEquals(DRAG_UPDATED,x.gesture.drag(0,px(A),py(A),A));assertEquals(A,x.gesture.candidate());
        assertEquals(before,b.snapshot());
        var release=up(x,A);
        assertEquals(DRAG_CANCELLED,release.event());assertEquals(A,release.cell());assertTrue(release.moving());
        assertEquals(IDLE,x.selection.mode());assertEquals(PlacementGesture.State.IDLE,x.gesture.state());
        assertEquals(before,b.snapshot());assertEquals(260,b.mana());
        assertEquals(1,b.at(A).id());assertEquals(1,b.snapshot().units().size());
    }

    @Test public void case06_touchCancelledAndExplicitCancelAbortAtomically() {
        for(boolean viaTouchCancelled:new boolean[]{true,false}){
            var b=all(300);b.place(FIRE_SLIME,A);b.place(NATURE_FLOWER,B);var x=sim(b);
            var before=b.snapshot();
            down(x,A);assertEquals(DRAG_STARTED,drag(x,D));
            if(viaTouchCancelled)assertEquals(DRAG_CANCELLED,x.gesture.touchCancelled(0));
            else x.gesture.cancel();
            assertEquals(PlacementGesture.State.IDLE,x.gesture.state());assertEquals(IDLE,x.selection.mode());
            assertEquals(before,b.snapshot());assertEquals(235,b.mana());assertNull(b.at(D));
            assertEquals(PlacementGesture.Event.NONE,x.gesture.up(0,D,px(D),py(D),T0+200).event());
            assertEquals(before,b.snapshot());
        }
    }

    @Test public void case07_cancelDragRestoresPriorInspectAndInvalidDropKeepsInspect() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);
        long id=b.at(A).id();var before=b.snapshot();
        assertEquals(OK,x.selection.tap(A));assertEquals(INSPECT,x.selection.mode());assertEquals(id,x.selection.unitId());
        down(x,A);assertEquals(DRAG_STARTED,drag(x,C));assertEquals(DRAGGING,x.selection.mode());
        assertEquals(DRAG_REJECTED,up(x,ROAD_CELL).event());
        assertEquals(INSPECT,x.selection.mode());assertEquals(id,x.selection.unitId());assertEquals(FIRE_SLIME,x.selection.type());
        assertEquals(before,b.snapshot());
        // Back/key cancel during a drag started from inspection restores inspection first; the screen's
        // back() path then clears it. Either way nothing on the board changes.
        down(x,A);assertEquals(DRAG_STARTED,drag(x,D));
        x.gesture.cancel();assertEquals(INSPECT,x.selection.mode());
        x.selection.cancel();assertEquals(IDLE,x.selection.mode());
        assertEquals(before,b.snapshot());assertEquals(260,b.mana());
        // cancelDrag outside a drag is a harmless no-op.
        assertFalse(x.selection.cancelDrag());assertEquals(OK,x.selection.tap(A));assertEquals(INSPECT,x.selection.mode());
    }

    @Test public void case08_repeatedTouchUpSecondPointerAndForeignPointersAreIgnored() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);
        down(x,A);assertEquals(DRAG_STARTED,drag(x,C));
        // A second finger cannot start a competing gesture or drag the active one.
        assertFalse(x.gesture.down(1,C,px(C),py(C),T0+10,SLOP));
        assertEquals(PlacementGesture.Event.NONE,x.gesture.drag(1,px(D),py(D),D));
        assertEquals(PlacementGesture.Event.NONE,x.gesture.touchCancelled(1));
        assertEquals(PlacementGesture.Event.NONE,x.gesture.up(1,D,px(D),py(D),T0+20).event());
        assertEquals(PlacementGesture.State.DRAGGING_UNIT,x.gesture.state());assertEquals(C,x.selection.target());
        var release=up(x,C);assertEquals(DRAG_COMMIT,release.event());assertEquals(C,b.at(C).cell());int mana=b.mana();
        var after=b.snapshot();
        // Repeated pointer-up / foreign pointer-up after commit never charge or move twice.
        assertEquals(PlacementGesture.Event.NONE,x.gesture.up(0,C,px(C),py(C),T0+300).event());
        assertEquals(PlacementGesture.Event.NONE,x.gesture.up(1,D,px(D),py(D),T0+300).event());
        assertEquals(after,b.snapshot());assertEquals(mana,b.mana());assertNull(b.at(A));
        // A fresh gesture on the old origin (now empty) is an ordinary tap, not a rollback.
        long moved=b.at(C).id();
        assertTrue(x.gesture.down(0,A,px(A),py(A),T0+400,SLOP));
        var tap=up(x,A);assertEquals(TAP,tap.event());
        assertEquals(OK,x.selection.tap(tap.cell()));assertEquals(IDLE,x.selection.mode());
        assertEquals(moved,b.at(C).id());assertEquals(1,b.snapshot().units().size());
    }

    @Test public void case09_stalePreviewRevisionIsRejectedByCommitPreview() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);
        long id=b.at(A).id();
        assertEquals(OK,x.selection.beginDrag(id,A));assertEquals(OK,x.selection.preview(C));
        assertEquals(C,x.selection.target());
        // An unrelated board change invalidates the prepared forecast before it is committed.
        assertEquals(OK,b.place(WATER_SLIME,D));int mana=b.mana();var afterChange=b.snapshot();
        assertEquals(NOT_FOUND,x.selection.commitPreview());
        assertEquals(afterChange,b.snapshot());assertEquals(mana,b.mana());assertEquals(id,b.at(A).id());assertNull(b.at(C));
        assertEquals(DRAGGING,x.selection.mode());
    }

    @Test public void case10_waveStartDuringGestureRejectsDrop() {
        var b=all(300);b.place(FIRE_SLIME,A);b.place(NATURE_FLOWER,B);var x=sim(b);
        long id=b.at(A).id();var before=b.snapshot();
        down(x,A);assertEquals(DRAG_STARTED,drag(x,C));
        assertTrue(b.beginWave());
        var afterWave=b.snapshot();
        var release=up(x,C);
        assertEquals(DRAG_REJECTED,release.event());assertEquals(NOT_PREP,release.outcome());
        assertEquals(IDLE,x.selection.mode());assertNull(x.selection.target());
        assertEquals(afterWave,b.snapshot());assertEquals(id,b.at(A).id());assertNull(b.at(C));
        assertEquals(2,b.snapshot().units().size());assertEquals(235,b.mana());
        assertNotEquals(before,afterWave);
    }

    @Test public void case11_removedOrReplacedUnitDuringGestureRejectsDrop() {
        var b=all(300);b.place(FIRE_SLIME,A);b.place(NATURE_FLOWER,B);var x=sim(b);
        long id=b.at(A).id();
        down(x,A);assertEquals(DRAG_STARTED,drag(x,C));
        assertEquals(OK,b.remove(id));int mana=b.mana();var removed=b.snapshot();
        var release=up(x,C);
        assertEquals(DRAG_REJECTED,release.event());assertEquals(NOT_FOUND,release.outcome());
        assertEquals(removed,b.snapshot());assertEquals(mana,b.mana());assertNull(b.at(C));assertNull(b.at(A));
        assertEquals(1,b.snapshot().units().size());assertEquals(IDLE,x.selection.mode());
        // Replacing the target with another defender mid-gesture is rejected as occupied.
        var b2=all(300);b2.place(FIRE_SLIME,A);var y=sim(b2);long slime=b2.at(A).id();
        down(y,A);assertEquals(DRAG_STARTED,drag(y,C));
        assertEquals(OK,b2.place(NATURE_FLOWER,C));int afterPlace=b2.mana();var placed=b2.snapshot();
        var rej=up(y,C);assertEquals(DRAG_REJECTED,rej.event());assertEquals(OCCUPIED,rej.outcome());
        assertEquals(placed,b2.snapshot());assertEquals(afterPlace,b2.mana());assertEquals(slime,b2.at(A).id());
        assertEquals(2,b2.snapshot().units().size());assertEquals(NATURE_FLOWER,b2.at(C).type());
    }

    @Test public void case12_moveIsLockedAfterFirstWaveAndTapStillInspects() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);
        long id=b.at(A).id();assertTrue(b.beginWave());assertTrue(b.finishNonFinalWave(0));
        var before=b.snapshot();
        down(x,A);assertEquals(SWIPE_CANCELLED,drag(x,C));
        assertEquals(PlacementGesture.State.IDLE,x.gesture.state());assertEquals(IDLE,x.selection.mode());assertEquals(before,b.snapshot());
        assertEquals(PlacementGesture.Event.NONE,up(x,C).event());assertEquals(before,b.snapshot());
        // Short tap still opens inspection (and Move is refused by the selection).
        assertTrue(x.gesture.down(0,A,px(A),py(A),T0+500,SLOP));
        var tap=up(x,A);assertEquals(TAP,tap.event());
        assertEquals(OK,x.selection.tap(tap.cell()));assertEquals(INSPECT,x.selection.mode());assertEquals(id,x.selection.unitId());
        assertFalse(x.selection.moveSelected());assertEquals(INSPECT,x.selection.mode());
        assertEquals(before,b.snapshot());
    }

    @Test public void case13_dragNeverStartsWhileCardSelectedOrExplicitMoveMode() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);
        long id=b.at(A).id();var before=b.snapshot();
        x.selection.select(WATER_SLIME);assertEquals(SELECTED,x.selection.mode());
        down(x,A);assertEquals(SWIPE_CANCELLED,drag(x,C));assertEquals(SELECTED,x.selection.mode());
        assertEquals(before,b.snapshot());assertNull(b.at(C));assertEquals(260,b.mana());
        // Explicit move mode keeps its own tap/hold semantics; a swipe cancels only the gesture.
        x.selection.cancel();assertEquals(OK,x.selection.tap(A));assertTrue(x.selection.moveSelected());assertEquals(MOVING,x.selection.mode());
        down(x,A);assertEquals(SWIPE_CANCELLED,drag(x,C));assertEquals(MOVING,x.selection.mode());
        assertEquals(OK,x.selection.tap(C));assertEquals(IDLE,x.selection.mode());assertEquals(id,b.at(C).id());assertNull(b.at(A));
    }

    @Test public void case14_tapHoldAndTwoTapPlacementStillWorkThroughTheSharedGesture() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);long id=b.at(A).id();
        // 1. Short tap on a placed slime opens inspection.
        down(x,A);var tap=up(x,A);assertEquals(TAP,tap.event());
        assertEquals(OK,x.selection.tap(A));assertEquals(INSPECT,x.selection.mode());assertEquals(id,x.selection.unitId());
        // 2. Card select + hold forecast never mutates; release commits exactly once at listed price.
        x.selection.cancel();x.selection.select(FIRE_SLIME);var before=b.snapshot();
        down(x,B);assertEquals(PlacementGesture.Event.NONE,x.gesture.updateHold(T0+Motion.holdPreviewMillis()-1,B));
        assertEquals(HOLD_PREVIEW,x.gesture.updateHold(T0+Motion.holdPreviewMillis()+1,B));
        assertEquals(before,b.snapshot());assertEquals(260,b.mana());
        var quote=x.selection.quote();assertNotNull(quote);assertEquals(220,quote.manaAfter());
        var committed=up(x,B);assertEquals(HOLD_COMMIT,committed.event());assertEquals(OK,committed.outcome());assertFalse(committed.moving());
        assertEquals(220,b.mana());assertEquals(FIRE_SLIME,b.at(B).type());assertEquals(IDLE,x.selection.mode());
        var afterCommit=b.snapshot();assertNotEquals(before,afterCommit);
        // Repeat touch-up does nothing.
        assertEquals(PlacementGesture.Event.NONE,up(x,B).event());assertEquals(afterCommit,b.snapshot());assertEquals(220,b.mana());
        // 3. Card tap then cell tap still upgrades (merge) the same slime in place.
        x.selection.select(FIRE_SLIME);down(x,A);var mergeTap=up(x,A);assertEquals(TAP,mergeTap.event());
        assertEquals(OK,x.selection.tap(mergeTap.cell()));assertEquals(2,b.at(A).battleLevel());assertEquals(id,b.at(A).id());
        assertEquals(180,b.mana());assertEquals(IDLE,x.selection.mode());assertEquals(2,b.snapshot().units().size());
        // 4. An unaffordable card tap never buys anything.
        var poor=board(10);var y=sim(poor);var poorBefore=poor.snapshot();
        y.selection.select(FIRE_SLIME);down(y,A);var poorTap=up(y,A);assertEquals(TAP,poorTap.event());
        assertEquals(NOT_ENOUGH_MANA,y.selection.tap(poorTap.cell()));assertEquals(poorBefore,poor.snapshot());
        assertEquals(10,poor.mana());assertEquals(SELECTED,y.selection.mode());
    }

    @Test public void case15_pressWithSmallJitterWithinSlopRemainsTap() {
        var b=all(300);b.place(FIRE_SLIME,A);var x=sim(b);
        assertTrue(x.gesture.down(0,A,px(A),py(A),T0,SLOP));
        assertEquals(PlacementGesture.Event.NONE,x.gesture.drag(0,px(A)+SLOP-1,py(A),A));
        assertEquals(PlacementGesture.State.PRESSED,x.gesture.state());
        var release=x.gesture.up(0,A,px(A)+SLOP-1,py(A),T0+80);
        assertEquals(TAP,release.event());assertEquals(A,release.cell());
        assertEquals(OK,x.selection.tap(A));assertEquals(INSPECT,x.selection.mode());
        // Crossing the slop on the same cell starts the drag (candidate stays the origin cell).
        assertTrue(x.gesture.down(0,A,px(A),py(A),T0+100,SLOP));
        assertEquals(DRAG_STARTED,x.gesture.drag(0,px(A)+SLOP+1,py(A),A));
        assertEquals(PlacementGesture.State.DRAGGING_UNIT,x.gesture.state());assertEquals(DRAGGING,x.selection.mode());
        assertEquals(DRAG_CANCELLED,up(x,A).event());assertEquals(INSPECT,x.selection.mode());
    }

    private static List<String> linkIds(Map<Long,Synergies.ActiveAuras> active,long slimeId){
        var auras=active.get(slimeId);
        return auras==null?List.of():auras.links().stream().map(l->l.rule().id()).toList();
    }
    private static List<String> signatures(Map<Long,Synergies.ActiveAuras> active){
        var out=new ArrayList<String>();
        for(var a:active.values())for(var l:a.links())
            out.add(l.rule().id()+"@"+l.slime().cell().col()+","+l.slime().cell().row()+">"+l.flower().cell().col()+","+l.flower().cell().row());
        Collections.sort(out);return out;
    }

    @Test public void case16_directFlowerDragForecastEqualsCommitAcrossLostAndGainedLink() throws Exception {
        var synergies=BattleSimulationTest.catalog();
        var b=new PreparationBoard(garden(),500,Set.of(DefenderType.values()));
        var flowerCell=new Cell(3,0);
        b.place(FIRE_SLIME,new Cell(2,0));b.place(NATURE_FLOWER,flowerCell);
        b.place(FIRE_SLIME,new Cell(6,0));b.place(ELECTRIC_FLOWER,new Cell(7,0));
        var x=sim(b);
        long flowerId=b.at(flowerCell).id();long fireId=b.at(new Cell(2,0)).id();long secondFireId=b.at(new Cell(6,0)).id();
        int mana=b.mana();
        var initial=synergies.resolve(b.snapshot().units());
        assertEquals(List.of("fire_nature"),linkIds(initial,fireId));
        assertEquals(List.of("fire_electric"),linkIds(initial,secondFireId));
        // Drag the nature flower from (3,0) to (7,1): the first fire slime loses IGNITE and the
        // second fire slime gains a second aura next to its existing electric flower.
        var target=new Cell(7,1);
        down(x,flowerCell);assertEquals(DRAG_STARTED,drag(x,target));
        var beforeUnits=b.snapshot().units();
        var changes=synergies.changes(beforeUnits,NATURE_FLOWER,target,flowerId);
        assertEquals(2,changes.size());
        assertTrue(changes.stream().anyMatch(c->c.slime().id()==fireId&&!c.before().isEmpty()&&c.after().isEmpty()));
        assertTrue(changes.stream().anyMatch(c->c.slime().id()==secondFireId&&!c.before().isEmpty()&&c.after().size()==2));
        var projected=synergies.hypothetical(beforeUnits,NATURE_FLOWER,target,flowerId);
        assertEquals(mana,b.mana());assertNotNull(b.at(flowerCell));assertNull(b.at(target));
        var release=up(x,target);assertEquals(DRAG_COMMIT,release.event());assertEquals(OK,release.outcome());
        var actual=synergies.resolve(b.snapshot().units());
        assertEquals(signatures(projected),signatures(actual));
        assertEquals(List.of(),linkIds(actual,fireId));
        assertEquals(Set.of("fire_nature","fire_electric"),Set.copyOf(linkIds(actual,secondFireId)));
        assertEquals(flowerId,b.at(target).id());assertEquals(mana,b.mana());assertNull(b.at(flowerCell));
        // Second drag to an empty corner (0,3): the second fire slime drops back to one aura.
        var corner=new Cell(0,3);
        down(x,target);assertEquals(DRAG_STARTED,drag(x,corner));
        var projected2=synergies.hypothetical(b.snapshot().units(),NATURE_FLOWER,corner,flowerId);
        assertEquals(DRAG_COMMIT,up(x,corner).event());
        var actual2=synergies.resolve(b.snapshot().units());
        assertEquals(signatures(projected2),signatures(actual2));
        assertEquals(List.of("fire_electric"),linkIds(actual2,secondFireId));
        assertEquals(List.of(),linkIds(actual2,fireId));
        assertEquals(mana,b.mana());
    }

    @Test public void case17_dragForecastCoversResonanceTwoAurasAndConflictRejection() throws Exception {
        var synergies=BattleSimulationTest.catalog();
        // Pure resonance forecast: light slime (7,0) + light flower moved from (5,3) to (6,1) (adjacent).
        var b=new PreparationBoard(garden(),500,Set.of(DefenderType.values()));
        var x=sim(b);
        b.place(LIGHT_SLIME,new Cell(7,0));b.place(LIGHT_FLOWER,new Cell(5,3));
        long lightSlime=b.at(new Cell(7,0)).id();long lightFlower=b.at(new Cell(5,3)).id();int mana=b.mana();
        assertEquals(List.of(),linkIds(synergies.resolve(b.snapshot().units()),lightSlime));
        down(x,new Cell(5,3));assertEquals(DRAG_STARTED,drag(x,new Cell(6,1)));
        var projected=synergies.hypothetical(b.snapshot().units(),LIGHT_FLOWER,new Cell(6,1),lightFlower);
        assertEquals(Synergies.Effect.PURE_RESONANCE,projected.get(lightSlime).links().get(0).rule().effect());
        assertEquals(List.of("light_light_resonance"),linkIds(projected,lightSlime));
        assertEquals(1.25,Synergies.damageMultiplier(projected.get(lightSlime)),1e-9);
        assertEquals(mana,b.mana());assertEquals(new Cell(5,3),b.at(new Cell(5,3)).cell());
        assertEquals(DRAG_COMMIT,up(x,new Cell(6,1)).event());
        var actual=synergies.resolve(b.snapshot().units());
        assertEquals(signatures(projected),signatures(actual));
        assertEquals(1.25,Synergies.damageMultiplier(actual.get(lightSlime)),1e-9);
        assertEquals(lightFlower,b.at(new Cell(6,1)).id());assertEquals(mana,b.mana());

        // Two simultaneous auras + cap conflict on a third flower reached by direct drag.
        var two=new PreparationBoard(garden(),500,Set.of(DefenderType.values()));var y=sim(two);
        var hub=new Cell(2,3);
        two.place(FIRE_SLIME,hub);two.place(NATURE_FLOWER,new Cell(1,3));two.place(ELECTRIC_FLOWER,new Cell(2,2));
        two.place(LIGHT_FLOWER,new Cell(0,3));
        long hubId=two.at(hub).id();long lightFlowerId=two.at(new Cell(0,3)).id();int builtMana=two.mana();
        var activeBefore=synergies.resolve(two.snapshot().units()).get(hubId);
        assertEquals(2,activeBefore.links().size());
        assertEquals(Set.of("fire_nature","fire_electric"),Set.copyOf(activeBefore.links().stream().map(l->l.rule().id()).toList()));
        down(y,new Cell(0,3));assertEquals(DRAG_STARTED,drag(y,new Cell(3,3)));
        var beforeCommit=two.snapshot().units();
        var projectedTwo=synergies.hypothetical(beforeCommit,LIGHT_FLOWER,new Cell(3,3),lightFlowerId);
        assertEquals(2,projectedTwo.get(hubId).links().size());
        assertTrue(projectedTwo.get(hubId).reasons().contains(Synergies.Reason.CAP_REACHED));
        assertEquals(builtMana,two.mana());
        assertEquals(DRAG_COMMIT,up(y,new Cell(3,3)).event());
        var actualTwo=synergies.resolve(two.snapshot().units());
        assertEquals(signatures(projectedTwo),signatures(actualTwo));
        assertEquals(projectedTwo.get(hubId).reasons(),actualTwo.get(hubId).reasons());
        assertTrue(actualTwo.get(hubId).reasons().contains(Synergies.Reason.CAP_REACHED));
        assertEquals(lightFlowerId,two.at(new Cell(3,3)).id());assertNull(two.at(new Cell(0,3)));
        assertEquals(builtMana,two.mana());assertEquals(1,two.snapshot().units().stream().filter(u->!u.type().flower()).count());
        assertEquals(3,two.snapshot().units().stream().filter(u->u.type().flower()).count());
    }

    @Test public void case18_pricesQuotesAndOrderStayStableAcrossCancelledAndCommittedDrags() {
        var b=all(300);b.place(FIRE_SLIME,A);b.place(NATURE_FLOWER,B);b.place(WATER_SLIME,C);var x=sim(b);
        var orderBefore=b.snapshot().units().stream().map(PreparationBoard.Unit::id).toList();
        var free=new Cell(0,2);
        var quoteFresh=b.quote(FIRE_SLIME,free);var quoteMerge=b.quote(FIRE_SLIME,A);
        assertEquals(OK,quoteFresh.outcome());assertEquals(40,quoteFresh.price());assertEquals(OK,quoteMerge.outcome());
        assertEquals(2,quoteMerge.toLevel());assertEquals(1L,quoteMerge.targetId());
        var before=b.snapshot();int mana=b.mana();
        for(int i=0;i<3;i++){
            down(x,A);assertEquals(DRAG_STARTED,drag(x,D));assertEquals(DRAG_CANCELLED,up(x,A).event());
            down(x,B);assertEquals(DRAG_STARTED,drag(x,ROAD_CELL));assertEquals(DRAG_REJECTED,up(x,ROAD_CELL).event());
            down(x,C);assertEquals(DRAG_STARTED,drag(x,BLOCKED_CELL));assertEquals(DRAG_REJECTED,up(x,BLOCKED_CELL).event());
            assertEquals(before,b.snapshot());assertEquals(mana,b.mana());
        }
        assertEquals(orderBefore,b.snapshot().units().stream().map(PreparationBoard.Unit::id).toList());
        assertEquals(List.of(1L,2L,3L),orderBefore);
        assertEquals(quoteFresh,b.quote(FIRE_SLIME,free));assertEquals(quoteMerge,b.quote(FIRE_SLIME,A));
        // A successful move keeps insertion order, id order, prices and mana untouched.
        down(x,A);assertEquals(DRAG_STARTED,drag(x,D));assertEquals(DRAG_COMMIT,up(x,D).event());
        assertEquals(orderBefore,b.snapshot().units().stream().map(PreparationBoard.Unit::id).toList());
        assertEquals(D,b.at(D).cell());assertEquals(1L,b.at(D).id());assertEquals(3,b.snapshot().units().size());
        assertEquals(mana,b.mana());assertEquals(quoteFresh,b.quote(FIRE_SLIME,free));
        var movedMerge=b.quote(FIRE_SLIME,D);
        assertEquals(OK,movedMerge.outcome());assertEquals(1L,movedMerge.targetId());assertEquals(2,movedMerge.toLevel());
        assertEquals(quoteMerge.price(),movedMerge.price());assertEquals(quoteMerge.manaAfter(),movedMerge.manaAfter());
        assertEquals(OK,b.quote(FIRE_SLIME,A).outcome());assertEquals(0L,b.quote(FIRE_SLIME,A).targetId());
    }
}
