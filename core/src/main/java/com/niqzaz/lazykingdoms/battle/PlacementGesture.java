package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.DevelopmentRules;
import com.niqzaz.lazykingdoms.ui.Motion;
import com.niqzaz.lazykingdoms.world.Cell;

/**
 * Pure-Java world gesture state machine shared by the screen and JVM tests.
 *
 * <p>It never mutates the board or profile on its own. It only translates pointer events into
 * {@link PlacementSelection} intents. A small movement before the hold delay is still a swipe
 * cancel for card placement; pressing a movable placed defender and crossing the same slop
 * starts a direct drag. Every release path either commits exactly once through the authoritative
 * {@link PreparationBoard} or cancels without charging mana, moving units or changing order.</p>
 */
public final class PlacementGesture {
    public enum State { IDLE, PRESSED, HOLD_PREVIEW, DRAGGING_UNIT, CANCELLED }
    public enum Event {
        NONE, HOLD_PREVIEW, DRAG_STARTED, DRAG_UPDATED, DRAG_CANCELLED, SWIPE_CANCELLED,
        TAP, HOLD_COMMIT, DRAG_COMMIT, DRAG_REJECTED
    }
    /** Result of a release (or a terminal drag event). {@code cell} is the target of the commit. */
    public record Release(Event event,Cell cell,PreparationBoard.Outcome outcome,boolean moving,PreparationBoard.Quote quote) {
        static Release none(){return new Release(Event.NONE,null,null,false,null);}
    }

    private final PreparationBoard board;
    private final PlacementSelection selection;
    private State state=State.IDLE;
    private int pointer=-1;
    private int downX,downY,lastX,lastY,slopPx=6;
    private long downTimeMs,dragUnitId=-1;
    private Cell downCell,candidate;

    public PlacementGesture(PreparationBoard board,PlacementSelection selection) {
        if(board==null||selection==null)throw new IllegalArgumentException("Board and selection required");
        this.board=board;this.selection=selection;
    }
    public State state(){return state;}
    public boolean active(){return state!=State.IDLE;}
    public int pointer(){return pointer;}
    public int lastX(){return lastX;}
    public int lastY(){return lastY;}
    /** Cell to decorate for hover/press; active previews also expose {@link PlacementSelection#target()}. */
    public Cell candidate(){return candidate;}

    /** Starts one pointer gesture on a board cell. Never commits or charges anything. */
    public boolean down(int pointer,Cell cell,int x,int y,long nowMs,int slopPx) {
        if(state!=State.IDLE||cell==null)return false;
        this.pointer=pointer;downCell=cell;candidate=cell;
        downX=x;downY=y;lastX=x;lastY=y;downTimeMs=nowMs;this.slopPx=Math.max(1,slopPx);
        dragUnitId=-1;
        if((selection.mode()==PlacementSelection.Mode.IDLE||selection.mode()==PlacementSelection.Mode.INSPECT)
                &&board.phase()==PreparationBoard.Phase.PREP&&(board.fieldMerges()||!board.snapshot().firstWaveStarted())){
            var unit=board.at(cell);
            if(unit!=null&&(board.fieldMerges()?board.canMerge(unit.id()):board.canMove(unit.id(),cell)==PreparationBoard.Outcome.OK))dragUnitId=unit.id();
        }
        state=State.PRESSED;
        return true;
    }

    /** Updates the pointer. Direct drag starts only when a movable placed defender is pressed. */
    public Event drag(int pointer,int x,int y,Cell cell) {
        if(pointer!=this.pointer||state==State.IDLE)return Event.NONE;
        lastX=x;lastY=y;
        double distance=Math.hypot(x-downX,y-downY);
        if(state==State.DRAGGING_UNIT){
            if(cell==null){selection.cancelDrag();clearPointer();return Event.DRAG_CANCELLED;}
            candidate=cell;selection.preview(cell);
            return Event.DRAG_UPDATED;
        }
        if(state==State.HOLD_PREVIEW){
            if(cell==null){selection.clearPreview();clearPointer();return Event.DRAG_CANCELLED;}
            candidate=cell;selection.preview(cell);
            return Event.HOLD_PREVIEW;
        }
        if(state!=State.PRESSED)return Event.NONE;
        if(distance>slopPx){
            if(dragUnitId>0){
                if(cell==null){selection.clearPreview();clearPointer();return Event.SWIPE_CANCELLED;}
                var started=selection.beginDrag(dragUnitId,downCell);
                if(started==PreparationBoard.Outcome.OK){
                    dragUnitId=selection.unitId();state=State.DRAGGING_UNIT;
                    candidate=cell;selection.preview(cell);
                    return Event.DRAG_STARTED;
                }
            }
            // A swipe never leaves a stale preview or selection change behind.
            selection.clearPreview();clearPointer();return Event.SWIPE_CANCELLED;
        }
        return Event.NONE;
    }

