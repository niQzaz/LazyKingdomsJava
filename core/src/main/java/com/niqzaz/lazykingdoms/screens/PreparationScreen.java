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
    private static final DefenderType[] SLIMES={DefenderType.FIRE_SLIME,DefenderType.WATER_SLIME,DefenderType.ELECTRIC_SLIME,DefenderType.NATURE_SLIME,DefenderType.DARK_SLIME,DefenderType.LIGHT_SLIME};
    private static final DefenderType[] FLOWERS={DefenderType.NATURE_FLOWER,DefenderType.ELECTRIC_FLOWER,DefenderType.LIGHT_FLOWER,DefenderType.WATER_FLOWER,DefenderType.FIRE_FLOWER,DefenderType.DARK_FLOWER};
    private boolean flowerTab,wide;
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
                    multiGesture=true;cancelPointer();selection.clearTarget();dirty=true;stage.cancelTouchFocus();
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
        board=new PreparationBoard(level.grid(),level.startingMana()+(!lab&&run.consumableUsed()?DevelopmentRules.ELIXIR_MANA:0),unlocked);
        selection=new PlacementSelection(board);
        battle=new BattleSimulation(board,level.heartHP(),waves,synergies,lab?42L:run.seed(),lab?java.util.Map.of():profiles.snapshot().progress().slimeLevels());
        receipt=null;saveError="";
        flowerTab=false;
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
    @Override public void pause() { cancelGesture(); selection.cancel(); dirty=true; if(battle.phase()==Phase.RUNNING){battle.pause();dirty=true;} }
    @Override public void resume() { safe=null; resizeIfNeeded(); }
    @Override public void resize(int width,int height) { resizeIfNeeded(); }
    private void resizeIfNeeded() {
        int width=Gdx.graphics.getWidth(),height=Gdx.graphics.getHeight();
        if (width<=0||height<=0) return;
        SafeBounds next=SafeBounds.of(width,height,Gdx.graphics.getSafeInsetLeft(),Gdx.graphics.getSafeInsetTop(),
                Gdx.graphics.getSafeInsetRight(),Gdx.graphics.getSafeInsetBottom());
        if (next.equals(safe)) return;
        safe=next; cancelGesture(); selection.cancel();
        // Fixed logical height; adapt to narrow or wide landscape without stretching cells.
        w=Math.max(960,Math.min(1760,720f*safe.width()/safe.height()));
        wide=w>=1279 && safe.width()/Math.max(1f,Gdx.graphics.getDensity())>=640;
        ui.setWorldSize(w,720); ui.update(safe.width(),safe.height(),true);
        ui.setScreenPosition(ui.getScreenX()+safe.x(),ui.getScreenY()+safe.y()); ui.apply(true);
        float sx=ui.getScreenWidth()/w,sy=ui.getScreenHeight()/720f;
        float margin=wide?230:24, floor=wide?164:204;
        int left=ui.getScreenX()+Math.round(margin*sx),bottom=ui.getScreenY()+Math.round(floor*sy);
        int areaW=Math.max(1,Math.round((w-2*margin)*sx)),areaH=Math.max(1,Math.round((606-floor)*sy));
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
            if (leaveConfirm||leaving||(battle.phase()!=Phase.PREP&&battle.phase()!=Phase.RUNNING)) return false;
            if (pointer!=-1) { cancelled=true; candidate=null; return true; }
            Cell cell=screenCell(x,y);
            if (cell==null) return false;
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
        var previous=selection.mode();
        var result=selection.tap(cell);
        if(result!=PreparationBoard.Outcome.OK)feedback=message(result);
        else if(previous==PlacementSelection.Mode.SELECTED||previous==PlacementSelection.Mode.MOVING)feedback=previewText(selection.target());
        else if(selection.mode()==PlacementSelection.Mode.INSPECT){
            var unit=board.byId(selection.unitId());
            feedback=unit.type().title()+(unit.type().flower()?"":" ур. "+unit.battleLevel())+"  "+effectText(unit.id());
        }else feedback="Выбери карточку или защитника.";
        dirty=true;
    }
    private void confirmPlacement(){
        var cell=selection.target();
        var quote=selection.quote();
        boolean moving=selection.mode()==PlacementSelection.Mode.MOVING;
        var result=selection.confirm();
        if(result==PreparationBoard.Outcome.OK){
            var placed=board.at(cell);
            if(moving)feedback="Пересажено бесплатно."+(placed!=null?" Ур. "+placed.battleLevel()+".":"");
            else if(quote!=null&&quote.merge())feedback="Улучшено: "+quote.type().title()+" до ур. "+quote.toLevel()+", урон "+formatDamage(battle.damage(quote.type(),quote.toLevel()))+".";
            else feedback="Защитник размещён.";
            if(placed!=null)feedback+=" "+effectText(placed.id());
        }else feedback=result==PreparationBoard.Outcome.NOT_FOUND?"Прогноз устарел. Выбери клетку снова.":message(result);
        dirty=true;
    }
    private String effectText(long id) {
        var links=synergies.resolve(board.snapshot().units()).values().stream().filter(l->l.slime().id()==id||l.flower().id()==id).toList();
        if(links.isEmpty())return "Нет эффекта.";
        return links.get(0).rule().effect().title()+(links.size()>1?" ("+links.size()+")":"")+".";
    }
    private String previewText(Cell cell) {
        if(cell==null)return feedback;
        boolean moving=selection.mode()==PlacementSelection.Mode.MOVING;
        if(!moving&&selection.mode()!=PlacementSelection.Mode.SELECTED)return feedback;
        if(moving){
            var guard=board.canMove(selection.unitId(),cell);
            if(guard!=PreparationBoard.Outcome.OK)return message(guard);
            var unit=board.byId(selection.unitId());
            var changes=synergies.changes(board.snapshot().units(),selection.type(),cell,selection.unitId());
            return "Пересадка бесплатно"+(unit!=null?" · ур. "+unit.battleLevel():"")+"  |  "+changesText(changes);
        }
        var type=selection.type();
        var quote=board.quote(type,cell);
        if(quote.outcome()==PreparationBoard.Outcome.NOT_ENOUGH_MANA)return message(quote.outcome())+" Нужно "+type.cost()+".";
        if(quote.outcome()!=PreparationBoard.Outcome.OK)return message(quote.outcome());
        var changes=synergies.changes(board.snapshot().units(),type,cell,-1);
        String price,stats;
        if(quote.merge()){
            price=type.title()+" ур. "+quote.fromLevel()+" > "+quote.toLevel()+"  |  "+quote.price()+" маны (остаток "+quote.manaAfter()+")";
            stats="Урон: "+formatDamage(battle.damage(type,quote.fromLevel()))+" > "+formatDamage(battle.damage(type,quote.toLevel()));
        }else{
            price=type.title()+" ур. 1  |  "+quote.price()+" маны (остаток "+quote.manaAfter()+")";
            stats=type.flower()?"Цветок":"Урон: "+formatDamage(battle.damage(type,1));
        }
        return price+"  |  "+stats+"  |  "+changesText(changes);
    }
    private String changesText(java.util.List<Synergies.Change> changes) {
        if(changes.isEmpty())return "Связи без изменений";
        return changes.stream().map(c->c.slime().type().title()+" "+(c.slime().cell().col()+1)+","+(c.slime().cell().row()+1)+": "+
                (c.before()==null?"нет":c.before().rule().effect().title())+" > "+
                (c.after()==null?"нет":c.after().rule().effect().title())).collect(java.util.stream.Collectors.joining("  |  "));
    }
    private String message(PreparationBoard.Outcome result) {
        return switch(result) {
            case ROAD -> "На дороге нельзя строить.";
            case OCCUPIED -> "Клетка уже занята.";
            case DIFFERENT_TYPE -> "Здесь другой защитник: слияние невозможно.";
            case MAX_LEVEL -> "Достигнут максимальный уровень 3.";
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
        cancelPointer();if(!board.unlocked(type)) {feedback="Этот вид пока закрыт.";dirty=true;return;} flowerTab=type.flower();selection.select(type);
        feedback=board.mana()<type.cost()?"Не хватает маны. Нужно "+type.cost()+".":type.flower()?"Выбрано: "+type.title()+". Тапни свободную клетку.":
                "Выбрано: "+type.title()+" (ур. 1), урон "+formatDamage(battle.damage(type,1))+". Тапни клетку или такого же слизня для улучшения.";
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
    private void cards(DefenderType[] types,float x,float y,float width,boolean panels){
        if(panels)label(types[0].flower()?"flowers-title":"slimes-title",types[0].flower()?"Цветы":"Слаймы",.53f,x,548,width,48);
        int columns=panels?2:6;
        float cardW=(width-6*(columns-1))/columns,cardH=panels?104:130;
        for(int i=0;i<types.length;i++){
            var type=types[i];
            String title=type.flower()?switch(type){
                case NATURE_FLOWER->"Природа";case ELECTRIC_FLOWER->"Молния";case LIGHT_FLOWER->"Свет";
                case WATER_FLOWER->"Вода";case FIRE_FLOWER->"Огонь";case DARK_FLOWER->"Тьма";default->type.title();
            }:type.title();
            boolean unlocked=board.unlocked(type);
            String price=unlocked?(board.mana()<type.cost()?"- ":"")+type.cost():"Закрыт";
            float cx=x+(i%columns)*(cardW+6),cy=panels?y+(2-i/columns)*(cardH+6):y;
            button(type.id(),title+"\n"+price,selection.type()==type,cx,cy,cardW,cardH,()->select(type));
            var card=(TextButton)stage.getRoot().findActor(type.id());
            var caption=card.getLabel();caption.setFontScale(panels?.36f:.42f);
            var icon=style.defenderIcon(type);icon.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
            card.clearChildren();card.pad(4);card.add(icon).size(panels?34:42).row();card.add(caption).expandX().fillX();
            if(!unlocked){card.setColor(.75f,.75f,.75f,1);icon.setColor(.65f,.65f,.65f,1);}
        }
    }
    private void startWave() {
        if(selection.target()!=null){feedback="Подтверди или отмени размещение.";dirty=true;return;}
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
        } else if(phase==Phase.PREP&&!leaveConfirm){
            button("start","Начать волну",true,w-240,612,224,96,this::startWave);
        } else label("phase","Результат",.52f,w-256,620,240,80);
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
            if(selection.mode()==PlacementSelection.Mode.INSPECT){var unit=board.byId(selection.unitId());label("feedback",unit.type().title()+(unit.type().flower()?"":" ур. "+unit.battleLevel())+"  "+effectText(unit.id()),.50f,20,111,w-40,48);}
            else if(lab)effectsLabel=label("feedback","",.48f,20,111,w-40,48);
            else label("feedback","Во время волны расстановка закрыта",.53f,20,111,w-40,48);
            remaining=label("remaining","",.68f,20,8,w-40,100);
        } else {
            feedbackLabel=label("feedback",feedback,.49f,20,wide?110:144,w-40,wide?48:56);
            if(wide) { cards(SLIMES,12,206,208,true);cards(FLOWERS,w-220,206,208,true); }
            switch(selection.mode()) {
                case INSPECT -> {
                    var unit=board.byId(selection.unitId());
                    if(unit==null) {cancelSelection();return;}
                    float left=w/2-426;
                    String inspect=unit.type().flower()?unit.type().title()
                            :unit.type().title()+" · ур. "+unit.battleLevel()+(unit.battleLevel()>=DevelopmentRules.MAX_BATTLE_LEVEL?" макс.":"")
                            +"\nУрон: "+formatDamage(battle.damage(unit.type(),unit.battleLevel()));
                    label("inspect",inspect,.50f,left,8,214,100);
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
                case MOVING, SELECTED -> {
                    boolean moving=selection.mode()==PlacementSelection.Mode.MOVING;
                    var quote=selection.quote();
                    String caption, action;
                    if(moving){
                        var movingUnit=board.byId(selection.unitId());
                        caption=selection.type().title()+(movingUnit!=null?" ур. "+movingUnit.battleLevel():"")+"  |  Пересадка";
                        action="Пересадить";
                    }else if(selection.target()!=null&&quote!=null&&quote.merge()){
                        caption=quote.type().title()+" ур. "+quote.fromLevel()+" > "+quote.toLevel()+"  |  "+quote.price()+" маны";
                        action="Улучшить "+quote.price();
                    }else{
                        caption=selection.type().title()+"  |  "+selection.type().cost()+" маны";
                        action="Посадить "+selection.type().cost();
                    }
                    label("selected",caption,.56f,16,8,w-470,100);
                    button("cancel","Отмена",false,w-440,8,200,100,this::cancelSelection);
                    if(selection.target()!=null)
                        button("confirm",action,true,w-232,8,216,100,this::confirmPlacement);
                    else label("target-hint","Выбери клетку",.52f,w-232,8,216,100);
                }
                default -> {
                    if(!wide){
                        button("slimes-tab","Слаймы",!flowerTab,12,84,172,54,()->{flowerTab=false;dirty=true;});
                        button("flowers-tab","Цветы",flowerTab,12,18,172,54,()->{flowerTab=true;dirty=true;});
                        cards(flowerTab?FLOWERS:SLIMES,194,8,w-206,false);
                    } else {
                        String names=battle.nextWaveTypes().stream().map(t->switch(t){case ORDINARY->"Обычные";case FAST->"Быстрые";case HEAVY->"Тяжёлые";case SPECIALIST->"Особые";}).collect(java.util.stream.Collectors.joining(", "));
                        label("next","Следующая волна: "+battle.nextWaveSize()+" врагов  |  "+names,.54f,20,8,w-40,96);
                    }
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
            dirty=true;cancelGesture();selection.cancel();
            if(battle.phase()==Phase.PREP)feedback=battle.canFinishEndless()?"Волна пройдена. +35 маны. Финиш или следующая волна.":"Волна пройдена. +35 маны. Пересадка закрыта.";
            if(battle.phase()==Phase.VICTORY||battle.phase()==Phase.DEFEAT)settleResult();
        }
        if(dirty) rebuild();
        updateLabels();
        ScreenUtils.clear(MenuStyle.BACKGROUND);
        Cell preview=selection.target()!=null?selection.target():candidate;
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

