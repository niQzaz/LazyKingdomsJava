package com.niqzaz.lazykingdoms.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.niqzaz.lazykingdoms.battle.PlacementSelection;
import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.profile.Profile;
import com.niqzaz.lazykingdoms.profile.ProfileService;
import com.niqzaz.lazykingdoms.content.SynergyCatalog;
import com.niqzaz.lazykingdoms.content.EnemyType;
import com.niqzaz.lazykingdoms.content.WaveSource;
import com.niqzaz.lazykingdoms.content.EndlessWaves;
import com.niqzaz.lazykingdoms.content.ChallengeGenerator;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import java.util.List;
import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.LevelLayout;
import com.niqzaz.lazykingdoms.content.CampaignLevel;
import com.niqzaz.lazykingdoms.content.DevelopmentRules;
import com.niqzaz.lazykingdoms.presentation.BoardRenderer;
import com.niqzaz.lazykingdoms.ui.MenuStyle;
import com.niqzaz.lazykingdoms.ui.SafeBounds;
import com.niqzaz.lazykingdoms.world.BoardCoordinates;
import com.niqzaz.lazykingdoms.world.Cell;
import java.util.Set;
import java.util.HashSet;

/** LK-02: independent board viewport, Stage overlay, pointer-up commands. */
public final class PreparationScreen extends ScreenAdapter {
    private final MenuStyle style;
    private final Runnable home;
    private final LevelLayout level;
    private PreparationBoard board;
    private PlacementSelection selection;
    private BattleSimulation battle;
    private final WaveSource waves;
    private final boolean fallback;
    private final Synergies synergies;
    private final boolean lab;
    private final ProfileService profiles;
    private Profile.Run run;
    private Profile.Receipt receipt;
    private String saveError="";
    private record Loadout(DefenderType slime,DefenderType flower,Synergies.Rule rule){
        String description(){return rule==null?"Смешанные элементы. Эффект зависит от соседних защитников.":rule.effect().title()+": "+rule.effect().description();}
    }
    private List<Loadout> availableRecipes;
    private int recipe;
    private Label feedbackLabel,effectsLabel;
    private int speed=1;
    private Label stats, remaining;
    private final FitViewport ui=new FitViewport(1280,720);
    private final FitViewport world;
    private final Stage stage=new Stage(ui);
    private final BoardRenderer renderer=new BoardRenderer();
    private final InputMultiplexer input;
    private final Vector2 cursor=new Vector2();
    private SafeBounds safe;
    private Cell candidate,downCell;
    private int pointer=-1,downX,downY;
    private boolean cancelled,dirty=true,leaveConfirm,leaving;
    private final Set<Integer> pressed=new HashSet<>();
    private boolean multiGesture;
    private String feedback="Выбери защитника, затем свободную клетку.";
    private float w=1280;

