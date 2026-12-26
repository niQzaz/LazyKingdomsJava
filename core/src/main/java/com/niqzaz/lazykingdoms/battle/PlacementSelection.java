package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.Cell;

/**
 * UI interaction state for two-tap placement, hold forecasts and direct drag & drop.
 *
 * <p>A card tap selects a type. A subsequent valid touchUp places, merges or moves immediately.
 * Holding a cell can set an explicit {@link #preview(Cell)} forecast; {@link #commitPreview()}
 * revalidates it before committing so a stale or repeated pointer-up can never charge twice.
 * A placed defender can also be dragged directly in PREP before the first wave:
 * {@link #beginDrag(long, Cell)} enters {@link Mode#DRAGGING}, previews are side-effect-free and
 * {@link #cancelDrag()} restores the previous selection without touching the board.
 * Choosing cards, previewing, dragging and cancelling never change the board.</p>
 */
public final class PlacementSelection {
    public enum Mode { IDLE, SELECTED, INSPECT, MOVING, DRAGGING }
    private final PreparationBoard board;
    private Mode mode=Mode.IDLE;
    private DefenderType type;
    private long id=-1;
    private Cell target;
    private PreparationBoard.Snapshot forecast;
    private PreparationBoard.Quote quote;
    private long forecastBoard=-1,forecastLayout=-1;
    // Selection context captured when a direct drag starts so cancelling it is atomic.
    private Mode dragReturnMode=Mode.IDLE;
    private DefenderType dragReturnType;
    private long dragReturnId=-1,dragRevision=-1;
    public PlacementSelection(PreparationBoard board) { this.board=board; }
    public Mode mode() { return mode; }
    public DefenderType type() { return type; }
    public long unitId() { return id; }
    /** Evaluated preview for the held target; null unless a card placement is previewed. */
    public PreparationBoard.Quote quote() { return quote; }
    /** True for both the explicit "move" command and a direct drag gesture. */
    public boolean movingSelection() { return mode==Mode.MOVING||mode==Mode.DRAGGING; }
    /** Tapping the already selected card cancels; another card switches immediately. */
    public void select(DefenderType type) {
        if(mode==Mode.SELECTED&&this.type==type){cancel();return;}
        clearPreview();clearDragReturn();this.type=type;id=-1;mode=Mode.SELECTED;
    }
    public void cancel() {
        clearPreview();clearDragReturn();mode=Mode.IDLE;type=null;id=-1;
    }
    private void clearDragReturn(){dragReturnMode=Mode.IDLE;dragReturnType=null;dragReturnId=-1;}
    public boolean moveSelected() {
        if (board.fieldMerges() || mode!=Mode.INSPECT || board.byId(id)==null || board.snapshot().firstWaveStarted() || board.phase()!=PreparationBoard.Phase.PREP) return false;
        clearPreview();mode=Mode.MOVING;return true;
    }
    /**
     * Starts a direct drag of a placed defender. Only a defender at {@code from} can be dragged,
     * only during PREP and only before the first wave; validation is side-effect-free.
     * The previous selection is remembered for {@link #cancelDrag()}.
     */
    public PreparationBoard.Outcome beginDrag(long unitId, Cell from) {
        if (mode==Mode.DRAGGING) return PreparationBoard.Outcome.NOT_FOUND;
        if (board.phase()!=PreparationBoard.Phase.PREP) return PreparationBoard.Outcome.NOT_PREP;
        if (!board.fieldMerges() && board.snapshot().firstWaveStarted()) return PreparationBoard.Outcome.MOVE_LOCKED;
        var unit=board.byId(unitId);
        if (unit==null || from==null || !unit.cell().equals(from)) return PreparationBoard.Outcome.NOT_FOUND;
        var guard=board.fieldMerges()?(board.canMerge(unitId)?PreparationBoard.Outcome.OK:PreparationBoard.Outcome.MOVE_LOCKED):board.canMove(unitId,from);
        if (guard!=PreparationBoard.Outcome.OK) return guard;
        clearPreview();
        dragReturnMode=mode==Mode.INSPECT?Mode.INSPECT:Mode.IDLE;
        dragReturnType=type;dragReturnId=id;
        dragRevision=board.boardRevision();
        mode=Mode.DRAGGING;type=unit.type();id=unit.id();
        return PreparationBoard.Outcome.OK;
    }
    /**
     * Cancels a direct drag without mutating the board and restores the selection that existed
     * before {@link #beginDrag(long, Cell)} (an inspection or idle state).
     */
    public boolean cancelDrag() {
        if (mode!=Mode.DRAGGING) return false;
        clearPreview();
        Mode restore=dragReturnMode;DefenderType priorType=dragReturnType;long priorId=dragReturnId;
        clearDragReturn();mode=Mode.IDLE;type=null;id=-1;
        if (restore==Mode.INSPECT) {
            var unit=board.byId(priorId);
            if (unit!=null) { mode=Mode.INSPECT;type=unit.type()!=null?unit.type():priorType;id=unit.id(); }
        }
        return true;
    }
    /** Immediate two-tap commit on touchUp. Invalid actions never mutate the board. */
    public PreparationBoard.Outcome tap(Cell cell) {
        clearPreview();
        if (mode==Mode.SELECTED) {
            if(cell==null)return PreparationBoard.Outcome.OUTSIDE;
            var evaluated=board.quote(type,cell);
            if(evaluated.outcome()!=PreparationBoard.Outcome.OK)return evaluated.outcome();
            var result=board.place(type,cell);
            if(result==PreparationBoard.Outcome.OK)cancel();
            return result;
        }
        if (mode==Mode.MOVING) {
            if(cell==null)return PreparationBoard.Outcome.OUTSIDE;
            var result=board.canDrop(id,cell);
            if(result!=PreparationBoard.Outcome.OK)return result;
            result=board.move(id,cell);
            if(result==PreparationBoard.Outcome.OK)cancel();
            return result;
        }
        if (mode==Mode.DRAGGING) return PreparationBoard.Outcome.NOT_FOUND;
        if(board.fieldMerges()&&mode==Mode.INSPECT&&board.phase()==PreparationBoard.Phase.PREP){
            var other=board.at(cell);
            if(other!=null&&other.id()==id){cancel();return PreparationBoard.Outcome.OK;}
            if(other!=null&&other.type()==type&&!type.flower()){
                var result=board.combine(id,other.id());
                if(result==PreparationBoard.Outcome.OK)cancel();
                return result;
            }
        }
        return inspect(cell);
    }
    /** Show a forecast for a held or dragged cell without spending mana or consuming an ID. */
    public PreparationBoard.Outcome preview(Cell cell) {
        clearPreview();
        if (mode!=Mode.SELECTED && mode!=Mode.MOVING && mode!=Mode.DRAGGING) return PreparationBoard.Outcome.NOT_FOUND;
        if(cell==null)return PreparationBoard.Outcome.OUTSIDE;
        target=cell;
        forecast=board.snapshot();forecastBoard=board.boardRevision();forecastLayout=board.layoutRevision();
        if(mode==Mode.SELECTED){
            quote=board.quote(type,cell);
            return quote.outcome();
        }
        return board.canDrop(id,cell);
    }
    /** Commit a held preview after revalidating revisions, price, target and level. */
    public PreparationBoard.Outcome commitPreview() {
        if(target==null)return PreparationBoard.Outcome.NOT_FOUND;
        boolean fresh=board.snapshot().equals(forecast)&&board.boardRevision()==forecastBoard&&board.layoutRevision()==forecastLayout;
        if(!fresh||(mode==Mode.DRAGGING&&dragRevision!=board.boardRevision())){
            // Report the current rejection reason, but never re-target a stale successful drop.
            var reason=mode==Mode.DRAGGING?board.canDrop(id,target):PreparationBoard.Outcome.NOT_FOUND;
            clearPreview();
            return reason==PreparationBoard.Outcome.OK?PreparationBoard.Outcome.NOT_FOUND:reason;
        }
        if(mode==Mode.SELECTED){
            var current=board.quote(type,target);
            // A previewed upgrade/placement must not silently turn into another intent or price.
            if(quote==null||!current.equals(quote)){clearPreview();return PreparationBoard.Outcome.NOT_FOUND;}
        }
        Cell held=target;
        var result=mode==Mode.SELECTED?board.quote(type,held).outcome()
                :mode==Mode.MOVING||mode==Mode.DRAGGING?board.canDrop(id,held):PreparationBoard.Outcome.NOT_FOUND;
        if(result==PreparationBoard.Outcome.OK)
            result=mode==Mode.SELECTED?board.place(type,held):mode==Mode.MOVING||mode==Mode.DRAGGING?board.drop(id,held):PreparationBoard.Outcome.NOT_FOUND;
        if(result==PreparationBoard.Outcome.OK)cancel();else clearPreview();
        return result;
    }
    /** Open inspection for a defender. Empty cells clear any stale inspection. */
    public PreparationBoard.Outcome inspect(Cell cell) {
        clearPreview();
        if(cell==null||!board.grid().contains(cell))return PreparationBoard.Outcome.OUTSIDE;
        var unit=board.at(cell);
        if(unit==null){cancel();return PreparationBoard.Outcome.OK;}
        id=unit.id();type=unit.type();mode=Mode.INSPECT;
        return PreparationBoard.Outcome.OK;
    }
    public Cell target(){return target;}
    public boolean hasPreview(){return target!=null;}
    public void clearPreview(){target=null;forecast=null;quote=null;forecastBoard=-1;forecastLayout=-1;}
    public PreparationBoard.Outcome removeSelected() {
        if (mode!=Mode.INSPECT) return PreparationBoard.Outcome.NOT_FOUND;
        var result=board.remove(id);
        if (result==PreparationBoard.Outcome.OK) cancel();
        return result;
    }
}
