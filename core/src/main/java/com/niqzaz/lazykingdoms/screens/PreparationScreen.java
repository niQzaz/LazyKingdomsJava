package com.niqzaz.lazykingdoms.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.niqzaz.lazykingdoms.battle.PlacementGesture;
import com.niqzaz.lazykingdoms.battle.BattleLoadout;
import com.niqzaz.lazykingdoms.battle.PlacementSelection;
import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.profile.Profile;
import com.niqzaz.lazykingdoms.profile.ProfileService;
import com.niqzaz.lazykingdoms.content.SynergyCatalog;
import com.niqzaz.lazykingdoms.content.EnemyType;
import com.niqzaz.lazykingdoms.content.WaveSource;
import com.niqzaz.lazykingdoms.content.RoyalOrder;
import com.niqzaz.lazykingdoms.content.EndlessWaves;
import com.niqzaz.lazykingdoms.content.ChallengeGenerator;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.battle.FirstBattle;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.LevelLayout;
import com.niqzaz.lazykingdoms.content.CampaignLevel;
import com.niqzaz.lazykingdoms.content.PilotMap;
import com.niqzaz.lazykingdoms.content.DevelopmentRules;
import com.niqzaz.lazykingdoms.content.Recipe;
import com.niqzaz.lazykingdoms.content.Oak;
import com.niqzaz.lazykingdoms.content.Era;
import com.niqzaz.lazykingdoms.content.RosterPages;
import com.niqzaz.lazykingdoms.presentation.BoardRenderer;
import com.niqzaz.lazykingdoms.ui.BattleLayout;
import com.niqzaz.lazykingdoms.ui.DesignTokens;
import com.niqzaz.lazykingdoms.ui.MenuStyle;
import com.niqzaz.lazykingdoms.ui.GardenAudio.Cue;
import com.niqzaz.lazykingdoms.ui.Motion;
import com.niqzaz.lazykingdoms.ui.SafeBounds;
import com.niqzaz.lazykingdoms.world.BoardCoordinates;
import com.niqzaz.lazykingdoms.world.Cell;
import java.util.Set;
import java.util.HashSet;

/** LK-07A.3a: two-tap instant placement, hold-to-preview forecast, fixed-tick combat view. */
public final class PreparationScreen extends ScreenAdapter {
    private final MenuStyle style;
    private final Runnable home,nextMap;
    private final LevelLayout level;
    private PreparationBoard board;
    private PlacementSelection selection;
    private BattleSimulation battle;
    private int scenery;
    private long soundedHit;
    private boolean bossPresent;
    private final WaveSource waves;
    private final boolean fallback;
    private final Synergies synergies;
    private final boolean lab;
    private final ProfileService profiles;
    private Profile.Run run;
    private final BattleLoadout loadout;
    private Profile.Receipt receipt;
    private String saveError="";
    private static final DefenderType[] FLOWERS={DefenderType.NATURE_FLOWER,DefenderType.ELECTRIC_FLOWER,DefenderType.LIGHT_FLOWER,DefenderType.WATER_FLOWER,DefenderType.FIRE_FLOWER,DefenderType.DARK_FLOWER};
    private boolean flowerTab,wide;
    private int labPage;
    private DefenderType[] slimeCards(){
        if(lab)return RosterPages.slimes(labPage).toArray(DefenderType[]::new);
        return java.util.Arrays.stream(DefenderType.values()).filter(t->!t.flower()&&board.unlocked(t)).toArray(DefenderType[]::new);
    }
    private Label feedbackLabel,effectsLabel;
    private String lastFitted;
    private int speed=1;
    private Label stats, remaining;
    private Image closedIcon,openIcon;
    private final FitViewport ui=new FitViewport(1280,720);
    private final FitViewport world;
    private final Stage stage=new Stage(ui);
    private final BoardRenderer renderer;
    private final InputMultiplexer input;
    private final Vector2 cursor=new Vector2();
    private SafeBounds safe;
    private Cell flashCell;
    private long flashUntilMs;
    private boolean dirty=true,leaveConfirm,leaving,flashValid,slow;
    private PlacementGesture gesture;
    private final Set<Integer> pressed=new HashSet<>();
    private boolean multiGesture;
    private String feedback="Выбери защитника, затем свободную клетку.";
    private float w=1280;
    private Synergies.RevisionCache auraCache;
    private String previewKey="",previewCache="";

