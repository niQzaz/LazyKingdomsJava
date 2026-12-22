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
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.*;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.profile.*;
import com.niqzaz.lazykingdoms.world.Cell;
import static com.niqzaz.lazykingdoms.content.DefenderType.FIRE_SLIME;

/** Opt-in GL + input smoke, separate from normal play; fails on any wrong visible state. */
final class FoundationSmoke extends ApplicationAdapter {
    private LazyKingdomsGame game;
    private Path saveDir;
    private int step;
    private long waitStart, challengeSeed;
    private List<Cell> challengeCells;
    @Override public void create(){
        try{saveDir=Files.createTempDirectory("lk07-smoke-");}
        catch(IOException e){throw new IllegalStateException(e);}
        game=new LazyKingdomsGame(saveDir);game.create();
    }
    private void restart(){game.dispose();game=new LazyKingdomsGame(saveDir);game.create();game.resize(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());}
    private void corrupt(String file){
        try{Files.writeString(saveDir.resolve(file),"{broken");}
        catch(IOException e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int w,int h){game.resize(w,h);}
    @Override public void pause(){game.pause();}
    @Override public void resume(){game.resume();}
    @Override public void dispose(){game.dispose();}
    @Override public void render(){
        game.render();
        switch(step++){
            case 0 -> {text("wallet","Золото: 150");text("progress","Открыто видов: 2");shot("home");click("Начать");}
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
            case 15 -> {mana(115);multi(point(5,0),actorPoint("cancel"));}
            case 16 -> {mana(115);multi(actorPoint("cancel"),point(5,0));}
            case 17 -> {mana(115);back();}
            case 18 -> {mana(115);click("back");}
            case 19 -> {require("stay");click("stay");}
            case 20 -> Gdx.graphics.setWindowedMode(1000,650);
            case 21 -> {mana(115);shot("board-resized");cell(1,0);}
            case 22 -> {shot("flower-inspect-resized");click("remove");}
            case 23 -> {mana(140);click("fire");}
            case 24 -> cell(2,0);
            case 25 -> click("fire");
            case 26 -> cell(3,3);
            case 27 -> click("fire");
            case 28 -> cell(6,1);
            case 29 -> {mana(20);click("start");}
            case 30 -> {require("remaining");cell(2,0);text("feedback","Огонь");mana(20);require("remaining");click("speed");}
            case 31 -> {shot("combat");click("pause");}
            case 32 -> {text("feedback","паузе");shot("pause");click("resume");waitStart=System.nanoTime();}
            case 33 -> {if(!awaitActor("start"))step--;else {mana(55);shot("between-waves");cell(2,0);}}
            case 34 -> {require("locked");if(stage().getRoot().findActor("move")!=null)throw new IllegalStateException("Move exploit");shot("locked-move");click("cancel");}
            case 35 -> click("start");
            case 36 -> {if(!awaitActor("start"))step--;else {mana(90);click("fire");}}
            case 37 -> cell(5,3);
            case 38 -> click("start");
            case 39 -> {if(!awaitActor("retry"))step--;else {text("feedback","Победа");text("feedback","Золото: +80");text("feedback","Всего: 230");shot("result");click("retry");}}
            case 40 -> {mana(140);require("fire_slime");shot("retry");click("back");}
            case 41 -> {text("wallet","Золото: 230");text("progress","Открыто видов: 4");shot("home-unlocked");require("Продолжить");click("Настройки");}
            case 42 -> {shot("settings-resized");click(toggleName());}
            case 43 -> click(toggleName());
            case 44 -> back();
            case 45 -> {require("Продолжить");back();}
            case 46 -> {require("Выйти");click("Остаться");}
            case 47 -> {require("Продолжить");click("Тест синергий");}
            case 48 -> {
                mana(500);shot("test-garden");
                mergeEvidence();
                for(var t:DefenderType.values())if(!t.flower())require(t.id());
                click("flowers-tab");game.render();
                for(var t:DefenderType.values())if(t.flower())require(t.id());
                click("nature_flower");game.render();
                Vector2 p=point(1,0);touch(p,p);game.render();require("confirm");mana(500);shot("compact-forecast");
                click("cancel");game.render();mana(500);
                click("fire");
            }
            case 49 -> cell(0,0);
            case 50 -> click("flower");
            case 51 -> {var p=point(1,0);Gdx.input.getInputProcessor().mouseMoved(Math.round(p.x),Math.round(p.y));}
            case 52 -> {text("feedback","Поджог");shot("aura-preview");cell(1,0);}
            case 53 -> {mana(435);text("feedback","Поджог");}
            case 54 -> {click("water_slime");}
            case 55 -> cell(4,1);
            case 56 -> click("electric_flower");
            case 57 -> cell(5,1);
            case 58 -> {text("feedback","Цепь");}
            case 59 -> {click("electric_slime");}
            case 60 -> cell(5,3);
            case 61 -> click("light_flower");
            case 62 -> cell(6,3);
            case 63 -> {text("feedback","Критический");}
            case 64 -> {click("dark_slime");}
            case 65 -> cell(0,3);
            case 66 -> click("fire_flower");
            case 67 -> cell(1,3);
            case 68 -> {text("feedback","Взрыв");}
            case 69 -> {click("nature_slime");}
            case 70 -> cell(6,0);
            case 71 -> click("water_flower");
            case 72 -> cell(5,0);
            case 73 -> {text("feedback","Исцеление");}
            case 74 -> {click("light_slime");}
            case 75 -> cell(3,0);
            case 76 -> click("dark_flower");
            case 77 -> cell(2,0);
            case 78 -> {mana(85);text("feedback","Золотая жила");shot("six-pairs");click("start");}
            case 79 -> {require("remaining");click("speed");waitStart=System.nanoTime();}
            case 80 -> {
                if(System.nanoTime()-waitStart<2_000_000_000L)step--;
                else {shot("synergy-combat");click("pause");}
            }
            case 81 -> {shot("synergy-pause");click("resume");waitStart=System.nanoTime();}
            case 82 -> {if(!awaitActor("start"))step--;else {shot("lab-wave-two");click("start");}}
            case 83 -> {if(!awaitActor("start"))step--;else {shot("lab-wave-three");click("start");}}
            case 84 -> {if(!awaitActor("retry"))step--;else {text("feedback","Победа");text("feedback","Лечение 1");text("mana","Сердце: 13");shot("lab-result");click("exit");}}
            case 85 -> {text("wallet","Золото: 230");click("Карта");}
            case 86 -> {require("locked-hill_roots");text("levelReward","90 золота");shot("campaign-map");click("level-quiet_path");}
            case 87 -> {text("levelReward","20 золота");click("play-level");}
            case 88 -> {mana(140);click("fire");}
            case 89 -> cell(2,0);
            case 90 -> click("fire");
            case 91 -> cell(3,3);
            case 92 -> click("fire");
            case 93 -> cell(6,1);
            case 94 -> click("start");
            case 95 -> {click("speed");waitStart=System.nanoTime();}
            case 96 -> {if(!awaitActor("start"))step--;else click("start");}
            case 97 -> {if(!awaitActor("start"))step--;else click("fire");}
            case 98 -> cell(5,3);
            case 99 -> click("start");
            case 100 -> {if(!awaitActor("retry"))step--;else {text("feedback","Золото: +20");text("feedback","Всего: 250");shot("repeat-result");click("exit");}}
            case 101 -> {text("wallet","Золото: 250");click("Развитие");}
            case 102 -> {text("damage","24,00");text("upgradePreview","25,92");shot("before-upgrade");click("upgrade");}
            case 103 -> {text("damage","25,92");text("developmentMessage","Уровень повышен");shot("after-upgrade");click("flowers");}
            case 104 -> {shot("collection-flowers");click("Назад");}
            case 105 -> {text("wallet","Золото: 190");restart();}
            case 106 -> {text("wallet","Золото: 190");text("progress","Открыто видов: 4");shot("cold-restart");click("Продолжить");}
            case 107 -> {text("levelReward","90 золота");click("play-level");}
            case 108 -> {mana(140);text("title","Два поворота");click("fire");}
            case 109 -> {text("feedback","25,92");shot("boosted-damage-in-battle");cell(2,0);}
            case 110 -> click("start");
            case 111 -> {require("remaining");restart();}
            case 112 -> {text("wallet","Золото: 190");text("notice","Незавершённый бой");shot("abandoned-restart");corrupt("profile.json");restart();}
            case 113 -> {text("wallet","Золото: 190");text("notice","резервная");shot("backup-restored");corrupt("profile.json");corrupt("profile.bak");restart();}
            case 114 -> {require("Новый профиль");text("recoveryReason","повреждено");shot("corrupt-blocked");click("Новый профиль");}
            case 115 -> {require("Создать новый");shot("reset-confirm");click("Отмена");}
            case 116 -> click("Новый профиль");
            case 117 -> click("Создать новый");
            case 118 -> {text("wallet","Золото: 150");text("progress","Открыто видов: 2");shot("reset-complete");openWorkshopFixture();}
            case 119 -> {text("wallet","Золото: 650");click("Развитие");}
            case 120 -> click("workshop-tab");
            case 121 -> {text("odds","100.0%");text("elixir-stock","0 / 3");shot("workshop-before");click("hatch");}
            case 122 -> {shot("incubator-confirm");click("confirm-hatch");}
            case 123 -> {text("developmentMessage","+10 биомассы");shot("incubator-result");click("craft");}
            case 124 -> {text("elixir-stock","1 / 3");text("developmentMessage","Эликсир готов");shot("elixir-crafted");click("Назад");}
            case 125 -> {text("wallet","Золото: 570");click("Карта");}
            case 126 -> {click("elixir-toggle");}
            case 127 -> {text("elixir-warning","Расходуется");shot("elixir-selected");click("play-level");}
            case 128 -> {mana(160);text("feedback","Эликсир");shot("elixir-in-battle");restart();}
            case 129 -> {text("wallet","Золото: 570");click("Развитие");}
            case 130 -> click("workshop-tab");
            case 131 -> {text("elixir-stock","0 / 3");shot("elixir-consumed-after-restart");click("Назад");}
            case 132 -> click("Испытания");
            case 133 -> {text("endless-record","Рекорд: 0");text("challenge-record","Рекорд: нет");shot("modes");click("next-map");}
            case 134 -> {text("endless-map","Два поворота");click("previous-map");}
            case 135 -> {text("endless-map","Тихая тропа");click("play-endless");}
            case 136 -> {mana(140);text("title","Endless");click("fire");}
            case 137 -> cell(2,0);
            case 138 -> click("fire");
            case 139 -> cell(3,3);
            case 140 -> click("fire");
            case 141 -> cell(6,1);
            case 142 -> click("start");
            case 143 -> {click("speed");waitStart=System.nanoTime();}
            case 144 -> {if(!awaitActor("start"))step--;else click("start");}
            case 145 -> {if(!awaitActor("start"))step--;else click("fire");}
            case 146 -> cell(5,3);
            case 147 -> click("start");
            case 148 -> {if(!awaitActor("start"))step--;else {text("feedback","Финиш");shot("endless-between");click("back");}}
            case 149 -> {require("finish-endless");shot("endless-finish");click("finish-endless");}
            case 150 -> {text("feedback","Рекорд: 3");text("feedback","Золото: +15");shot("endless-result");click("exit");}
            case 151 -> {text("endless-record","Рекорд: 3");shot("modes-record");click("new-seed");}
            case 152 -> {
                challengeSeed=Long.parseLong(((Label)require("challenge-seed")).getText().toString().substring("Код: ".length()));
                var grid=ChallengeGenerator.generate(challengeSeed).grid();challengeCells=new ArrayList<>();
                for(int x=0;x<grid.width();x++)for(int y=0;y<grid.height();y++){var c=new Cell(x,y);if(grid.buildable(c))challengeCells.add(c);}
                challengeCells.sort(Comparator.<Cell>comparingLong(c->-grid.route().stream().filter(r->Math.hypot(c.col()-r.col(),c.row()-r.row())<=FIRE_SLIME.radius()).count()).thenComparingInt(Cell::col).thenComparingInt(Cell::row));
                click("play-challenge");
            }
            case 153 -> {mana(140);text("title",Long.toString(challengeSeed));shot("challenge-map");click("fire");}
            case 154 -> challengeCell(0);
            case 155 -> click("fire");
            case 156 -> challengeCell(1);
            case 157 -> click("fire");
            case 158 -> challengeCell(2);
            case 159 -> click("start");
            case 160 -> {click("speed");waitStart=System.nanoTime();}
            case 161 -> {if(!awaitActor("start"))step--;else click("fire");}
            case 162 -> challengeCell(3);
            case 163 -> click("start");
            case 164 -> {if(!awaitActor("start"))step--;else click("fire");}
            case 165 -> challengeCell(4);
            case 166 -> click("start");
            case 167 -> {if(!awaitActor("retry"))step--;else {text("feedback","Победа");text("feedback","Золото: +45");text("feedback",Long.toString(challengeSeed));shot("challenge-result");click("retry");}}
            case 168 -> {mana(140);text("title",Long.toString(challengeSeed));shot("challenge-repeat");restart();}
            case 169 -> {text("wallet","Золото: 630");click("Испытания");}
            case 170 -> {
                text("endless-record","Рекорд: 3");shot("endless-record-restart");
                Gdx.app.log("LK-07","Smoke PASS: LK-07A.2 merge preview/confirm/max-level/refund evidence; LK-06 regression; Endless real 3 waves, voluntary finish, persisted reward and record; generated challenge real 3 waves, same-code retry and cold abandon.");
                Gdx.app.exit();
            }
            default -> throw new IllegalStateException("Unexpected smoke state");
        }
    }
    /** LK-07A.2 evidence: preview, confirm, level pips, max level and cumulative refund on one live board. */
    private void mergeEvidence(){
        click("fire");game.render();
        cell(7,3);game.render();mana(460);
        click("fire");game.render();
        Vector2 p=point(7,3);
        touch(p,p);game.render();require("confirm");mana(460);
        text("feedback","ур. 1 > 2");text("feedback","39,60");shot("merge-forecast-2");
        click("confirm");game.render();mana(420);
        text("feedback","Улучшено");text("feedback","39,60");shot("merge-level-2");
        click("fire");game.render();
        touch(p,p);game.render();require("confirm");mana(420);
        text("feedback","ур. 2 > 3");text("feedback","54,00");shot("merge-forecast-3");
        click("confirm");game.render();mana(380);
        text("feedback","Улучшено");text("feedback","54,00");shot("merge-level-3");
        click("fire");game.render();
        touch(p,p);game.render();mana(380);
        text("feedback","Достигнут максимальный уровень 3.");
        if(stage().getRoot().findActor("confirm")!=null)throw new IllegalStateException("Max-level merge offered confirm");
        shot("merge-max-level");
        click("cancel");game.render();
        cell(7,3);game.render();
        text("inspect","ур. 3");text("inspect","54,00");shot("merge-inspect");
        click("remove");game.render();mana(500);text("feedback","120");
        if(stage().getRoot().findActor("confirm")!=null||stage().getRoot().findActor("move")!=null)
            throw new IllegalStateException("Merge confirm or inspect survived removal");
    }
    /** Separate advanced fixture for graphics/UI coverage; full six-level victory is tested in DevelopmentTest. */
    private void openWorkshopFixture(){
        try{
            saveDir=Files.createTempDirectory("lk07-workshop-fixture-");
            var store=new SaveRepository(saveDir);var old=store.open(false).profile();
            var ranks=new EnumMap<DefenderType,Integer>(DefenderType.class);
            for(var t:DefenderType.values())if(!t.flower())ranks.put(t,1);
            var ids=new HashSet<String>();for(var l:CampaignLevel.values())ids.add(l.id);
            var progress=new Profile.Progress(Set.of(DefenderType.values()),ranks,ids);
            var advanced=new Profile(old.profileId(),old.revision()+1,0,1,null,null,new Wallet(650,10,0),progress,false,Profile.Meta.initial());
            if(store.commit(old,advanced)!=SaveRepository.CommitStatus.SUCCESS)throw new IllegalStateException("Fixture commit failed");
            restart();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    private boolean awaitActor(String name) {
        if(System.nanoTime()-waitStart>120_000_000_000L)throw new IllegalStateException("Timed out waiting for "+name);
        return stage().getRoot().findActor(name)!=null;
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
    private void click(String name){
        if(name.equals("fire"))name="fire_slime";
        if(name.equals("flower"))name="nature_flower";
        if((name.endsWith("_slime")||name.endsWith("_flower"))&&stage().getRoot().findActor(name)==null){
            Vector2 tab=actorPoint(name.endsWith("_flower")?"flowers-tab":"slimes-tab");touch(tab,tab);game.render();
        }
        Vector2 p=actorPoint(name);touch(p,p);
    }
    private void multi(Vector2 first,Vector2 second){
        var input=Gdx.input.getInputProcessor();
        input.touchDown(Math.round(first.x),Math.round(first.y),0,Input.Buttons.LEFT);
        input.touchDown(Math.round(second.x),Math.round(second.y),1,Input.Buttons.LEFT);
        input.touchUp(Math.round(first.x),Math.round(first.y),0,Input.Buttons.LEFT);
        input.touchUp(Math.round(second.x),Math.round(second.y),1,Input.Buttons.LEFT);
    }
    private Vector2 point(int col,int row) {
        // Project using the actual independent viewport. Do not duplicate layout constants.
        try {
            var field=game.getScreen().getClass().getDeclaredField("world");field.setAccessible(true);
            var viewport=(com.badlogic.gdx.utils.viewport.Viewport)field.get(game.getScreen());
            Vector2 p=viewport.project(new Vector2(col+.5f,viewport.getWorldHeight()-row-.5f));
            return new Vector2(p.x,Gdx.graphics.getHeight()-p.y);
        } catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private void challengeCell(int index){var c=challengeCells.get(index);cell(c.col(),c.row());}
    private void cell(int col,int row){
        Vector2 p=point(col,row);
        String prior=((Label)require("mana")).getText().toString();
        touch(p,p);game.render();
        if(stage().getRoot().findActor("confirm")!=null){
            if(!prior.equals(((Label)require("mana")).getText().toString()))throw new IllegalStateException("Preview spent mana");
            touch(p,p);game.render();
            if(!prior.equals(((Label)require("mana")).getText().toString()))throw new IllegalStateException("Double tap spent mana");
            click("confirm");game.render();
        }
    }
    private void drag(int a,int b,int c,int d){touch(point(a,b),point(c,d));}
    private void touch(Vector2 from,Vector2 to){
        var input=Gdx.input.getInputProcessor();
        if(!input.touchDown(Math.round(from.x),Math.round(from.y),0,Input.Buttons.LEFT))
            throw new IllegalStateException("Touch not handled at step "+step+" "+from);
        if(!from.equals(to))input.touchDragged(Math.round(to.x),Math.round(to.y),0);
        input.touchUp(Math.round(to.x),Math.round(to.y),0,Input.Buttons.LEFT);
    }
    private void shot(String name){
        var path=Gdx.files.local("../lwjgl3/build/lk07-smoke/"+name+".png");
        path.parent().mkdirs();
        Pixmap pixels=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(path,pixels,-1,true);}finally{pixels.dispose();}
    }
}

