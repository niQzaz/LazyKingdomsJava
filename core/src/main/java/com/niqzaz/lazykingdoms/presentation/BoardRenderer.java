package com.niqzaz.lazykingdoms.presentation;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.battle.PlacementSelection;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.BoardCoordinates;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Outcome.OK;

/** Original stylised garden primitives; independent of simulation timing. */
public final class BoardRenderer implements Disposable {
    private final ShapeRenderer shapes=new ShapeRenderer();
    private static final Color GRASS=Color.valueOf("A8C77B"), GRASS_ALT=Color.valueOf("B3CD86"),
            EDGE=Color.valueOf("739453"), PATH=Color.valueOf("D9BB85"), PATH_EDGE=Color.valueOf("A98B5B"),
            AVAILABLE=Color.valueOf("D5E5AE"), SELECT=Color.valueOf("548BBD"),
            FIRE=Color.valueOf("D96A3A"), FIRE_LIGHT=Color.valueOf("F7B55D"),
            FLOWER=Color.valueOf("F8E7AB"), STEM=Color.valueOf("597A4B"), CORE=Color.valueOf("D47773"),
            INK=Color.valueOf("263B2D"), CREAM=Color.valueOf("F5E8CA"), NATURE=Color.valueOf("72B77A"), ELECTRIC=Color.valueOf("EACA54"), DARK=Color.valueOf("987AC6"), GOLD=Color.valueOf("E7B74B");
    public void draw(Viewport viewport, PreparationBoard board, PlacementSelection selection,
                     Cell candidate, BattleSimulation.Snapshot battle,Synergies synergies) {
        Grid grid=board.grid();
        var units=board.snapshot().units();
        var links=synergies.resolve(units);
        boolean selecting=selection.mode()==PlacementSelection.Mode.SELECTED||selection.mode()==PlacementSelection.Mode.MOVING;
        boolean moving=selection.mode()==PlacementSelection.Mode.MOVING;
        long movingId=moving?selection.unitId():-1;
        var previewQuote=selecting&&candidate!=null&&!moving?board.quote(selection.type(),candidate):null;
        boolean mergePreview=previewQuote!=null&&previewQuote.merge();
        boolean validPreview=selecting&&candidate!=null&&(moving?board.canMove(movingId,candidate)==OK:previewQuote.outcome()==OK);
        var previews=validPreview?synergies.preview(units,selection.type(),candidate,movingId):java.util.List.<Synergies.Link>of();
        viewport.apply();
        shapes.setProjectionMatrix(viewport.getCamera().combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(EDGE); shapes.rect(0,0,grid.width(),grid.height());
        for (int row=0;row<grid.height();row++) for (int col=0;col<grid.width();col++) {
            Cell cell=new Cell(col,row);
            float y=grid.height()-1-row;
            boolean allowed=selection.mode()==PlacementSelection.Mode.SELECTED
                    ? board.canPlace(selection.type(),cell)==OK
                    : selection.mode()==PlacementSelection.Mode.MOVING && board.canMove(selection.unitId(),cell)==OK;
            shapes.setColor(allowed?AVAILABLE:((row+col)%2==0?GRASS:GRASS_ALT));
            shapes.rect(col+0.025f,y+0.025f,0.95f,0.95f);
            if (grid.blocked().contains(cell)) {
                shapes.setColor(INK); shapes.rect(col+.21f,y+.21f,.58f,.58f);
            }
        }
        road(grid,PATH_EDGE,.82f);
        road(grid,PATH,.69f);
        for (int i=0;i<grid.route().size()-1;i++) {
            Cell a=grid.route().get(i),b=grid.route().get(i+1);
            float x=BoardCoordinates.centerX(a), y=BoardCoordinates.centerY(a,grid);
            float dx=b.col()-a.col(), dy=a.row()-b.row();
            shapes.setColor(PATH_EDGE);
            shapes.triangle(x+dx*.22f,y+dy*.22f,
                    x-dx*.08f-dy*.13f,y-dy*.08f+dx*.13f,
                    x-dx*.08f+dy*.13f,y-dy*.08f-dx*.13f);
        }
        Cell finish=grid.route().get(grid.route().size()-1);
        float fx=BoardCoordinates.centerX(finish),fy=BoardCoordinates.centerY(finish,grid);
        shapes.setColor(INK); shapes.circle(fx,fy,.35f,28);
        shapes.setColor(CORE);
        shapes.circle(fx-.1f,fy+.08f,.16f,20);
        shapes.circle(fx+.1f,fy+.08f,.16f,20);
        shapes.triangle(fx-.25f,fy+.08f,fx+.25f,fy+.08f,fx,fy-.24f);
        // Aura links beneath defenders; outline for the actual eight-neighbour footprint.
        if(board.snapshot().phase()==PreparationBoard.Phase.PREP){
            for(var unit:units)if(unit.type().flower()){
                shapes.setColor(element(unit.type()));
                for(int row=unit.cell().row()-1;row<=unit.cell().row()+1;row++)for(int col=unit.cell().col()-1;col<=unit.cell().col()+1;col++){
                    Cell c=new Cell(col,row);if(!grid.buildable(c)||c.equals(unit.cell()))continue;
                    float y=grid.height()-1-row;
                    shapes.rect(col+.10f,y+.10f,.10f,.035f);shapes.rect(col+.10f,y+.10f,.035f,.10f);
                }
            }
        }
        // Render the projected link set, not the union with links that would disappear.
        if(validPreview){
            var projected=synergies.hypothetical(units,selection.type(),candidate,movingId);
            for(var link:projected.values())drawLink(grid,link,previews.contains(link));
        }else for(var link:links.values())drawLink(grid,link,false);
        for (var unit:units) {
            float x=BoardCoordinates.centerX(unit.cell()),y=BoardCoordinates.centerY(unit.cell(),grid);
            boolean focused=selection.unitId()==unit.id();
            var link=links.get(unit.id());
            if(link!=null){shapes.setColor(effectColor(link.rule().effect()));shapes.circle(x,y,.445f,30);}
            shapes.setColor(focused?SELECT:INK); shapes.circle(x,y,.37f,30);
            int shownLevel=mergePreview&&unit.cell().equals(candidate)?previewQuote.toLevel():unit.battleLevel();
            drawUnit(x,y,unit.type(),shownLevel);
        }
        if(validPreview&&!mergePreview) {
            float x=BoardCoordinates.centerX(candidate),y=BoardCoordinates.centerY(candidate,grid);
            shapes.setColor(previews.isEmpty()?INK:effectColor(previews.get(0).rule().effect()));shapes.circle(x,y,.40f,30);
            drawUnit(x,y,selection.type(),1);
        }
        for(var e:battle.enemies()) {
            Grid.RoutePoint point=grid.positionAt(e.distance());
            float x=(float)point.col(),y=grid.height()-(float)point.row();
            float radius=e.type()==com.niqzaz.lazykingdoms.content.EnemyType.HEAVY?.27f:.19f;
            shapes.setColor(INK);shapes.circle(x,y,radius+.035f,20);
            shapes.setColor(switch(e.type()) {
                case ORDINARY -> CREAM;case FAST -> Color.GOLD;case HEAVY -> Color.SLATE;case SPECIALIST -> Color.VIOLET;
            });
            shapes.circle(x,y,radius,20);
            shapes.setColor(INK);shapes.circle(x-.065f,y+.035f,.028f,10);shapes.circle(x+.065f,y+.035f,.028f,10);
            if(e.burning()){shapes.setColor(FIRE_LIGHT);shapes.circle(x,y-radius,.075f,14);}
            shapes.setColor(INK);shapes.rect(x-.22f,y+radius+.07f,.44f,.055f);
            shapes.setColor(CORE);shapes.rect(x-.21f,y+radius+.08f,.42f*(float)(e.hp()/e.maxHp()),.035f);
        }
        for(var shot:battle.shots()){
            float t=1-shot.ticks()/6f;
            float x=(float)(shot.fromX()+(shot.toX()-shot.fromX())*t);
            float y=grid.height()-(float)(shot.fromY()+(shot.toY()-shot.fromY())*t);
            shapes.setColor(element(shot.type()));
            shapes.circle(x,y,.075f,14);
        }
        shapes.end();
        if(!battle.pulses().isEmpty()){
            shapes.begin(ShapeRenderer.ShapeType.Line);
            for(var p:battle.pulses()){
                float x=(float)p.col(),y=grid.height()-(float)p.row();
                float radius=.23f+(12-p.ticks())*.035f;
                shapes.setColor(effectColor(p.effect()));
                shapes.circle(x,y,radius,24);shapes.circle(x,y,radius+.03f,24);
            }
            shapes.end();
        }
        if (candidate!=null && grid.contains(candidate) && selection.mode()!=PlacementSelection.Mode.IDLE
                && selection.type()!=null) {
            shapes.begin(ShapeRenderer.ShapeType.Line);
            shapes.setColor(SELECT);
            float x=BoardCoordinates.centerX(candidate), y=BoardCoordinates.centerY(candidate,grid);
            shapes.rect(x-.47f,y-.47f,.94f,.94f);
            if (selection.mode()==PlacementSelection.Mode.SELECTED || selection.mode()==PlacementSelection.Mode.MOVING)
                range(x,y,selection.type());
            shapes.end();
        }
    }
    private void drawLink(Grid grid,Synergies.Link link,boolean ghost){
        float x=BoardCoordinates.centerX(link.slime().cell()),y=BoardCoordinates.centerY(link.slime().cell(),grid);
        float fx=BoardCoordinates.centerX(link.flower().cell()),fy=BoardCoordinates.centerY(link.flower().cell(),grid);
        shapes.setColor(INK);shapes.rectLine(x,y,fx,fy,ghost?.105f:.074f);
        shapes.setColor(effectColor(link.rule().effect()));shapes.rectLine(x,y,fx,fy,ghost?.075f:.041f);
        shapes.circle((x+fx)/2,(y+fy)/2,ghost?.1f:.065f,18);
    }
    private static Color element(DefenderType type){
        return switch(type){
            case FIRE_SLIME,FIRE_FLOWER->FIRE_LIGHT;
            case WATER_SLIME,WATER_FLOWER->SELECT;
            case NATURE_SLIME,NATURE_FLOWER->NATURE;
            case ELECTRIC_SLIME,ELECTRIC_FLOWER->ELECTRIC;
            case LIGHT_SLIME,LIGHT_FLOWER->CREAM;
            case DARK_SLIME,DARK_FLOWER->DARK;
        };
    }
    private static Color effectColor(Synergies.Effect e){
        return switch(e){case IGNITE->FIRE_LIGHT;case CHAIN->Color.SKY;case CRITICAL->Color.GOLD;case EXPLOSION->FIRE;case VAMPIRISM->Color.LIME;case GOLD_VEIN->GOLD;};
    }
    private void road(Grid grid,Color color,float width) {
        shapes.setColor(color);
        for (int i=0;i<grid.route().size();i++) {
            Cell a=grid.route().get(i);
            float x=BoardCoordinates.centerX(a),y=BoardCoordinates.centerY(a,grid);
            shapes.circle(x,y,width/2,24);
            if (i+1<grid.route().size()) {
                Cell b=grid.route().get(i+1);
                shapes.rectLine(x,y,BoardCoordinates.centerX(b),BoardCoordinates.centerY(b,grid),width);
            }
        }
    }
    private void drawUnit(float x,float y,DefenderType type,int level) {
        if (type.flower()) {
            shapes.setColor(STEM); shapes.rect(x-.055f,y-.30f,.11f,.45f);
            shapes.setColor(type==DefenderType.NATURE_FLOWER?FLOWER:element(type));
            for (int i=0;i<6;i++) {
                double a=i*Math.PI/3;
                shapes.circle(x+(float)Math.cos(a)*.18f,y+.03f+(float)Math.sin(a)*.18f,.13f,16);
            }
            shapes.setColor(FIRE_LIGHT); shapes.circle(x,y+.03f,.13f,20);
        } else {
            shapes.setColor(type==DefenderType.FIRE_SLIME?FIRE:element(type)); shapes.circle(x,y-.06f,.31f,28);
            shapes.triangle(x-.25f,y+.08f,x+.25f,y+.08f,x,y+.35f);
            shapes.setColor(FIRE_LIGHT); shapes.circle(x,y+.10f,.13f,20);
            shapes.setColor(INK); shapes.circle(x-.10f,y-.10f,.035f,12); shapes.circle(x+.10f,y-.10f,.035f,12);
            // Local battle-level pips: one, two or three gold dots under the slime.
            int count=Math.max(1,Math.min(level,3));float step=.095f,start=x-(count-1)*step/2f;
            for(int i=0;i<count;i++){
                float px=start+i*step,py=y-.395f;
                shapes.setColor(INK);shapes.circle(px,py,.078f,16);
                shapes.setColor(GOLD);shapes.circle(px,py,.050f,16);
            }
        }
    }
    private void range(float x,float y,DefenderType type) {
        if (type.flower()) shapes.rect(x-1.5f,y-1.5f,3,3);
        else shapes.circle(x,y,(float)type.radius(),64);
    }
    @Override public void dispose() { shapes.dispose(); }
}

