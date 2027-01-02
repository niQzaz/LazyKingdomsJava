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
import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.profile.*;
import com.niqzaz.lazykingdoms.ui.Motion;
import com.niqzaz.lazykingdoms.world.Cell;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.FIRE_SLIME;

/**
 * Opt-in GL + input smoke, separate from normal play; fails on any wrong visible state.
 * Covers LK-07A.3a two-tap placement, hold forecast, cancellations, instant upgrades, max level,
 * move forecast with lost links, dual-aura conflicts, projectile flight/impact evidence,
 * the test-garden matrix, and the LK-07/LK-06 menu, profile, Endless and Challenge regressions.
 */
final class FoundationSmoke extends ApplicationAdapter {
    private LazyKingdomsGame game;
    private Path saveDir;
    private int step;
    private long waitStart, challengeSeed, holdDeadline;
    private List<Cell> challengeCells;
    private Vector2 pointerDown, pointerLast;
    private final Map<Long,double[]> projFirst=new HashMap<>();
    private final Set<String> seen=new HashSet<>();
    private int prevImpacts, prevKills, prevHeart, prevLeaks, prevChain, prevExplosion;
    private PreparationBoard.Snapshot dragBefore;
    private long dragId;
    private int dragMana;
    private byte[] routeProfileBefore;
    private BattleSimulation.Snapshot routePaused;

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