    public PreparationScreen(MenuStyle style,Runnable home,LevelLayout level,ProfileService profiles,Profile.Run run,WaveSource waves,boolean fallback) {
        this.style=style; this.home=home; this.level=level;lab=level.id().equals("synergy_garden");this.profiles=profiles;this.run=run;
        synergies=SynergyCatalog.parse(Gdx.files.internal("content/synergies.json").readString("UTF-8"));
        this.waves=waves;this.fallback=fallback;
        reset();
        world=new FitViewport(level.grid().width(),level.grid().height());
        input=new InputMultiplexer(new InputAdapter() {
            @Override public boolean touchDown(int x,int y,int p,int button) {
                pressed.add(p);
                if (pressed.size()>1) {
                    multiGesture=true;cancelPointer();stage.cancelTouchFocus();
                }
                return multiGesture;
            }
            @Override public boolean touchUp(int x,int y,int p,int button) {
                boolean blocked=multiGesture||!pressed.remove(p);
                if (multiGesture) pressed.remove(p);
                if (pressed.isEmpty()) multiGesture=false;
                return blocked;
            }
            @Override public boolean touchCancelled(int x,int y,int p,int button) {
                boolean blocked=multiGesture||!pressed.remove(p);
                if (multiGesture) pressed.remove(p);
                if (pressed.isEmpty()) multiGesture=false;
                return blocked;
            }
            @Override public boolean keyDown(int key) {
                if (key==Input.Keys.BACK || key==Input.Keys.ESCAPE) { back(); return true; }
                return false;
            }
        },stage,new BoardInput());
    }
    private boolean endless(){return !lab&&run.mode()==Profile.Mode.ENDLESS;}
    private boolean challenge(){return !lab&&run.mode()==Profile.Mode.CHALLENGE;}
    private void reset() {
        Set<DefenderType> unlocked=lab?Set.of(DefenderType.values()):profiles.snapshot().progress().unlocked();
        var loadouts=new java.util.ArrayList<Loadout>();
        for(var r:synergies.rules())if(unlocked.contains(r.slime())&&unlocked.contains(r.flower()))loadouts.add(new Loadout(r.slime(),r.flower(),r));
        for(var t:DefenderType.values())if(unlocked.contains(t)){
            if(t.flower()&&loadouts.stream().noneMatch(l->l.flower()==t))loadouts.add(new Loadout(DefenderType.FIRE_SLIME,t,null));
            if(!t.flower()&&loadouts.stream().noneMatch(l->l.slime()==t))loadouts.add(new Loadout(t,DefenderType.NATURE_FLOWER,null));
        }
        availableRecipes=List.copyOf(loadouts);
        board=new PreparationBoard(level.grid(),level.startingMana()+(!lab&&run.consumableUsed()?DevelopmentRules.ELIXIR_MANA:0),unlocked);
        selection=new PlacementSelection(board);
        battle=new BattleSimulation(board,level.heartHP(),waves,synergies,lab?42L:run.seed(),lab?java.util.Map.of():profiles.snapshot().progress().slimeLevels());
        receipt=null;saveError="";
        recipe=0;
        speed=1;leaveConfirm=false;dirty=true;
        feedback=lab?"Тестовый сад. Все пары доступны, наград нет.":run.consumableUsed()?"Эликсир: +20 стартовой маны. Выбери защитника.":"Выбери защитника, затем свободную клетку.";
        if(fallback)feedback="Резервная карта. "+feedback;
        cancelPointer();
    }
    @Override public void show() {
        Gdx.input.setCatchKey(Input.Keys.BACK,true); Gdx.input.setInputProcessor(input);
        resizeIfNeeded(); rebuild();
    }
    @Override public void hide() {
        cancelGesture();
        if (Gdx.input.getInputProcessor()==input) {
            Gdx.input.setInputProcessor(null); Gdx.input.setCatchKey(Input.Keys.BACK,false);
        }
    }
    @Override public void pause() { cancelGesture(); if(battle.phase()==Phase.RUNNING){battle.pause();dirty=true;} }
    @Override public void resume() { safe=null; resizeIfNeeded(); }
    @Override public void resize(int width,int height) { resizeIfNeeded(); }
    private void resizeIfNeeded() {
        int width=Gdx.graphics.getWidth(),height=Gdx.graphics.getHeight();
        if (width<=0||height<=0) return;
        SafeBounds next=SafeBounds.of(width,height,Gdx.graphics.getSafeInsetLeft(),Gdx.graphics.getSafeInsetTop(),
                Gdx.graphics.getSafeInsetRight(),Gdx.graphics.getSafeInsetBottom());
        if (next.equals(safe)) return;
        safe=next; cancelGesture();
        // Fixed logical height; adapt to narrow or wide landscape without stretching cells.
        w=Math.max(960,Math.min(1760,720f*safe.width()/safe.height()));
        ui.setWorldSize(w,720); ui.update(safe.width(),safe.height(),true);
        ui.setScreenPosition(ui.getScreenX()+safe.x(),ui.getScreenY()+safe.y()); ui.apply(true);
        float sx=ui.getScreenWidth()/w,sy=ui.getScreenHeight()/720f;
        int left=ui.getScreenX()+Math.round(24*sx),bottom=ui.getScreenY()+Math.round(162*sy);
        int areaW=Math.max(1,Math.round((w-48)*sx)),areaH=Math.max(1,Math.round(444*sy));
        world.update(areaW,areaH,true);
        world.setScreenPosition(world.getScreenX()+left,world.getScreenY()+bottom); world.apply(true);
        dirty=true;
    }
    private Cell screenCell(int x,int y) {
        // One unproject; check exact viewport bounds before float rounding at the edge.
        int bottom=Gdx.graphics.getHeight()-1-y;
        if (x<world.getScreenX() || x>=world.getScreenX()+world.getScreenWidth()
                || bottom<world.getScreenY() || bottom>=world.getScreenY()+world.getScreenHeight()) return null;
        world.unproject(cursor.set(x,y));
        return BoardCoordinates.cellAt(cursor.x,cursor.y,board.grid());
    }
    private void cancelPointer() { pointer=-1; downCell=null; candidate=null; cancelled=false; }
    private void cancelGesture() {
        pressed.clear();multiGesture=false;cancelPointer();stage.cancelTouchFocus();
    }
    private final class BoardInput extends InputAdapter {
        @Override public boolean touchDown(int x,int y,int p,int button) {
            if (leaveConfirm||leaving||battle.phase()!=Phase.PREP) return false;
            if (pointer!=-1) { cancelled=true; candidate=null; return true; }
            Cell cell=screenCell(x,y);
            if (cell==null && selection.mode()==PlacementSelection.Mode.IDLE) return false;
            pointer=p;downCell=cell;candidate=cell;downX=x;downY=y;cancelled=false;return true;
        }
        @Override public boolean touchDragged(int x,int y,int p) {
            if (p!=pointer) return false;
            double limit=Math.max(6,world.getScreenWidth()/(double)board.grid().width()*.25);
            if (Math.hypot(x-downX,y-downY)>limit) { cancelled=true;candidate=null; }
            return true;
        }
        @Override public boolean touchUp(int x,int y,int p,int button) {
            if (p!=pointer) return false;
            Cell cell=screenCell(x,y);
            boolean commit=!cancelled && java.util.Objects.equals(downCell,cell)
                    && Math.hypot(x-downX,y-downY)<=Math.max(6,world.getScreenWidth()/(double)board.grid().width()*.25);
            cancelPointer();
            if (commit && !leaveConfirm && !leaving) handleCell(cell);
            return true;
        }
        @Override public boolean touchCancelled(int x,int y,int p,int button) {
            if (p!=pointer) return false; cancelPointer(); return true;
        }
        @Override public boolean mouseMoved(int x,int y) {
            if (pointer==-1 && !leaveConfirm && battle.phase()==Phase.PREP) candidate=screenCell(x,y);
            return false;
        }
    }
    private void handleCell(Cell cell) {
        PlacementSelection.Mode previous=selection.mode();
        var result=selection.tap(cell);
        feedback=result==PreparationBoard.Outcome.OK?switch(previous) {
            case SELECTED -> "Защитник размещён.";
            case MOVING -> "Пересажено бесплатно.";
            default -> selection.mode()==PlacementSelection.Mode.INSPECT?"Выбран защитник.":"Выбери карточку или защитника.";
        }:message(result);
        if(result==PreparationBoard.Outcome.OK&&board.at(cell)!=null){
            var unit=board.at(cell);
            feedback+=" "+effectText(unit.id());
        }
        dirty=true;
    }
    private String effectText(long id) {
        var links=synergies.resolve(board.snapshot().units()).values().stream().filter(l->l.slime().id()==id||l.flower().id()==id).toList();
        if(links.isEmpty())return "Нет эффекта.";
        return links.get(0).rule().effect().title()+(links.size()>1?" ("+links.size()+")":"")+".";
    }
    private Loadout currentRecipe(){return availableRecipes.get(recipe);}
    private void changeRecipe(int delta){
        cancelSelection();recipe=Math.floorMod(recipe+delta,availableRecipes.size());
        var rule=currentRecipe();feedback=rule.description();dirty=true;
    }
    private String previewText(Cell cell) {
        if(cell==null)return feedback;
        boolean moving=selection.mode()==PlacementSelection.Mode.MOVING;
        if(!moving&&selection.mode()!=PlacementSelection.Mode.SELECTED)return feedback;
        var type=selection.type();
        var guard=moving?board.canMove(selection.unitId(),cell):board.canPlace(type,cell);
        if(guard!=PreparationBoard.Outcome.OK)return message(guard);
        var links=synergies.preview(board.snapshot().units(),type,cell,moving?selection.unitId():-1);
        if(links.isEmpty())return "Нет эффекта в этой клетке.";
        var e=links.get(0).rule().effect();
        return e.title()+": "+e.description()+(links.size()>1?"  Целей: "+links.size():"");
    }
    private String message(PreparationBoard.Outcome result) {
        return switch(result) {
            case ROAD -> "На дороге нельзя строить.";
            case OCCUPIED -> "Клетка уже занята.";
            case NOT_ENOUGH_MANA -> "Не хватает маны.";
            case OUTSIDE -> "Клетка вне поля.";
            case BLOCKED -> "Здесь препятствие.";
            case LOCKED -> "Этот вид пока закрыт.";
            case NOT_PREP -> "Редактирование недоступно.";
            case MOVE_LOCKED -> "После первой волны только продажа и покупка.";
            case NOT_FOUND -> "Защитник не найден.";
            case OK -> "";
        };
    }
    private void select(DefenderType type) {
        cancelPointer();selection.select(type);
        feedback=board.mana()<type.cost()?"Не хватает маны. Нужно "+type.cost()+".":type.flower()?currentRecipe().description():"Выбрано: "+type.title()+"  Урон: "+formatDamage(battle.damage(type))+". Тапни клетку.";
        dirty=true;
    }
    private void cancelSelection() {
        cancelPointer();selection.cancel();feedback="Выбери карточку или защитника.";dirty=true;
    }
    private void back() {
        if (leaving) return;
        cancelPointer();
        if (leaveConfirm) {leaveConfirm=false;feedback="Продолжай игру.";dirty=true;return;}
        if(battle.phase()==Phase.RUNNING){battle.pause();dirty=true;return;}
        if(battle.phase()==Phase.VICTORY||battle.phase()==Phase.DEFEAT){if(lab||receipt!=null)exit();return;}
        if (selection.mode()!=PlacementSelection.Mode.IDLE) {cancelSelection();return;}
        if (!board.snapshot().firstWaveStarted() && board.snapshot().units().isEmpty()) {exit();return;}
        leaveConfirm=true;feedback=battle.canFinishEndless()?"Завершить с наградой или выйти без неё?":"Выйти? Текущий бой будет сброшен.";dirty=true;
    }
    private void exit() {
        if(!lab&&receipt==null){
            if(battle.phase()==Phase.VICTORY||battle.phase()==Phase.DEFEAT)return;
            try{profiles.abandon(run);}
            catch(ProfileService.SaveFailure e){leaveConfirm=true;feedback=e.getMessage();dirty=true;return;}
        }
        leaving=true;home.run();
    }
    private void settleResult(){
        if(lab||receipt!=null)return;
        try{receipt=profiles.finishRun(run,battle);saveError="";}
        catch(ProfileService.SaveFailure e){saveError=e.getMessage();}
        dirty=true;
    }
    private void retryBattle(){
        if(lab){reset();return;}
        if(receipt==null)return;
        try{run=switch(run.mode()){
            case CAMPAIGN->profiles.beginCampaign(level.id());
            case ENDLESS->profiles.beginEndless(level.id(),false);
            case CHALLENGE->profiles.beginChallenge(run.seed(),false);
        };reset();}
        catch(ProfileService.SaveFailure e){saveError=e.getMessage();dirty=true;}
    }
    private String rewardText(){
        if(receipt==null)return "";
        String value="Золото: +"+receipt.credited().gold()+"   Всего: "+profiles.snapshot().wallet().gold();
        if(receipt.overflow().gold()>0)value+="   Лимит: -"+receipt.overflow().gold();
        if(receipt.credited().biomass()>0)value+="   Биомасса: +"+receipt.credited().biomass();
        if(!receipt.newlyUnlocked().isEmpty())value+="   Открыто: "+receipt.newlyUnlocked().stream().sorted().map(DefenderType::title).collect(java.util.stream.Collectors.joining(" и "));
        return value;
    }