    /**
     * Advances the optional hold timer. Only card placement or the explicit move mode is previewed
     * this way; a stationary press on a defender remains a tap until it moves past slop.
     */
    public Event updateHold(long nowMs,Cell cell) {
        if(state!=State.PRESSED||board.phase()!=PreparationBoard.Phase.PREP)return Event.NONE;
        var mode=selection.mode();
        if(mode!=PlacementSelection.Mode.SELECTED&&mode!=PlacementSelection.Mode.MOVING)return Event.NONE;
        if(nowMs-downTimeMs<Motion.holdPreviewMillis())return Event.NONE;
        if(cell==null){selection.clearPreview();clearPointer();return Event.SWIPE_CANCELLED;}
        candidate=cell;selection.preview(cell);state=State.HOLD_PREVIEW;
        return Event.HOLD_PREVIEW;
    }

    /**
     * Releases the active pointer. A valid direct drag or hold commits exactly once; an invalid
     * drop restores the pre-drag selection and reports the domain outcome without any change.
     */
    public Release up(int pointer,Cell cell,int x,int y,long nowMs) {
        if(pointer!=this.pointer)return Release.none();
        lastX=x;lastY=y;
        State released=state;Cell origin=downCell;
        int startX=downX,startY=downY;
        clearPointer();
        if(released==State.DRAGGING_UNIT){
            if(cell==null){
                selection.cancelDrag();
                return new Release(Event.DRAG_REJECTED,null,PreparationBoard.Outcome.OUTSIDE,true,null);
            }
            if(cell.equals(origin)){
                selection.cancelDrag();
                return new Release(Event.DRAG_CANCELLED,origin,null,true,null);
            }
            if(!cell.equals(selection.target()))selection.preview(cell);
            if(selection.target()==null){
                selection.cancelDrag();
                return new Release(Event.DRAG_REJECTED,cell,PreparationBoard.Outcome.NOT_FOUND,true,null);
            }
            var outcome=selection.commitPreview();
            if(outcome==PreparationBoard.Outcome.OK)
                return new Release(Event.DRAG_COMMIT,cell,outcome,true,null);
            selection.cancelDrag();
            return new Release(Event.DRAG_REJECTED,cell,outcome,true,null);
        }
        if(released==State.HOLD_PREVIEW){
            if(cell==null){selection.clearPreview();return Release.none();}
            if(!cell.equals(selection.target()))selection.preview(cell);
            Cell target=selection.target();
            if(target==null){selection.clearPreview();return Release.none();}
            boolean moving=selection.mode()==PlacementSelection.Mode.MOVING;
            var quote=selection.quote();
            var outcome=selection.commitPreview();
            return new Release(Event.HOLD_COMMIT,target,outcome,moving,quote);
        }
        if(released==State.CANCELLED){
            selection.clearPreview();
            return Release.none();
        }
        if(released==State.PRESSED){
            boolean same=cell!=null&&cell.equals(origin)&&Math.hypot(x-startX,y-startY)<=slopPx;
            if(!same||cell==null){selection.clearPreview();return Release.none();}
            return new Release(Event.TAP,cell,null,false,null);
        }
        return Release.none();
    }

    /** Android/libGDX cancellation: abort a drag or preview, never commit. */
    public Event touchCancelled(int pointer) {
        if(pointer!=this.pointer)return Event.NONE;
        Event event=Event.NONE;
        if(state==State.DRAGGING_UNIT){selection.cancelDrag();event=Event.DRAG_CANCELLED;}
        else selection.clearPreview();
        clearPointer();
        return event;
    }

    /** Aborts any active gesture (pause, resize, second finger, destructive UI action). */
    public void cancel() {
        if(state==State.DRAGGING_UNIT)selection.cancelDrag();
        else if(state==State.HOLD_PREVIEW)selection.clearPreview();
        clearPointer();
    }

    /** Desktop hover candidate, ignored while a gesture is active. */
    public void hover(Cell cell) {
        if(state==State.IDLE)candidate=cell;
    }

    private void clearPointer() {
        state=State.IDLE;pointer=-1;downCell=null;candidate=null;dragUnitId=-1;
        lastX=0;lastY=0;
    }
}
