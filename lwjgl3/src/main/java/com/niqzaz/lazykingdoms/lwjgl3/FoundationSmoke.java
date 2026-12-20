package com.niqzaz.lazykingdoms.lwjgl3;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.ScreenUtils;
import com.niqzaz.lazykingdoms.LazyKingdomsGame;

/** Opt-in GL + input smoke, separate from normal play; fails on any wrong visible state. */
final class FoundationSmoke extends ApplicationAdapter {
    private final LazyKingdomsGame game=new LazyKingdomsGame();
    private int step;
    @Override public void create(){game.create();}
    @Override public void resize(int w,int h){game.resize(w,h);}
    @Override public void pause(){game.pause();}
    @Override public void resume(){game.resume();}
    @Override public void dispose(){game.dispose();}
    @Override public void render(){
        game.render();
        switch(step++){
            case 0 -> {shot("home");click("Начать");}
            case 1 -> {mana(140);shot("board-empty");click("fire");}
            case 2 -> {shot("selection");cell(0,1);}
            case 3 -> {mana(140);text("feedback","На дороге");cell(2,0);}
            case 4 -> {mana(100);click("flower");}
            case 5 -> cell(2,0);
            case 6 -> {mana(100);text("feedback","занята");cell(1,0);}
            case 7 -> {mana(75);shot("placed");cell(2,0);}
            case 8 -> {require("move");shot("inspect");click("move");}
            case 9 -> cell(3,1);
            case 10 -> {mana(75);text("feedback","На дороге");cell(4,0);}
            case 11 -> {mana(75);text("feedback","Пересажено");cell(4,0);}
            case 12 -> click("remove");
            case 13 -> {mana(115);click("fire");}
            case 14 -> {drag(5,0,6,0);}
            case 15 -> {mana(115);multi(point(5,0),actorPoint("flower"));}
            case 16 -> {mana(115);multi(actorPoint("flower"),point(5,0));}
            case 17 -> {mana(115);back();}
            case 18 -> {mana(115);click("back");}
            case 19 -> {require("stay");click("stay");}
            case 20 -> click("route");
            case 21 -> {shot("route-demo");Gdx.graphics.setWindowedMode(1000,650);}
            case 22 -> {mana(115);shot("board-resized");cell(1,0);}
            case 23 -> {shot("flower-inspect-resized");click("remove");}
            case 24 -> {mana(140);click("back");}
            case 25 -> {require("Начать");click("Настройки");}
            case 26 -> {shot("settings-resized");click(toggleName());}
            case 27 -> click(toggleName());
            case 28 -> back();
            case 29 -> {require("Начать");back();}
            case 30 -> {require("Выйти");click("Остаться");}
            case 31 -> {
                require("Начать");
                Gdx.app.log("LK-02","Smoke PASS: real GL, route, placement, rejected road/occupied, free move, refund, drag/multitouch cancel, resize, menu regression");
                Gdx.app.exit();
            }
            default -> throw new IllegalStateException("Unexpected smoke state");
        }
    }
    private String toggleName(){return stage().getRoot().findActor("Крупный текст: выкл.")!=null?"Крупный текст: выкл.":"Крупный текст: вкл.";}
    private Stage stage(){return (Stage)((InputMultiplexer)Gdx.input.getInputProcessor()).getProcessors().get(1);}
    private Actor require(String name){
        Actor actor=stage().getRoot().findActor(name);
        if(actor==null||!actor.isVisible())throw new IllegalStateException("Missing actor: "+name+" at step "+step);
        return actor;
    }
    private void text(String name,String part) {
        String actual=((Label)require(name)).getText().toString();
        if(!actual.contains(part))throw new IllegalStateException("Expected "+part+" in "+actual+" at step "+step);
    }
    private void mana(int value){text("mana","Мана: "+value+" ");}
    private void back(){Gdx.input.getInputProcessor().keyDown(Input.Keys.ESCAPE);}
    private Vector2 actorPoint(String name){
        Actor actor=require(name);
        return stage().stageToScreenCoordinates(actor.localToStageCoordinates(new Vector2(actor.getWidth()/2,actor.getHeight()/2)));
    }
    private void click(String name){Vector2 p=actorPoint(name);touch(p,p);}
    private void multi(Vector2 first,Vector2 second){
        var input=Gdx.input.getInputProcessor();
        input.touchDown(Math.round(first.x),Math.round(first.y),0,Input.Buttons.LEFT);
        input.touchDown(Math.round(second.x),Math.round(second.y),1,Input.Buttons.LEFT);
        input.touchUp(Math.round(first.x),Math.round(first.y),0,Input.Buttons.LEFT);
        input.touchUp(Math.round(second.x),Math.round(second.y),1,Input.Buttons.LEFT);
    }
    private Vector2 point(int col,int row) {
        float w=stage().getViewport().getWorldWidth();
        float cell=Math.min((w-48)/8,444f/4);
        return stage().stageToScreenCoordinates(new Vector2(w/2+(col-3.5f)*cell,384+(1.5f-row)*cell));
    }
    private void cell(int col,int row){Vector2 p=point(col,row);touch(p,p);}
    private void drag(int a,int b,int c,int d){touch(point(a,b),point(c,d));}
    private void touch(Vector2 from,Vector2 to){
        var input=Gdx.input.getInputProcessor();
        if(!input.touchDown(Math.round(from.x),Math.round(from.y),0,Input.Buttons.LEFT))
            throw new IllegalStateException("Touch not handled at step "+step+" "+from);
        if(!from.equals(to))input.touchDragged(Math.round(to.x),Math.round(to.y),0);
        input.touchUp(Math.round(to.x),Math.round(to.y),0,Input.Buttons.LEFT);
    }
    private void shot(String name){
        var path=Gdx.files.local("../lwjgl3/build/lk02-smoke/"+name+".png");
        path.parent().mkdirs();
        Pixmap pixels=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(path,pixels,-1,true);}finally{pixels.dispose();}
    }
}
