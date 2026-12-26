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
        game.render();
        switch(step++){
            // ---------------------------------------------------------- LK-07 regression (quiet path)
            case 0 -> {text("wallet","Золото: 150");text("progress","Открыто видов: 2");shot("home");click("Начать");}
            case 1 -> {mana(140);shot("board-empty");click("fire");}
            case 2 -> {shot("card-selected");text("selected","Огонь");text("selected","40 маны");cell(0,1);}
            case 3 -> {mana(140);text("feedback","На дороге");cell(2,0);}
            case 4 -> {mana(100);text("feedback","Защитник размещён");click("flower");}
            case 5 -> {text("selected","Цветок природы");cell(2,0);}
            case 6 -> {mana(100);text("feedback","занята");cell(1,0);}
            case 7 -> {mana(75);text("feedback","Поджог");shot("placed");cell(2,0);}
            case 8 -> {require("move");require("remove");text("inspect","Огонь");text("inspect","Ур. 1");text("inspect","24,00");text("feedback","Поджог");shot("inspect-wide");click("move");}
            case 9 -> {text("selected","Пересадка");cell(3,1);}
            case 10 -> {text("feedback","На дороге");cell(4,0);}
            case 11 -> {mana(75);text("feedback","Пересажено");cell(4,0);}
            case 12 -> {text("feedback","Нет эффекта");click("remove");}
            case 13 -> {mana(115);click("fire");}
            case 14 -> {drag(5,0,6,0);}
            case 15 -> {mana(115);require("selected");multi(point(5,0),actorPoint("cancel"));}
            case 16 -> {text("feedback","Жест отменён");mana(115);click("fire");game.render();multi(actorPoint("cancel"),point(5,0));}
            case 17 -> {text("feedback","Жест отменён");mana(115);click("fire");game.render();back();}
            case 18 -> {if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("stay")!=null)throw new IllegalStateException("Back did not cancel selection");text("feedback","Выбери карточку");click("fire");game.render();click("cancel");}
            case 19 -> {if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Cancel button did not clear selection");back();}
            case 20 -> {require("stay");click("stay");}
            case 21 -> {click("fire");game.render();click("flower");game.render();text("selected","Цветок природы");click("flower");game.render();if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Same card did not toggle off");mana(115);}
            case 22 -> {shot("board-wide");Gdx.graphics.setWindowedMode(1000,650);}
            case 23 -> {mana(115);shot("compact-resized");require("slimes-tab");require("flowers-tab");cell(1,0);}
            case 24 -> {text("feedback","Цветок природы");shot("flower-inspect-compact");click("remove");}
            case 25 -> {mana(140);shot("compact-empty");click("fire");}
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
            case 41 -> {if(!awaitActor("retry"))step--;else {text("feedback","Победа");text("feedback","Золото: +80");text("feedback","Всего: 230");shot("result");click("retry");}}
            case 42 -> {mana(140);require("fire_slime");shot("retry");click("back");}
            case 43 -> {text("wallet","Золото: 230");text("progress","Открыто видов: 4");shot("home-unlocked");require("Продолжить");click("Настройки");}
            case 44 -> {shot("settings-resized");click(toggleName());}
            case 45 -> {require("Крупный текст: вкл.");click("Крупный текст: вкл.");}
            case 46 -> {require("Крупный текст: выкл.");click("Меньше анимаций: выкл.");}
            case 47 -> {require("Меньше анимаций: вкл.");if(!Motion.reduced())throw new IllegalStateException("Reduced motion toggle did not apply");shot("reduced-motion-on");click("Меньше анимаций: вкл.");}
            case 48 -> {require("Меньше анимаций: выкл.");if(Motion.reduced())throw new IllegalStateException("Reduced motion toggle did not reset");back();}
            case 49 -> {require("Продолжить");back();}
            case 50 -> {require("Выйти");click("Остаться");}
            case 51 -> {require("Продолжить");click("Тест синергий");}

            // ---------------------------------------------------------- test garden: cards, reset, wide layout
            case 52 -> {
                mana(500);shot("garden-compact");
                for(var t:DefenderType.values())if(!t.flower())require(t.id());
                click("flowers-tab");game.render();
                for(var t:DefenderType.values())if(t.flower())require(t.id());
                shot("garden-compact-flowers");click("reset");
            }
            case 53 -> {text("feedback","Тестовый сад сброшен");Gdx.graphics.setWindowedMode(1280,720);}
            case 54 -> {
                mana(500);require("reset");require("slow");shot("garden-wide");
                for(var t:DefenderType.values())require(t.id());
                if(stage().getRoot().findActor("slimes-tab")!=null)throw new IllegalStateException("Wide layout should not need category tabs");
            }

            // ---------------------------------------------------------- hold preview, cancel, instant place
            case 55 -> {
                click("fire_slime");game.render();text("selected","Огонь");text("selected","40 маны");mana(500);shot("01-card-selected");
                holdDown(2,0);
            }
            case 56 -> {
                if(!holdElapsed()){step--;return;}
                mana(500);text("feedback","40 маны (остаток 460)");text("feedback","Урон: 24,00");text("feedback","Связи без изменений");
                if(board().at(new Cell(2,0))!=null)throw new IllegalStateException("Hold preview committed a defender");
                shot("02-hold-preview");dragPointerOutside();releasePointer();
            }
            case 57 -> {
                mana(500);require("selected");
                if(board().at(new Cell(2,0))!=null)throw new IllegalStateException("Release outside still placed a defender");
                shot("03-hold-cancelled");back();
            }
            case 58 -> {
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("stay")!=null)throw new IllegalStateException("Back did not cancel held selection");
                text("feedback","Выбери карточку");mana(500);
                click("fire_slime");game.render();cell(2,0);
            }
            case 59 -> {
                mana(460);text("feedback","Защитник размещён");
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("confirm")!=null)throw new IllegalStateException("Placement left selection or confirm behind");
                if(board().at(new Cell(2,0))==null)throw new IllegalStateException("Two-tap placement did not place");
                shot("04-instant-placement");click("nature_flower");game.render();holdDown(3,0);
            }
            case 60 -> {
                if(!holdElapsed()){step--;return;}
                mana(460);text("feedback","получено");text("feedback","Поджог");text("feedback","остаток 435");shot("05-first-aura-preview");releasePointer();
            }
            case 61 -> {
                mana(435);text("feedback","Поджог");
                if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Release after hold did not commit");
                shot("06-first-aura-placed");cell(2,0);
            }
            case 62 -> {
                require("inspect");text("inspect","Огонь · Ур. 1");text("inspect","24,00");text("inspect","1,00/с");text("inspect","2,50");
                text("feedback","Поджог");require("move");shot("07-first-aura-inspect");
                click("fire_slime");game.render();holdDown(2,0);
            }
            case 63 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","Огонь Ур. 1 > 2");text("feedback","Урон: 24,00 > 39,60");text("feedback","40 маны (остаток 395)");mana(435);
                shot("08-upgrade-hold-preview");releasePointer();
            }
            case 64 -> {
                mana(395);text("feedback","Улучшено");text("feedback","Ур. 2");text("feedback","39,60");text("feedback","Поджог");
                shot("09-instant-upgrade-level2");click("fire_slime");game.render();holdDown(2,0);
            }
            case 65 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","Огонь Ур. 2 > 3");text("feedback","Урон: 39,60 > 54,00");text("feedback","40 маны (остаток 355)");
                shot("10-upgrade-to3-hold-preview");releasePointer();
            }
            case 66 -> {
                mana(355);text("feedback","Улучшено");text("feedback","Ур. 3");text("feedback","54,00");
                shot("11-level3-placed");click("fire_slime");game.render();holdDown(2,0);
            }
            case 67 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","Достигнут максимальный уровень 3.");mana(355);shot("12-max-level-hold-preview");releasePointer();
            }
            case 68 -> {
                text("feedback","Достигнут максимальный уровень 3.");mana(355);require("selected");shot("13-max-level-rejected");back();
            }
            case 69 -> {
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("stay")!=null)throw new IllegalStateException("Back after max-level rejection did not cancel selection");
                mana(355);cell(2,0);
            }

            // ---------------------------------------------------------- inspect, move, lost link, drag forecast
            case 70 -> {
                require("inspect");text("inspect","Огонь · Ур. 3 макс.");text("inspect","54,00");text("feedback","Поджог");require("move");
                shot("14-inspect-level3");click("move");
            }
            case 71 -> {text("selected","Пересадка");text("selected","Ур. 3");require("cancel");holdDown(2,3);}
            case 72 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","Пересадка бесплатно");text("feedback","Ур. 3");text("feedback","потеряно");text("feedback","Поджог > нет");mana(355);
                shot("15-lost-link-hold-preview");dragPointerTo(4,0);
            }
            case 73 -> {
                text("feedback","Пересадка бесплатно");text("feedback","Урон без изменений");text("feedback","Связи без изменений");
                shot("16-move-drag-forecast");releasePointer();
            }
            case 74 -> {
                mana(355);text("feedback","Пересажено");text("feedback","Ур. 3");text("feedback","Поджог");
                if(board().at(new Cell(2,0))!=null||board().at(new Cell(4,0))==null)throw new IllegalStateException("Move did not relocate the slime");
                shot("17-moved");click("electric_flower");game.render();holdDown(5,0);
            }
            case 75 -> {
                if(!holdElapsed()){step--;return;}
                text("feedback","дополнено");text("feedback","Поджог + Цепь");text("feedback","остаток 330");mana(355);shot("18-two-links-preview");releasePointer();
            }
            case 76 -> {
                mana(330);if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Second flower did not commit");
                shot("19-two-links-placed");cell(4,0);
            }
            case 77 -> {
                require("inspect");text("feedback","Поджог + Цепь");text("inspect","Огонь · Ур. 3 макс.");text("inspect","54,00");
                var auras=auraFor(4,0);if(auras.links().size()!=2)throw new IllegalStateException("Expected two active links, got "+auras.links().size());
                shot("20-two-links-inspect");click("fire_flower");game.render();holdDown(4,1);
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
            case 93 -> {mana(280);text("feedback","Возвращено маны: 45");cell(7,1);}
            case 94 -> {text("feedback","Цветок света");click("remove");}
            case 95 -> {
                mana(305);if(stage().getRoot().findActor("move")!=null||board().at(new Cell(7,0))!=null||board().at(new Cell(7,1))!=null)
                    throw new IllegalStateException("Weak-defense garden sell failed");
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
                text("mana","Мана: 340   Сердце: 17");text("feedback","Волна пройдена");
                if(fx(s,Synergies.Effect.IGNITE)==0||fx(s,Synergies.Effect.CHAIN)==0||fx(s,Synergies.Effect.EXPLOSION)!=0)
                    throw new IllegalStateException("Unexpected effects for the two-link fire slime: "+s.effects());
                shot("29-wave-cleared-leaked-heart");click("reset");
            }
            case 101 -> {
                mana(500);text("feedback","Тестовый сад сброшен");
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
                placeNow("fire_slime",0,0);placeNow("fire_slime",0,0);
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
            case 115 -> {require("locked-hill_roots");text("levelReward","90 золота");shot("campaign-map");click("level-quiet_path");}
            case 116 -> {text("levelReward","20 золота");click("play-level");}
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
            case 129 -> {if(!awaitActor("retry"))step--;else {text("feedback","Золото: +20");text("feedback","Всего: 250");shot("repeat-result");click("exit");}}
            case 130 -> {text("wallet","Золото: 250");click("Развитие");}
            case 131 -> {text("damage","24,00");text("upgradePreview","25,92");shot("before-upgrade");click("upgrade");}
            case 132 -> {text("damage","25,92");text("developmentMessage","Уровень повышен");shot("after-upgrade");click("flowers");}
            case 133 -> {shot("collection-flowers");click("Назад");}
            case 134 -> {text("wallet","Золото: 190");restart();}
            case 135 -> {text("wallet","Золото: 190");text("progress","Открыто видов: 4");shot("cold-restart");click("Продолжить");}
            case 136 -> {text("levelReward","90 золота");click("play-level");}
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
            case 150 -> {text("odds","100.0%");text("elixir-stock","0 / 3");shot("workshop-before");click("hatch");}
            case 151 -> {shot("incubator-confirm");click("confirm-hatch");}
            case 152 -> {text("developmentMessage","+10 биомассы");shot("incubator-result");click("craft");}
            case 153 -> {text("elixir-stock","1 / 3");text("developmentMessage","Эликсир готов");shot("elixir-crafted");click("Назад");}
            case 154 -> {text("wallet","Золото: 570");click("Карта");}
            case 155 -> {click("elixir-toggle");}
            case 156 -> {text("elixir-warning","Расходуется");shot("elixir-selected");click("play-level");}
            case 157 -> {mana(160);text("feedback","Эликсир");shot("elixir-in-battle");restart();}
            case 158 -> {text("wallet","Золото: 570");click("Развитие");}
            case 159 -> click("workshop-tab");
            case 160 -> {text("elixir-stock","0 / 3");shot("elixir-consumed-after-restart");click("Назад");}
            case 161 -> click("Испытания");
            case 162 -> {text("endless-record","Рекорд: 0");text("challenge-record","Рекорд: нет");shot("modes");click("next-map");}
            case 163 -> {text("endless-map","Два поворота");click("previous-map");}
            case 164 -> {text("endless-map","Тихая тропа");click("play-endless");}
            case 165 -> {mana(140);text("title","Endless");click("fire");}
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
                click("play-challenge");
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
            case 197 -> {mana(140);text("title",Long.toString(challengeSeed));shot("challenge-repeat");restart();}
            case 198 -> {text("wallet","Золото: 630");click("Испытания");}
            case 199 -> {
                text("endless-record","Рекорд: 3");shot("endless-record-restart");click("Назад");
            }
            case 200 -> {text("wallet","Золото: 630");click("Тест синергий");}

            // ---------------------------------------------------------- LK-07A.3a.1 visuals, inspection, direct drag
            case 201 -> {
                mana(500);require("asset-status");text("asset-status","PNG 57 / 131");text("asset-status","fallback");
                require("fire_slime");require("nature_flower");require("hud-panel");require("feedback-panel");
                if(!board().snapshot().units().isEmpty())throw new IllegalStateException("Fresh test garden is not empty");
                shot("lk31-wide-layout");click("fire_slime");game.render();
            }
            case 202 -> {
                card("fire_slime","Выбрано");text("selected","Огонь");text("selected","40 маны");mana(500);
                shot("lk31-selected-slime");click("nature_flower");game.render();
            }
            case 203 -> {
                card("nature_flower","Выбрано");card("fire_slime","40");
                if(cardText("fire_slime").contains("Выбрано"))throw new IllegalStateException("Previous card stayed highlighted");
                text("selected","Цветок природы");text("selected","25 маны");mana(500);
                shot("lk31-selected-flower");cell(3,0);
            }
            case 204 -> {
                mana(475);require("asset-status");
                if(board().at(new Cell(3,0))==null||board().at(new Cell(3,0)).paidMana()!=25)
                    throw new IllegalStateException("Flower was not placed for 25 mana");
                if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Selection left after tap placement");
                click("fire_slime");game.render();cell(2,0);
            }
            case 205 -> {
                mana(435);text("feedback","Защитник размещён");text("feedback","Поджог");
                if(board().at(new Cell(2,0))==null||board().at(new Cell(2,0)).type()!=FIRE_SLIME)
                    throw new IllegalStateException("Slime was not placed at 2,0");
                if(!linksAt(2,0).equals("fire_nature"))throw new IllegalStateException("Expected fire_nature link, got "+linksAt(2,0));
                if(labAssetStatus()==null)throw new IllegalStateException("asset-status label missing in wide IDLE PREP");
                shot("lk31-main-after");cell(2,0);
            }
            case 206 -> {
                require("inspect");text("inspect","Огонь · Ур. 1");text("inspect","24,00");text("inspect","Радиус");
                text("feedback","Поджог");require("move");require("remove");require("cancel");mana(435);
                if(board().at(new Cell(2,0))==null)throw new IllegalStateException("Inspection moved the slime");
                shot("lk31-inspect-slime");click("cancel");
            }
            case 207 -> {
                if(stage().getRoot().findActor("inspect")!=null||stage().getRoot().findActor("bottom-panel")!=null)
                    throw new IllegalStateException("Cancel did not close inspection");
                mana(435);cell(3,0);
            }
            case 208 -> {
                require("inspect");text("inspect","Цветок природы");text("feedback","Поджог");require("move");require("remove");require("cancel");
                if(stage().getRoot().findActor("move")==null)throw new IllegalStateException("Flower inspection has no Move button before the first wave");
                shot("lk31-inspect-flower");click("cancel");
            }
            case 209 -> {
                if(stage().getRoot().findActor("inspect")!=null||stage().getRoot().findActor("selected")!=null)
                    throw new IllegalStateException("Expected IDLE before starting a direct drag");
                dragBefore=board().snapshot();dragId=board().at(new Cell(2,0)).id();dragMana=board().mana();
                holdDown(2,0);
            }
            case 210 -> dragPointerBy(48f,0f);
            case 211 -> {
                require("selected");text("selected","Перетаскивание");text("selected","Огонь Ур. 1");require("bottom-panel");
                text("feedback","Пересадка бесплатно");text("feedback","Связи без изменений");mana(435);
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Drag start mutated the board");
                if(stage().getRoot().findActor("inspect")!=null)throw new IllegalStateException("Stale inspect panel during drag");
                shot("lk31-drag-start");dragPointerTo(4,0);
            }
            case 212 -> {
                text("selected","Перетаскивание");text("selected","Огонь Ур. 1");
                text("feedback","Пересадка бесплатно");text("feedback","Связи без изменений");text("feedback","Ур. 1");
                mana(435);
                if(board().at(new Cell(2,0))==null||board().at(new Cell(4,0))!=null)throw new IllegalStateException("Drag preview mutated unit positions");
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Valid hover preview mutated the board");
                shot("lk31-drag-valid-cell");dragPointerTo(5,0);
            }
            case 213 -> {
                text("feedback","Пересадка бесплатно");text("feedback","Урон без изменений");text("feedback","потеряно");
                text("feedback","Поджог > нет");mana(435);
                if(board().at(new Cell(2,0))==null||board().at(new Cell(5,0))!=null)throw new IllegalStateException("Synergy forecast committed early");
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Forecast mutated the board");
                shot("lk31-drag-synergy-forecast");dragPointerTo(2,1);
            }
            case 214 -> {
                text("selected","Перетаскивание");text("feedback","На дороге нельзя строить.");mana(435);
                if(board().at(new Cell(2,0))==null||board().at(new Cell(2,0)).id()!=dragId||board().at(new Cell(2,1))!=null)
                    throw new IllegalStateException("Invalid hover changed unit positions");
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Invalid hover mutated the board");
                shot("lk31-drag-invalid-cell");dragPointerTo(2,0);
            }
            case 215 -> {
                text("selected","Перетаскивание");text("feedback","Связи без изменений");mana(435);
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Origin hover mutated the board");
                releasePointer(); // release on the origin cell cancels
            }
            case 216 -> {
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("bottom-panel")!=null||stage().getRoot().findActor("inspect")!=null)
                    throw new IllegalStateException("Origin-release cancel left drag UI behind");
                text("feedback","Пересадка отменена.");mana(435);
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Origin-release cancel mutated the board");
                if(board().at(new Cell(2,0)).id()!=dragId)throw new IllegalStateException("Unit id changed after cancel");
                shot("lk31-drag-cancelled");holdDown(2,0);
            }
            case 217 -> dragPointerTo(2,1);
            case 218 -> {
                require("selected");text("selected","Перетаскивание");text("feedback","На дороге нельзя строить.");
                if(board().at(new Cell(2,0))==null||board().at(new Cell(2,0)).id()!=dragId)throw new IllegalStateException("Invalid drop target moved the unit");
                releasePointer();
            }
            case 219 -> {
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("bottom-panel")!=null)
                    throw new IllegalStateException("Rejected drop left drag UI behind");
                text("feedback","На дороге нельзя строить.");mana(435);
                if(board().at(new Cell(2,1))!=null||!dragBefore.equals(board().snapshot()))
                    throw new IllegalStateException("Rejected drop mutated the board");
                if(board().at(new Cell(2,0)).id()!=dragId)throw new IllegalStateException("Rejected drop changed the unit");
                holdDown(3,0);
            }
            case 220 -> dragPointerTo(4,0);
            case 221 -> {
                require("selected");text("selected","Перетаскивание");text("selected","Цветок природы");
                text("feedback","Пересадка бесплатно");text("feedback","потеряно");mana(435);
                if(board().at(new Cell(3,0))==null||board().at(new Cell(4,0))!=null)throw new IllegalStateException("Flower drag preview mutated the board");
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Flower drag preview mutated state");
                back(); // Back/Escape during a direct drag cancels atomically
            }
            case 222 -> {
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("bottom-panel")!=null)
                    throw new IllegalStateException("Back-during-drag left drag UI behind");
                text("feedback","Пересадка отменена.");mana(435);
                if(!dragBefore.equals(board().snapshot())||board().at(new Cell(3,0))==null||board().at(new Cell(4,0))!=null)
                    throw new IllegalStateException("Back-during-drag mutated the board");
                holdDown(2,0);
            }
            case 223 -> dragPointerTo(4,0);
            case 224 -> {
                require("selected");text("selected","Перетаскивание");text("selected","Огонь Ур. 1");
                text("feedback","Пересадка бесплатно");text("feedback","Связи без изменений");mana(435);
                if(!dragBefore.equals(board().snapshot()))throw new IllegalStateException("Valid drag hover committed before release");
                releasePointer();
            }
            case 225 -> {
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("bottom-panel")!=null)
                    throw new IllegalStateException("Committed drag left drag UI behind");
                text("feedback","Пересажено бесплатно.");text("feedback","Ур. 1");text("feedback","Поджог");mana(435);
                var moved=board().at(new Cell(4,0));
                if(board().at(new Cell(2,0))!=null||moved==null||moved.id()!=dragId||moved.type()!=FIRE_SLIME||moved.battleLevel()!=1||moved.paidMana()!=40)
                    throw new IllegalStateException("Direct drag did not move the same slime atomically");
                if(board().snapshot().units().size()!=2||board().mana()!=dragMana)throw new IllegalStateException("Direct drag changed unit count or mana");
                if(!linksAt(4,0).equals("fire_nature"))throw new IllegalStateException("Expected fire_nature after drag, got "+linksAt(4,0));
                if(!dragBefore.equals(new PreparationBoard.Snapshot(dragMana,PreparationBoard.Phase.PREP,false,board().snapshot().units().stream().map(u->u.id()==dragId?new PreparationBoard.Unit(u.id(),u.type(),new Cell(2,0),u.paidMana(),u.battleLevel()):u).toList())))
                    throw new IllegalStateException("Only the dragged unit position may differ after a successful move");
                shot("lk31-drag-moved");Gdx.graphics.setWindowedMode(1000,650);
            }
            case 226 -> {
                mana(435);require("slimes-tab");require("flowers-tab");
                if(stage().getRoot().findActor("asset-status")!=null)throw new IllegalStateException("asset-status must be hidden in compact layout");
                if(board().at(new Cell(4,0))==null||board().at(new Cell(3,0))==null)throw new IllegalStateException("Compact layout lost placed defenders");
                shot("lk31-compact-layout");holdDown(4,0);
            }
            case 227 -> dragPointerTo(4,1);
            case 228 -> {
                require("selected");text("selected","Перетаскивание");text("selected","Огонь Ур. 1");
                text("feedback","Пересадка бесплатно");text("feedback","Связи без изменений");mana(435);
                if(board().at(new Cell(4,0))==null||board().at(new Cell(4,1))!=null)throw new IllegalStateException("Compact drag preview mutated the board");
                shot("lk31-compact-drag-valid");releasePointer();
            }
            case 229 -> {
                if(stage().getRoot().findActor("selected")!=null)throw new IllegalStateException("Compact drag left selection behind");
                text("feedback","Пересажено бесплатно.");text("feedback","Поджог");mana(435);require("slimes-tab");
                var moved=board().at(new Cell(4,1));
                if(board().at(new Cell(4,0))!=null||moved==null||moved.id()!=dragId||board().snapshot().units().size()!=2)
                    throw new IllegalStateException("Compact direct drag did not move the slime atomically");
                if(!linksAt(4,1).equals("fire_nature"))throw new IllegalStateException("Compact drag lost the aura: "+linksAt(4,1));
                Gdx.graphics.setWindowedMode(1280,720);
            }
            case 230 -> {
                mana(435);require("asset-status");text("asset-status","fallback");
                if(stage().getRoot().findActor("slimes-tab")!=null)throw new IllegalStateException("Wide layout restored with compact tabs");
                Motion.setReduced(true);
                if(!Motion.reduced())throw new IllegalStateException("Reduced motion flag did not apply");
                holdDown(3,0);
            }
            case 231 -> dragPointerBy(48f,0f);
            case 232 -> {
                require("selected");text("selected","Перетаскивание");text("selected","Цветок природы");
                if(board().at(new Cell(3,0))==null||board().at(new Cell(4,1))==null)throw new IllegalStateException("Reduced-motion drag preview mutated the board");
                if(!Motion.reduced())throw new IllegalStateException("Reduced motion was reset during the gesture");
                shot("lk31-reduced-motion-battle");releasePointer();
            }
            case 233 -> {
                if(stage().getRoot().findActor("selected")!=null||stage().getRoot().findActor("bottom-panel")!=null)
                    throw new IllegalStateException("Reduced-motion cancel left drag UI behind");
                text("feedback","Пересадка отменена.");mana(435);
                if(board().at(new Cell(3,0))==null||board().at(new Cell(4,1))==null)throw new IllegalStateException("Reduced-motion cancel mutated the board");
                Motion.setReduced(false);
                if(Motion.reduced())throw new IllegalStateException("Reduced motion flag did not reset");
                click("reset");
            }
            case 234 -> {
                mana(500);text("feedback","Тестовый сад сброшен.");
                if(!board().snapshot().units().isEmpty())throw new IllegalStateException("Final garden reset left defenders behind");
                require("asset-status");text("asset-status","PNG 57 / 131");text("asset-status","fallback");
                require("fire_slime");require("nature_flower");require("hud-panel");
                shot("lk31-asset-fallback");
                Gdx.app.log("LK-07","Smoke PASS: LK-07A.3a.1 Storybook Fantasy tokens/panels/cards, inspection panels, asset-status fallback (PNG 57/131, registry v1, LK-ART-01.2 art with procedural fallback), direct drag & drop of placed slime/flower with lifted piece, valid/invalid/synergy forecasts, atomic cancel (origin release, Back, rejected drop), free successful moves in wide and compact layouts, reduced-motion battle frame; LK-07A.3a two-tap placement, hold forecast, cancellation, instant upgrade to max level, move forecast with lost links, dual-aura conflict, pure resonance, projectile start/mid/pre-impact/impact/death/chain/explosion/HP-change evidence, test-garden reset and three-wave victory; LK-07/LK-06 regression; Endless and generated challenge.");
                Gdx.app.exit();
            }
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
                    var rp=grid.positionAt(e.distance());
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

    private void placeNow(String card,int col,int row){click(card);game.render();cell(col,row);game.render();}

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