    private String formatDamage(double d){return String.format(java.util.Locale.ROOT,"%.2f",d).replace('.',',');}
    private Label label(String name,String text,float scale,float x,float y,float width,float height) {
        Label label=style.label(text,scale,false);
        label.setName(name);label.setAlignment(Align.center);
        if (name.equals("inspect") || name.equals("feedback")) label.setWrap(true);
        label.setBounds(x,y,width,height);
        stage.addActor(label);return label;
    }
    private void button(String name,String text,boolean primary,float x,float y,float width,float height,Runnable action) {
        TextButton button=style.button(text,primary); button.setName(name);button.getLabel().setFontScale(name.equals("flower")||name.equals("start")?.49f:.58f);
        button.setBounds(x,y,width,height);
        button.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event,float x,float y) {
                if (!dirty&&!leaving) {cancelPointer();action.run();}
            }
        });
        stage.addActor(button);
    }
    private void startWave() {
        if(battle.start()) {
            selection.cancel();cancelGesture();feedback="Волна началась.";dirty=true;
        } else {feedback="Сначала размести защитника.";dirty=true;}
    }
    private String effectSummary(BattleSimulation.Snapshot snap) {
        String[] labels={"Поджог","Цепь","Крит","Взрыв","Лечение","Жила"};
        var order=new Synergies.Effect[]{Synergies.Effect.IGNITE,Synergies.Effect.CHAIN,Synergies.Effect.CRITICAL,Synergies.Effect.EXPLOSION,Synergies.Effect.VAMPIRISM,Synergies.Effect.GOLD_VEIN};
        var text=new StringBuilder();
        for(int i=0;i<labels.length;i++){
            if(i>0)text.append("   ");
            text.append(labels[i]).append(" ").append(snap.effects().getOrDefault(order[i],0));
        }
        return text.toString();
    }
    private void updateLabels() {
        var snap=battle.snapshot();
        String value="Мана: "+board.mana()+"   Сердце: "+snap.heart();
        if(stats!=null&&!stats.getText().toString().equals(value))stats.setText(value);
        if(effectsLabel!=null){value=effectSummary(snap);if(!effectsLabel.getText().toString().equals(value))effectsLabel.setText(value);}
        if(remaining!=null) {
            value="Осталось врагов: "+snap.remaining()+"   Побеждено: "+snap.kills()+(lab?"   Жила: "+snap.pendingGold():"");
            if(!remaining.getText().toString().equals(value))remaining.setText(value);
        }
    }
    private void rebuild() {
        stage.clear();dirty=false;stats=null;remaining=null;feedbackLabel=null;effectsLabel=null;
        Phase phase=battle.phase(); var snap=battle.snapshot();
        button("back",battle.canFinishEndless()&&!leaveConfirm&&selection.mode()==PlacementSelection.Mode.IDLE?"Финиш":"Назад",false,16,612,150,96,this::back);
        int shown=phase==Phase.PREP?Math.min(snap.wave()+1,snap.waveCount()):snap.wave();
        String header=endless()?"Endless: волна "+shown:challenge()?"Код "+run.seed()+"  "+shown+"/3":(lab?"Тестовый сад   ":CampaignLevel.byId(level.id()).title+"   ")+shown+"/"+snap.waveCount();
        label("title",header,challenge()?.57f:.68f,174,660,w-444,48);
        stats=label("mana","",.58f,174,616,w-444,44);
        if(!leaveConfirm&&(phase==Phase.RUNNING||phase==Phase.PAUSED)) {
            button("speed","x"+speed,false,w-260,612,100,96,()->{speed=speed==1?2:1;dirty=true;});
            button("pause",phase==Phase.RUNNING?"Пауза":"Далее",true,w-152,612,136,96,()->{
                if(phase==Phase.RUNNING)battle.pause();else battle.resume();dirty=true;
            });
        } else if(availableRecipes.size()>1&&phase==Phase.PREP&&!leaveConfirm){
            button("previousRecipe","Пред.",false,w-260,612,116,96,()->changeRecipe(-1));
            button("nextRecipe","След.",false,w-136,612,120,96,()->changeRecipe(1));
        } else label("phase",phase==Phase.PREP?"Подготовка":"Результат",.52f,w-256,620,240,80);
        if (leaveConfirm) {
            label("feedback",feedback,.60f,20,111,w-40,48);
            if(battle.canFinishEndless()){
                float left=w/2-405;
                button("stay","Остаться",false,left,8,250,100,()->{leaveConfirm=false;feedback="Продолжай игру.";dirty=true;});
                int reward=EndlessWaves.award(battle.clearedWaves())+snap.pendingGold();
                button("finish-endless","Финиш +"+reward,true,left+260,8,290,100,()->{if(battle.finishEndless()){leaveConfirm=false;settleResult();dirty=true;}});
                button("exit","Без награды",false,left+560,8,250,100,this::exit);
            }else{
                button("stay","Остаться",true,w/2-254,8,248,100,()->{leaveConfirm=false;feedback="Продолжай игру.";dirty=true;});
                button("exit","Выйти",false,w/2+6,8,248,100,this::exit);
            }
        } else if(phase==Phase.VICTORY||phase==Phase.DEFEAT) {
            if(!lab&&receipt==null){
                label("feedback",saveError.isEmpty()?"Сохраняем результат...":saveError,.56f,20,111,w-40,48);
                button("retrySave","Повторить сохранение",true,w/2-240,8,480,100,this::settleResult);
            }else{
                String result=(phase==Phase.VICTORY?"Победа!":"Поражение")+"   Волны: "+snap.wave()+"/"+snap.waveCount()+"   Побеждено: "+snap.kills();
                if(endless())result=(phase==Phase.VICTORY?"Завершено":"Поражение")+"   Волн: "+battle.clearedWaves()+"   Рекорд: "+profiles.snapshot().meta().bestEndless().getOrDefault(level.id(),0);
                else if(challenge())result=(phase==Phase.VICTORY?"Победа!":"Поражение")+"   Код: "+run.seed()+"   Рекорд: "+profiles.snapshot().meta().challengeBest().getOrDefault(ChallengeGenerator.key(run.seed()),0)+" HP";
                if(lab)result+="   Бонус: "+snap.rewardGold()+" (тест)\n"+effectSummary(snap);
                else result+="\n"+(saveError.isEmpty()?rewardText():saveError);
                label("feedback",result,.46f,20,111,w-40,48);
                button("retry",challenge()?"Тот же код":"Повторить",true,w/2-254,8,248,100,this::retryBattle);
                button("exit","В меню",false,w/2+6,8,248,100,this::exit);
            }
        } else if(phase==Phase.PAUSED) {
            label("feedback","Бой на паузе",.65f,20,111,w-40,48);
            button("resume","Продолжить",true,w/2-254,8,248,100,()->{battle.resume();dirty=true;});
            button("leave","Выйти",false,w/2+6,8,248,100,this::back);
        } else if(phase==Phase.RUNNING) {
            if(lab)effectsLabel=label("feedback","",.48f,20,111,w-40,48);
            else label("feedback","Во время волны расстановка закрыта",.53f,20,111,w-40,48);
            remaining=label("remaining","",.68f,20,8,w-40,100);
        } else {
            feedbackLabel=label("feedback",feedback,.55f,20,111,w-40,48);
            switch(selection.mode()) {
                case INSPECT -> {
                    var unit=board.byId(selection.unitId());
                    if(unit==null) {cancelSelection();return;}
                    float left=w/2-426;
                    label("inspect",unit.type().title()+(unit.type().flower()?"":"\nУрон: "+formatDamage(battle.damage(unit.type()))),.50f,left,8,214,100);
                    if(!board.snapshot().firstWaveStarted()) {
                        button("move","Пересадить",true,left+222,8,222,100,()->{
                            if(selection.moveSelected()){feedback="Выбери новую клетку.";dirty=true;}
                        });
                    } else label("locked","Пересадка\nзакрыта",.51f,left+222,8,222,100);
                    button("remove","Продать +"+board.refund(unit.id()),false,left+452,8,222,100,()->{
                        int refund=board.refund(unit.id());var result=selection.removeSelected();
                        feedback=result==PreparationBoard.Outcome.OK?"Возвращено маны: "+refund:message(result);dirty=true;
                    });
                    button("cancel","Отмена",false,left+682,8,170,100,this::cancelSelection);
                }
                case MOVING -> {
                    label("moving","Пересадка бесплатна до первой волны",.60f,24,8,w-260,100);
                    button("cancel","Отмена",true,w-226,8,210,100,this::cancelSelection);
                }
                default -> {
                    float left=w/2-448;
                    var rule=currentRecipe();
                    button("fire",rule.slime().title()+" "+rule.slime().cost(),selection.type()==rule.slime(),left,8,192,100,()->select(rule.slime()));
                    button("flower",rule.flower().title()+" "+rule.flower().cost(),selection.type()==rule.flower(),left+200,8,306,100,()->select(rule.flower()));
                    if (selection.mode()==PlacementSelection.Mode.SELECTED)
                        button("cancel","Отмена",false,left+514,8,150,100,this::cancelSelection);
                    else {
                        var types=battle.nextWaveTypes();
                        String names=types.stream().map(t->switch(t){case ORDINARY->"Обыч.";case FAST->"Быстр.";case HEAVY->"Тяж.";case SPECIALIST->"Особ.";}).collect(java.util.stream.Collectors.joining(", "));
                        Label next=label("next",lab?"Пара "+(recipe+1)+"/"+availableRecipes.size()+"\n"+rule.rule().effect().title():(availableRecipes.size()>1?"Пара "+(recipe+1)+"/"+availableRecipes.size()+"\n":"")+"Врагов: "+battle.nextWaveSize()+"\n"+names,lab?.42f:.38f,left+514,8,150,100);
                        next.setWrap(true);
                    }
                    button("start","Начать волну",true,left+672,8,224,100,this::startWave);
                }
            }
        }
        updateLabels();
    }
    @Override public void render(float delta) {
        resizeIfNeeded();
        Phase previous=battle.phase();
        if(!leaveConfirm)battle.advance(delta,speed);
        if(previous!=battle.phase()) {
            dirty=true;cancelGesture();
            if(battle.phase()==Phase.PREP)feedback=battle.canFinishEndless()?"Волна пройдена. +35 маны. Финиш или следующая волна.":"Волна пройдена. +35 маны. Пересадка закрыта.";
            if(battle.phase()==Phase.VICTORY||battle.phase()==Phase.DEFEAT)settleResult();
        }
        if(dirty) rebuild();
        updateLabels();
        ScreenUtils.clear(MenuStyle.BACKGROUND);
        Cell preview=candidate;
        if (preview==null && selection.mode()==PlacementSelection.Mode.INSPECT) {
            var unit=board.byId(selection.unitId()); if(unit!=null) preview=unit.cell();
        }
        if(feedbackLabel!=null){
            String value=previewText(preview);
            if(!feedbackLabel.getText().toString().equals(value))feedbackLabel.setText(value);
        }
        renderer.draw(world,board,selection,preview,battle.snapshot(),synergies);
        ui.apply();stage.act(Math.min(delta,1f/15f));stage.draw();
    }
    @Override public void dispose() { renderer.dispose();stage.dispose(); }
}