    private Object screenField(String name){
        try{
            var field=game.getScreen().getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(game.getScreen());
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private BattleSimulation battle(){return (BattleSimulation)screenField("battle");}
    private PreparationBoard board(){return (PreparationBoard)screenField("board");}

    @Override public void render(){
        // Sampling a short flight must not depend on PNG write latency or runner FPS.
        if(step==96)game.getScreen().render(0f);
        else if(step==97)game.getScreen().render(1f/BattleSimulation.TICKS_PER_SECOND);
        else game.render();
        switch(step++){
            // ---------------------------------------------------------- LK-07 regression (quiet path)
            case 0 -> {text("wallet","Золото: 150");text("progress","Открыто видов: 2");shot("home");
                fitsLabel("progress");fitsLabel("wallet");fitsLabel("objective");shot("v409-home");click("lesson");game.render();text("step-title","Огневик");click("advance");game.render();
                text("step-title","Поджог");shot("v409-lesson");click("skip");game.render();click("Настройки");game.render();
                shot("v411b-settings");
                for(String control:List.of("music","effects")){
                    String initial=((com.badlogic.gdx.scenes.scene2d.ui.TextButton)require(control)).getText().toString();
                    click(control);game.render();text(control,initial.contains("выкл.")?"вкл.":"выкл.");
                    click(control);game.render();text(control,initial);
                }
                text("tips","выкл.");click("tips");game.render();text("tips","вкл.");click("Назад");game.render();
                click("guide");game.render();text("pair-fire_nature","Поджог");shot("v409-guide");
                for(String type:List.of("water","electric","light","dark","nature")){
                    click("guide-"+type+"_slime");game.render();
                }
                click("enemies");game.render();text("enemy-GOLEM","голем");text("enemy-WARDEN","страж");fitsLabel("enemy-WARDEN");shot("v411-enemies");shot("v409-enemies");back();game.render();
                click("Начать");game.render();text("loadout-slimes","1 / 6");text("loadout-flowers","1 / 3");shot("loadout-starter");
                for(String name:List.of("loadout-dark_slime","loadout-dark_flower","loadout-play","loadout-auto")){
                    var point=actorPoint(name);
                    if(point.x<0||point.x>=Gdx.graphics.getWidth()||point.y<0||point.y>=Gdx.graphics.getHeight())
                        throw new IllegalStateException("Loadout control off-screen: "+name+" "+point);
                }
                byte[] before=profileBytes();
                click("loadout-dark_slime");game.render();text("loadout-feedback","закрыт");
                click("loadout-fire_slime");game.render();text("loadout-slimes","0 / 6");
                click("loadout-play");game.render();text("loadout-feedback","хотя бы одного");
                sameProfile(before);shot("loadout-no-slime");
                back();game.render();require("Начать");sameProfile(before);
                enterDefault("Начать");}
            case 1 -> {mana(140);text("feedback","поворота");shot("board-empty");click("fire");}
            case 2 -> {text("feedback","Золотой плюс");shot("card-selected");text("selected","Огонь");text("selected","40 маны");cell(0,1);}
            case 3 -> {mana(140);text("feedback","На дороге");cell(2,0);}
            case 4 -> {mana(100);text("feedback","Защитник размещён");text("feedback","цветок природы");click("flower");}
            case 5 -> {text("selected","Цветок природы");cell(2,0);}
            case 6 -> {mana(100);text("feedback","занята");cell(1,0);}
            case 7 -> {mana(75);text("feedback","Поджог");text("feedback","второго");shot("placed");cell(2,0);}
            case 8 -> {require("locked");require("remove");text("inspect","Огонь");text("feedback","Поджог");shot("inspect-wide");cell(2,0);}
            case 9 -> {if(stage().getRoot().findActor("inspect")!=null)throw new IllegalStateException("Second tap did not clear selection");click("fire");}
            case 10 -> {cell(2,0);mana(75);text("feedback","Улучши вид");click("cancel");}
            case 11 -> {drag(2,0,4,0);game.render();mana(75);if(board().at(new Cell(4,0))!=null)throw new IllegalStateException("Free relocation");cell(2,0);}
            case 12 -> {text("feedback","Поджог");click("remove");}
            case 13 -> {mana(95);click("fire");}
            case 14 -> {drag(5,0,6,0);}
            case 15 -> {mana(95);require("selected");multi(point(5,0),actorPoint("cancel"));}
            case 16 -> {text("feedback","Жест отменён");mana(95);click("fire");game.render();multi(actorPoint("cancel"),point(5,0));}
            case 17 -> {text("feedback","Жест отменён");mana(95);click("fire");game.render();back();}
            case 18 -> {if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("stay")!=null)throw new IllegalStateException("Back did not cancel selection");text("feedback","Выбери карточку");click("fire");game.render();click("cancel");}
            case 19 -> {if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Cancel button did not clear selection");back();}
            case 20 -> {require("stay");click("stay");}
            case 21 -> {click("fire");game.render();click("flower");game.render();text("selected","Цветок природы");click("flower");game.render();if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Same card did not toggle off");mana(95);}
            case 22 -> {shot("board-wide");Gdx.graphics.setWindowedMode(1000,650);}
            case 23 -> {mana(95);shot("compact-resized");require("slimes-tab");require("flowers-tab");cell(1,0);}
            case 24 -> {text("feedback","Цветок природы");shot("flower-inspect-compact");click("remove");}
            case 25 -> {mana(107);restart();game.render();enterDefault("Начать");game.render();mana(140);shot("compact-empty");click("fire");}
            case 26 -> cell(2,0);
            case 27 -> click("fire");
            case 28 -> cell(3,3);
            case 29 -> click("fire");
            case 30 -> cell(6,1);
            case 31 -> {mana(20);click("start");}
            case 32 -> {require("remaining");cell(2,0);text("feedback","Огонь");mana(20);require("remaining");click("speed");}
            case 33 -> {shot("combat");click("pause");}
            case 34 -> {text("feedback","паузе");shot("pause");click("resume");waitStart=System.nanoTime();}
            case 35 -> {if(!awaitActor("start"))step--;else {mana(55);shot("between-waves");cell(2,0);}}
            case 36 -> {require("locked");if(stage().getRoot().findActor("move")!=null)throw new IllegalStateException("Move exploit");text("inspect","Огонь");shot("locked-move");click("cancel");}
            case 37 -> click("start");
            case 38 -> {if(!awaitActor("start"))step--;else {mana(90);click("fire");}}
            case 39 -> cell(5,3);
            case 40 -> click("start");
            case 41 -> {if(!awaitActor("retry"))step--;else {text("feedback","Победа");text("feedback","Золото: +80");text("feedback","Всего: 230");text("feedback","задания");shot("result");click("retry");}}
            case 42 -> {mana(140);require("fire_slime");shot("retry");click("back");}
            case 43 -> {text("wallet","Золото: 230");text("progress","Открыто видов: 4");shot("home-unlocked");require("Продолжить");click("Настройки");}
            case 44 -> {shot("settings-resized");click(toggleName());}
            case 45 -> {require("Крупный текст: вкл.");click("Крупный текст: вкл.");}
            case 46 -> {require("Крупный текст: выкл.");click("Меньше анимаций: выкл.");}
            case 47 -> {require("Меньше анимаций: вкл.");if(!Motion.reduced())throw new IllegalStateException("Reduced motion toggle did not apply");shot("reduced-motion-on");click("Меньше анимаций: вкл.");}
            case 48 -> {require("Меньше анимаций: выкл.");if(Motion.reduced())throw new IllegalStateException("Reduced motion toggle did not reset");back();}
            case 49 -> {require("Продолжить");back();}
            case 50 -> {require("Выйти");click("Остаться");}
            case 51 -> {require("Продолжить");click("labs");game.render();click("Тест синергий");}

            // ---------------------------------------------------------- test garden: cards, reset, wide layout
            case 52 -> {
                mana(540);shot("garden-compact");
                for(var t:DefenderType.values())if(!t.flower()&&!t.specialist())require(t.id());
                click("lab-page");game.render();
                for(var t:DefenderType.values())if(t.specialist())require(t.id());
                shot("v404-compact");
                click("flowers-tab");game.render();
                for(var t:DefenderType.values())if(t.flower())require(t.id());
                shot("garden-compact-flowers");click("reset");
            }
            case 53 -> {text("feedback","Тестовый сад сброшен");Gdx.graphics.setWindowedMode(1280,720);}
            case 54 -> {
                mana(540);require("reset");require("slow");shot("garden-wide");
                for(var t:DefenderType.values())if(!t.specialist())require(t.id());
                click("lab-page");game.render();
                for(var t:DefenderType.values())if(t.specialist())require(t.id());
                shot("v404-wide");click("lab-page");game.render();
                if(stage().getRoot().findActor("slimes-tab")!=null)throw new IllegalStateException("Wide layout should not need category tabs");
            }

            // ---------------------------------------------------------- hold preview, cancel, instant place
            case 55 -> {
                click("fire_slime");game.render();text("selected","Огонь");text("selected","40 маны");mana(540);shot("01-card-selected");
                holdDown(2,0);
            }
            case 56 -> {
                if(!holdElapsed()){step--;return;}
                mana(540);text("feedback","40 маны (остаток 500)");text("feedback","Урон: 24,00");text("feedback","Связи без изменений");
                if(board().at(new Cell(2,0))!=null)throw new IllegalStateException("Hold preview committed a defender");
                shot("02-hold-preview");dragPointerOutside();releasePointer();
            }
            case 57 -> {
                mana(540);require("selected");
                if(board().at(new Cell(2,0))!=null)throw new IllegalStateException("Release outside still placed a defender");
                shot("03-hold-cancelled");back();
            }
            case 58 -> {
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("stay")!=null)throw new IllegalStateException("Back did not cancel held selection");
                text("feedback","Выбери карточку");mana(540);
                click("fire_slime");game.render();cell(2,0);
            }
            case 59 -> {
                mana(500);text("feedback","Защитник размещён");
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("confirm")!=null)throw new IllegalStateException("Placement left selection or confirm behind");
                if(board().at(new Cell(2,0))==null)throw new IllegalStateException("Two-tap placement did not place");
                shot("04-instant-placement");click("nature_flower");game.render();holdDown(3,0);
            }
            case 60 -> {
                if(!holdElapsed()){step--;return;}
                mana(500);text("feedback","получено");text("feedback","Поджог");text("feedback","остаток 475");shot("05-first-aura-preview");releasePointer();
            }
            case 61 -> {
                mana(475);text("feedback","Поджог");
                if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Release after hold did not commit");
                shot("06-first-aura-placed");cell(2,0);
            }
            case 62 -> {
                require("inspect");text("inspect","Огонь · Ур. 1");text("inspect","24,00");text("inspect","1,00/с");text("inspect","2,50");
                text("feedback","Поджог");require("locked");shot("07-first-aura-inspect");
                click("fire_slime");game.render();holdDown(2,0);
            }
            case 63 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","Огонь Ур. 1 > 2");text("feedback","Урон: 24,00 > 39,60");text("feedback","40 маны (остаток 435)");mana(475);
                text("feedback","Покупка");shot("08-upgrade-hold-preview");releasePointer();
            }
            case 64 -> {
                mana(435);text("feedback","Улучшено");text("feedback","Ур. 2");text("feedback","39,60");text("feedback","Поджог");
                shot("09-instant-upgrade-level2");click("fire_slime");game.render();holdDown(2,0);
            }
            case 65 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","две одинаковые формы");releasePointer();game.render();mana(435);
                click("cancel");game.render();placeNow("fire_slime",4,0);placeNow("fire_slime",4,0);
            }
            case 66 -> {mana(355);cell(2,0);cell(4,0);}
            case 67 -> {
                mana(355);text("feedback","Слияние выполнено");
                if(board().at(new Cell(2,0))!=null||board().at(new Cell(4,0)).battleLevel()!=3)
                    throw new IllegalStateException("II + II failed");
                shot("11-level3-placed");click("fire_slime");game.render();holdDown(4,0);
            }
            case 68 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","Достигнут максимальный уровень 3.");releasePointer();
            }
            case 69 -> {mana(355);require("selected");shot("13-max-level-rejected");back();}
            case 70 -> {cell(4,0);require("inspect");text("inspect","Огонь · Ур. 3 макс.");text("inspect","54,00");text("feedback","Поджог");}
            case 71 -> {require("locked");text("inspect","1,20/с");shot("14-inspect-level3");cell(4,0);}
            case 72 -> {dragBefore=board().snapshot();drag(4,0,2,3);}
            case 73 -> {if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Max form moved");}
            case 74 -> {mana(355);click("electric_flower");game.render();holdDown(5,0);}
            case 75 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","дополнено");text("feedback","Поджог + Цепь");text("feedback","остаток 330");mana(355);text("feedback","Разгон");shot("18-two-links-preview");releasePointer();
            }
            case 76 -> {
                mana(330);if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Second flower did not commit");
                text("feedback","Разгон активен");shot("19-two-links-placed");cell(4,0);
            }
            case 77 -> {
                require("inspect");text("feedback","Поджог + Цепь");text("inspect","Огонь · Ур. 3 макс.");text("inspect","54,00");
                var auras=auraFor(4,0);if(auras.links().size()!=2)throw new IllegalStateException("Expected two active links, got "+auras.links().size());
                text("feedback","Разгон");text("inspect","1,36/с");text("feedback","Связи 2/2");shot("20-two-links-inspect");click("fire_flower");game.render();holdDown(4,1);
            }
            case 78 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","Связи без изменений");text("feedback","лимит 2 эффектов");text("feedback","остаток 305");shot("21-conflict-hold-preview");releasePointer();
            }
            case 79 -> {
                mana(305);
                var auras=auraFor(4,0);
                if(auras.links().size()!=2||!auras.reasons().contains(Synergies.Reason.CAP_REACHED))
                    throw new IllegalStateException("Expected CAP_REACHED with two active links, got links="+auras.links().size()+" reasons="+auras.reasons());
                text("feedback","лимит 2 эффектов");shot("22-conflict-three-flowers");cell(4,0);
            }
            case 80 -> {text("feedback","Поджог + Цепь");shot("23-conflict-inspect");back();}

            // ---------------------------------------------------------- pure resonance, compact layout
            case 81 -> {click("light_slime");game.render();cell(7,0);}
            case 82 -> {
                mana(260);text("feedback","Защитник размещён");shot("24-light-slime");
                click("light_flower");game.render();holdDown(7,1);
            }
            case 83 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","20,00 > 25,00");text("feedback","резонанс");text("feedback","Чистый резонанс");text("feedback","остаток 235");
                shot("25-resonance-hold-preview");releasePointer();
            }
            case 84 -> {mana(235);cell(7,0);}
            case 85 -> {
                require("inspect");text("inspect","Свет · Ур. 1");text("inspect","25,00");text("feedback","Чистый резонанс");
                var auras=auraFor(7,0);if(auras.links().size()!=1||auras.links().get(0).rule().effect()!=Synergies.Effect.PURE_RESONANCE)
                    throw new IllegalStateException("Resonance link missing");
                shot("26-resonance-inspect-actual-damage");back();
            }
            case 86 -> {Gdx.graphics.setWindowedMode(1000,650);}
            case 87 -> {
                mana(235);require("slimes-tab");require("flowers-tab");shot("compact-garden-board");
                click("water_slime");game.render();holdDown(0,2);
            }
            case 88 -> {
                if(!holdElapsed()){step--;return;}
                mana(235);text("feedback","Вода Ур. 1");text("feedback","40 маны (остаток 195)");text("feedback","Урон: 15,00");
                shot("compact-hold-preview");dragPointerOutside();releasePointer();
            }
            case 89 -> {
                mana(235);require("selected");if(board().at(new Cell(0,2))!=null)throw new IllegalStateException("Compact cancelled hold placed a defender");
                shot("compact-hold-cancelled");back();
            }
            case 90 -> {
                if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Compact back did not cancel selection");
                mana(235);Gdx.graphics.setWindowedMode(1280,720);
            }

            // ---------------------------------------------------------- weak defense wave: flight frames, impact, HP change
            case 91 -> {
                mana(235);require("reset");
                cell(7,0);
            }
            case 92 -> {text("inspect","Свет · Ур. 1");click("remove");}
            case 93 -> {mana(257);text("feedback","Возвращено маны: 22");cell(7,1);}
            case 94 -> {text("feedback","Цветок света");click("remove");}
            case 95 -> {
                mana(269);if(stage().getRoot().findActor("move")!=null||board().at(new Cell(7,0))!=null||board().at(new Cell(7,1))!=null)
                    throw new IllegalStateException("Weak-defense garden sell failed");
                // Form III now clears this wave. Isolate the leak check from the preceding sell checks.
                click("reset");game.render();
                placeNow("fire_slime",1,0);placeNow("fire_slime",1,0);
                placeNow("nature_flower",0,0);placeNow("electric_flower",2,0);mana(410);
                shot("27-weak-defense-ready");click("start");
            }
            case 96 -> {require("remaining");beginWatch();shot("28-wave-active");}
            case 97 -> {if(!watchA1()){step--;return;}}
            case 98 -> {click("speed");game.render();text("remaining","");beginWatch();}
            case 99 -> {if(!watchA2()){step--;return;}}
            case 100 -> {
                require("start");
                var s=battle().snapshot();
                if(!seen.contains("hp"))throw new IllegalStateException("Expected a heart loss in the weak-defense wave");
                if(s.heart()!=17||s.leaks()!=1||s.kills()!=13)throw new IllegalStateException("Unexpected weak wave result heart="+s.heart()+" leaks="+s.leaks()+" kills="+s.kills());
                if(!s.projectiles().isEmpty())throw new IllegalStateException("Hung projectiles after wave end: "+s.projectiles().size());
                if(s.shotsFired()!=s.impacts()||s.lostProjectiles()!=0)throw new IllegalStateException("Unexpected projectile accounting shots="+s.shotsFired()+" impacts="+s.impacts()+" lost="+s.lostProjectiles());
                text("mana","Мана: 445   Сердце: 17");text("feedback","Волна пройдена");
                if(fx(s,Synergies.Effect.IGNITE)==0||fx(s,Synergies.Effect.CHAIN)==0||fx(s,Synergies.Effect.EXPLOSION)!=0)
                    throw new IllegalStateException("Unexpected effects for the two-link fire slime: "+s.effects());
                shot("29-wave-cleared-leaked-heart");click("reset");
            }
            case 101 -> {
                mana(540);text("feedback","Тестовый сад сброшен");
                if(!battle().snapshot().projectiles().isEmpty()||!board().snapshot().units().isEmpty())throw new IllegalStateException("Garden reset left state behind");
                shot("38-reset");
            }

            // ---------------------------------------------------------- full six-pair board and three-wave combat
            case 102 -> {
                placeNow("fire_slime",0,0);placeNow("nature_flower",1,0);
                placeNow("water_slime",4,1);placeNow("electric_flower",5,1);
                placeNow("electric_slime",5,3);placeNow("light_flower",6,3);
            }
            case 103 -> {
                placeNow("dark_slime",0,3);placeNow("fire_flower",1,3);
                placeNow("nature_slime",6,0);placeNow("water_flower",5,0);
                placeNow("light_slime",3,0);placeNow("dark_flower",2,0);
            }
            case 104 -> {
                placeNow("fire_slime",0,0);placeNow("fire_slime",4,0);placeNow("fire_slime",4,0);cell(4,0);cell(0,0);
                mana(5);
                var units=board().snapshot().units();
                long slimes=units.stream().filter(u->!u.type().flower()).count();
                long flowers=units.stream().filter(u->u.type().flower()).count();
                if(slimes!=6||flowers!=6)throw new IllegalStateException("Expected 6 slimes and 6 flowers, got "+slimes+"/"+flowers);
                var fire=board().at(new Cell(0,0));if(fire==null||fire.battleLevel()!=3)throw new IllegalStateException("Fire slime not level 3");
                String links=linksAt(0,0);
                if(!links.equals("fire_nature"))
                    throw new IllegalStateException("Unexpected links on fire slime: "+links);
                if(!linksAt(4,1).equals("water_electric,water_water_resonance"))throw new IllegalStateException("Unexpected water links: "+linksAt(4,1));
                if(!linksAt(5,3).equals("electric_light"))throw new IllegalStateException("Unexpected electric links: "+linksAt(5,3));
                if(!linksAt(0,3).equals("dark_fire"))throw new IllegalStateException("Unexpected dark links: "+linksAt(0,3));
                if(!linksAt(6,0).equals("nature_water,nature_electric"))throw new IllegalStateException("Unexpected nature links: "+linksAt(6,0));
                if(!linksAt(3,0).equals("light_dark"))throw new IllegalStateException("Unexpected light links: "+linksAt(3,0));
                shot("40-full-garden-board");click("start");
            }
            case 105 -> {game.render();click("speed");game.render();beginCapture();shot("41-active-wave");}
            case 106 -> {if(!watchBEnd(true)){step--;return;}}
            case 107 -> {
                require("start");
                var s=battle().snapshot();
                if(!seen.contains("wave-active")&&!seen.contains("active"))throw new IllegalStateException("No active wave frame captured");
                if(!seen.contains("b_chain")||!seen.contains("b_explosion"))throw new IllegalStateException("Chain/explosion evidence missing: "+seen);
                if(s.kills()!=14||s.leaks()!=0||s.heart()!=20||!s.projectiles().isEmpty())throw new IllegalStateException("Bad wave 1 end state: kills="+s.kills()+" leaks="+s.leaks()+" heart="+s.heart()+" flying="+s.projectiles().size());
                if(fx(s,Synergies.Effect.CHAIN)==0||fx(s,Synergies.Effect.EXPLOSION)==0||fx(s,Synergies.Effect.GOLD_VEIN)==0||fx(s,Synergies.Effect.IGNITE)==0||fx(s,Synergies.Effect.PURE_RESONANCE)==0)
                    throw new IllegalStateException("Expected legacy + resonance effects in wave 1: "+s.effects());
                if(s.lostProjectiles()==0)throw new IllegalStateException("Expected at least one projectile lifetime loss in wave 1");
                text("mana","Мана: 40   Сердце: 20");text("feedback","Волна пройдена");shot("44-wave1-cleared");click("start");
            }
            case 108 -> {game.render();beginCapture();}
            case 109 -> {if(!watchBEnd(false)){step--;return;}}
            case 110 -> {
                require("start");
                var s=battle().snapshot();
                if(s.kills()!=29||s.leaks()!=0||s.heart()!=20||!s.projectiles().isEmpty())throw new IllegalStateException("Bad wave 2 end state: kills="+s.kills()+" leaks="+s.leaks()+" heart="+s.heart()+" flying="+s.projectiles().size());
                text("mana","Мана: 75   Сердце: 20");shot("45-wave2-cleared");click("start");
            }
            case 111 -> {game.render();beginCapture();}
            case 112 -> {if(!watchBEnd(false)){step--;return;}}
            case 113 -> {
                require("retry");require("exit");
                var s=battle().snapshot();
                if(s.kills()!=45||s.leaks()!=0||s.heart()!=20||!s.projectiles().isEmpty())throw new IllegalStateException("Bad final state: kills="+s.kills()+" leaks="+s.leaks()+" heart="+s.heart()+" flying="+s.projectiles().size());
                if(fx(s,Synergies.Effect.CHAIN)==0||fx(s,Synergies.Effect.EXPLOSION)==0||fx(s,Synergies.Effect.GOLD_VEIN)==0||fx(s,Synergies.Effect.CRITICAL)==0||fx(s,Synergies.Effect.IGNITE)==0)
                    throw new IllegalStateException("Missing final effects: "+s.effects());
                if(s.rewardGold()!=17)throw new IllegalStateException("Unexpected garden test bonus gold: "+s.rewardGold());
                text("feedback","Победа");text("feedback","Волны: 3/3");text("feedback","Побеждено: 45");text("feedback","Цепь");text("feedback","Взрыв");
                text("mana","Мана: 75   Сердце: 20");shot("46-victory-result");click("exit");
            }

            // ---------------------------------------------------------- campaign map, repeat, development
            case 114 -> {text("wallet","Золото: 230");text("progress","Открыто видов: 4");shot("home-after-garden");click("Карта");}
            case 115 -> {require("locked-hill_roots");text("levelReward","90 золота");shot("campaign-map");
                byte[] before=profileBytes();click("region-next");game.render();click("region-next");game.render();
                click("locked-thorn_front");game.render();text("map-locked","уровень 11");shot("v407-locked");
                click("region-next");game.render();click("locked-crosswind");game.render();text("map-locked","уровень 12");shot("v411-first-locked");
                click("region-next");game.render();click("locked-shield_gorge");game.render();text("map-locked","уровень 17");shot("v411-last-locked");
                click("region-prev");game.render();click("region-prev");game.render();
                click("region-prev");game.render();click("region-prev");game.render();sameProfile(before);click("level-quiet_path");}
            case 116 -> {text("levelReward","20 золота");enterDefault("play-level");}
            case 117 -> {mana(140);click("fire");}
            case 118 -> cell(2,0);
            case 119 -> click("fire");
            case 120 -> cell(3,3);
            case 121 -> click("fire");
            case 122 -> cell(6,1);
            case 123 -> click("start");
            case 124 -> {click("speed");waitStart=System.nanoTime();}
            case 125 -> {if(!awaitActor("start"))step--;else click("start");}
            case 126 -> {if(!awaitActor("start"))step--;else click("fire");}
            case 127 -> cell(5,3);
            case 128 -> click("start");
            case 129 -> {if(!awaitActor("retry"))step--;else {text("feedback","Золото: +20");text("feedback","Всего: 250");shot("repeat-result");text("next-map","К уровню 2");shot("v410-victory");
                byte[] saved=profileBytes();click("next-map");game.render();text("levelReward","90 золота");
                shot("v410-next");sameProfile(saved);click("Назад");}}
            case 130 -> {text("wallet","Золото: 250");text("Развитие","подарки");shot("v410-gifts");click("Развитие");}
            case 131 -> {
                click("specials");game.render();text("rarity","Необычная");require("claim");shot("v404-claim");
                click("type-eclipse");game.render();text("rarity","Легендарная");text("unlockCondition","уровня 6");shot("v404-locked");
                click("type-ember");game.render();click("claim");game.render();text("developmentMessage","добавлен");shot("v404-owned");
                click("slimes");game.render();text("damage","24,00");text("upgradePreview","25,92");require("bio-locked");shot("before-upgrade");click("upgrade");}
            case 132 -> {text("damage","25,92");text("developmentMessage","Уровень повышен");shot("after-upgrade");click("flowers");}
            case 133 -> {shot("collection-flowers");click("Назад");}
            case 134 -> {text("wallet","Золото: 190");restart();}
            case 135 -> {text("wallet","Золото: 190");text("progress","Открыто видов: 5");shot("cold-restart");click("Продолжить");}
            case 136 -> {text("levelReward","90 золота");enterDefault("play-level");}
            case 137 -> {mana(140);text("title","Два поворота");click("fire");}
            case 138 -> {text("feedback","25,92");shot("boosted-damage-in-battle");cell(2,0);}
            case 139 -> click("start");
            case 140 -> {require("remaining");restart();}
            case 141 -> {text("wallet","Золото: 190");text("notice","Незавершённый бой");shot("abandoned-restart");corrupt("profile.json");restart();}
            case 142 -> {text("wallet","Золото: 190");text("notice","резервная");shot("backup-restored");corrupt("profile.json");corrupt("profile.bak");restart();}
            case 143 -> {require("Новый профиль");text("recoveryReason","повреждено");shot("corrupt-blocked");click("Новый профиль");}
            case 144 -> {require("Создать новый");shot("reset-confirm");click("Отмена");}
            case 145 -> click("Новый профиль");
            case 146 -> click("Создать новый");
            case 147 -> {text("wallet","Золото: 150");text("progress","Открыто видов: 2");shot("reset-complete");openWorkshopFixture();}
            case 148 -> {text("wallet","Золото: 650");click("Развитие");}
            case 149 -> click("workshop-tab");
            case 150 -> {
                text("tier-COMMON","60%");shot("v405-shop");byte[] before=profileBytes();
                click("offer-ROYAL");game.render();text("tier-LEGENDARY","10%");shot("v405-royal");
                click("hatch");game.render();click("cancel-hatch");game.render();sameProfile(before);
                click("offer-MAGIC");game.render();text("tier-RARE","23%");
                click("offer-MEADOW");game.render();click("hatch");}
            case 151 -> {shot("v405-confirm");click("confirm-hatch");}
            case 152 -> {
                text("inventory","1");click("incubator-tab");game.render();shot("v405-ready");
                click("claim-cocoon");game.render();text("developmentMessage","+10 биомассы");shot("v405-claimed");
                click("start-MEADOW");game.render();text("countdown","Осталось");shot("v405-timer");
                click("elixir-tab");game.render();shot("v406-ready");click("lab-claim");}
            case 153 -> {text("recipe-ABUNDANCE","1 / 3");text("developmentMessage","Готов эликсир");shot("v406-stock");
                byte[] before=profileBytes();click("recipe-RESONANCE");game.render();text("lab-hint","Алхимия");
                shot("v406-locked");click("recipe-COMPOST");game.render();sameProfile(before);click("lab-start");game.render();
                text("lab-clock","Осталось");shot("v406-timer");click("Назад");}
            case 154 -> {text("wallet","Золото: 550");click("Карта");}
            case 155 -> {
                click("region-prev");game.render();click("region-prev");game.render();click("level-thorn_front");game.render();
                text("levelUnlock","Терновый голем");shot("v407-forest");
                click("region-prev");game.render();click("level-grove_heart");game.render();
                text("levelUnlock","Корень-исполин");shot("v407-root");
                click("region-next");game.render();click("level-thorn_front");game.render();click("elixir-toggle");}
            case 156 -> {text("elixir-warning","Расходуется");shot("elixir-selected");
                byte[] before=profileBytes();
                click("play-level");game.render();text("loadout-feedback","Эликсир");
                text("loadout-slimes","6 / 6");text("loadout-flowers","3 / 3");
                click("loadout-dark_flower");game.render();text("loadout-feedback","Все места");
                shot("loadout-full");
                click("loadout-page");game.render();click("loadout-ember");game.render();text("loadout-feedback","Все места");
                shot("v404-special-loadout");click("loadout-page");game.render();
                click("loadout-nature_flower");game.render();click("loadout-dark_flower");game.render();
                text("loadout-flowers","3 / 3");sameProfile(before);
                back();game.render();text("elixir-warning","Расходуется");sameProfile(before);
                click("play-level");game.render();
                click("loadout-water_slime");game.render();click("loadout-nature_flower");game.render();
                click("loadout-dark_flower");game.render();shot("loadout-custom");click("loadout-play");}
            case 157 -> {mana(140);text("title","Терновый рубеж");shot("v407-field");text("feedback","Эликсир");
                if(board().unlocked(DefenderType.WATER_SLIME)||board().unlocked(DefenderType.NATURE_FLOWER)||!board().unlocked(DefenderType.DARK_FLOWER))
                    throw new IllegalStateException("Attempt roster differs from selected cards");
                if(stage().getRoot().findActor("water_slime")!=null||stage().getRoot().findActor("nature_flower")!=null)
                    throw new IllegalStateException("Excluded card visible in battle");
                shot("elixir-in-battle");restart();}
            case 158 -> {text("wallet","Золото: 550");click("Развитие");}
            case 159 -> {click("incubator-tab");game.render();text("countdown","Осталось");
                shot("v405-reload");click("elixir-tab");System.out.println("[V4-05] Smoke PASS: shop, cancel, buy, claim, timer, reload.");}
            case 160 -> {text("recipe-ABUNDANCE","0 / 3");text("lab-clock","Осталось");shot("v406-reload");
                System.out.println("[V4-06] Smoke PASS: lab claim, locked recipe, compost, mana, reload.");click("Назад");}
            case 161 -> click("Испытания");
            case 162 -> {text("endless-record","Рекорд: 0");text("challenge-record","Рекорд: нет");shot("modes");click("next-map");}
            case 163 -> {text("endless-map","Два поворота");click("previous-map");game.render();
                click("previous-map");game.render();text("endless-map","Щитовое ущелье");text("endless-rules","Босс");
                shot("v407-endless");click("next-map");System.out.println("[V4-07] Smoke PASS: region gates, bosses, forest deployment and Endless selection.");}
            case 164 -> {text("endless-map","Тихая тропа");click("play-endless");game.render();
                click("loadout-water_slime");game.render();shot("loadout-endless");click("loadout-play");}
            case 165 -> {mana(140);text("title","Endless");if(board().unlocked(DefenderType.WATER_SLIME))throw new IllegalStateException("Endless ignored selection");click("fire");}
            case 166 -> cell(2,0);
            case 167 -> click("fire");
            case 168 -> cell(3,3);
            case 169 -> click("fire");
            case 170 -> cell(6,1);
            case 171 -> click("start");
            case 172 -> {click("speed");waitStart=System.nanoTime();}
            case 173 -> {if(!awaitActor("start"))step--;else click("start");}
            case 174 -> {if(!awaitActor("start"))step--;else click("fire");}
            case 175 -> cell(5,3);
            case 176 -> click("start");
            case 177 -> {if(!awaitActor("start"))step--;else {text("feedback","Финиш");shot("endless-between");click("back");}}
            case 178 -> {require("finish-endless");shot("endless-finish");click("finish-endless");}
            case 179 -> {text("feedback","Рекорд: 3");text("feedback","Золото: +15");shot("endless-result");click("exit");}
            case 180 -> {text("endless-record","Рекорд: 3");shot("modes-record");click("new-seed");}
            case 181 -> {
                challengeSeed=Long.parseLong(((Label)require("challenge-seed")).getText().toString().substring("Код: ".length()));
                var grid=ChallengeGenerator.generate(challengeSeed).grid();challengeCells=new ArrayList<>();
                for(int x=0;x<grid.width();x++)for(int y=0;y<grid.height();y++){var c=new Cell(x,y);if(grid.buildable(c))challengeCells.add(c);}
                challengeCells.sort(Comparator.<Cell>comparingLong(c->-grid.route().stream().filter(r->Math.hypot(c.col()-r.col(),c.row()-r.row())<=FIRE_SLIME.radius()).count()).thenComparingInt(Cell::col).thenComparingInt(Cell::row));
                click("play-challenge");game.render();
                text("loadout-slimes","5 / 6");shot("loadout-challenge-preset");
                click("loadout-play");
            }
            case 182 -> {mana(140);text("title",Long.toString(challengeSeed));shot("challenge-map");click("fire");}
            case 183 -> challengeCell(0);
            case 184 -> click("fire");
            case 185 -> challengeCell(1);
            case 186 -> click("fire");
            case 187 -> challengeCell(2);
            case 188 -> click("start");
            case 189 -> {click("speed");waitStart=System.nanoTime();}
            case 190 -> {if(!awaitActor("start"))step--;else click("fire");}
            case 191 -> challengeCell(3);
            case 192 -> click("start");
            case 193 -> {if(!awaitActor("start"))step--;else click("fire");}
            case 194 -> challengeCell(4);
            case 195 -> click("start");
            case 196 -> {if(!awaitActor("retry"))step--;else {text("feedback","Победа");text("feedback","Золото: +45");text("feedback",Long.toString(challengeSeed));shot("challenge-result");click("retry");}}
            case 197 -> {mana(140);text("title",Long.toString(challengeSeed));
                if(board().unlocked(DefenderType.WATER_SLIME))throw new IllegalStateException("Retry lost roster");
                shot("challenge-repeat");restart();}
            case 198 -> {text("wallet","Золото: 610");click("Испытания");}
            case 199 -> {
                text("endless-record","Рекорд: 3");shot("endless-record-restart");click("Назад");
            }
            case 200 -> {text("wallet","Золото: 610");click("labs");game.render();click("Тест синергий");}

            // ---------------------------------------------------------- LK-07A.3a.1 visuals, inspection, direct drag
            case 201 -> {
                mana(540);require("asset-status");text("asset-status","PNG 57 / 131");text("asset-status","fallback");
                require("fire_slime");require("nature_flower");require("hud-panel");require("feedback-panel");
                if(!board().snapshot().units().isEmpty())throw new IllegalStateException("Fresh test garden is not empty");
                shot("lk31-wide-layout");click("fire_slime");game.render();
            }
            case 202 -> {
                card("fire_slime","Выбрано");text("selected","Огонь");text("selected","40 маны");mana(540);
                shot("lk31-selected-slime");click("nature_flower");game.render();
            }
            case 203 -> {
                card("nature_flower","Выбрано");card("fire_slime","40");
                if(cardText("fire_slime").contains("Выбрано"))throw new IllegalStateException("Previous card stayed highlighted");
                text("selected","Цветок природы");text("selected","25 маны");mana(540);
                shot("lk31-selected-flower");cell(3,0);
            }
            case 204 -> {
                mana(515);require("asset-status");
                if(board().at(new Cell(3,0))==null||board().at(new Cell(3,0)).paidMana()!=25)
                    throw new IllegalStateException("Flower was not placed for 25 mana");
                if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Selection left after tap placement");
                click("fire_slime");game.render();cell(2,0);
            }
            case 205 -> {
                mana(475);text("feedback","Защитник размещён");text("feedback","Поджог");
                if(board().at(new Cell(2,0))==null||board().at(new Cell(2,0)).type()!=FIRE_SLIME)
                    throw new IllegalStateException("Slime was not placed at 2,0");
                if(!linksAt(2,0).equals("fire_nature"))throw new IllegalStateException("Expected fire_nature link, got "+linksAt(2,0));
                if(labAssetStatus()==null)throw new IllegalStateException("asset-status label missing in wide IDLE PREP");
                shot("lk31-main-after");cell(2,0);
            }
            case 206 -> {
                require("inspect");text("inspect","Огонь · Ур. 1");text("inspect","24,00");text("inspect","Радиус");
                text("feedback","Поджог");require("locked");require("remove");require("cancel");mana(475);
                if(board().at(new Cell(2,0))==null)throw new IllegalStateException("Inspection moved the slime");
                shot("lk31-inspect-slime");click("cancel");
            }
            case 207 -> {
                if(stage().getRoot().findActor("inspect")!=null||stage().getRoot().findActor("bottom-panel")!=null)
                    throw new IllegalStateException("Cancel did not close inspection");
                mana(475);cell(3,0);
            }
            case 208 -> {
                require("inspect");text("inspect","Цветок природы");text("feedback","Поджог");require("locked");require("remove");require("cancel");
                if(stage().getRoot().findActor("move")!=null)throw new IllegalStateException("Unexpected move command");
                shot("lk31-inspect-flower");click("cancel");
            }
            case 209 -> {
                placeNow("fire_slime",4,0);mana(435);
                dragBefore=board().snapshot();dragId=board().at(new Cell(4,0)).id();
                holdDown(2,0);
            }
            case 210 -> dragPointerTo(5,0);
            case 211 -> {text("feedback","Перенос закрыт");shot("v4-empty-drop");releasePointer();}
            case 212 -> {
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Relocated unit");
                holdDown(2,0);dragPointerTo(2,1);
            }
            case 213 -> {text("feedback","На дороге");releasePointer();}
            case 214 -> {
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Road drop");
                holdDown(2,0);dragPointerTo(4,0);
            }
            case 215 -> {text("feedback","Без доплаты");mana(435);shot("v4-preview");dragPointerTo(2,0);releasePointer();}
            case 216 -> {
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Cancel mutated board");
                holdDown(2,0);dragPointerTo(4,0);back();
            }
            case 217 -> {
                releasePointer();
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Back committed drag");
                holdDown(2,0);dragPointerTo(4,0);
            }
            case 218 -> {text("feedback","Слияние");releasePointer();}
            case 219 -> {
                mana(435);var result=board().at(new Cell(4,0));
                if(result.id()!=dragId||result.battleLevel()!=2||result.paidMana()!=80||board().at(new Cell(2,0))!=null)
                    throw new IllegalStateException("Drag merge failed");
                text("feedback","Поджог");shot("v4-drag-merge");
                Gdx.graphics.setWindowedMode(1000,650);
            }
            case 220 -> {
                require("slimes-tab");click("slimes-tab");game.render();
                touch(actorPoint("fire_slime"),point(2,1));game.render();mana(435);
                touch(actorPoint("fire_slime"),point(2,0));game.render();mana(395);
                touch(actorPoint("fire_slime"),point(2,0));game.render();mana(355);
                if(board().at(new Cell(2,0)).battleLevel()!=2)throw new IllegalStateException("Card drag upgrade failed");
            }
            case 221 -> {Motion.setReduced(true);holdDown(2,0);dragPointerTo(4,0);}
            case 222 -> {text("feedback","Без доплаты");fitsLabel("feedback");
                Actor panel=require("bottom-panel"), line=require("feedback");
                if(line.getY()+line.getHeight()>panel.getY()+panel.getHeight())
                    throw new IllegalStateException("Merge preview outside panel");
                shot("v4-compact-merge");releasePointer();}
            case 223 -> {
                mana(355);var result=board().at(new Cell(4,0));
                if(result.id()!=dragId||result.battleLevel()!=3||result.paidMana()!=160||board().at(new Cell(2,0))!=null)
                    throw new IllegalStateException("Compact merge failed");
                if(!Motion.reduced())throw new IllegalStateException("Reduced motion reset");
                Motion.setReduced(false);Gdx.graphics.setWindowedMode(1280,720);
            }
            case 224 -> {
                require("asset-status");
                touch(actorPoint("nature_flower"),point(1,0));game.render();mana(330);
                if(board().at(new Cell(1,0))==null)throw new IllegalStateException("Flower drag failed");
                click("reset");
            }
            case 225 -> {
                mana(540);text("feedback","Тестовый сад сброшен.");
                if(!board().snapshot().units().isEmpty())throw new IllegalStateException("Final garden reset left defenders behind");
                require("asset-status");text("asset-status","PNG 57 / 131");text("asset-status","fallback");
                require("fire_slime");require("nature_flower");require("hud-panel");
                shot("lk31-asset-fallback");
                routeProfileBefore=profileBytes();click("back");
            }
            case 226 -> {sameProfile(routeProfileBefore);shot("v4c-home");click("labs");game.render();click("Тест маршрутов");}
            case 227 -> {
                text("title","Развилка");mana(360);text("next","Входы:");
                if(board().grid().routeCount()!=3||!battle().nextWaveEntryCounts().equals(List.of(4,4,0)))
                    throw new IllegalStateException("Junction didn't load the correct entries");
                routeHudFits();text("next","3 — тихо");shot("v4c-three-entries-prep");
                click("fire_slime");game.render();cell(4,5);mana(360);text("feedback","На дороге");
                cell(7,0);mana(360);text("feedback","На дороге");
                click("cancel");game.render();
                // Cover both long approaches and the short third path to the common heart.
                for(var c:List.of(new Cell(3,2),new Cell(3,4),new Cell(5,2),new Cell(6,2),new Cell(8,2),new Cell(5,4)))
                    placeNow("fire_slime",c.col(),c.row());
                placeNow("nature_flower",5,1);placeNow("nature_flower",6,4);mana(70);
                shot("v4c-defense");click("start");waitStart=System.nanoTime();
            }
            case 228 -> {
                var enemies=battle().snapshot().enemies();
                if(enemies.stream().map(BattleSimulation.EnemyView::routeIndex).distinct().count()<2){
                    if(System.nanoTime()-waitStart>5_000_000_000L)throw new IllegalStateException("Two entries didn't spawn");step--;
                }else{shot("v4c-two-entries-active");click("pause");game.render();routePaused=battle().snapshot();}
            }
            case 229 -> {
                if(!routePaused.equals(battle().snapshot()))throw new IllegalStateException("Multi-route pause advanced simulation");
                click("resume");game.render();click("speed");waitStart=System.nanoTime();
            }
            case 230 -> {
                if(!awaitActor("start"))step--;
                else{
                    if(!battle().nextWaveEntryCounts().equals(List.of(4,2,4)))throw new IllegalStateException("Upcoming wave entries incorrect");
                    shot("v4c-next-wave");click("start");waitStart=System.nanoTime();
                }
            }
            case 231 -> {
                var enemies=battle().snapshot().enemies();
                if(enemies.stream().map(BattleSimulation.EnemyView::routeIndex).distinct().count()<3){
                    if(System.nanoTime()-waitStart>5_000_000_000L)throw new IllegalStateException("Three entries didn't spawn");step--;
                }else{
                    shot("v4c-three-entries-active");Gdx.graphics.setWindowedMode(1000,650);
                }
            }
            case 232 -> {routeHudFits();shot("v4c-compact-active");waitStart=System.nanoTime();}
            case 233 -> {
                if(!awaitActor("start"))step--;
                else{routeHudFits();shot("v4c-compact-prep");Gdx.graphics.setWindowedMode(1280,720);}
            }
            case 234 -> {
                mana(140);placeNow("fire_slime",8,4);placeNow("light_slime",9,2);
                shot("v4c-final-defense");click("start");waitStart=System.nanoTime();
            }
            case 235 -> {
                if(!awaitActor("retry"))step--;
                else{
                    var s=battle().snapshot();
                    if(battle().phase()!=PreparationBoard.Phase.VICTORY||s.kills()+s.leaks()!=31||s.remaining()!=0)
                        throw new IllegalStateException("Multi-route wave accounting/result: "+s);
                    sameProfile(routeProfileBefore);shot("v4c-victory");click("retry");
                }
            }
            case 236 -> {
                mana(360);
                if(!board().snapshot().units().isEmpty()||battle().snapshot().wave()!=0)throw new IllegalStateException("Junction retry did not reset");
                click("back");
            }
            case 237 -> {
                sameProfile(routeProfileBefore);require("Настройки");click("labs");game.render();require("Тест маршрутов");
                Gdx.app.log("V4-03C","Smoke PASS: all previous modes plus simultaneous 2/3 entries, shared heart, rejected placement on secondary route, pause, compact resize, victory and reward-free retry.");
                for(String name:List.of("Назад","Тест синергий","Тест маршрутов","Тест босса")){
                    var button=(com.badlogic.gdx.scenes.scene2d.ui.TextButton)require(name);
                    if(button.getLabel().getPrefWidth()>button.getWidth()-8)throw new IllegalStateException("Lab menu text clipped: "+name);
                    var point=actorPoint(name);
                    if(point.x<0||point.x>=Gdx.graphics.getWidth()||point.y<0||point.y>=Gdx.graphics.getHeight())
                        throw new IllegalStateException("Lab menu control off-screen: "+name);
                }
                shot("v4d-home");click("Тест босса");
            }
            case 238 -> {
                text("title","Корень-исполин");text("next","Босс");text("feedback","Щит 4 с");mana(320);routeHudFits();
                if(!battle().nextWaveEntryCounts().equals(List.of(1,4)))throw new IllegalStateException("Boss encounter routes");
                shot("v4d-boss-prep");
                for(var c:List.of(new Cell(3,2),new Cell(3,4),new Cell(5,2),new Cell(6,2),new Cell(8,2),new Cell(5,4)))
                    placeNow("fire_slime",c.col(),c.row());
                placeNow("nature_flower",5,1);placeNow("nature_flower",6,4);mana(30);click("start");waitStart=System.nanoTime();
            }
            case 239 -> {
                var boss=liveBoss();
                if(boss==null||battle().snapshot().tick()<12){
                    if(System.nanoTime()-waitStart>5_000_000_000L)throw new IllegalStateException("Boss didn't spawn");
                    step--;
                }else{
                    if(!boss.boss().shielded()||boss.routeIndex()!=0||boss.maxHp()!=600)
                        throw new IllegalStateException("Initial boss phase is wrong");
                    text("remaining","Щит (-50%)");shot("v4d-shield");
                    click("pause");game.render();routePaused=battle().snapshot();
                }
            }
            case 240 -> {
                if(!routePaused.equals(battle().snapshot()))throw new IllegalStateException("Boss timer advanced on pause");
                text("feedback","Щит (-50%)");shot("v4d-boss-paused");
                click("resume");game.render();click("speed");waitStart=System.nanoTime();
            }
            case 241 -> {
                var boss=liveBoss();
                if(boss==null)throw new IllegalStateException("Boss died before exposed phase");
                if(boss.boss().shielded()){
                    if(System.nanoTime()-waitStart>12_000_000_000L)throw new IllegalStateException("Boss did not expose core");
                    step--;
                }else{
                    text("remaining","Уязвим (100%)");shot("v4d-exposed");
                    Gdx.graphics.setWindowedMode(1000,650);
                }
            }
            case 242 -> {routeHudFits();text("remaining","Уязвим (100%)");shot("v4d-compact-exposed");}
            case 243 -> {
                var boss=liveBoss();
                if(boss==null)throw new IllegalStateException("Boss died before renewed shield");
                if(!boss.boss().shielded()){
                    if(System.nanoTime()-waitStart>15_000_000_000L)throw new IllegalStateException("Boss shield did not return");
                    step--;
                }else{
                    text("remaining","Щит (-50%)");shot("v4d-renewed-shield");Gdx.graphics.setWindowedMode(1280,720);
                    waitStart=System.nanoTime();
                }
            }
            case 244 -> {
                if(!awaitActor("retry"))step--;
                else{
                    var s=battle().snapshot();
                    if(battle().phase()!=PreparationBoard.Phase.VICTORY||s.kills()!=5||s.leaks()!=0||s.heart()!=20)
                        throw new IllegalStateException("Boss encounter accounting "+s);
                    sameProfile(routeProfileBefore);shot("v4d-boss-victory");click("retry");
                }
            }
            case 245 -> {
                mana(320);if(!board().snapshot().units().isEmpty()||battle().snapshot().wave()!=0)throw new IllegalStateException("Boss retry not reset");
                shot("v4d-retry-prep");placeNow("nature_flower",5,1);click("start");game.render();click("speed");waitStart=System.nanoTime();
            }
            case 246 -> {
                if(!awaitActor("retry"))step--;
                else{
                    var s=battle().snapshot();
                    if(battle().phase()!=PreparationBoard.Phase.VICTORY||s.kills()!=0||s.leaks()!=5||s.heart()!=8)
                        throw new IllegalStateException("Boss arrival was not exactly 8 HP plus four escorts "+s);
                    sameProfile(routeProfileBefore);shot("v4d-boss-leaked");click("exit");
                }
            }
            case 247 -> {
                sameProfile(routeProfileBefore);require("Настройки");click("labs");game.render();require("Тест босса");
                Gdx.app.log("V4-03D","Smoke PASS: boss shield, exposed phase, pause, resize, shield returns, victory at 20 HP, leak at 8 HP, retry, no profile write.");
                click("Тест синергий");
            }
            case 248 -> {
                click("lab-page");game.render();
                placeNow("ember",2,0);placeNow("bubble",3,0);placeNow("thorn",4,0);
                placeNow("thunder",5,0);placeNow("prism",6,0);placeNow("eclipse",7,0);
                if(board().snapshot().units().size()!=6)throw new IllegalStateException("Special tiles missing");
                shot("v404-special-field");click("start");waitStart=System.nanoTime();
            }
            case 249 -> {
                if(battle().snapshot().impacts()<3){
                    if(System.nanoTime()-waitStart>12_000_000_000L)throw new IllegalStateException("Missing special shots");
                    step--;
                }else{
                    shot("v404-special-active");sameProfile(routeProfileBefore);
                    Gdx.app.log("V4-04","Smoke PASS: collection unlock, reload, pages, roster cap, all six new defenders and live combat.");
                    openWorkshopFixture();
                }
            }
            case 250 -> {
                shot("v409-advanced");click("quests");game.render();shot("v409-quests");
                click("take-quest_first");game.render();text("quest-status","25");text("state-quest_first","Получено");
                restart();game.render();text("wallet","Золото: 675");click("quests");game.render();text("state-quest_first","Получено");
                back();game.render();Gdx.app.log("V4-09","Smoke PASS: lesson, skip, tips, guide, enemies, claim and reload.");
                byte[] prior=profileBytes();
                click("oak");game.render();shot("v408-oak");click("rebirth");game.render();
                text("next-era","Осеннее");text("reset-status","таймеры");text("reset-status","задания");require("claim-reset-goals");fitsLabel("reset-status");shot("v410-confirm");shot("v408-confirm");click("cancel-reset");game.render();sameProfile(prior);
                click("rebirth");game.render();click("claim-reset-goals");game.render();text("reset-status","Золото получено");fitsLabel("reset-status");shot("v410-claimed");click("confirm-reset");game.render();text("oak-message","20");
                click("oak-buy");game.render();text("oak-lock","Уже открыто");shot("v408-owned");restart();
            }
            case 251 -> {
                text("wallet","Осеннее");text("progress","0 / "+CampaignLevel.values().length);shot("v408-home");
                click("Карта");game.render();shot("v408-map");click("play-level");game.render();click("loadout-play");
            }
            case 252 -> {
                mana(145);text("title","II");
                if(board().grid().routeCount()!=2)throw new IllegalStateException("Missing autumn entrance");
                shot("v408-autumn");Gdx.app.log("V4-08","Smoke PASS: cancel, rebirth, oak purchase, reload and autumn deployment.");
                // Leave the unstarted autumn run before recording immutable pilot baseline.
                tapThrough("back","labs");shot("v410a-menu");
                pilotSmoke();
                freshJourney();
            }
            case 253 -> {playJourneyWave();step--;}
            default -> throw new IllegalStateException("Unexpected smoke state "+(step-1));
        }
    }

    // ---------------------------------------------------------------- watchers and helpers

    private static int fx(BattleSimulation.Snapshot s,Synergies.Effect e){return s.effects().getOrDefault(e,0);}
    private void beginCapture(){
        var s=battle().snapshot();
        prevImpacts=s.impacts();prevKills=s.kills();prevHeart=s.heart();prevLeaks=s.leaks();
        prevChain=fx(s,Synergies.Effect.CHAIN);prevExplosion=fx(s,Synergies.Effect.EXPLOSION);
        projFirst.clear();
    }
    private void beginWatch(){seen.clear();beginCapture();}
    private void updatePrev(BattleSimulation.Snapshot s){
        prevImpacts=s.impacts();prevKills=s.kills();prevHeart=s.heart();prevLeaks=s.leaks();
        prevChain=fx(s,Synergies.Effect.CHAIN);prevExplosion=fx(s,Synergies.Effect.EXPLOSION);
    }
    /** Captures first flight, mid-flight, pre-impact, impact, kill and chain frames at 1x. */
    private boolean watchA1(){
        var sim=battle();var s=sim.snapshot();var grid=board().grid();
        if(!seen.contains("start")&&s.shotsFired()>0&&!s.projectiles().isEmpty()&&s.impacts()==0){
            if(s.heart()!=20||s.kills()!=0||s.leaks()!=0)throw new IllegalStateException("Premature heart loss or kill before first projectile impact");
            shot("30-projectile-start");seen.add("start");
        }
        for(var p:s.projectiles()){
            double[] first=projFirst.get(p.id());
            if(first==null)projFirst.put(p.id(),new double[]{p.x(),p.y()});
            else if(!seen.contains("mid")&&Math.hypot(p.x()-first[0],p.y()-first[1])>0.8){shot("31-projectile-mid");seen.add("mid");}
            if(!seen.contains("pre")){
                for(var e:s.enemies())if(e.id()==p.targetId()){
                    var rp=grid.positionAt(e.routeIndex(),e.distance());
                    double tx=rp.col(),ty=grid.height()-rp.row();
                    if(Math.hypot(p.x()-tx,p.y()-ty)<=0.9){shot("32-projectile-pre-impact");seen.add("pre");}
                    break;
                }
            }
        }
        if(!seen.contains("impact")&&s.impacts()>prevImpacts){shot("33-impact");seen.add("impact");}
        if(!seen.contains("death")&&s.kills()>prevKills){shot("34-death");seen.add("death");}
        if(!seen.contains("chain")&&fx(s,Synergies.Effect.CHAIN)>prevChain){shot("35-chain");seen.add("chain");}
        if(s.heart()<prevHeart){
            if(s.leaks()<=prevLeaks)throw new IllegalStateException("Heart dropped without a leak");
            if(!seen.contains("hp")){shot("36-hp-change");seen.add("hp");}
        }
        updatePrev(s);
        if(seen.containsAll(List.of("start","mid","pre","impact","death","chain")))return true;
        if(sim.phase()!=PreparationBoard.Phase.RUNNING)throw new IllegalStateException("Wave ended before flight evidence completed: "+seen);
        return false;
    }
    /** Waits for the weak-defense wave to end and captures the first heart change. */
    private boolean watchA2(){
        var sim=battle();var s=sim.snapshot();
        if(sim.phase()==PreparationBoard.Phase.RUNNING && sim.threatenedEntry()>=0 && seen.add("danger")){
            text("remaining","У сердца");shot("v412e-danger");
        }
        if(s.heart()<prevHeart){
            if(s.leaks()<=prevLeaks)throw new IllegalStateException("Heart dropped without a leak");
            if(!seen.contains("hp")){shot("36-hp-change");seen.add("hp");}
        }
        updatePrev(s);
        return sim.phase()!=PreparationBoard.Phase.RUNNING;
    }
    /** Watches a garden wave; optionally captures wave/chain/explosion frames, and requires heart 20. */
    private boolean watchBEnd(boolean capture){
        var sim=battle();var s=sim.snapshot();
        if(sim.phase()==PreparationBoard.Phase.RUNNING){
            if(capture&&!seen.contains("wave-active")&&!s.projectiles().isEmpty()&&!s.enemies().isEmpty()){shot("41-active-wave");seen.add("wave-active");}
            if(!seen.contains("b_chain")&&fx(s,Synergies.Effect.CHAIN)>prevChain){if(capture)shot("42-chain");seen.add("b_chain");}
            if(!seen.contains("b_explosion")&&fx(s,Synergies.Effect.EXPLOSION)>prevExplosion){if(capture)shot("43-explosion");seen.add("b_explosion");}
            if(s.heart()<prevHeart&&s.leaks()<=prevLeaks)throw new IllegalStateException("Garden heart dropped without a leak");
            if(s.heart()!=20)throw new IllegalStateException("Expected full garden heart during six-pair waves, got "+s.heart());
            updatePrev(s);
            return false;
        }
        return true;
    }
    private Synergies.ActiveAuras auraFor(int col,int row){
        var unit=board().at(new Cell(col,row));
        if(unit==null)throw new IllegalStateException("No unit at "+col+","+row);
        var cache=(Synergies.RevisionCache)screenField("auraCache");
        var auras=cache.resolve(board()).get(unit.id());
        return auras==null?new Synergies.ActiveAuras(List.of(),List.of()):auras;
    }
    private String linksAt(int col,int row){
        return auraFor(col,row).links().stream().map(l->l.rule().id()).collect(java.util.stream.Collectors.joining(","));
    }

    private BattleSimulation.EnemyView liveBoss(){
        return battle().snapshot().enemies().stream().filter(e->e.boss()!=null).findFirst().orElse(null);
    }
    private void routeHudFits(){
        Actor slow=require("slow");
        for(String name:List.of("title","mana")){
            Label label=(Label)require(name);
            if(label.getX()+label.getWidth()>slow.getX()||label.getPrefWidth()>label.getWidth()+1)
                throw new IllegalStateException("Lab HUD overlaps controls: "+name+" at step "+step);
        }
    }

    private String cardText(String name){
        Actor actor=require(name);
        if(!(actor instanceof com.badlogic.gdx.scenes.scene2d.ui.TextButton button))
            throw new IllegalStateException("Actor is not a card button: "+name);
        return button.getLabel().getText().toString();
    }
    private void card(String name,String part){
        String actual=cardText(name);
        if(!actual.contains(part))throw new IllegalStateException("Expected "+part+" in card "+name+" but was "+actual+" at step "+step);
    }
    private String labAssetStatus(){
        Actor actor=stage().getRoot().findActor("asset-status");
        return actor instanceof Label label?label.getText().toString():null;
    }
    /** Moves the active test pointer by a pixel offset from the original touch-down position. */
    private void dragPointerBy(float dx,float dy){
        dragPointerTo(new Vector2(pointerDown.x+dx,pointerDown.y+dy));
    }
    private void holdDown(int col,int row){
        Vector2 p=point(col,row);pointerDown=p;pointerLast=p;
        if(!Gdx.input.getInputProcessor().touchDown(Math.round(p.x),Math.round(p.y),0,Input.Buttons.LEFT))
            throw new IllegalStateException("Hold touchDown not handled at cell "+col+","+row);
        holdDeadline=System.nanoTime()+(Motion.holdPreviewMillis()+160)*1_000_000L;
    }
    private boolean holdElapsed(){return System.nanoTime()>=holdDeadline;}
    private void dragPointerTo(Vector2 to){
        pointerLast=to;
        if(!Gdx.input.getInputProcessor().touchDragged(Math.round(to.x),Math.round(to.y),0))
            throw new IllegalStateException("Drag not handled at step "+step);
    }
    private void dragPointerTo(int col,int row){dragPointerTo(point(col,row));}
    private void dragPointerOutside(){dragPointerTo(new Vector2(8f,Gdx.graphics.getHeight()-8f));}
    private void releasePointer(){
        Vector2 p=pointerLast!=null?pointerLast:pointerDown;pointerDown=null;pointerLast=null;
        Gdx.input.getInputProcessor().touchUp(Math.round(p.x),Math.round(p.y),0,Input.Buttons.LEFT);
    }

    // No profile fixtures or settlement calls here. Every game command goes through the input processor.
    private long gardenClock=1_800_000_000_000L;
    private int journeyLevel;
    private void bootJourney(){
        game.dispose();
        game=new LazyKingdomsGame(saveDir,()->gardenClock);
        game.create();game.resize(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());game.render();
    }
    private void tapThrough(String... buttons){
        for(String button:buttons){click(button);game.render();}
    }
    private void pilotSmoke(){
        byte[] before=profileBytes();
        for(String name:List.of("Тест синергий","Тест маршрутов","Тест босса",
                PilotMap.CROSSWIND.title,PilotMap.CONFLUENCE.title,PilotMap.SHIELD.title)){
            var b=(com.badlogic.gdx.scenes.scene2d.ui.TextButton)require(name);
            var point=actorPoint(name);
            if(b.getLabel().getPrefWidth()>b.getWidth()-8||point.x<0||point.x>=Gdx.graphics.getWidth()
                    ||point.y<0||point.y>=Gdx.graphics.getHeight())throw new IllegalStateException("Pilot menu clipping "+name);
        }
        for(var pilot:PilotMap.values()){
            tapThrough(pilot.title);text("title",pilot.title);mana(160);routeHudFits();
            if(board().grid().routeCount()!=2||battle().snapshot().waveCount()!=3||!board().unlocked(DefenderType.BUBBLE)
                    ||board().unlocked(DefenderType.ECLIPSE))throw new IllegalStateException("Pilot setup "+pilot.id);
            shot("v410a-"+pilot.id+"-prep");
            // These exact legal rank-1 layouts are independently exercised by the JVM balance study.
            switch(pilot){
                case CROSSWIND -> {
                    placeNow("electric_flower",6,3);placeNow("fire_slime",6,2);
                    placeNow("fire_slime",5,4);placeNow("fire_slime",6,4);
                }
                case CONFLUENCE -> {
                    placeNow("electric_flower",5,1);placeNow("fire_slime",5,2);
                    placeNow("fire_slime",6,2);placeNow("fire_slime",4,2);
                }
                case SHIELD -> {
                    placeNow("electric_flower",7,3);placeNow("fire_slime",6,3);
                    tapThrough("lab-page");placeNow("prism",7,2);tapThrough("lab-page");placeNow("fire_slime",6,2);
                }
            }
            Cell existing=pilot==PilotMap.CROSSWIND?new Cell(6,2):pilot==PilotMap.CONFLUENCE?new Cell(5,2):new Cell(6,3);
            if(board().quote(FIRE_SLIME,existing).outcome()!=PreparationBoard.Outcome.FORM_LOCKED)
                throw new IllegalStateException("Pilot rank-one form guard");
            for(int w=0;w<3;w++){
                if(w==1){
                    if(pilot==PilotMap.SHIELD)placeNow("fire_slime",4,3);
                    else{tapThrough("lab-page");placeNow("bubble",5,pilot==PilotMap.CROSSWIND?2:4);tapThrough("lab-page");}
                }else if(w==2){
                    if(pilot==PilotMap.SHIELD)placeNow("fire_slime",3,3);
                    else if(pilot==PilotMap.CROSSWIND)placeNow("electric_slime",8,4);
                    else placeNow("electric_slime",4,1);
                }
                shot("v410a-"+pilot.id+"-wave-"+(w+1));tapThrough("start");
                if(w==0)tapThrough("speed");
                boolean shield=false,exposed=false,slow=false;
                for(int frame=0;frame<1200&&battle().phase()==PreparationBoard.Phase.RUNNING;frame++){
                    game.getScreen().render(.25f);
                    if(pilot==PilotMap.SHIELD&&w==2){
                        var boss=liveBoss();
                        if(boss!=null&&boss.boss().shielded()&&!shield){shield=true;text("remaining","Щит");shot("v410a-shield-active");}
                        if(boss!=null&&!boss.boss().shielded()&&!exposed){exposed=true;text("remaining","Уязвим");shot("v410a-shield-exposed");}
                    }
                    if(pilot==PilotMap.CONFLUENCE&&w==1&&!slow&&battle().snapshot().enemies().stream().anyMatch(BattleSimulation.EnemyView::slowed)){
                        slow=true;shot("v410a-slow-active");
                    }
                }
                if(pilot==PilotMap.SHIELD&&w==2&&(!shield||!exposed))throw new IllegalStateException("Missing boss phases in pilot");
                if(pilot==PilotMap.CONFLUENCE&&w==1&&!slow)throw new IllegalStateException("Missing slow effect in pilot");
                if(battle().phase()!=(w==2?PreparationBoard.Phase.VICTORY:PreparationBoard.Phase.PREP))
                    throw new IllegalStateException("Pilot battle failed "+pilot.id+" wave "+w);
                sameProfile(before);
            }
            shot("v410a-"+pilot.id+"-victory");require("retry");
            if(stage().getRoot().findActor("next-map")!=null)throw new IllegalStateException("Pilot opened campaign");
            tapThrough("retry");mana(160);
            if(!board().snapshot().units().isEmpty()||battle().snapshot().wave()!=0)throw new IllegalStateException("Pilot retry retained state");
            sameProfile(before);
            if(pilot==PilotMap.CROSSWIND){
                placeNow("electric_flower",6,3);
                for(int w=0;w<3&&battle().phase()==PreparationBoard.Phase.PREP;w++){
                    tapThrough("start");if(w==0)tapThrough("speed");
                    for(int frame=0;frame<1200&&battle().phase()==PreparationBoard.Phase.RUNNING;frame++)game.getScreen().render(.25f);
                }
                if(battle().phase()!=PreparationBoard.Phase.DEFEAT)throw new IllegalStateException("Pilot loss did not occur");
                sameProfile(before);text("feedback","Последний прорыв");shot("v410a-defeat");tapThrough("retry");mana(160);
            }
            tapThrough("back");require(pilot.title);sameProfile(before);
        }
        Gdx.app.log("V4-10A","Pilot smoke PASS: three completed maps, slow and boss phases, loss, retry, return to test menu, unchanged profile.");
    }
    private void freshJourney(){
        try{saveDir=Files.createTempDirectory("lk-alpha-player-");}
        catch(IOException e){throw new IllegalStateException(e);}
        bootJourney();text("wallet","Золото: 150");tapThrough("lesson","advance","advance","advance","advance");
        tapThrough("Начать","loadout-play");journeyLevel=1;
    }
    private void firstShoppingTrip(){
        tapThrough("exit","quests","take-quest_first","Назад","Развитие","upgrade","workshop-tab",
                "offer-MEADOW","hatch","confirm-hatch","incubator-tab","start-MEADOW");
        text("countdown","Осталось");tapThrough("Назад");text("wallet","Золото: 95");
        game.pause();gardenClock+=1_800_000L;bootJourney();
        tapThrough("idle","Развитие","incubator-tab","claim-cocoon","Назад","quests","take-quest_hatch","Назад");
        text("wallet","Золото: 130");shot("v410-reloaded");tapThrough("Карта","play-level","loadout-auto","loadout-play");
        if(!board().unlocked(DefenderType.WATER_SLIME))throw new IllegalStateException("Missing water after auto selection");
    }
    private void playJourneyWave(){
        var grid=board().grid();
        var cells=new ArrayList<Cell>();
        for(int x=0;x<grid.width();x++)for(int y=0;y<grid.height();y++){
            Cell c=new Cell(x,y);if(grid.buildable(c))cells.add(c);
        }
        cells.sort(Comparator.comparingLong(c->-grid.routes().stream().flatMap(List::stream)
                .filter(r->Math.hypot(r.col()-c.col(),r.row()-c.row())<=FIRE_SLIME.radius()).count()));
        boolean opening=board().snapshot().units().isEmpty();
        if(journeyLevel>=13){
            Cell aura;
            if(opening){
                aura=cells.stream().max(Comparator.comparingDouble(c->cells.stream()
                        .filter(other->!other.equals(c)&&Synergies.adjacent(c,other))
                        .mapToDouble(other->grid.routes().stream().flatMap(List::stream)
                                .filter(r->Math.hypot(r.col()-other.col(),r.row()-other.row())<=FIRE_SLIME.radius()).count())
                        .boxed().sorted(Comparator.reverseOrder()).limit(3).mapToDouble(n->n).sum())).orElseThrow();
                placeNow("electric_flower",aura.col(),aura.row());
            }else aura=board().snapshot().units().stream().filter(u->u.type()==DefenderType.ELECTRIC_FLOWER)
                    .findFirst().orElseThrow().cell();
            cells.sort(Comparator.comparingLong(c->-grid.routes().stream().flatMap(List::stream)
                    .filter(r->Math.hypot(r.col()-c.col(),r.row()-c.row())<=FIRE_SLIME.radius()).count()
                    -(Synergies.adjacent(c,aura)?6:0)));
        }else if(opening){
            var fire=cells.get(0);
            placeNow("fire",fire.col(),fire.row());
            var flower=cells.stream().filter(c->Synergies.adjacent(c,fire)).findFirst().orElseThrow();
            placeNow("flower",flower.col(),flower.row());
            if(journeyLevel>1){
                var water=cells.stream().filter(c->board().at(c)==null).findFirst().orElseThrow();
                placeNow("water_slime",water.col(),water.row());
            }
        }
        for(var c:cells)if(board().mana()>=40&&board().at(c)==null)placeNow("fire",c.col(),c.row());
        if(opening&&journeyLevel>=13)shot("v411-map-"+journeyLevel);
        tapThrough("start");if(opening)tapThrough("speed");
        // Feed elapsed frames through the actual screen. All fixed simulation ticks still execute.
        boolean sawShield=false,sawOpen=false;
        for(int frame=0;frame<1200&&battle().phase()==PreparationBoard.Phase.RUNNING;frame++){
            game.getScreen().render(.25f);
            if(journeyLevel==CampaignLevel.SHIELD_GORGE.number()){
                var boss=liveBoss();
                if(boss!=null&&boss.type()==EnemyType.WARDEN){
                    if(boss.boss().shielded()&&!sawShield){sawShield=true;shot("v411-warden-shield");}
                    if(!boss.boss().shielded()&&!sawOpen){sawOpen=true;shot("v411-warden-open");}
                }
            }
        }
        if(journeyLevel==CampaignLevel.SHIELD_GORGE.number()&&battle().snapshot().wave()==battle().snapshot().waveCount()
                &&battle().phase()==PreparationBoard.Phase.VICTORY&&(!sawShield||!sawOpen))
            throw new IllegalStateException("Missing final guardian phases");
        if(battle().phase()==PreparationBoard.Phase.PREP)return;
        if(battle().phase()!=PreparationBoard.Phase.VICTORY)throw new IllegalStateException("Journey lost on "+journeyLevel);
        require("next-map");
        Gdx.app.log("ALPHA","Map "+journeyLevel+" won, heart "+battle().snapshot().heart());
        if(journeyLevel>=13)shot("v411-win-"+journeyLevel);
        if(journeyLevel==1)firstShoppingTrip();
        else if(journeyLevel<=4)tapThrough("exit","Развитие","upgrade","Назад","Карта","play-level","loadout-play");
        else if(journeyLevel<CampaignLevel.values().length)tapThrough("next-map","play-level","loadout-play");
        else{
            text("next-map","К дубу");shot("v410-final");tapThrough("next-map","rebirth","confirm-reset");
            text("oak-message","20");tapThrough("oak-buy","Назад");bootJourney();
            text("wallet","Осеннее");text("progress","0 / "+CampaignLevel.values().length);
            tapThrough("Карта","play-level","loadout-play");mana(145);
            if(board().grid().routeCount()!=2)throw new IllegalStateException("Missing autumn road after journey");
            shot("v410-autumn");Gdx.app.log("ALPHA","Smoke PASS: one fresh profile, tutorial, purchase, incubation, reload, upgrade, squad, campaign, oak, autumn");
            ordersJourney();
            Gdx.app.exit();return;
        }
        journeyLevel++;
    }
    /** Exercise real actors on a reborn save, then switch to an independent debug save. */
    private void ordersJourney(){
        tapThrough("back","Испытания");shot("h-modes");
        tapThrough("orders");shot("h-dew-scout");
        require("order-lock");
        byte[] before=profileBytes();
        tapThrough("royal_v1_dew_a","Назад");sameProfile(before);
        tapThrough("royal_v1_dew_a","scout-squad");
        click("loadout-play");click("loadout-play");game.render();
        mana(165);
        defendOrder(true,4,0,5,1,4,1,3,1,3,0,5,0);
        text("feedback","Первый бой сохранён");
        bootJourney();tapThrough("Испытания","orders","royal_v1_dew_b","scout-squad","loadout-play");
        defendOrder(false,5,1,4,1,3,1,2,1,2,3);
        text("feedback","+90");shot("h-dew-result");
        tapThrough("retry");defendOrder(false,5,1,4,1,3,1,2,1,2,3);
        text("feedback","уже получена");shot("h-replay");
        tapThrough("exit","Назад","Назад","Настройки");
        if(toggleName().endsWith("выкл."))tapThrough(toggleName());
        if(!Motion.reduced())tapThrough("Меньше анимаций: выкл.");
        back();game.render();
        tapThrough("Испытания","orders","royal_v1_ash");shot("h-ash-scout");
        fitsLabel("royal_v1_ash_b-rule");
        tapThrough("royal_v1_ash_a","scout-squad","loadout-play");
        defendOrder(false,3,0,4,2,4,0,2,0,1,2);
        tapThrough("exit","royal_v1_ash_b","loadout-auto");shot("h-ash-squad");
        tapThrough("scout-squad","loadout-play");
        defendOrder(true,5,3,4,2,5,2,4,3,6,2,3,0);
        text("feedback","+90");shot("h-ash-result");
        tapThrough("exit","royal_v1_pass");shot("h-pass-scout");
        fitsLabel("royal_v1_pass_b-rule");
        tapThrough("royal_v1_pass_a","scout-squad","loadout-play");
        defendOrder(true,3,0,3,1,2,0,4,0,5,2,1,2);
        tapThrough("exit","royal_v1_pass_b","scout-squad","loadout-play");
        defendOrder(false,3,0,3,1,2,0,5,2,4,0);
        text("feedback","+90");shot("h-pass-result");
        tapThrough("exit","Назад","Назад");
        byte[] primary=profileBytes();
        tapThrough("labs","lab-orders");require("order-lock");shot("h-debug");
        tapThrough("Назад","Назад","labs","lab-orders");
        sameProfile(primary);
        Gdx.app.log("ORDERS","PASS: 6 wins, cancel, double tap, pause/resume, reload, repeat, Lab isolation");
    }
    private void defendOrder(boolean chain,int... xy){
        var job=battle().order();
        String type=job.ward()==WaveSource.Ward.ASH?"water_slime":"fire";
        int pos=0;
        if(chain){placeNow("electric_flower",xy[0],xy[1]);pos=2;}
        boolean closed=false,open=false;
        for(int wave=0;wave<3;wave++){
            while(pos<xy.length&&board().mana()>=40){
                placeNow(type,xy[pos],xy[pos+1]);pos+=2;
            }
            if(wave==0)shot("h-"+job.id()+"-prep");
            tapThrough("start");
            if(wave==1)tapThrough("speed");
            for(int frame=0;frame<1500&&battle().phase()==PreparationBoard.Phase.RUNNING;frame++){
                game.getScreen().render(.25f);
                var boss=liveBoss();
                if(boss==null||job.ward()==WaveSource.Ward.NORMAL)continue;
                if(!closed&&boss.boss().shielded()&&boss.hp()<boss.maxHp()){
                    closed=true;shot("h-"+job.id()+"-closed");
                    game.pause();game.resume();game.getScreen().render(0);
                    var paused=battle().snapshot();game.getScreen().render(.25f);
                    if(!paused.equals(battle().snapshot()))throw new IllegalStateException("Clock moved on pause");
                    shot("h-"+job.id()+"-paused");tapThrough("resume");
                }
                if(!open&&!boss.boss().shielded()){open=true;shot("h-"+job.id()+"-open");}
            }
        }
        if(job.ward()!=WaveSource.Ward.NORMAL&&(!open||!closed))throw new IllegalStateException("Missing phase "+job);
        if(battle().phase()!=PreparationBoard.Phase.VICTORY||battle().snapshot().leaks()!=0)
            throw new IllegalStateException("Order failed "+job+" "+battle().snapshot());
    }
    private void placeNow(String card,int col,int row){click(card);game.render();cell(col,row);game.render();}

    private void openWorkshopFixture(){
        try{
            saveDir=Files.createTempDirectory("lk07-workshop-fixture-");
            var store=new SaveRepository(saveDir);var old=store.open(false).profile();
            var ranks=new EnumMap<DefenderType,Integer>(DefenderType.class);
            for(var t:DefenderType.values())if(!t.flower())ranks.put(t,1);
            var ids=new HashSet<String>();for(var l:CampaignLevel.values())ids.add(l.id);
            // Synthetic complete current campaign: production settlement writes the same milestone.
            var progress=new Profile.Progress(Set.of(DefenderType.values()),ranks,ids,Map.of(),CampaignLevel.finale().id);
            var advanced=new Profile(old.profileId(),old.revision()+1,0,1,null,null,new Wallet(650,10,0),progress,false,false,Profile.Meta.initial(),
                    new Incubator(java.util.Map.of(),new Incubator.Slot(1,Cocoon.MEADOW,FIRE_SLIME,1800000L)),
                    new Laboratory(0,java.util.Map.of(),new Laboratory.Job(1,Recipe.ABUNDANCE,2700000L)));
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
        Actor item=require(name);
        String actual=item instanceof com.badlogic.gdx.scenes.scene2d.ui.TextButton button
                ?button.getText().toString():((Label)item).getText().toString();
        if(!actual.contains(part))throw new IllegalStateException("Expected "+part+" in "+actual+" at step "+step);
    }
    private void fitsLabel(String name){
        Label label=(Label)require(name);
        if(label.getPrefHeight()>label.getHeight()+1f)throw new IllegalStateException("Clipped label "+name);
    }
    private void mana(int value){text("mana","Мана: "+value+" ");}
    private void back(){Gdx.input.getInputProcessor().keyDown(Input.Keys.ESCAPE);}
    private Vector2 actorPoint(String name){
        Actor actor=require(name);
        return stage().stageToScreenCoordinates(actor.localToStageCoordinates(new Vector2(actor.getWidth()/2,actor.getHeight()/2)));
    }
    private byte[] profileBytes(){
        try{return Files.readAllBytes(saveDir.resolve("profile.json"));}
        catch(IOException e){throw new IllegalStateException(e);}
    }
    private void sameProfile(byte[] before){
        if(!Arrays.equals(before,profileBytes()))throw new IllegalStateException("Loadout screen wrote profile before start");
    }
    private void enterDefault(String button){
        click(button);game.render();require("loadout-play");shot("loadout-"+step);click("loadout-play");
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
    /** A tap on a cell is the second tap of instant placement: touchUp commits once. */
    private void cell(int col,int row){
        Vector2 p=point(col,row);
        touch(p,p);game.render();
        if(stage().getRoot().findActor("confirm")!=null)throw new IllegalStateException("Unexpected confirm button after instant tap at step "+(step-1));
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