    public PreparationScreen(MenuStyle style,Runnable home,Runnable nextMap,LevelLayout level,ProfileService profiles,Profile.Run run,WaveSource waves,boolean fallback,BattleLoadout loadout) {
        this.style=style; this.home=home; this.nextMap=nextMap; this.level=level;lab=run==null;this.profiles=profiles;this.run=run;this.loadout=lab?null:java.util.Objects.requireNonNull(loadout);
        // LK-ART-01.2: approved manner-B artwork; -Dlk.legacyRender=true keeps the procedural look for comparison.
        renderer=new BoardRenderer(style.registry(),!Boolean.getBoolean("lk.legacyRender"),style.font(),style.story);
        if(!lab&&run.mode()!=Profile.Mode.CHALLENGE&&run.mode()!=Profile.Mode.ORDER){
            var region=CampaignLevel.byId(level.id());
            scenery=region.crystal()?2:region.forest()?1:0;
            renderer.forest(region.forest());renderer.crystal(region.crystal());
        }
        synergies=SynergyCatalog.parse(Gdx.files.internal("content/synergies-v2.json").readString("UTF-8"));
        this.waves=waves;this.fallback=fallback;
        reset();
        world=new FitViewport(level.grid().width(),level.grid().height());
        input=new InputMultiplexer(new InputAdapter() {
            @Override public boolean touchDown(int x,int y,int p,int button) {
                pressed.add(p);
                if (pressed.size()>1&&!multiGesture) {
                    multiGesture=true;
                    // Cancel the active gesture once; swallow every pointer until all fingers lift.
                    cancelPointer();selection.cancel();clearFlash();
                    feedback="Жест отменён: несколько касаний.";dirty=true;stage.cancelTouchFocus();
                }
                return multiGesture;
            }
            @Override public boolean touchUp(int x,int y,int p,int button) {
                pressed.remove(p);
                boolean blocked=multiGesture;
                if (multiGesture&&pressed.isEmpty())multiGesture=false;
                return blocked;
            }
            @Override public boolean touchCancelled(int x,int y,int p,int button) {
                pressed.remove(p);
                boolean blocked=multiGesture;
                if (multiGesture&&pressed.isEmpty())multiGesture=false;
                return blocked;
            }
            @Override public boolean keyDown(int key) {
                if (key==Input.Keys.BACK || key==Input.Keys.ESCAPE) { back(); return true; }
                return false;
            }
        },stage,new BoardInput());
    }
    private boolean teaching;
    private boolean firstLesson(){
        return !lab&&run.mode()==Profile.Mode.CAMPAIGN&&com.niqzaz.lazykingdoms.profile.Garden.teach(profiles.snapshot());
    }
    private Era era(){return !lab&&run.mode()==Profile.Mode.CAMPAIGN?Era.of(run.epoch()):Era.SPRING;}
    private PilotMap pilot(){return lab?PilotMap.find(level.id()):null;}
    private boolean bossTest(){return lab&&level.id().equals("boss_garden");}
    private String labTitle(){return pilot()!=null?pilot().title:bossTest()?"Корень-исполин":level.grid().routeCount()>1?"Развилка":"Тестовый сад";}
    private boolean endless(){return !lab&&run.mode()==Profile.Mode.ENDLESS;}
    private boolean challenge(){return !lab&&run.mode()==Profile.Mode.CHALLENGE;}
    private void reset() {
        Set<DefenderType> unlocked=pilot()!=null?PilotMap.ROSTER:lab?Set.of(DefenderType.values()):loadout.types();
        // The reward-free test garden exposes all forms without boosting base damage.
        var formRanks=new java.util.EnumMap<DefenderType,Integer>(DefenderType.class);
        if(lab){
            if(pilot()==null)for(var type:unlocked)if(!type.flower())formRanks.put(type,DevelopmentRules.MAX_RANK);
        }else formRanks.putAll(profiles.snapshot().progress().slimeLevels());
        var profile=lab?null:profiles.snapshot();
        boolean fixed=lab||waves instanceof RoyalOrder.Mission;
        var power=waves instanceof RoyalOrder.Mission?RoyalOrder.power(formRanks):formRanks;
        renderer.season(era().ordinal());
        renderer.auraStrength(fixed?1:Oak.aura(profile));
        board=new PreparationBoard(level.grid(),level.startingMana()+(fixed?0:Oak.mana(profile))+(!lab&&run.elixir()==Recipe.ABUNDANCE?DevelopmentRules.ELIXIR_MANA:0),unlocked,formRanks);
        auraCache=new Synergies.RevisionCache(synergies);
        previewKey="";previewCache="";
        selection=new PlacementSelection(board);
        gesture=new PlacementGesture(board,selection);
        soundedHit=0;bossPresent=false;
        battle=new BattleSimulation(board,level.heartHP()+(fixed?0:Oak.heart(profile)),waves,synergies,lab?PilotMap.SEED:run.seed(),lab?java.util.Map.of():power,false,lab?null:run.elixir(),
                fixed?1:Oak.damage(profile),fixed?1:Oak.aura(profile),era());
        receipt=null;saveError="";
        teaching=firstLesson();
        flowerTab=false;labPage=0;
        speed=1;slow=false;leaveConfirm=false;dirty=true;
        feedback=lab?pilot()!=null?pilot().hint:bossTest()?"Щит 4 с, открыт 4 с. Прорыв: -8 HP. Наград нет.":level.grid().routeCount()>1?"Развилка. Защити общее сердце. Наград нет.":"Тестовый сад. Все пары доступны, наград нет.":run.consumableUsed()?"Эликсир "+run.elixir().title+" / "+run.elixir().effect:teaching?FirstBattle.suggest(board,auraCache.resolve(board)).text():"Выбери защитника, затем свободную клетку.";
        if(battle.order()!=null)feedback=battle.order().hint();
        if(!lab&&run.mode()==Profile.Mode.CAMPAIGN&&era()==Era.SPRING
                &&CampaignLevel.byId(level.id()).number()>=4&&!run.consumableUsed())
            feedback=switch(CampaignLevel.byId(level.id())){
                case GROVE_DEPTHS -> "Быстрые бегут стаей. Цепная молния заденет соседей.";
                case THREE_BROOKS -> "Элита идёт по одному через вход 1. Сосредоточьте огонь.";
                case MIST_GLADE -> "Сначала стая из входа 1. Позже понадобятся обе дороги.";
                case ECHO_GARDENS -> "Сначала элита из входа 1, затем группы с двух сторон.";
                case MOON_TERRACES -> "У элиты первой волны на 10% больше здоровья. Вход 1.";
                default -> "Часть маны придёт после первых двух волн. Усиливайте сад между волнами.";
            };
        if(fallback)feedback="Резервная карта. "+feedback;
        if(renderer!=null)renderer.clearTransientVisuals();
        cancelGesture();clearFlash();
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
    @Override public void pause() { cancelGesture(); selection.cancel(); clearFlash(); dirty=true; if(battle.phase()==Phase.RUNNING){battle.pause();dirty=true;} }
    @Override public void resume() { safe=null; resizeIfNeeded(); }
    @Override public void resize(int width,int height) { resizeIfNeeded(); }
    private void resizeIfNeeded() {
        int width=Gdx.graphics.getWidth(),height=Gdx.graphics.getHeight();
        if (width<=0||height<=0) return;
        SafeBounds next=SafeBounds.of(width,height,Gdx.graphics.getSafeInsetLeft(),Gdx.graphics.getSafeInsetTop(),
                Gdx.graphics.getSafeInsetRight(),Gdx.graphics.getSafeInsetBottom());
        if (next.equals(safe)) return;
        safe=next; cancelGesture(); selection.cancel(); clearFlash();
        // Fixed logical height; adapt to narrow or wide landscape without stretching cells.
        var layout=BattleLayout.of(safe.width(),safe.height(),Gdx.graphics.getDensity());
        w=layout.width();wide=layout.wide();
        ui.setWorldSize(w,BattleLayout.HEIGHT); ui.update(safe.width(),safe.height(),true);
        ui.setScreenPosition(ui.getScreenX()+safe.x(),ui.getScreenY()+safe.y()); ui.apply(true);
        float sx=ui.getScreenWidth()/w,sy=ui.getScreenHeight()/BattleLayout.HEIGHT;
        float margin=layout.sideMargin(), floor=layout.boardFloor();
        int left=ui.getScreenX()+Math.round(margin*sx),bottom=ui.getScreenY()+Math.round(floor*sy);
        int areaW=Math.max(1,Math.round((w-2*margin)*sx)),areaH=Math.max(1,Math.round((layout.boardTop()-floor)*sy));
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
    private void cancelPointer() { if(gesture!=null)gesture.cancel(); }
    private void cancelGesture() {
        pressed.clear();multiGesture=false;cancelPointer();selection.clearPreview();stage.cancelTouchFocus();
    }
    private void clearFlash(){flashCell=null;flashValid=false;flashUntilMs=0;}
    private void showFlash(Cell cell,boolean valid){
        flashCell=cell;flashValid=valid;flashUntilMs=System.currentTimeMillis()+Motion.feedbackMillis();
    }
    private double swipeLimit(){return Math.max(6,world.getScreenWidth()/(double)board.grid().width()*.25);}
    private final class BoardInput extends InputAdapter {
        @Override public boolean touchDown(int x,int y,int p,int button) {
            if (leaveConfirm||leaving||(battle.phase()!=Phase.PREP&&battle.phase()!=Phase.RUNNING)) return false;
            if (gesture.active()) { cancelPointer(); selection.clearPreview(); return true; }
            Cell cell=screenCell(x,y);
            if (cell==null) return false;
            // A purchase or move is never started on touchDown; only a release may commit.
            return gesture.down(p,cell,x,y,System.currentTimeMillis(),(int)Math.ceil(swipeLimit()));
        }
        @Override public boolean touchDragged(int x,int y,int p) {
            if (p!=gesture.pointer()) return false;
            handleGestureEvent(gesture.drag(p,x,y,screenCell(x,y)));
            return true;
        }
        @Override public boolean touchUp(int x,int y,int p,int button) {
            if (p!=gesture.pointer()) return false;
            if(leaveConfirm||leaving){cancelPointer();selection.clearPreview();return true;}
            handleRelease(gesture.up(p,screenCell(x,y),x,y,System.currentTimeMillis()));
            return true;
        }
        @Override public boolean touchCancelled(int x,int y,int p,int button) {
            if (p!=gesture.pointer()) return false;
            handleGestureEvent(gesture.touchCancelled(p));
            selection.clearPreview();return true;
        }
        @Override public boolean mouseMoved(int x,int y) {
            if (!gesture.active() && !leaveConfirm && battle.phase()==Phase.PREP) gesture.hover(screenCell(x,y));
            return false;
        }
    }
    /** Reacts to a non-committing gesture transition without touching the authoritative board. */
    private void handleGestureEvent(PlacementGesture.Event event){
        switch(event){
            case DRAG_STARTED -> {clearFlash();dirty=true;feedback="Совмести двух одинаковых слаймов одной формы.";}
            case DRAG_CANCELLED -> {clearFlash();dirty=true;feedback="Слияние отменено.";}
            default -> {}
        }
    }
    /** Shows the hold forecast once the configured threshold has elapsed without cancelling. */
    private void updateHold(){
        var event=gesture.updateHold(System.currentTimeMillis(),screenCell(gesture.lastX(),gesture.lastY()));
        handleGestureEvent(event);
    }
    /** Maps the single releasing commit/cancel gesture result to UI feedback. */
    private void handleRelease(PlacementGesture.Release release){
        switch(release.event()){
            case TAP -> handleCell(release.cell());
            case HOLD_COMMIT -> {
                var cell=release.cell();
                var result=release.outcome();
                if(result==PreparationBoard.Outcome.OK){
                    showFlash(cell,true);
                    afterPlacement(cell,release.moving(),release.quote());
                }else{
                    if(cell!=null)showFlash(cell,false);
                    feedback=result==PreparationBoard.Outcome.NOT_FOUND?"Прогноз устарел. Повтори действие.":message(result);
                    dirty=true;
                }
            }
            case DRAG_COMMIT -> {
                showFlash(release.cell(),true);
                afterPlacement(release.cell(),true,null);
            }
            case DRAG_REJECTED -> {
                if(release.cell()!=null)showFlash(release.cell(),false);
                feedback=release.outcome()==PreparationBoard.Outcome.NOT_FOUND?"Прогноз устарел. Повтори действие.":message(release.outcome());
                dirty=true;
            }
            case DRAG_CANCELLED -> {feedback="Слияние отменено.";dirty=true;}
            default -> {}
        }
    }
    private void handleCell(Cell cell) {
        var previous=selection.mode();
        boolean moving=previous==PlacementSelection.Mode.MOVING||previous==PlacementSelection.Mode.DRAGGING;
        var preQuote=previous==PlacementSelection.Mode.SELECTED?board.quote(selection.type(),cell):null;
        long layoutBefore=board.layoutRevision();
        var result=selection.tap(cell);
        if(result!=PreparationBoard.Outcome.OK){
            showFlash(cell,false);
            feedback=message(result);
            if(result==PreparationBoard.Outcome.NOT_ENOUGH_MANA&&previous==PlacementSelection.Mode.SELECTED&&selection.type()!=null)
                feedback=shortfall(selection.type());
        } else if(previous==PlacementSelection.Mode.INSPECT&&board.layoutRevision()!=layoutBefore){
            showFlash(cell,true);
            afterPlacement(cell,true,null);
        } else if(previous==PlacementSelection.Mode.SELECTED||previous==PlacementSelection.Mode.MOVING||previous==PlacementSelection.Mode.DRAGGING){
            showFlash(cell,true);
            afterPlacement(cell,moving,preQuote);
        } else if(selection.mode()==PlacementSelection.Mode.INSPECT){
            var unit=board.byId(selection.unitId());
            feedback=unit.type().title()+(unit.type().flower()?"":" Ур. "+unit.battleLevel())+"  "+effectText(unit.id());
        } else feedback="Выбери карточку или защитника.";
        dirty=true;
    }
    private void afterPlacement(Cell cell,boolean moving,PreparationBoard.Quote quote){
        var placed=board.at(cell);
        if(placed!=null&&(moving||quote!=null&&quote.merge()))renderer.merged(cell);
        if(moving)feedback="Слияние выполнено."+(placed!=null?" Ур. "+placed.battleLevel()+".":"");
        else if(quote!=null&&quote.merge())feedback="Улучшено: "+quote.type().title()+" до Ур. "+quote.toLevel()+", урон "+formatDamage(battle.damage(quote.type(),quote.toLevel()))+".";
        else feedback="Защитник размещён.";
        if(placed!=null)feedback+=" "+effectText(placed.id());
        if(teaching && placed!=null && battle.snapshot().wave()==0){
            var hint=FirstBattle.suggest(board,auraCache.resolve(board));
            feedback=(auraCache.resolve(board).values().stream().anyMatch(a->a.has(Synergies.Effect.IGNITE))?"Поджог активен. ":"Защитник размещён. ")+hint.text();
            if(!wide && hint.card()!=null && hint.card().flower()!=flowerTab)
                feedback+=" Вкладка «"+(hint.card().flower()?"Цветы":"Слаймы")+"».";
        }
        dirty=true;
    }
    private String rateText(DefenderType type,int form,Synergies.ActiveAuras active){
        return formatDamage((double)BattleSimulation.TICKS_PER_SECOND/BattleSimulation.attackPeriod(type,form,active))+"/с";
    }
    private String effectText(long id) {
        var resolved=auraCache.resolve(board);
        var effects=new java.util.LinkedHashSet<String>();
        for(var auras:resolved.values())
            for(var link:auras.links())
                if(link.slime().id()==id||link.flower().id()==id)effects.add(link.rule().effect().title());
        if(effects.isEmpty()){
            var unit=board.byId(id);
            if(unit!=null&&unit.type().flower()){
                var reason=rejectionFor(resolved,unit.type(),unit.cell());
                if(reason!=null)return "Связь не активна: "+reasonText(reason)+".";
            }
            return "Нет эффекта.";
        }
        var unit=board.byId(id);
        String result=String.join(" + ",effects)+".";
        if(unit!=null && !unit.type().flower())
            result="Связи "+resolved.get(id).links().size()+"/2 · "+result;
        if(unit!=null&&unit.battleLevel()>1){
            var active=resolved.get(id);
            return result+(BattleSimulation.accelerated(unit.battleLevel(),active)
                ?" Разгон "+rateText(unit.type(),unit.battleLevel(),active)
                :" Две связи ускорят стрельбу.");
        }
        if(unit!=null&&unit.type().flower()){
            for(var active:resolved.values())for(var link:active.links())
                if(link.flower().id()==id&&BattleSimulation.accelerated(link.slime().battleLevel(),active))
                    return result+" Разгон активен.";
        }
        return result;
    }
    private static Synergies.Reason rejectionFor(Map<Long,Synergies.ActiveAuras> resolved,DefenderType flower,Cell cell){
        for(var auras:resolved.values())
            for(var r:auras.rejections())
                if(r.flower()==flower&&r.flowerCell().equals(cell))return r.reason();
        return null;
    }
    private static String reasonText(Synergies.Reason reason){
        return switch(reason){
            case CAP_REACHED -> "достигнут лимит 2 эффектов";
            case DUPLICATE_EFFECT -> "такой эффект уже активен";
            case GROUP_CONFLICT -> "конфликт взаимоисключающих эффектов";
            case NO_RECIPE -> "нет подходящего рецепта";
        };
    }
    private static List<Synergies.Link> linksOf(Synergies.ActiveAuras a){return a==null?List.of():a.links();}
    private String previewText(Cell cell) {
        if(cell==null)return feedback;
        if(selection.mode()==PlacementSelection.Mode.INSPECT){
            if(flashCell!=null&&!flashValid)return feedback;
            var unit=board.byId(selection.unitId());
            return unit==null?feedback:unit.type().title()+(unit.type().flower()?"":" Ур. "+unit.battleLevel())+"  "+effectText(unit.id());
        }
        boolean moving=selection.movingSelection();
        if(!moving&&selection.mode()!=PlacementSelection.Mode.SELECTED)return feedback;
        var units=board.snapshot().units();
        var beforeAuras=auraCache.resolve(board);
        if(moving){
            var guard=board.canDrop(selection.unitId(),cell);
            if(guard!=PreparationBoard.Outcome.OK)return message(guard);
            var to=board.at(cell);
            double damage=battle.damage(to.type(),to.battleLevel()+1)*battle.auraDamage(beforeAuras.get(to.id()));
            return "Слияние: "+to.type().title()+" Ур. "+to.battleLevel()+" > "+(to.battleLevel()+1)
                    +"  |  Урон: "+formatDamage(damage)+" · "+rateText(to.type(),to.battleLevel()+1,beforeAuras.get(to.id()))+"  |  Без доплаты"+(BattleSimulation.accelerated(to.battleLevel()+1,beforeAuras.get(to.id()))?" · Разгон":"");
        }
        var type=selection.type();
        var quote=board.quote(type,cell);
        if(quote.outcome()==PreparationBoard.Outcome.NOT_ENOUGH_MANA)return shortfall(type);
        if(quote.outcome()!=PreparationBoard.Outcome.OK)return message(quote.outcome());
        var changes=synergies.changes(units,type,cell,-1);
        Map<Long,Synergies.ActiveAuras> afterMap=null;
        String price,stats;
        if(quote.merge()){
            var old=board.byId(quote.targetId());
            long ghost=old==null?Long.MAX_VALUE:old.id();
            double beforeDmg=old==null?0:battle.damage(type,quote.fromLevel())*battle.auraDamage(beforeAuras.get(old.id()));
            var afterAuras=synergies.hypothetical(units,type,cell,-1).get(ghost);
            double afterDmg=battle.damage(type,quote.toLevel())*battle.auraDamage(afterAuras);
            price="Покупка: "+type.title()+" Ур. "+quote.fromLevel()+" > "+quote.toLevel()+"  |  "+quote.price()+" маны (остаток "+quote.manaAfter()+")";
            stats="Урон: "+formatDamage(beforeDmg)+" > "+formatDamage(afterDmg)+" · "+rateText(type,quote.toLevel(),afterAuras);
        }else{
            price=type.title()+" Ур. 1  |  "+quote.price()+" маны (остаток "+quote.manaAfter()+")";
            if(type.flower()){
                // A flower is a support piece: forecast the damage change of the slimes it affects.
                afterMap=synergies.hypothetical(units,type,cell,-1);
                var deltas=new ArrayList<String>();
                boolean speedsUp=false;
                for(var c:changes){
                    var sl=c.slime();
                    if(BattleSimulation.accelerated(sl.battleLevel(),afterMap.get(sl.id()))
                            &&!BattleSimulation.accelerated(sl.battleLevel(),beforeAuras.get(sl.id())))speedsUp=true;
                    double b=battle.damage(sl.type(),sl.battleLevel())*battle.auraDamage(beforeAuras.get(sl.id()));
                    double a=battle.damage(sl.type(),sl.battleLevel())*battle.auraDamage(afterMap.get(sl.id()));
                    if(Math.abs(a-b)>1e-9)deltas.add(formatDamage(b)+" > "+formatDamage(a));
                }
                stats=deltas.isEmpty()?"Цветок":"Урон: "+String.join(", ",deltas);
                if(speedsUp)stats+=" · Разгон";
            }
            else{
                afterMap=synergies.hypothetical(units,type,cell,-1);
                var afterAuras=afterMap.get(Long.MAX_VALUE);
                double afterDmg=battle.damage(type,1)*battle.auraDamage(afterAuras);
                double base=battle.damage(type,1);
                stats=Math.abs(afterDmg-base)<1e-9?"Урон: "+formatDamage(base):"Урон: "+formatDamage(base)+" > "+formatDamage(afterDmg)+" (резонанс)";
            }
        }
        String conflict="";
        if(type.flower()&&afterMap!=null){
            var reason=rejectionFor(afterMap,type,cell);
            if(reason!=null)conflict="  |  Конфликт: "+reasonText(reason);
        }
        return price+"  |  "+stats+"  |  "+changesText(changes)+conflict;
    }
    private String changesText(List<Synergies.Change> changes) {
        if(changes.isEmpty())return "Связи без изменений";
        var parts=new ArrayList<String>();
        for(var c:changes){
            var before=c.before().stream().map(l->l.rule().effect().title()).distinct().toList();
            var after=c.after().stream().map(l->l.rule().effect().title()).distinct().toList();
            String b=before.isEmpty()?"нет":String.join(" + ",before);
            String a=after.isEmpty()?"нет":String.join(" + ",after);
            String tag=before.isEmpty()?"получено":after.isEmpty()?"потеряно"
                    :after.containsAll(before)?"дополнено":before.containsAll(after)?"частично потеряно":"замена";
            parts.add(c.slime().type().title()+" "+(c.slime().cell().col()+1)+","+(c.slime().cell().row()+1)+": "+b+" > "+a+" ("+tag+")");
        }
        return String.join("  |  ",parts);
    }
    private String shortfall(DefenderType type){
        return "Не хватает маны. Цена "+type.cost()+", есть "+board.mana()+". Нужно ещё "+(type.cost()-board.mana())+".";
    }
    private String message(PreparationBoard.Outcome result) {
        return switch(result) {
            case ROAD -> "На дороге нельзя строить.";
            case OCCUPIED -> "Клетка уже занята.";
            case DIFFERENT_TYPE -> "Здесь другой защитник: слияние невозможно.";
            case DIFFERENT_FORM -> "Для слияния нужны две одинаковые формы.";
            case FORM_LOCKED -> "Улучши вид в коллекции. Форма II с ур. "+DevelopmentRules.rankForForm(2)+", III с ур. "+DevelopmentRules.rankForForm(3)+".";
            case MAX_LEVEL -> "Достигнут максимальный уровень 3.";
            case NOT_ENOUGH_MANA -> "Не хватает маны.";
            case OUTSIDE -> "Клетка вне поля.";
            case BLOCKED -> "Здесь препятствие.";
            case LOCKED -> "Этот вид пока закрыт.";
            case NOT_PREP -> "Редактирование недоступно.";
            case MOVE_LOCKED -> "Перенос закрыт. Выбери слайма того же вида и формы.";
            case NOT_FOUND -> "Защитник не найден.";
            case OK -> "";
        };
    }
    private void select(DefenderType type) {
        cancelPointer();clearFlash();
        if(!board.unlocked(type)) {feedback="Этот вид пока закрыт.";dirty=true;return;}
        boolean wasSame=selection.mode()==PlacementSelection.Mode.SELECTED&&selection.type()==type;
        flowerTab=type.flower();selection.select(type);
        if(wasSame){feedback="Выбор отменён.";dirty=true;return;}
        feedback=board.mana()<type.cost()?shortfall(type):type.flower()?"Выбрано: "+type.title()+". Тапни свободную клетку или удерживай для прогноза.":
                "Выбрано: "+type.title()+" (Ур. 1), урон "+formatDamage(battle.damage(type,1))+". Тапни клетку или такого же слизня для улучшения.";
        if(teaching && battle.snapshot().wave()==0 && FirstBattle.suggest(board,auraCache.resolve(board)).card()==type)
            feedback="Золотой плюс отмечает подходящую клетку. Можно выбрать другую.";
        dirty=true;
    }
    private void cancelSelection() {
        cancelPointer();selection.cancel();clearFlash();feedback="Выбери карточку или защитника.";dirty=true;
    }
    private void back() {
        if (leaving) return;
        if(selection.mode()==PlacementSelection.Mode.DRAGGING){
            cancelGesture();selection.cancel();clearFlash();feedback="Слияние отменено.";dirty=true;return;
        }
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
        try{run=profiles.beginSelected(run.mode(),level.id(),run.seed(),false,loadout);reset();}
        catch(ProfileService.SaveFailure e){saveError=e.getMessage();dirty=true;}
    }
    private String orderResult(BattleSimulation.Snapshot snap,boolean won){
        var job=battle.order();
        String score=(won?"Победа":"Поражение")+"  ·  "+snap.heart()+" HP  ·  Прорывы "+snap.leaks();
        if(!saveError.isEmpty())return score+"\n"+saveError;
        if(!job.swarm()){
            String cause=switch(job.ward()){
                case NORMAL -> "Щит";
                case ASH -> "Защита от огня";
                case SMALL -> "Предел ранга";
            };
            score+="  ·  "+cause+" снизил"+(job.ward()==WaveSource.Ward.ASH?"а":"")+" урон на "+Math.round(battle.blockedDamage());
        }
        if(!won)return score+"\n"+job.hint();
        String payout=receipt.credited().gold()+receipt.overflow().gold()>0?rewardText():
                job.second()?"Награда уже получена":"Первый бой сохранён. Теперь можно сменить отряд.";
        if(snap.leaks()>0)payout=(job.second()?payout:"Бой сохранён")+"  ·  "+job.hint();
        else payout+="  ·  Без прорывов";
        return score+"\n"+payout;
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
        if (name.equals("inspect") || name.equals("feedback") || name.equals("asset-status")) label.setWrap(true);
        label.setBounds(x,y,width,height);
        stage.addActor(label);return label;
    }
    private void button(String name,String text,boolean primary,float x,float y,float width,float height,Runnable action) {
        TextButton button=style.button(text,primary); button.setName(name);button.getLabel().setFontScale(name.equals("flower")||name.equals("start")?.49f:name.equals("slow")?.44f:.58f);
        button.setBounds(x,y,width,height);
        button.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event,float x,float y) {
                if (!dirty&&!leaving) {cancelPointer();action.run();}
            }
        });
        stage.addActor(button);
    }
    private Image panel(String name,float x,float y,float width,float height){
        Image image=style.panel();image.setName(name);image.setBounds(x,y,width,height);return image;
    }
    /** Scene2D owns this pointer through release, even when it leaves the card.
     * Do not rebuild the stage while dragging: that would cancel its touch focus. */
    private final class CardInput extends ClickListener {
        private final DefenderType type;
        private int startX,startY;
        private boolean dragging;
        CardInput(DefenderType type){this.type=type;}
        private Vector2 screen(InputEvent event){
            return stage.stageToScreenCoordinates(cursor.set(event.getStageX(),event.getStageY()));
        }
        private Cell target(InputEvent event){
            var pos=screen(event);
            return screenCell(Math.round(pos.x),Math.round(pos.y));
        }
        @Override public boolean touchDown(InputEvent event,float x,float y,int pointer,int button){
            if(dirty||leaving||leaveConfirm||!super.touchDown(event,x,y,pointer,button))return false;
            var pos=screen(event);
            startX=Math.round(pos.x);startY=Math.round(pos.y);dragging=false;
            return true;
        }
        @Override public void touchDragged(InputEvent event,float x,float y,int pointer){
            super.touchDragged(event,x,y,pointer);
            if(!dragging){
                var pos=screen(event);
                if(Math.hypot(pos.x-startX,pos.y-startY)<=swipeLimit())return;
                dragging=true;
                cancelPointer();selection.cancel();clearFlash();
                if(board.unlocked(type))selection.select(type);
            }
            var cell=target(event);
            if(cell==null)selection.clearPreview();
            else selection.preview(cell);
        }
        @Override public void clicked(InputEvent event,float x,float y){
            if(!dragging&&!dirty&&!leaving&&!event.isTouchFocusCancel())select(type);
        }
        @Override public void touchUp(InputEvent event,float x,float y,int pointer,int button){
            super.touchUp(event,x,y,pointer,button);
            if(!dragging)return;
            dragging=false;
            if(event.isTouchFocusCancel()||multiGesture||dirty||leaving||leaveConfirm||board.phase()!=Phase.PREP||selection.type()!=type&&board.unlocked(type)){
                selection.cancel();return;
            }
            var cell=target(event);
            if(cell==null||!board.unlocked(type)){
                selection.cancel();feedback=cell==null?"Размещение отменено.":message(PreparationBoard.Outcome.LOCKED);
                dirty=true;return;
            }
            if(!cell.equals(selection.target()))selection.preview(cell);
            var quote=selection.quote();
            var result=selection.commitPreview();
            if(result==PreparationBoard.Outcome.OK){
                flowerTab=type.flower();showFlash(cell,true);afterPlacement(cell,false,quote);
            }else{
                selection.cancel();showFlash(cell,false);feedback=message(result);dirty=true;
            }
        }
    }
    private void cards(DefenderType[] types,float x,float y,float width,boolean panels){
        if(panels&&lab&&!types[0].flower())
            button("lab-page",RosterPages.count()>2?RosterPages.next(labPage):labPage>0?"Базовые":"Особые",false,x,539,width,63,()->{cancelSelection();labPage=(labPage+1)%RosterPages.count();dirty=true;});
        else if(panels){
            stage.addActor(panel(types[0].flower()?"flower-heading":"slime-heading",x,540,width,62));
            label(types[0].flower()?"flowers-title":"slimes-title",types[0].flower()?"Цветы":"Слаймы",.53f,x,548,width,48);
        }
        int columns=panels?2:6;
        float cardW=(width-6*(columns-1))/columns,cardH=panels?104:130;
        int slot=0;
        for(var type:types){
            if(!board.unlocked(type))continue;
            int i=slot++;
            String title=type.flower()?switch(type){
                case NATURE_FLOWER->"Природа";case ELECTRIC_FLOWER->"Молния";case LIGHT_FLOWER->"Свет";
                case WATER_FLOWER->"Вода";case FIRE_FLOWER->"Огонь";case DARK_FLOWER->"Тьма";default->type.title();
            }:type.title();
            boolean marked=battle.order()!=null&&battle.order().marked(type);
            if(marked&&waves.ward()==WaveSource.Ward.ASH)title+=" 40%";
            boolean unlocked=board.unlocked(type);
            boolean selected=selection.mode()==PlacementSelection.Mode.SELECTED&&selection.type()==type;
            boolean affordable=unlocked&&board.mana()>=type.cost();
            String price=!affordable?"Цена "+type.cost():selected?"Выбрано · "+type.cost():Integer.toString(type.cost());
            if(marked&&waves.ward()==WaveSource.Ward.SMALL)price=type.cost()+" · до 3";
            float cx=x+(i%columns)*(cardW+6),cy=panels?y+(2-i/columns)*(cardH+6):y;
            TextButton card=style.card(title+"\n"+price,selected,affordable,panels?DesignTokens.FONT_CARD_COMPACT:DesignTokens.FONT_CARD);
            if(marked){
                card.getLabel().setColor(DesignTokens.CTA_EDGE);
                card.getLabel().setFontScale(panels?.32f:.42f);
            }else if(type.specialist())card.getLabel().setFontScale(Math.min(panels?.35f:.44f,(cardW-10)/(type.title().length()*30f)));
            card.setName(type.id());card.setBounds(cx,cy,cardW,cardH);
            card.addListener(new CardInput(type));
            stage.addActor(card);
            var caption=card.getLabel();
            var icon=style.defenderIcon(type);icon.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
            card.clearChildren();card.pad(4);card.add(icon).size(panels?34:42).row();card.add(caption).expandX().fillX();
            if(!affordable)icon.setColor(1f,1f,1f,unlocked?.70f:.45f);
        }
        if(slot==0)label("empty-roster","Нет в отряде",.48f,x,y,width,panels?300:130);
    }
    private void startWave() {
        if(selection.target()!=null)selection.clearPreview();
        if(battle.start()) {
            selection.cancel();cancelGesture();clearFlash();feedback="Волна началась.";dirty=true;
        } else {feedback="Сначала размести защитника.";dirty=true;}
    }
    private String effectSummary(BattleSimulation.Snapshot snap) {
        var order=new Synergies.Effect[]{Synergies.Effect.IGNITE,Synergies.Effect.CHAIN,Synergies.Effect.CRITICAL,Synergies.Effect.EXPLOSION,Synergies.Effect.VAMPIRISM,Synergies.Effect.GOLD_VEIN};
        var text=new StringBuilder();
        for(int i=0;i<order.length;i++){
            if(i>0)text.append("   ");
            text.append(order[i].title()).append(" ").append(snap.effects().getOrDefault(order[i],0));
        }
        text.append("   Резонанс ").append(snap.effects().getOrDefault(Synergies.Effect.PURE_RESONANCE,0));
        return text.toString();
    }
    private String projectileDiagnostics(BattleSimulation.Snapshot snap) {
        double avg=snap.impacts()==0?0:snap.totalFlightTicks()/(double)snap.impacts()/BattleSimulation.TICKS_PER_SECOND;
        return "Выстрелы: "+snap.shotsFired()+"  Попадания: "+snap.impacts()+"  Потери: "+snap.lostProjectiles()
                +"  В полёте: "+snap.projectiles().size()+"  Ср. полёт: "+formatDamage(avg)+"с";
    }
    /** Keep the HUD readable without spilling into the lab's extra speed control. */
    private static void fitHudLabel(Label label,float maxScale){
        label.setFontScale(maxScale);
        float preferred=label.getPrefWidth();
        if(preferred>label.getWidth()-8)
            label.setFontScale(maxScale*(label.getWidth()-8)/preferred);
    }
    /** True simulation state, including on pause; no renderer-side clock. */
    private String bossStatus(BattleSimulation.Snapshot snap){
        var boss=snap.enemies().stream().filter(e->e.boss()!=null).findFirst().orElse(null);
        if(boss==null)return "";
        var b=boss.boss();
        int seconds=(b.ticksRemaining()+BattleSimulation.TICKS_PER_SECOND-1)/BattleSimulation.TICKS_PER_SECOND;
        if(waves.ward()!=WaveSource.Ward.NORMAL){
            String rule=waves.ward()==WaveSource.Ward.ASH?"Огонь 40%":"Ранг до 3";
            return (int)Math.ceil(boss.hp())+" / "+(int)boss.maxHp()+" HP   ·   "+
                (b.shielded()?rule:"Открыт · урон 100%")+"   ·   "+seconds+" с";
        }
        return (boss.type()==EnemyType.GOLEM?"Голем: ":boss.type()==EnemyType.WARDEN?"Страж: ":"Босс: ")+(int)Math.ceil(boss.hp())+" / "+(int)boss.maxHp()+" HP   |   "
                +(b.shielded()?"Щит (-"+boss.type().shieldReductionPercent()+"%)":boss.type()==EnemyType.GOLEM?"Рывок (100%)":"Уязвим (100%)")+" · "+seconds+" с";
    }
    private void updateLabels() {
        var snap=battle.snapshot();
        if(closedIcon!=null){
            var live=snap.enemies().stream().filter(e->e.boss()!=null).findFirst().orElse(null);
            closedIcon.setVisible(live!=null&&live.boss().shielded());
            openIcon.setVisible(live!=null&&!live.boss().shielded());
        }
        String value="Мана: "+board.mana()+"   Сердце: "+snap.heart();
        if(stats!=null&&!stats.getText().toString().equals(value)){
            stats.setText(value);
            if(lab)fitHudLabel(stats,.58f);
        }
        if(stats!=null)stats.setColor(snap.heart()<=5?DesignTokens.CTA:DesignTokens.PARCHMENT);
        if(effectsLabel!=null){
            value=effectSummary(snap);
            if(!effectsLabel.getText().toString().equals(value)){
                effectsLabel.setText(value);effectsLabel.setWrap(false);fitHudLabel(effectsLabel,.46f);
            }
        }
        if(remaining!=null) {
            value="Осталось врагов: "+snap.remaining()+"   Побеждено: "+snap.kills()+(lab?"   Жила: "+snap.pendingGold():"");
            int danger=battle.threatenedEntry();
            if(danger>=0)value+="   У сердца"+(level.grid().routeCount()>1?" · вход "+(danger+1):"!");
            if(battle.waveLeaks()>0)value+="   Прорывы: "+battle.waveLeaks();
            remaining.setColor(danger>=0?DesignTokens.CTA:DesignTokens.PARCHMENT);
            String boss=bossStatus(snap);
            if(!boss.isEmpty())value=boss+"\n"+value;
            else if(lab)value+="\n"+projectileDiagnostics(snap);
            if(!remaining.getText().toString().equals(value)){
                remaining.setText(value);
                fitHudLabel(remaining,value.contains("\n")?.59f:.68f);
            }
        }
    }
    private String entrySummary(){
        var counts=battle.nextWaveEntryCounts();
        var summary=new StringBuilder("Входы:");
        for(int i=0;i<counts.size();i++)summary.append("   ").append(i+1).append(" — ").append(counts.get(i)==0?"тихо":counts.get(i));
        return summary.toString();
    }
    private void rebuild() {
        stage.clear();closedIcon=openIcon=null;lastFitted=null;dirty=false;stats=null;remaining=null;feedbackLabel=null;effectsLabel=null;
        Phase phase=battle.phase(); var snap=battle.snapshot();
        renderer.suggest(null);
        renderer.entries(phase==Phase.PREP?battle.nextWaveEntryCounts():List.of());
        if(teaching && !leaveConfirm && phase==Phase.PREP && snap.wave()==0
                && selection.mode()==PlacementSelection.Mode.SELECTED){
            var hint=FirstBattle.suggest(board,auraCache.resolve(board));
            if(hint.card()==selection.type())renderer.suggest(hint.cell());
        }
        boolean bottomBar=leaveConfirm||phase==Phase.VICTORY||phase==Phase.DEFEAT||phase==Phase.PAUSED||phase==Phase.RUNNING
                ||(phase==Phase.PREP&&(selection.mode()==PlacementSelection.Mode.INSPECT||selection.mode()==PlacementSelection.Mode.MOVING
                ||selection.mode()==PlacementSelection.Mode.DRAGGING||selection.mode()==PlacementSelection.Mode.SELECTED));
        stage.addActor(panel("hud-panel",8,608,w-16,104));
        if(bottomBar)stage.addActor(panel("bottom-panel",8,4,w-16,!wide&&phase==Phase.PREP&&!leaveConfirm?198:156));
        else if(phase==Phase.PREP){
            stage.addActor(panel("feedback-panel",8,4,w-16,wide?156:198));
        }
        button("back",battle.canFinishEndless()&&!leaveConfirm&&selection.mode()==PlacementSelection.Mode.IDLE?"Финиш":"Назад",false,16,612,lab?120:150,96,this::back);
        if(lab&&!leaveConfirm)button("reset","Сброс",false,142,612,120,96,()->{reset();feedback=pilot()!=null?pilot().hint:bossTest()?"Щит 4 с, открыт 4 с. Прорыв: -8 HP. Наград нет.":level.grid().routeCount()>1?"Развилка сброшена.":"Тестовый сад сброшен.";dirty=true;});
        int shown=phase==Phase.PREP?Math.min(snap.wave()+1,snap.waveCount()):snap.wave();
        String header=battle.order()!=null?battle.order().threat()+"  ·  "+shown+"/3":endless()?"Endless: волна "+shown:challenge()?"Код "+run.seed()+"  "+shown+"/3":(lab?labTitle()+"   ":era().numeral+" · "+CampaignLevel.byId(level.id()).title+"   ")+shown+"/"+snap.waveCount();
        boolean showSlow=lab&&!leaveConfirm&&(phase==Phase.PREP||phase==Phase.RUNNING||phase==Phase.PAUSED);
        float titleX=lab?274:174,titleW=lab?(showSlow?w-680:w-554):w-444;
        Label title=label("title",header,challenge()?.57f:.68f,titleX,660,titleW,48);
        if(!challenge())fitHudLabel(title,.68f);
        stats=label("mana","",.58f,titleX,616,titleW,44);
        if(showSlow)
            button("slow","Медленно",slow,w-394,612,124,96,()->{slow=!slow;dirty=true;});
        if(!leaveConfirm&&(phase==Phase.RUNNING||phase==Phase.PAUSED)) {
            button("speed","x"+speed,false,w-260,612,100,96,()->{speed=speed==1?2:1;dirty=true;});
            button("pause",phase==Phase.RUNNING?"Пауза":"Далее",true,w-152,612,136,96,()->{
                if(phase==Phase.RUNNING)battle.pause();else battle.resume();dirty=true;
            });
        } else if(phase==Phase.PREP&&!leaveConfirm){
            button("start","Начать волну",true,w-240,612,224,96,this::startWave);
        } else label("phase","Результат",.52f,w-256,620,240,80);
        if(waves.ward()!=WaveSource.Ward.NORMAL&&(phase==Phase.RUNNING||phase==Phase.PAUSED)){
            closedIcon=style.emblem(MenuStyle.Emblem.MAGIC);openIcon=style.emblem(MenuStyle.Emblem.SPROUT);
            for(var icon:List.of(closedIcon,openIcon)){
                icon.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
                icon.setBounds(24,phase==Phase.RUNNING?35:103,58,58);stage.addActor(icon);
            }
        }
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
                if(!lab&&run.mode()==Profile.Mode.CAMPAIGN&&phase==Phase.VICTORY)
                    result+="   Звёзды: "+CampaignLevel.stars(snap.leaks())+"/3";
                if(phase==Phase.DEFEAT && battle.fatalBreach()!=null && saveError.isEmpty()){
                    result+="   "+FirstBattle.loss(battle.fatalBreach(),board);
                    if(endless())result+="   "+rewardText();
                }else if(lab){
                    result+="   Бонус: "+snap.rewardGold()+" (тест)\n"+effectSummary(snap);
                }else{
                    if(teaching && phase==Phase.VICTORY && saveError.isEmpty())
                        result+="   В меню откройте задания (+"+com.niqzaz.lazykingdoms.profile.Garden.Goal.FIRST.gold+" золота)";
                    result+="\n"+(saveError.isEmpty()?rewardText():saveError);
                }
                boolean victory=phase==Phase.VICTORY;
                if(battle.order()!=null)result=orderResult(snap,victory);
                var seal=style.emblem(victory?MenuStyle.Emblem.CROWN:MenuStyle.Emblem.SCROLL);
                seal.setBounds(19,98,54,54);stage.addActor(seal);
                Label summary=label("feedback",result,.44f,78,94,w-100,64);
                summary.setColor(victory?DesignTokens.CTA_EDGE:DesignTokens.PARCHMENT);
                summary.setWrap(false);
                fitHudLabel(summary,.44f);
                if(battle.order()!=null){
                    button("retry","Повторить",false,w/2-332,8,296,86,this::retryBattle);
                    button("exit",victory&&!battle.order().second()?"Ко второму бою":"К заказам",true,w/2-20,8,352,86,this::exit);
                }else if(!lab&&run.mode()==Profile.Mode.CAMPAIGN&&phase==Phase.VICTORY){
                    boolean complete=CampaignLevel.completed(profiles.snapshot().progress().clearedLevelIds());
                    button("exit","В меню",false,w/2-440,8,228,86,this::exit);
                    button("retry","Повторить",false,w/2-200,8,272,86,this::retryBattle);
                    String goal=complete?"К дубу":"К уровню "+CampaignLevel.next(profiles.snapshot().progress().clearedLevelIds()).number();
                    button("next-map",goal,true,w/2+86,8,354,86,()->{leaving=true;nextMap.run();});
                }else{
                    button("retry",challenge()?"Тот же код":"Повторить",true,w/2-254,8,248,86,this::retryBattle);
                    button("exit","В меню",false,w/2+6,8,248,86,this::exit);
                }
            }
        } else if(phase==Phase.PAUSED) {
            String boss=bossStatus(snap);
            Label pauseText=label("feedback",boss.isEmpty()?"Бой на паузе":"Бой на паузе  |  "+boss,boss.isEmpty()?.65f:.53f,20,111,w-40,48);
            if(!boss.isEmpty())fitHudLabel(pauseText,.53f);
            button("resume","Продолжить",true,w/2-254,8,248,100,()->{battle.resume();dirty=true;});
            button("leave","Выйти",false,w/2+6,8,248,100,this::back);
        } else if(phase==Phase.RUNNING) {
            if(selection.mode()==PlacementSelection.Mode.INSPECT){var unit=board.byId(selection.unitId());label("feedback",unit.type().title()+(unit.type().flower()?"":" Ур. "+unit.battleLevel())+"  "+effectText(unit.id()),.50f,20,111,w-40,48);}
            else if(lab)effectsLabel=label("feedback","",.46f,24,106,w-48,48);
            else label("feedback",battle.order()!=null?battle.order().hint():teaching?"Враги у сердца отнимают здоровье. Усилить защиту можно между волнами.":"Во время волны расстановка закрыта",.53f,20,111,w-40,48);
            remaining=label("remaining","",.68f,closedIcon==null?20:90,8,w-(closedIcon==null?40:180),100);
        } else {
            feedbackLabel=label("feedback",feedback,.49f,20,wide?110:144,w-40,wide?48:56);
            if(wide) { cards(slimeCards(),12,206,208,true);cards(FLOWERS,w-220,206,208,true); }
            switch(selection.mode()) {
                case INSPECT -> {
                    var unit=board.byId(selection.unitId());
                    if(unit==null) {cancelSelection();return;}
                    float left=w/2-426;
                    var currentAuras=auraCache.resolve(board).get(unit.id());
                    double inspectMultiplier=battle.auraDamage(currentAuras);
                    double inspectDamage=unit.type().flower()?0:battle.damage(unit.type(),unit.battleLevel())*inspectMultiplier;
                    String inspectRate=unit.type().flower()?"":rateText(unit.type(),unit.battleLevel(),currentAuras);
                    String head=unit.type().title()+" · Ур. "+unit.battleLevel()+(unit.battleLevel()>=DevelopmentRules.MAX_BATTLE_LEVEL?" макс.":"");
                    String insp=unit.type().flower()?unit.type().title():(wide
                            ?head+"\nУрон: "+formatDamage(inspectDamage)+" · "+inspectRate+" · Радиус: "+formatDamage(battle.effectiveRadius(unit))
                            :head+"\nУрон: "+formatDamage(inspectDamage)+" · "+inspectRate+"\nРадиус: "+formatDamage(battle.effectiveRadius(unit)));
                    label("inspect",insp,unit.type().flower()?.50f:wide?.46f:.42f,unit.type().flower()||!wide?left:24,8,unit.type().flower()||!wide?214:400,100);
                    String hint=unit.type().flower()?"Цветок":unit.battleLevel()==DevelopmentRules.MAX_BATTLE_LEVEL?"Макс. форма":
                            board.canMerge(unit.id())?"Выбери пару\nтой же формы":"Откроется с\nур. "+DevelopmentRules.rankForForm(unit.battleLevel()+1);
                    label("locked",hint,.48f,left+222,8,222,100);
                    button("remove","Продать +"+board.refund(unit.id()),false,left+452,8,222,100,()->{
                        int refund=board.refund(unit.id());var result=selection.removeSelected();
                        feedback=result==PreparationBoard.Outcome.OK?"Возвращено маны: "+refund:message(result);dirty=true;
                    });
                    button("cancel","Отмена",false,left+682,8,170,100,this::cancelSelection);
                }
                case MOVING, DRAGGING, SELECTED -> {
                    boolean dragging=selection.mode()==PlacementSelection.Mode.DRAGGING;
                    boolean moving=selection.movingSelection();
                    String caption;
                    if(dragging){
                        var dragUnit=board.byId(selection.unitId());
                        caption="Перетаскивание"+(dragUnit!=null?" · "+selection.type().title()+" Ур. "+dragUnit.battleLevel():"")+"  |  Совмести с такой же формой";
                    }else if(moving){
                        var movingUnit=board.byId(selection.unitId());
                        caption="Слияние"+(movingUnit!=null?" · "+selection.type().title()+" Ур. "+movingUnit.battleLevel():"")+"  |  Выберите такую же форму";
                    }else{
                        caption=selection.type().title()+"  |  "+selection.type().cost()+" маны  |  Тапни клетку или удерживай";
                    }
                    fitHudLabel(label("selected",caption,.52f,16,8,w-240,100),.52f);
                    button("cancel","Отмена",false,w-220,8,204,100,this::cancelSelection);
                }
                default -> {
                    if(lab&&wide)label("asset-status",style.assetStatus(),DesignTokens.FONT_SMALL,12,52,208,88);
                    if(!wide){
                        button("slimes-tab","Слаймы",!flowerTab&&labPage==0,12,lab?101:84,172,lab?45:54,()->{labPage=0;flowerTab=false;dirty=true;});
                        if(lab)button("lab-page","Особые",!flowerTab&&labPage>0,12,53,172,45,()->{labPage=flowerTab||labPage+1>=RosterPages.count()?1:labPage+1;flowerTab=false;dirty=true;});
                        button("flowers-tab","Цветы",flowerTab,12,lab?5:18,172,lab?45:54,()->{flowerTab=true;dirty=true;});
                        cards(flowerTab?FLOWERS:slimeCards(),194,8,w-206,false);
                    } else {
                        String names=battle.nextWaveTypes().stream().map(t->switch(t){case ORDINARY->"Обычные";case FAST->"Быстрые";case HEAVY->"Тяжёлые";case SPECIALIST->"Особые";case BOSS->"Босс";case GOLEM->"Голем";case WARDEN->"Страж";case ELITE->"Элита";}).collect(java.util.stream.Collectors.joining(", "));
                        Label next=label("next",level.grid().routeCount()>1?entrySummary()+"  |  "+names:"Следующая волна: "+battle.nextWaveSize()+" врагов  |  "+names,.54f,lab?210:20,8,lab?w-244:w-40,96);
                        fitHudLabel(next,.54f);
                    }
                }
            }
        }
        updateLabels();
    }
    @Override public void render(float delta) {
        resizeIfNeeded();
        if(flashCell!=null&&System.currentTimeMillis()>flashUntilMs)clearFlash();
        updateHold();
        Phase previous=battle.phase();
        if(!leaveConfirm)battle.advance(delta*(slow?0.5f:1f),speed);
        if(previous!=battle.phase()) {
            dirty=true;cancelGesture();selection.cancel();clearFlash();
            if(battle.phase()==Phase.PREP){
                int reward=waves.wave(battle.clearedWaves()-1).manaReward();
                feedback="Волна пройдена. +"+reward+" маны. "+(battle.canFinishEndless()?"Финиш или следующая волна.":"Усильте оборону.");
                if(teaching)feedback="Волна пройдена. +"+reward+" маны. "+
                        (board.mana()>=DefenderType.FIRE_SLIME.cost()&&board.unlocked(DefenderType.FIRE_SLIME)
                        ?"Добавьте Огневика или сохраните ману.":"Остаток маны перейдёт в следующую волну.");
            }
            if(battle.phase()==Phase.PREP && battle.waveLeaks()>0)feedback+=" Прорывы: "+battle.waveLeaks()+".";
            if(battle.phase()==Phase.VICTORY||battle.phase()==Phase.DEFEAT)settleResult();
        }
        if(dirty) rebuild();
        updateLabels();
        ScreenUtils.clear(MenuStyle.BACKGROUND);
        Cell preview=selection.target()!=null?selection.target():gesture.candidate();
        if (preview==null && selection.mode()==PlacementSelection.Mode.INSPECT) {
            var unit=board.byId(selection.unitId()); if(unit!=null) preview=unit.cell();
        }
        if(feedbackLabel!=null){
            String key=preview==null?"-:"+feedback:preview.col()+","+preview.row()+"|"+selection.mode()+"|"+selection.type()+"|"+selection.unitId()
                    +"|"+board.boardRevision()+"|"+board.layoutRevision()+"|"+(selection.target()!=null)+"|"+battle.phase()+"|"+(flashCell!=null)+"|"+feedback;
            if(!key.equals(previewKey)){previewKey=key;previewCache=previewText(preview);}
            String message=previewCache;
            if(!wide&&level.grid().routeCount()>1&&selection.mode()==PlacementSelection.Mode.IDLE)
                message=previewCache+"\n"+entrySummary();
            if(!feedbackLabel.getText().toString().equals(message))feedbackLabel.setText(message);
            if(!message.equals(lastFitted)){
                lastFitted=message;
                feedbackLabel.setFontScale(.49f);
                for(float scale=.47f;scale>.33f && feedbackLabel.getPrefHeight()>feedbackLabel.getHeight()+1;scale-=.02f)
                    feedbackLabel.setFontScale(scale);
            }
        }
        // Visual time (idle loops, attack one-shots, 360 ms activation flash) freezes with pause/overlays.
        float visualDelta=!leaveConfirm&&(battle.phase()==Phase.RUNNING||battle.phase()==Phase.PREP)?Math.min(delta,0.1f):0f;
        var frame=battle.snapshot();
        if(previous==Phase.RUNNING){
            boolean boss=false;
            for(var enemy:frame.enemies())if(enemy.boss()!=null)boss=true;
            if(boss&&!bossPresent)style.audio.play(Cue.BOSS);
            bossPresent=boss;
            if(battle.hitSequence()>soundedHit){
                soundedHit=battle.hitSequence();
                style.audio.play(Cue.HIT);
            }
            if(battle.phase()==Phase.VICTORY)style.audio.play(Cue.WIN);
        }
        ui.apply();style.landscape(stage,scenery);
        renderer.draw(world,board,selection,preview,frame,synergies,flashCell,flashValid,visualDelta);
        ui.apply();stage.act(Math.min(delta,1f/15f));stage.draw();
    }
    @Override public void dispose() { renderer.dispose();stage.dispose(); }
}
