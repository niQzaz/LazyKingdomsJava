package com.niqzaz.lazykingdoms.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.niqzaz.lazykingdoms.profile.ProfileService;
import com.niqzaz.lazykingdoms.profile.Profile;
import com.niqzaz.lazykingdoms.profile.Garden;
import com.niqzaz.lazykingdoms.content.*;
import java.util.*;
import com.niqzaz.lazykingdoms.battle.BattleLoadout;
import com.niqzaz.lazykingdoms.profile.SaveRepository;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.niqzaz.lazykingdoms.ui.MenuStyle;
import com.niqzaz.lazykingdoms.ui.Motion;
import com.niqzaz.lazykingdoms.ui.MenuStyle.Emblem;
import com.niqzaz.lazykingdoms.ui.DesignTokens;
import com.niqzaz.lazykingdoms.ui.Navigation;
import com.niqzaz.lazykingdoms.ui.SafeBounds;

/** Menu navigation and settings; preparation is a separate screen. */
public final class FoundationScreen extends ScreenAdapter {
    private final FitViewport viewport = new FitViewport(1280, 720);
    private final Stage stage = new Stage(viewport);
    private final Navigation navigation = new Navigation();
    private final MenuStyle style;
    private final ProfileService profiles;
    private final SaveRepository.Loaded loaded;
    private final Runnable retryLoad,resetProfile;
    private boolean resetConfirm;
    private String error="";
    @FunctionalInterface public interface OpenMode {void open(Profile.Mode mode,String mapId,long seed,Recipe elixir,BattleLoadout loadout);}
    private final BattleLoadout preferredLoadout;
    private final EnumSet<DefenderType> draft=EnumSet.noneOf(DefenderType.class);
    private Profile.Mode draftMode;
    private String draftMap;
    private long draftSeed;
    private Recipe draftElixir;
    private final OpenMode openMode;
    private final Runnable openSynergyTest,openRouteTest,openBossTest;
    private final java.util.function.Consumer<PilotMap> openPilot;
    private CampaignLevel endlessMap=CampaignLevel.QUIET_PATH;
    private RoyalOrder selectedRoad=RoyalOrder.DEW;
    private long challengeSeed=new Random().nextInt((int)ChallengeGenerator.MAX_SEED+1);
    private Recipe modeElixir;
    private CampaignLevel chosenLevel;
    private Recipe useElixir;
    private boolean flowers;
    private int draftPage;
    private DefenderType chosenType=DefenderType.FIRE_SLIME;
    private String developmentMessage="";
    private boolean confirmPurchase;
    private final InputMultiplexer input;
    private Navigation.Destination displayed;
    private SafeBounds bounds;
    private boolean largeText;
    private boolean dirty = true;

    public FoundationScreen(MenuStyle style,ProfileService profiles,SaveRepository.Loaded loaded,BattleLoadout preferredLoadout,OpenMode openMode,Runnable openSynergyTest,Runnable openRouteTest,Runnable openBossTest,java.util.function.Consumer<PilotMap> openPilot,Runnable retryLoad,Runnable resetProfile) {
        garden=new GardenMenu(this,style,profiles,navigation);
        this.style = style;
        this.preferredLoadout=preferredLoadout;this.openMode=openMode;this.openSynergyTest=openSynergyTest;this.openRouteTest=openRouteTest;this.openBossTest=openBossTest;this.openPilot=openPilot;
        this.profiles=profiles;this.loaded=loaded;this.retryLoad=retryLoad;this.resetProfile=resetProfile;
        largeText=loaded.ready()&&profiles.snapshot().largeText();
        input = new InputMultiplexer(new InputAdapter() {
            @Override public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                    if(!loaded.ready()){
                        if(resetConfirm){resetConfirm=false;dirty=true;}else Gdx.app.exit();
                    }else{error="";developmentMessage="";confirmPurchase=false;navigation.back();}
                    return true;
                }
                return false;
            }
        }, stage);
    }

    @Override public void show() {
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(input);
        updateViewport();
        rebuild();
    }
    @Override public void hide() {
        stage.cancelTouchFocus();
        if (Gdx.input.getInputProcessor() == input) {
            Gdx.input.setInputProcessor(null);
            Gdx.input.setCatchKey(Input.Keys.BACK, false);
        }
    }
    @Override public void pause() { stage.cancelTouchFocus(); }
    @Override public void resume() { dirty=true;bounds = null; updateViewport(); }
    @Override public void resize(int width, int height) { updateViewport(); }

    private void updateViewport() {
        int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        if (w <= 0 || h <= 0) return;
        SafeBounds next = SafeBounds.of(w, h, Gdx.graphics.getSafeInsetLeft(),
                Gdx.graphics.getSafeInsetTop(), Gdx.graphics.getSafeInsetRight(),
                Gdx.graphics.getSafeInsetBottom());
        if (next.equals(bounds)) return;
        stage.cancelTouchFocus();
        bounds = next;
        viewport.update(next.width(), next.height(), true);
        viewport.setScreenPosition(viewport.getScreenX()+next.x(), viewport.getScreenY()+next.y());
        viewport.apply(true);
    }

    public void openNext(){
        var p=profiles.snapshot();
        if(CampaignLevel.completed(p.progress().clearedLevelIds()))navigation.oak();
        else{chosenLevel=CampaignLevel.next(p.progress().clearedLevelIds());useElixir=null;navigation.map();}
        dirty=true;
    }
    private Runnable switchProfile;
    private boolean orderLab;
    public void enableOrderLab(boolean active,Runnable toggle){orderLab=active;switchProfile=toggle;}
    public void openOrders(){navigation.orders();dirty=true;}
    public void openTests(){navigation.tests();dirty=true;}
    public void openModes(){navigation.modes();dirty=true;}
    public void restoreModes(Profile.Mode mode,String map,long seed){
        if(mode==Profile.Mode.ORDER){
            selectedRoad=RoyalOrder.find(map).road();navigation.orders();dirty=true;return;
        }
        if(mode==Profile.Mode.ENDLESS)endlessMap=CampaignLevel.byId(map);
        if(mode==Profile.Mode.CHALLENGE)challengeSeed=seed;
        openModes();
    }
    public void showError(String message){error=message;dirty=true;}
    private final GardenMenu garden;
    private Label status;
    private long lastStatus;
    void refresh(){dirty=true;}
    private void updateStatus(){
        if(status==null)return;
        long now=profiles.now();
        if(now/1000==lastStatus)return;
        lastStatus=now/1000;
        var p=profiles.snapshot();var slot=p.incubator().slot();var job=p.laboratory().job();
        StringJoiner tasks=new StringJoiner("   /   ");
        if(slot!=null)tasks.add("Кокон · "+timeLeft(slot.secondsLeft(now)));
        if(job!=null)tasks.add(job.recipe().title+" · "+timeLeft(job.secondsLeft(now)));
        status.setText(tasks.length()>0?tasks.toString():Garden.teach(p)?"Огонь + цветок природы = Поджог":
            DevelopmentRules.upgrades(p)?"Доход сада · 10 золота в час, до 80":"Защитите сердце сада.");
    }
    private String timeLeft(long seconds){return seconds==0?"готово":((seconds+59)/60)+" мин";}
    private void home(Table root){
        var p=profiles.snapshot();var era=Era.of(p.epoch());
        var cleared=p.progress().clearedLevelIds();var next=CampaignLevel.next(cleared);
        boolean started=p.epoch()>0||!cleared.isEmpty();
        // Fixed virtual canvas inside the safe FitViewport. Leave the palace and mascot visible.
        put(style.title(),30,527,600,183);
        var panel=style.panel();
        panel.getColor().a=.93f;
        put(panel,40,132,564,386);
        put(style.emblem(Emblem.GOLD),66,458,42,42);
        put(named("wallet","Золото: "+p.wallet().gold()+"     "+era.numeral+" · "+era.title,era.title.length()>12?.41f:.51f,false),116,452,472,50);
        var objective=named("objective",CampaignLevel.completed(cleared)?"Кампания пройдена":next.number()+". "+next.title,.76f,false);
        objective.setColor(com.badlogic.gdx.graphics.Color.valueOf("FFCF77"));
        put(objective,70,397,510,54);
        put(named("progress","Карта: "+cleared.size()+" / "+CampaignLevel.values().length+"   Открыто видов: "+p.progress().unlocked().size(),.48f,true),70,354,510,44);
        status=named("garden-status","",.46f,false);lastStatus=-1;
        put(status,70,300,510,56);
        String play=started?"Продолжить":"Начать";
        put(compact(play,play,true,()->{
            if(started){chosenLevel=next;useElixir=null;navigation.map();}else begin(next,null);
        }),62,222,520,76);
        if(started){
            put(compact("Карта","Карта",false,()->{chosenLevel=next;useElixir=null;navigation.map();}),62,146,184,68);
            long income=p.meta().pendingIdleGold();
            if(income>0)put(compact("idle","Собрать +"+income+" золота",true,()->{
                try{profiles.claimIdle(p.revision());error="";}catch(ProfileService.SaveFailure e){error=e.getMessage();}dirty=true;
            }),256,146,326,68);
            else if(ProfileService.endlessUnlocked(p))put(compact("Испытания","Испытания",false,this::openModes),256,146,326,68);
            else put(named("modes-locked","Испытания после 5-й карты",.42f,true),262,146,312,68);
        }else put(compact("lesson","Как играть",false,garden::tutorial),62,146,520,68);
        int ready=Garden.ready(p);
        int gifts=(int)Arrays.stream(DefenderType.values()).filter(t->DevelopmentRules.claimable(p,t)).count();
        var dock=new java.util.ArrayList<TextButton>();
        if(started)dock.add(compact("Развитие",gifts>0?"Развитие\nподарки: "+gifts:"Развитие",false,()->{developmentMessage="";navigation.collection();}));
        dock.add(compact("quests","Задания"+(ready>0?"  +"+ready:""),ready>0,garden::journal));
        dock.add(compact("guide","Справочник",false,navigation::guide));
        dock.add(compact("oak",Oak.finished(p)?"Перерождение":"Древний дуб",Oak.finished(p),()->{developmentMessage="";navigation.oak();}));
        if(started)dock.add(compact("lesson","Как играть",false,garden::tutorial));
        if(ProfileService.endlessUnlocked(p)&&p.meta().pendingIdleGold()>0)
            dock.add(compact("Испытания","Испытания",false,this::openModes));
        dock.add(compact("Настройки","Настройки",false,()->{error="";navigation.settings();}));
        float step=1210f/dock.size();
        for(int i=0;i<dock.size();i++){
            var item=dock.get(i);
            Emblem art=switch(item.getName()){
                case "quests" -> Emblem.SCROLL; case "guide" -> Emblem.BOOK;
                case "oak" -> Emblem.OAK; case "lesson" -> Emblem.MAP;
                case "Развитие" -> Emblem.CHEST; case "Испытания" -> Emblem.CROWN;
                default -> Emblem.GEAR;
            };
            var icon=style.emblem(art);
            var text=item.getLabel();
            text.setAlignment(Align.center);
            text.setFontScale(dock.size()>6?.385f:dock.size()>5?.425f:.51f);
            item.clearChildren();item.pad(4,4,8,4);
            item.add(icon).size(art==Emblem.CHEST&&gifts>0?40:dock.size()>5?54:62).row();
            item.add(text).minWidth(0).expandX().fillX();
            put(item,40+i*step,10,step-10,114);
        }
        var labs=compact("labs",orderLab?"Lab · Тесты":"Тесты",false,navigation::tests);
        labs.getLabel().setFontScale(.49f);
        put(labs,1092,636,148,64);
        String note=error.isEmpty()?profiles.notice():error;
        if(!note.isEmpty()){
            put(style.panel(),624,512,612,112);
            put(named("notice",note,.49f,false),644,518,574,100);
        }
    }
    private void put(com.badlogic.gdx.scenes.scene2d.Actor actor,float x,float y,float w,float h){
        actor.setBounds(x,y,w,h);
        stage.addActor(actor);
    }
    private void sheet(float x,float y,float width,float height,float alpha){
        var image=style.panel();
        image.getColor().a=alpha;
        image.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
        put(image,x,y,width,height);
    }
    private void rebuild() {
        status=null;
        displayed = navigation.destination();
        dirty = false;
        countdown=null;
        stage.clear();
        Table root = new Table();
        root.setFillParent(true);
        root.pad(displayed==Navigation.Destination.HOME?12:30);
        if(loaded.ready()){
            // Fixed virtual canvas: leave the region visible around high-contrast content.
            switch(displayed){
                case WORKSHOP, COLLECTION -> sheet(36,15,1208,494,.92f);
                case REBIRTH -> sheet(36,124,1208,459,.92f);
                case JOURNAL,GUIDE -> sheet(36,12,1208,574,.91f);
                case LESSON -> sheet(60,198,1160,337,.91f);
                case LOADOUT -> sheet(44,118,1192,470,.90f);
                case MODES -> sheet(48,130,1184,454,.86f);
                case MAP -> sheet(46,45,612,542,.76f);
                default -> {}
            }
        }
        stage.addActor(root);
        if(!loaded.ready()){
            heading(root,resetConfirm?"Создать новый профиль?":"Сохранение недоступно");
            Label reason=body(resetConfirm?"Старый прогресс не будет загружен. Исходные файлы останутся в папке восстановления.":loaded.notice());
            reason.setName("recoveryReason");root.add(reason).width(900).padBottom(24).row();
            if(!resetConfirm&&loaded.status()==SaveRepository.LoadStatus.CORRUPT)
                root.add(named("recovery-help","Повторите чтение. Новый профиль начнётся с первого уровня. Повреждённые файлы сохранятся отдельно.",.58f,true)).width(960).height(96).row();
            if(resetConfirm){
                root.add(action("Создать новый",true,resetProfile)).width(580).height(112).padBottom(16).row();
                root.add(action("Отмена",false,()->{resetConfirm=false;dirty=true;})).width(580).height(112);
            }else{
                root.add(action("Повторить",true,retryLoad)).width(580).height(112).padBottom(16).row();
                if(loaded.status()==SaveRepository.LoadStatus.CORRUPT)
                    root.add(action("Новый профиль",false,()->{resetConfirm=true;dirty=true;})).width(580).height(112).padBottom(16).row();
                root.add(action("Выйти",false,()->Gdx.app.exit())).width(580).height(112);
            }
            return;
        }
        switch (displayed) {
            case HOME -> home(root);
            case GUIDE -> garden.guide(root);
            case LESSON -> garden.steps(root);
            case JOURNAL -> garden.goals(root);
            case TESTS -> {
                navTitle(root,"Тестовые сады","Без наград");
                Table tests=new Table();
                tests.add(named("old-tests","Механики",.64f,true)).width(550).height(60).row();
                tests.add(testAction("Тест синергий",openSynergyTest)).size(550,100).padBottom(12).row();
                tests.add(testAction("Тест маршрутов",openRouteTest)).size(550,100).padBottom(12).row();
                tests.add(testAction("Тест босса",openBossTest)).size(550,100);
                Table pilots=new Table();
                pilots.add(named("pilot-header","Новые карты · ранг 1",.64f,true)).width(550).height(60).row();
                for(var pilot:PilotMap.values()){
                    pilots.add(testAction(pilot.title,()->openPilot.accept(pilot))).size(550,100).padBottom(12).row();
                }
                Table groups=new Table();
                groups.add(tests).top().padRight(32);groups.add(pilots).top();
                root.add(groups).width(1160).row();
                root.add(named("pilot-note","Пилоты: мана 160 + 40 + 40. Сюжетные виды, без бонусов дуба.",.60f,true))
                        .width(1100).height(76).row();
                if(switchProfile!=null)root.add(compact("lab-orders",orderLab?"Вернуть основной профиль":"Заказы · отдельный профиль",true,switchProfile)).size(760,84);
            }
            case OAK -> renderOak(root);
            case REBIRTH -> renderRebirth(root);
            case MAP -> renderMap(root);
            case COLLECTION -> renderCollection(root);
            case WORKSHOP -> renderWorkshop(root);
            case MODES -> renderModes(root);
            case ORDERS -> renderOrders(root);
            case LOADOUT -> renderLoadout(root);
            case LEVEL_PREVIEW -> throw new IllegalStateException("Preparation uses its own screen");
            case SETTINGS -> {
                navTitle(root,"Настройки","Профиль на устройстве");
                Table mix=new Table();
                mix.add(compact("music","Музыка: "+(style.audio.music()?"вкл.":"выкл."),false,()->{style.audio.toggleMusic();dirty=true;})).size(340,80).padRight(12);
                mix.add(compact("effects","Звуки: "+(style.audio.effects()?"вкл.":"выкл."),false,()->{style.audio.toggleEffects();dirty=true;})).size(340,80);
                root.add(mix).padBottom(12).row();
                if(!error.isEmpty())root.add(body(error)).width(880).padBottom(12).row();
                root.add(action(largeText ? "Крупный текст: вкл." : "Крупный текст: выкл.", true, () -> {
                    try{profiles.setLargeText(!largeText);largeText=profiles.snapshot().largeText();error="";}
                    catch(ProfileService.SaveFailure e){error=e.getMessage();}
                    dirty=true;
                })).width(692).height(82).padBottom(12).row();
                root.add(action(Motion.reduced() ? "Меньше анимаций: вкл." : "Меньше анимаций: выкл.", true, () -> {
                    boolean next=!Motion.reduced();
                    try{profiles.setReducedMotion(next);Motion.setReduced(profiles.snapshot().reducedMotion());error="";}
                    catch(ProfileService.SaveFailure e){Motion.setReduced(profiles.snapshot().reducedMotion());error=e.getMessage();}
                    dirty=true;
                })).width(692).height(82).padBottom(12).row();
                var p=profiles.snapshot();
                if(!DevelopmentRules.upgrades(p)){
                    boolean on=Garden.teach(p);
                    root.add(compact("tips","Подсказки первого боя: "+(on?"вкл.":"выкл."),false,()->{
                        try{profiles.tips(p.revision(),!on);error="";}catch(ProfileService.SaveFailure e){error=e.getMessage();}
                        dirty=true;
                    })).size(700,84).row();
                }
                root.add(named("save-info","Автосохранение после каждого действия в профиле. Если основной файл повреждён, игра проверит резервную копию при запуске.",.55f,true)).size(1060,98).row();
            }
            case EXIT_CONFIRM -> {
                heading(root, "Выйти из игры?");
                root.add(action("Остаться", true, navigation::back)).width(456).height(132).padBottom(20).row();
                root.add(action("Выйти", false, () -> { if (navigation.canExit()) Gdx.app.exit(); })).width(456).height(132);
            }
        }
    }
    private void begin(CampaignLevel level,Recipe elixir){chooseLoadout(Profile.Mode.CAMPAIGN,level.id,0,elixir);}
    private void chooseLoadout(Profile.Mode mode,String map,long seed,Recipe elixir){
        var owned=profiles.snapshot().progress().unlocked();
        draft.clear();
        draft.addAll(preferredLoadout!=null&&preferredLoadout.availableTo(owned)
                ?preferredLoadout.types():BattleLoadout.defaults(owned).types());
        draftPage=draft.stream().mapToInt(RosterPages::index).max().orElse(0);draftMode=mode;draftMap=map;draftSeed=seed;draftElixir=elixir;
        error="";navigation.loadout();dirty=true;
    }
    private int selectedCount(boolean flowers){return (int)draft.stream().filter(t->t.flower()==flowers).count();}
    private void toggleDraft(DefenderType type){
        error="";
        if(!profiles.snapshot().progress().unlocked().contains(type))error=DevelopmentRules.claimable(profiles.snapshot(),type)?"Вид закрыт. Заберите бесплатно в разделе Развитие / Особые.":
                "Этот вид ещё закрыт."+(type.specialist()?" Заберите в коллекции после уровня "+type.rewardLevel()+".":"");
        else if(!draft.remove(type)){
            int cap=type.flower()?BattleLoadout.MAX_FLOWERS:BattleLoadout.MAX_SLIMES;
            if(selectedCount(type.flower())>=cap)error="Все места заняты. Сначала уберите один вид.";
            else draft.add(type);
        }
        dirty=true;
    }
    private void renderLoadout(Table root){
        var p=profiles.snapshot();
        var job=draftMode==Profile.Mode.ORDER?RoyalOrder.find(draftMap):null;
        String mission=switch(draftMode){
            case CAMPAIGN->CampaignLevel.byId(draftMap).title;
            case ENDLESS->"Endless · "+CampaignLevel.byId(draftMap).title;
            case CHALLENGE->"Код "+draftSeed;
            case ORDER->job.threat()+" · "+job.road().title;
        };
        navTitle(root,"Отряд",mission);
        Table columns=new Table();
        for(boolean flowerGroup:new boolean[]{false,true}){
            Table group=new Table();
            int count=selectedCount(flowerGroup);
            int cap=flowerGroup?BattleLoadout.MAX_FLOWERS:BattleLoadout.MAX_SLIMES;
            Label countLabel=style.label((flowerGroup?"Цветы":"Слаймы")+"  "+count+" / "+cap,.75f,false);
            countLabel.setName(flowerGroup?"loadout-flowers":"loadout-slimes");
            countLabel.setAlignment(Align.left);
            // The group's header has an explicit size: an unconstrained wrapped label can
            // report an excessive preferred height and push the bottom action out of the viewport.
            if(flowerGroup)group.add(countLabel).colspan(3).width(546).height(54).left().padBottom(4).row();
            else{
                Table header=new Table();
                header.add(countLabel).width(260).left();
                var page=compact("loadout-page",RosterPages.next(draftPage),false,()->{
                    draftPage=(draftPage+1)%RosterPages.count();error="";dirty=true;
                });
                page.getLabel().setFontScale(.51f);
                header.add(page).width(278).height(54);
                group.add(header).colspan(3).width(546).height(54).padBottom(4).row();
            }
            int i=0;
            for(var type:DefenderType.values()){
                if(type.flower()!=flowerGroup||(!flowerGroup&&RosterPages.index(type)!=draftPage))continue;
                boolean owned=p.progress().unlocked().contains(type),chosen=draft.contains(type);
                String name=type.flower()?type.title().substring("Цветок ".length()):type.speciesName();
                String state=chosen?"В отряде":owned?"Добавить":"Закрыт";
                if(!type.flower()){
                    int rank=p.progress().slimeLevels().getOrDefault(type,1);
                    state=type.element().title()+" / "+(chosen?"Взят":owned?"Взять":"Закрыт");
                    if(owned)name+=" "+(rank>=10?"III":rank>=5?"II":"I");
                }
                String stats=owned?type.cost()+" маны"+(type.flower()?"":", ур. "+p.progress().slimeLevels().get(type)):"";
                if(job!=null&&owned&&!type.flower()){
                    int rank=p.progress().slimeLevels().get(type);
                    stats=type.cost()+" маны · сила "+Math.max(5,rank);
                    if(job.marked(type))state=(job.ward()==WaveSource.Ward.ASH?"Огонь 40%":"Ранг до 3")+(chosen?" / взят":" / взять");
                }
                var card=style.card(name+"\n"+state+(owned?"\n"+stats:""),chosen,owned,.40f);
                card.setName("loadout-"+type.id());
                if(job!=null&&owned&&job.marked(type)){
                    card.getLabel().setColor(DesignTokens.CTA_EDGE);
                    card.getLabel().setFontScale(.37f);
                }
                var icon=style.defenderIcon(type);
                icon.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
                if(!owned)icon.setColor(1,1,1,.45f);
                var caption=card.getLabel();card.clearChildren();card.pad(6);
                card.add(icon).size(54).padBottom(1).row();card.add(caption).expandX().fillX();
                card.addListener(new ClickListener(){
                    @Override public void clicked(InputEvent event,float x,float y){
                        if(!dirty&&displayed==Navigation.Destination.LOADOUT&&navigation.destination()==displayed)toggleDraft(type);
                    }
                });
                group.add(card).width(174).height(148).pad(4);
                if(++i%3==0)group.row();
            }
            columns.add(group).top().padRight(flowerGroup?0:28);
        }
        root.add(columns).expandY().top().row();
        String message=!error.isEmpty()?error:selectedCount(false)==0?"Выберите хотя бы одного слайма."
                :draftElixir!=null?"Эликсир "+draftElixir.title+" / "+draftElixir.effect:selectedCount(true)==0?"В отряде нет цветов. Без них не сработают синергии.":
                "Коснитесь карточки, чтобы добавить или убрать вид.";
        if(job!=null&&error.isEmpty()&&selectedCount(false)>0)message=job.hint();
        root.add(named("loadout-feedback",message,job==null?.64f:.50f,false)).width(1160).height(55).row();
        Table actions=new Table();
        actions.add(compact("loadout-auto","Автовыбор",false,()->{
            draftPage=0;draft.clear();draft.addAll(BattleLoadout.defaults(profiles.snapshot().progress().unlocked()).types());error="";dirty=true;
        })).width(290).height(90).padRight(18);
        if(job!=null)actions.add(compact("scout-squad","По разведке",false,()->{
            draftPage=0;draft.clear();draft.addAll(job.suggested());draft.retainAll(p.progress().unlocked());
            error="";dirty=true;
        })).width(290).height(90).padRight(18);
        actions.add(compact("loadout-play","В бой",selectedCount(false)>0,()->{
            if(selectedCount(false)==0){error="Выберите хотя бы одного слайма.";dirty=true;return;}
            var chosen=new BattleLoadout(draft);
            if(!chosen.availableTo(profiles.snapshot().progress().unlocked())){error="В отряде закрытый вид.";dirty=true;return;}
            dirty=true;openMode.open(draftMode,draftMap,draftSeed,draftElixir,chosen);
        })).width(360).height(90);
        root.add(actions);
    }
    private void navigateHome(){developmentMessage="";error="";confirmPurchase=false;navigation.back();}
    void navTitle(Table root,String title,String funds){
        Table bar=new Table();
        bar.add(action("Назад",false,this::navigateHome)).width(184).height(88).padRight(20);
        Emblem art=switch(displayed){
            case OAK -> Emblem.OAK; case REBIRTH -> Emblem.SEED;
            case ORDERS -> Emblem.ROYAL; case MAP,MODES -> Emblem.MAP; case COLLECTION,WORKSHOP -> Emblem.CHEST;
            case LOADOUT,TESTS -> Emblem.CROWN; case SETTINGS -> Emblem.GEAR;
            case JOURNAL -> Emblem.SCROLL; default -> Emblem.BOOK;
        };
        style.frame(bar,false);
        bar.add(style.emblem(art)).size(70).padRight(14);
        var heading=style.label(title,.86f,false);
        heading.setColor(DesignTokens.CTA_EDGE);
        bar.add(heading).expandX().left();
        var wallet=style.label(funds,.58f,false);
        float available=1160-184-20-84-heading.getPrefWidth()-38;
        if(wallet.getPrefWidth()>available)wallet.setFontScale(.58f*available/wallet.getPrefWidth());
        bar.add(wallet).right().padRight(22);
        root.add(bar).width(1160).padBottom(14).row();
    }
    Label named(String name,String value,float scale,boolean muted){
        Label l=style.label(value,scale,muted);l.setName(name);l.setWrap(true);
        switch(name){
            case "next-era","oak-title","levelReward","step-title","countdown","lab-essence","recipe-title" -> l.setColor(DesignTokens.CTA_EDGE);
            case "keep","developmentMessage","oak-message","quest-status" -> l.setColor(.69f,.95f,.77f,1);
            case "reset-status" -> l.setColor(1,.75f,.49f,1);
            default -> {}
        }
        return l;
    }
    TextButton compact(String name,String title,boolean primary,Runnable task){
        var b=action(title,primary,task);b.setName(name);b.getLabel().setFontScale(.65f);b.getLabel().setWrap(true);return b;
    }
    private Oak selectedNode=Oak.COMBAT;
    private void renderOak(Table root){
        var p=profiles.snapshot();
        navTitle(root,"Древний дуб","Семена: "+p.wallet().wisdomSeeds());
        Table body=new Table(),list=new Table(),detail=new Table();
        String[] branches={"Бой","Запасы","Магия"};
        Table tabs=new Table();
        for(int i=0;i<3;i++){
            Oak first=Oak.values()[5*i];
            tabs.add(compact("branch-"+i,branches[i],selectedNode.ordinal()/5==i,()->{
                selectedNode=first;developmentMessage="";dirty=true;
            })).width(176).height(76).padRight(6);
        }
        list.add(tabs).padBottom(10).row();
        for(Oak node:Oak.values())if(node.ordinal()/5==selectedNode.ordinal()/5){
            String state=node.owned(p)?"открыто":node.available(p)?node.cost+" сем.":"закрыто";
            list.add(compact("oak-"+node.id,node.title+"   /   "+state,node==selectedNode,()->{
                selectedNode=node;developmentMessage="";dirty=true;
            })).width(536).height(76).padBottom(7).row();
        }
        Oak node=selectedNode;
        style.frame(detail,false);detail.pad(12,18,12,18);
        var nodeTitle=new Table();
        nodeTitle.add(style.emblem(switch(node.ordinal()/5){case 0->Emblem.CROWN;case 1->Emblem.CHEST;default->Emblem.POTION;})).size(64).padRight(10);
        nodeTitle.add(named("oak-title",node.title,.80f,false)).width(460);
        detail.add(nodeTitle).height(64).row();
        detail.add(named("oak-effect",node.effect,.66f,false)).width(550).height(54).row();
        StringJoiner parents=new StringJoiner(", ");
        for(var parent:node.parents)if(!parent.owned(p))parents.add(parent.title);
        String lock=node.owned(p)?"Уже открыто":!node.available(p)?"Сначала откройте: "+parents:
                p.wallet().wisdomSeeds()<node.cost?"Не хватает семян: "+(node.cost-p.wallet().wisdomSeeds()):"";
        if(lock.isEmpty())detail.add(compact("oak-buy","Открыть за "+node.cost+" сем.",true,()->
                perform(()->profiles.learn(p.revision(),node),"Узел открыт навсегда."))).width(530).height(88).row();
        else detail.add(named("oak-lock",lock,.62f,true)).width(550).height(60).row();
        if(!developmentMessage.isEmpty())detail.add(named("oak-message",developmentMessage,.56f,true)).width(550).height(56).row();
        else detail.add(named("oak-message","",.56f,true)).height(4).row();
        var era=Era.of(p.epoch());
        detail.add(named("oak-era",era.numeral+" · "+era.title,.63f,false)).width(550).height(46).row();
        if(Oak.finished(p))detail.add(compact("rebirth","Перерождение  +"+Oak.seeds(p)+" сем.",true,()->{
            developmentMessage="";navigation.rebirth();
        })).width(530).height(94).row();
        else detail.add(named("oak-goal","После карты "+CampaignLevel.finale().number()+" — "+Oak.seeds(p)+" сем. Виды ур. 5+: "+Oak.developedSpecies(p)+". За 2-й, 3-й и 4-й вид по семени.",.6f,true)).width(550).height(100).row();
        body.add(list).top().padRight(44);body.add(detail).bottom();
        root.add(body).width(1160).top();
    }
    private void renderRebirth(Table root){
        var p=profiles.snapshot();var now=Era.of(p.epoch());var next=Era.of(p.epoch()+1);
        navTitle(root,"Перерождение","Семена: "+p.wallet().wisdomSeeds()+" + "+Oak.seeds(p));
        root.add(named("next-era",now.numeral+" · "+now.title+"   /   "+next.numeral+" · "+next.title,.70f,false)).width(1160).height(69).row();
        root.add(named("era-rules",(now==next?"Повтор эпохи. ":"")+next.rules,.62f,true)).width(1160).height(82).row();
        root.add(named("keep","Виды ур. 5+: "+Oak.developedSpecies(p)+". Бонус за виды: +"+Oak.diversityBonus(p)+" из 3. Останутся виды, семена, дуб, рекорды, настройки и доступ к режимам.",.52f,false)).width(1160).height(94).row();
        root.add(named("reset","Карта и виды с ур. 1, звёзды сбросятся. Золото: "+p.wallet().gold()+" > "+Oak.initialGold(p)+". Биомасса: "+p.wallet().biomass()+" > 0. Эссенция: "+p.laboratory().essence()+" > 0. Пропадут доход сада, награды заданий, эликсиры, коконы и таймеры.",.52f,false)).width(1160).height(128).row();
        boolean pending=p.incubator().slot()!=null||p.laboratory().job()!=null||p.meta().pendingIdleGold()>0;
        int goalGold=Garden.readyGold(p);
        String warning=goalGold>0?(pending?"Есть таймеры и задания: ":"Задания: ")+goalGold+" зол. пропадут при сбросе.":pending?"Есть незабранные ресурсы или таймеры.":"Отменить перерождение после подтверждения нельзя.";
        root.add(named("reset-status",developmentMessage.isEmpty()?warning:developmentMessage,.56f,true)).width(1160).height(58).row();
        Table actions=new Table();
        actions.add(compact("cancel-reset","Отмена",false,this::navigateHome)).width(goalGold>0?260:400).height(92).padRight(20);
        if(goalGold>0)actions.add(compact("claim-reset-goals","Забрать "+goalGold+" зол.",false,()->perform(
                ()->profiles.claimReadyGoals(p.revision()),"Золото получено. Отмените сброс, чтобы потратить его."))).width(350).height(92).padRight(20);
        actions.add(compact("confirm-reset","Переродиться",true,()->perform(()->{
            profiles.rebirth(p.revision());style.celebrateEpoch();chosenLevel=null;useElixir=null;navigation.back();
        },"Эпоха "+next.numeral+". Получено семян: "+Oak.seeds(p)))).width(goalGold>0?480:580).height(92);
        root.add(actions);
    }
    private void turnPage(int delta){
        int index=chosenLevel.ordinal()/4+delta;
        chosenLevel=CampaignLevel.values()[index*4];useElixir=null;error="";dirty=true;
    }
    private void renderMap(Table root){
        var p=profiles.snapshot();
        if(chosenLevel==null)chosenLevel=CampaignLevel.next(p.progress().clearedLevelIds());
        var levels=CampaignLevel.values();int page=chosenLevel.ordinal()/4;
        navTitle(root,chosenLevel.region(),Era.of(p.epoch()).numeral+" · Золото: "+p.wallet().gold());
        Table panel=new Table();Table list=new Table(),pages=new Table();
        if(page>0)pages.add(compact("region-prev","Ранее",false,()->turnPage(-1))).width(181).height(80);
        else pages.add().width(181);
        pages.add(style.label((page+1)+" / "+((levels.length+3)/4),.63f,true)).width(126).padLeft(38);
        if((page+1)*4<levels.length)pages.add(compact("region-next","Далее",false,()->turnPage(1))).width(181).height(80);
        else pages.add().width(181);
        list.add(pages).padBottom(9).row();
        for(int i=page*4;i<Math.min(levels.length,page*4+4);i++){
            var level=levels[i];
            boolean open=level.available(p.progress().clearedLevelIds());
            int stars=p.progress().stars(level.id);
            String title=level.number()+". "+level.title+"   "+(stars>0?stars+"/3":open?"Открыт":"Закрыт");
            var item=compact((open?"level-":"locked-")+level.id,title,chosenLevel==level,()->{
                chosenLevel=level;useElixir=null;error="";dirty=true;
            });
            if(open)style.illustrated(item,style.emblem(stars>0?Emblem.CROWN:Emblem.MAP),60,.53f);
            else item.getLabel().setFontScale(.55f);
            list.add(item).width(568).height(90).padBottom(7).row();
        }
        panel.add(list).top().padRight(24);
        Table detail=new Table();detail.top();
        style.frame(detail,false);detail.pad(15,18,18,18);
        boolean cleared=p.progress().clearedLevelIds().contains(chosenLevel.id);
        detail.add(style.label(chosenLevel.title,.83f,false)).width(520).left().padBottom(10).row();
        detail.add(named("levelReward",(cleared?"Повторная победа: ":"Первая победа: ")+Oak.gold(p,chosenLevel,!cleared)+" золота"+(Oak.biomass(p,chosenLevel,!cleared)>0?" + "+Oak.biomass(p,chosenLevel,true)+" биомассы":""),.68f,false)).width(520).left().padBottom(10).row();
        if(!chosenLevel.available(p.progress().clearedLevelIds())){
            detail.add(named("map-locked","Сначала пройдите уровень "+chosenLevel.ordinal()+".",.64f,true)).width(520).row();
            panel.add(detail).expand().top().left();root.add(panel).width(1160).expand().top();return;
        }
        if(!cleared||!chosenLevel.objective().isEmpty()){
            String unlock=p.epoch()>0&&chosenLevel.number()<=5?Era.of(p.epoch()).rules:chosenLevel.unlocks.isEmpty()?chosenLevel.objective():"Откроется: "+String.join(" и ",chosenLevel.unlocks.stream().map(DefenderType::title).toList())+(chosenLevel==CampaignLevel.TWILIGHT_GARDEN?" + Endless.":".");
            detail.add(named("levelUnlock",unlock,.58f,true)).width(520).left().padBottom(10).row();
        }
        if(cleared)detail.add(named("map-stars","Звёзды: "+p.progress().stars(chosenLevel.id)+"/3. Для трёх не допускайте прорывов.",.52f,true)).width(520).padBottom(8).row();
        if(!p.laboratory().stock().isEmpty()&&DevelopmentRules.elixir(p)){
            detail.add(elixirButton(p,false)).width(520).height(90).padBottom(8).row();
            if(useElixir!=null)detail.add(named("elixir-warning","Расходуется при входе, даже при уходе.",.60f,true)).width(520).padBottom(8).row();
        }
        if(!error.isEmpty())detail.add(named("mapError",error,.59f,true)).width(520).padBottom(8).row();
        detail.add(compact("play-level","Выбрать отряд",true,()->begin(chosenLevel,useElixir))).width(360).height(102).left().row();
        panel.add(detail).expand().top().left();root.add(panel).width(1160).expand().top();
    }
    private void renderOrders(Table root){
        var flags=profiles.snapshot().meta().tutorialFlags();
        boolean won=selectedRoad.second().won(flags);
        boolean clean=selectedRoad.first().clean(flags)&&selectedRoad.second().clean(flags);
        navTitle(root,orderLab?"Заказы · Lab":"Королевские заказы",clean?"Обе защиты чистые":won?"Награда получена":"За два боя  +"+RoyalOrder.REWARD+" золота");
        Table tabs=new Table();
        for(var road:RoyalOrder.values()){
            String mark=road.second().won(flags)?"  2/2":road.first().won(flags)?"  1/2":"";
            var tab=compact(road.key,road.title+mark,road==selectedRoad,()->{selectedRoad=road;dirty=true;});
            tab.getLabel().setFontScale(.50f);
            tabs.add(tab).size(380,78).pad(4);
        }
        root.add(tabs).row();
        Table pair=new Table();
        for(var job:List.of(selectedRoad.first(),selectedRoad.second())){
            boolean ready=!job.second()||selectedRoad.first().won(flags);
            Table card=new Table();style.frame(card,false);card.pad(14);
            var icon=style.emblem(job.clean(flags)?Emblem.CROWN:job.swarm()?Emblem.MEADOW:Emblem.MAGIC);
            Table top=new Table();
            top.add(icon).size(68).padRight(10);
            top.add(style.label((job.second()?"2. ":"1. ")+job.threat(),.72f,false));
            card.add(top).height(76).row();
            var rule=named(job.id()+"-rule",job.rule(),largeText?.54f:.50f,false);
            card.add(rule).size(514,112).row();
            String mark=job.clean(flags)?"Без прорывов":job.won(flags)?"Победа · улучши защиту":"";
            var record=style.label(mark,.50f,false);record.setColor(DesignTokens.CTA_EDGE);
            card.add(record).height(40).row();
            if(ready){
                String title=job.won(flags)?"Повторить бой":job.second()?"Сменить отряд":"Выбрать отряд";
                card.add(compact(job.id(),title,!job.won(flags),()->chooseLoadout(Profile.Mode.ORDER,job.id(),job.road().seed,null))).size(492,82);
            }else card.add(named("order-lock","После победы в первом бою",.54f,true)).size(492,82);
            pair.add(card).size(566,352).pad(9);
        }
        root.add(pair).row();
        Table terms=new Table();style.frame(terms,true);
        terms.add(named("orders-terms","Одна дорога · 165 маны · +35 за волну · без Дуба и эликсиров\nСила от ранга 5. Формы свои. Защити оба раза без прорывов ради короны.",.47f,false)).size(1130,82);
        root.add(terms);
    }
    private void renderModes(Table root){
        var p=profiles.snapshot();navTitle(root,"Испытания","Золото: "+p.wallet().gold());
        var maps=Arrays.stream(CampaignLevel.values()).filter(l->ProfileService.endlessMap(p,l)).toList();
        if(maps.isEmpty()){root.add(body("Режимы откроются после уровня 5."));return;}
        if(!maps.contains(endlessMap))endlessMap=maps.get(0);
        Table panel=new Table(),endless=new Table(),challenge=new Table();endless.top();challenge.top();
        endless.add(style.label("Бесконечный сад",.85f,false)).width(550).left().padBottom(8).row();
        endless.add(named("endless-map",endlessMap.title,.79f,false)).width(550).left().padBottom(6).row();
        Table arrows=new Table();
        arrows.add(compact("previous-map","Пред. карта",false,()->{endlessMap=maps.get(Math.floorMod(maps.indexOf(endlessMap)-1,maps.size()));dirty=true;})).width(260).height(82).padRight(10);
        arrows.add(compact("next-map","След. карта",false,()->{endlessMap=maps.get((maps.indexOf(endlessMap)+1)%maps.size());dirty=true;})).width(260).height(82);
        endless.add(arrows).left().padBottom(8).row();
        endless.add(named("endless-record","Рекорд: "+p.meta().bestEndless().getOrDefault(endlessMap.id,0)+" волн",.70f,false)).width(550).padBottom(8).row();
        endless.add(named("endless-rules",endlessMap.number()>=8?"Несколько входов. Босс каждую 10-ю волну. Награда с 3-й.":"Награда с 3-й волны. Финиш между волнами, предел 1000.",.64f,true)).width(550).padBottom(9).row();
        endless.add(compact("play-endless","Выбрать отряд",true,()->chooseLoadout(Profile.Mode.ENDLESS,endlessMap.id,0,modeElixir))).width(520).height(96).left().row();
        challenge.add(style.label("Испытание по коду",.94f,false)).width(550).left().padBottom(8).row();
        if(!ProfileService.challengeUnlocked(p)){
            challenge.add(named("challenge-lock","Победите на уровне 6, чтобы открыть испытания по коду.",.72f,true)).width(550).padBottom(12).row();
        }else{
            challenge.add(named("challenge-seed","Код: "+challengeSeed,.79f,false)).width(550).left().padBottom(6).row();
            Table codes=new Table();
            codes.add(compact("new-seed","Новый код",false,()->{long next=new Random().nextInt((int)ChallengeGenerator.MAX_SEED+1);challengeSeed=next==challengeSeed?(next+1)%(ChallengeGenerator.MAX_SEED+1):next;error="";dirty=true;})).width(260).height(82).padRight(10);
            codes.add(compact("enter-seed","Ввести код",false,this::enterSeed)).width(260).height(82);
            challenge.add(codes).left().padBottom(8).row();
            int best=p.meta().challengeBest().getOrDefault(ChallengeGenerator.key(challengeSeed),0);
            challenge.add(named("challenge-record",best==0?"Рекорд: нет":"Рекорд: "+best+" HP",.70f,false)).width(550).padBottom(8).row();
            challenge.add(named("challenge-rules","3 волны. Один код — одна карта и состав волн.",.64f,true)).width(550).padBottom(9).row();
            challenge.add(compact("play-challenge","Отряд для испытания",true,()->chooseLoadout(Profile.Mode.CHALLENGE,ChallengeGenerator.LEVEL_ID,challengeSeed,modeElixir))).width(520).height(96).left().row();
        }
        panel.add(endless).top().padRight(25);panel.add(challenge).top();root.add(panel).width(1160).expandY().top().row();
        Table actions=new Table();
        if(p.epoch()>0){
            var orders=compact("orders","Королевские заказы",true,navigation::orders);
            actions.add(style.illustrated(orders,style.emblem(Emblem.ROYAL),55,.55f)).size(490,82).padRight(12);
        }
        if(!p.laboratory().stock().isEmpty()&&DevelopmentRules.elixir(p))
            actions.add(elixirButton(p,true)).width(p.epoch()>0?625:850).height(78);
        root.add(actions).padTop(6).row();
        if(!error.isEmpty())root.add(named("modes-error",error,.60f,true)).width(1160).padTop(6);
    }
    private void enterSeed(){
        Gdx.input.getTextInput(new Input.TextInputListener(){
            @Override public void input(String value){Gdx.app.postRunnable(()->{
                if(navigation.destination()!=Navigation.Destination.MODES)return;
                try{long next=Long.parseLong(value.trim());ChallengeGenerator.check(next);challengeSeed=next;error="";}
                catch(IllegalArgumentException ex){error="Введите целое число от 0 до 999999999.";}
                dirty=true;
            });}
            @Override public void canceled(){}
        },"Код испытания",Long.toString(challengeSeed),"0-999999999");
    }
    private void developmentTabs(Table root,boolean workshop){
        Table tabs=new Table();
        tabs.add(style.illustrated(compact("collection-tab","Коллекция",!workshop,()->{developmentMessage="";confirmPurchase=false;navigation.collection();dirty=true;}),style.emblem(Emblem.BOOK),46,.54f)).width(260).height(78).padRight(12);
        if(DevelopmentRules.incubator(profiles.snapshot())){
            tabs.add(tab("workshop-tab","Магазин",WorkshopPage.SHOP,workshop)).width(260).height(78).padRight(12);
            tabs.add(tab("incubator-tab","Инкубатор",WorkshopPage.SLOT,workshop)).width(280).height(78).padRight(12);
            tabs.add(tab("elixir-tab","Лаборатория",WorkshopPage.ELIXIR,workshop)).width(320).height(78);
        }
        root.add(tabs).width(1160).left().padBottom(10).row();
    }
    private String damage(double value){return String.format(Locale.ROOT,"%.2f",value).replace('.',',');}
    private void perform(Runnable action,String success){
        try{action.run();developmentMessage=success;}catch(ProfileService.SaveFailure e){developmentMessage=e.getMessage();}
        dirty=true;
    }
    private void renderCollection(Table root){
        var p=profiles.snapshot();navTitle(root,"Развитие","Золото: "+p.wallet().gold()+"   Биомасса: "+p.wallet().biomass());developmentTabs(root,false);
        Table panel=new Table(),list=new Table(),details=new Table();list.top();details.top();
        Table category=new Table();
        for(var first:List.of(DefenderType.FIRE_SLIME,DefenderType.EMBER,DefenderType.NATURE_FLOWER)){
            boolean extra=first.specialist();
            String tab=first.flower()?"flowers":extra?"specials":"slimes";
            String title=first.flower()?"Цветы":extra?"Особые":"Базовые";
            if(extra&&Arrays.stream(DefenderType.values()).anyMatch(t->DevelopmentRules.claimable(p,t)))title+=" +";
            var button=compact(tab,title,first.flower()==flowers&&extra==chosenType.specialist(),()->{
                flowers=first.flower();chosenType=first;developmentMessage="";dirty=true;
            });
            button.getLabel().setFontScale(.51f);
            category.add(button).width(156).height(70).padRight(6);
        }
        list.add(category).colspan(2).padBottom(8).row();
        int page=RosterPages.index(chosenType);
        int i=0;
        for(var type:DefenderType.values()){
            if(type.flower()!=flowers||RosterPages.index(type)!=page)continue;
            boolean owned=p.progress().unlocked().contains(type);
            String name=flowers?type.title().substring("Цветок ".length()):type.speciesName();
            String state=owned?(flowers?"Открыт":"Ур. "+p.progress().slimeLevels().get(type))
                    :DevelopmentRules.claimable(p,type)?"Получить":"Закрыт";
            var tile=compact("type-"+type.id(),name+"\n"+state,type==chosenType,()->{chosenType=type;developmentMessage="";dirty=true;});
            var portrait=style.defenderIcon(type);
            if(!owned && !DevelopmentRules.claimable(p,type))portrait.setColor(.76f,.81f,.86f,.78f);
            style.illustrated(tile,portrait,68,.44f);
            list.add(tile).width(238).height(94).padRight(8).padBottom(8);
            if(++i%2==0)list.row();
        }
        if(page>0&&RosterPages.count()>2){
            if(i%2!=0)list.row();
            int next=page+1==RosterPages.count()?1:page+1;
            list.add(compact("special-next","Особые "+page+" / "+(RosterPages.count()-1)+"   Далее",false,()->{
                chosenType=RosterPages.slimes(next).get(0);developmentMessage="";dirty=true;
            })).colspan(2).size(480,64);
        }
        panel.add(list).top().padRight(26);
        var t=chosenType;boolean owned=p.progress().unlocked().contains(t);
        int rank=p.progress().slimeLevels().getOrDefault(t,1);
        Table head=new Table();
        head.add(style.defenderIcon(t)).size(76).padRight(18);
        head.add(style.label(t.speciesName(),.80f,false)).left();
        details.add(head).height(64).left().row();
        if(!flowers){
            String forms=rank>=10?"I, II, III":rank>=5?"I, II  ·  III с ур. 10":"I  ·  II с ур. 5, III с ур. 10";
            var rarity=named("rarity",t.element().title()+"   /   "+t.rarity().title,.57f,true);
            rarity.setColor(MenuStyle.rarity(t.rarity()));
            details.add(rarity).width(620).height(36).row();
            details.add(named("ability",t.ability(),.51f,false)).width(620).height(58).row();
            details.add(named("damage","Урон: "+damage(Oak.damage(p)*DevelopmentRules.damage(t,rank))+"   Радиус: "+t.radius()+"   Мана: "+t.cost(),.53f,false)).width(620).height(37).row();
            details.add(named("forms","Формы: "+forms+(owned&&rank<5&&Oak.developedSpecies(p)>0&&Oak.diversityBonus(p)<3?" · Ур. 5: +1 семя":"") ,.47f,true)).width(620).height(37).row();
            if(owned&&rank<10&&DevelopmentRules.upgrades(p)){
                int price=Oak.upgrade(p,rank);
                details.add(named("upgradePreview","Улучшить: ур. "+rank+" до "+(rank+1)+"   Урон "+damage(Oak.damage(p)*DevelopmentRules.damage(t,rank+1)),.54f,false)).width(620).height(40).row();
                Table pay=new Table();
                if(p.wallet().gold()>=price)pay.add(compact("upgrade","За "+price+" золота",true,()->perform(()->profiles.upgrade(p.revision(),t),"Уровень повышен."))).size(290,80);
                else pay.add(named("upgradeLocked","Не хватает "+(price-p.wallet().gold())+" золота",.48f,true)).size(290,80);
                if(rank<DevelopmentRules.rankForForm(2)){
                    int bio=DevelopmentRules.biomassCost(rank);
                    if(p.wallet().biomass()>=bio)pay.add(compact("upgrade-bio","За "+bio+" биомассы",false,
                        ()->perform(()->profiles.upgradeWithBiomass(p.revision(),t),"Уровень повышен за биомассу."))).size(300,80).padLeft(12);
                    else pay.add(named("bio-locked","Не хватает "+(bio-p.wallet().biomass())+" биомассы",.48f,true)).size(300,80).padLeft(12);
                }
                details.add(pay).height(80).left().row();
            }else if(owned)details.add(named("rank",rank==10?"Максимальный уровень":"Улучшения откроются после уровня 1.",.56f,true)).width(620).height(50).row();
        }else details.add(named("flowerStats","Мана: "+t.cost()+"   Аура: 8 соседних клеток",.6f,false)).width(620).height(54).row();
        if(!owned){
            int stage=t.specialist()?t.rewardLevel():Arrays.stream(CampaignLevel.values()).filter(l->l.unlocks.contains(t)).findFirst().orElseThrow().number();
            if(DevelopmentRules.claimable(p,t))
                details.add(compact("claim","Получить бесплатно",true,()->perform(()->profiles.claimSpecies(p.revision(),t),"Вид добавлен в коллекцию."))).width(500).height(80).left().row();
            else details.add(named("unlockCondition","Бесплатно после уровня "+stage+" · "+CampaignLevel.values()[stage-1].title,.55f,true)).width(620).height(72).row();
        }
        if(!developmentMessage.isEmpty())details.add(named("developmentMessage",developmentMessage,.52f,false)).width(620).height(50).row();
        panel.add(details).expand().top().left();root.add(panel).width(1160).expand().top();
    }
    private enum WorkshopPage { SHOP, SLOT, ELIXIR }
    private WorkshopPage page=WorkshopPage.SHOP;
    private Cocoon offer=Cocoon.MEADOW;
    private Label countdown;
    private long lastSecond=-1;
    private TextButton tab(String id,String title,WorkshopPage target,boolean workshop){
        var tab=compact(id,title,workshop&&page==target,()->{
            page=target;confirmPurchase=false;developmentMessage="";navigation.workshop();dirty=true;
        });
        return style.illustrated(tab,style.emblem(switch(target){
            case SHOP->Emblem.CHEST;case SLOT->Emblem.MAGIC;case ELIXIR->Emblem.POTION;
        }),46,.54f);
    }
    private void renderWorkshop(Table root){
        var p=profiles.snapshot();
        navTitle(root,"Развитие","Золото: "+p.wallet().gold()+"   Биомасса: "+p.wallet().biomass());
        developmentTabs(root,true);
        Table panel=new Table();
        if(page==WorkshopPage.SHOP)renderShop(panel,p);
        else if(page==WorkshopPage.SLOT)renderSlot(panel,p);
        else renderElixir(panel,p);
        root.add(panel).width(1160).expand().top().row();
        root.add(named("developmentMessage",developmentMessage,.56f,false)).width(1160).height(44).left();
    }
    private static String duration(Profile p,Cocoon kind){
        int minutes=DevelopmentRules.cocoonMinutes(p,kind);
        return minutes<60?minutes+" мин":minutes/60+" ч";
    }
    private void renderShop(Table panel,Profile p){
        Table list=new Table(),details=new Table();
        for(var kind:Cocoon.values()){
            var button=compact("offer-"+kind.name(),kind.title+"\n"+Oak.cocoon(p,kind)+" золота / "+duration(p,kind),kind==offer,()->{
                offer=kind;confirmPurchase=false;developmentMessage="";dirty=true;
            });
            style.illustrated(button,style.emblem(Emblem.valueOf(kind.name())),72,.48f);
            list.add(button).width(350).height(94).padBottom(9).row();
        }
        details.add(named("odds","Редкость и шанс   /   за повтор   /   виды",.56f,true)).width(775).padBottom(6).row();
        for(var tier:DefenderType.Rarity.values()){
            var species=Cocoon.pool(tier);
            int chance=offer.percent(tier);
            String each=species.size()>1?" (по "+String.format(Locale.ROOT,"%.2f",chance/(double)species.size()).replace(".",",")+"%)":"";
            String names=String.join(", ",species.stream().map(DefenderType::speciesName).toList());
            var line=new Table();
            var tierLabel=named("tier-"+tier,tier.title+" "+chance+"%",.5f,false);
            tierLabel.setColor(MenuStyle.rarity(tier));line.add(tierLabel).width(255).left();
            line.add(named("duplicate-"+tier,"+"+Cocoon.biomass(tier),.5f,false)).width(90).left();
            line.add(named("pool-"+tier,names+each,.45f,true)).width(430).left();
            details.add(line).height(tier==DefenderType.Rarity.COMMON?94:49).row();
        }
        panel.add(list).top().padRight(25);panel.add(details).top().row();
        Table actions=new Table();var kind=offer;
        if(!kind.available())actions.add(named("unavailable","Нет видов одной из редкостей.",.6f,true)).width(770);
        else if(p.wallet().gold()<Oak.cocoon(p,kind))actions.add(named("hatchPrice","Не хватает золота: "+(Oak.cocoon(p,kind)-p.wallet().gold()),.6f,true)).width(770);
        else if(confirmPurchase){
            actions.add(compact("cancel-hatch","Отмена",false,()->{confirmPurchase=false;dirty=true;})).width(290).height(82).padRight(18);
            actions.add(compact("confirm-hatch","Купить за "+Oak.cocoon(p,kind)+" золота",true,()->{
                confirmPurchase=false;
                perform(()->profiles.buyCocoon(p.revision(),kind),kind.title+" кокон в запасе. Запустите его в инкубаторе.");
            })).width(460).height(82);
        }else{
            actions.add(compact("hatch","Купить кокон за "+Oak.cocoon(p,kind)+" золота",true,()->{
                confirmPurchase=true;developmentMessage="";dirty=true;
            })).width(550).height(82);
        }
        actions.add(named("inventory","В запасе: "+p.incubator().count(kind),.61f,false)).width(290).padLeft(30);
        panel.add(actions).colspan(2).padTop(6).row();
    }
    private void renderSlot(Table panel,Profile p){
        var inventory=p.incubator();var slot=inventory.slot();
        var stock=new Table();var current=new Table();
        stock.add(style.label("Запас коконов",.74f,false)).left().padBottom(12).row();
        for(var kind:Cocoon.values()){
            String title=kind.title+" / "+inventory.count(kind);
            if(slot==null&&inventory.count(kind)>0)
                stock.add(compact("start-"+kind.name(),title+"   "+duration(p,kind)+" / Старт",true,()->perform(
                        ()->profiles.startCocoon(p.revision(),kind),"Кокон отправлен в инкубатор."))).width(525).height(88).padBottom(8).row();
            else stock.add(named("stock-"+kind.name(),title+"   "+duration(p,kind),.62f,true)).width(525).height(88).padBottom(8).row();
        }
        current.add(style.emblem(slot==null?Emblem.SPROUT:Emblem.valueOf(slot.kind().name()))).size(142).padBottom(7).row();
        if(slot==null){
            current.add(named("slot","Ячейка свободна",.78f,false)).width(565).row();
            current.add(named("hint","Купите кокон в магазине и выберите его в запасе. Одновременно растёт один слайм.",.62f,true)).width(565).padTop(18).row();
        }else{
            current.add(named("slot",slot.kind().title+" кокон",.8f,false)).width(565).row();
            if(slot.ready(profiles.now())){
                current.add(compact("claim-cocoon","Забрать слайма",true,()->{
                    try{
                        var h=profiles.claimCocoon(p.revision());
                        developmentMessage=h.type().speciesName()+(h.duplicate()?" / повтор, +"+h.creditedBiomass()+" биомассы":" / новый вид открыт!");
                        if(h.overflow()>0)developmentMessage+=" Лимит, потеряно "+h.overflow()+".";
                    }catch(ProfileService.SaveFailure e){developmentMessage=e.getMessage();}
                    dirty=true;
                })).width(500).height(96).padTop(18).row();
            }else{
                countdown=named("countdown","",.8f,false);lastSecond=-1;
                current.add(countdown).width(565).padTop(16).row();
                current.add(named("offline","Можно закрыть игру. Заберите слайма, когда таймер закончится.",.6f,true)).width(565).padTop(16).row();
            }
        }
        panel.add(stock).top().padRight(45);panel.add(current).top();
    }
    private void updateTimer(){
        if(countdown==null)return;
        var p=profiles.snapshot();long now=profiles.now();
        long left=page==WorkshopPage.ELIXIR?p.laboratory().job().secondsLeft(now):p.incubator().slot().secondsLeft(now);
        if(left==0){dirty=true;return;}
        if(left!=lastSecond){
            lastSecond=left;
            countdown.setText(String.format(Locale.ROOT,"Осталось %02d:%02d:%02d",left/3600,left/60%60,left%60));
        }
    }
    private Recipe selectedRecipe=Recipe.COMPOST;
    private void renderElixir(Table panel,Profile p){
        var lab=p.laboratory();var job=lab.job();
        Table recipes=new Table(),detail=new Table();
        for(var r:Recipe.values()){
            String count=r==Recipe.COMPOST?"":("   "+lab.count(r)+" / 3");
            var icon=style.emblem(switch(r){
                case COMPOST -> Emblem.BERRIES;
                case POWER -> Emblem.POTION;
                case HEART -> Emblem.SPROUT;
                case ABUNDANCE -> Emblem.GOLD;
                case RESONANCE -> Emblem.ESSENCE;
            });
            recipes.add(style.illustrated(compact("recipe-"+r.name(),r.title+count,selectedRecipe==r,()->{
                selectedRecipe=r;developmentMessage="";dirty=true;
            }),icon,50,.58f)).width(422).height(72).padBottom(7).row();
        }
        var r=selectedRecipe;
        var essence=new Table();
        essence.add(style.emblem(Emblem.ESSENCE)).size(48).padRight(12);
        essence.add(named("lab-essence","Эссенция: "+lab.essence(),.68f,true)).width(580);
        detail.add(essence).height(46).left().row();
        detail.add(named("recipe-title",r.title+"   /   "+DevelopmentRules.recipeMinutes(p,r)+" мин",.76f,false)).width(660).height(57).row();
        detail.add(named("recipe-cost","Нужно: "+Oak.price(p,r),.61f,true)).width(660).height(42).row();
        detail.add(named("recipe-result",r==Recipe.COMPOST?"Выход: 5 эссенции для эликсиров":r.effect+" на один бой",.62f,false)).width(660).height(58).row();
        boolean ready=job!=null&&job.secondsLeft(profiles.now())==0;
        if(job!=null){
            detail.add(named("lab-current",(ready?"Готово: ":"В работе: ")+job.recipe().title,.62f,true)).width(660).height(50).row();
            if(ready){
                detail.add(compact("lab-claim","Забрать: "+job.recipe().title,true,()->perform(
                        ()->profiles.claimRecipe(p.revision(),job.id()),job.recipe()==Recipe.COMPOST?
                            "Получено 5 эссенции. Выберите рецепт эликсира.":
                            "Готов эликсир "+job.recipe().title+". Выберите его перед боем."))).width(620).height(90).row();
            }else{
                countdown=named("lab-clock","",.72f,false);lastSecond=-1;
                detail.add(countdown).width(660).height(64).row();
            }
        }
        String reason="";
        if(!DevelopmentRules.elixir(p))reason="Откроется после уровня 3.";
        else if(r==Recipe.RESONANCE&&!DevelopmentRules.alchemy(p))reason="Нужен узел Наследия «Алхимия».";
        else if(job!=null)reason=ready?"Заберите результат, чтобы освободить ячейку.":"Заказ завершится и при закрытой игре.";
        else if(lab.full(r))reason="Запас заполнен. Используйте эликсир в бою.";
        else if(r==Recipe.COMPOST&&p.wallet().biomass()<Oak.compost(p))reason="Биомассу дают победы и повторы из коконов.";
        else if(r!=Recipe.COMPOST&&lab.essence()<r.cost)reason="Сначала приготовьте компост.";
        if(!reason.isEmpty())detail.add(named("lab-hint",reason,.53f,true)).width(660).height(54).row();
        else detail.add(compact("lab-start","Начать за "+Oak.price(p,r),true,()->perform(
                ()->profiles.startRecipe(p.revision(),r),"Запущено: "+r.title+". Можно продолжать игру."))).width(610).height(92).padTop(25).row();
        panel.add(recipes).top().padRight(42);panel.add(detail).top();
    }
    private Recipe nextElixir(Profile p,Recipe current){
        for(var r:Recipe.values())if((current==null||r.ordinal()>current.ordinal())&&p.laboratory().count(r)>0)return r;
        return null;
    }
    private TextButton elixirButton(Profile p,boolean modes){
        var chosen=modes?modeElixir:useElixir;
        String label=chosen==null?"Эликсир: нет / выбрать":chosen.title+" ("+p.laboratory().count(chosen)+") / "+chosen.effect;
        if(modes&&chosen!=null)label+=" / расход при входе";
        var button=compact(modes?"mode-elixir":"elixir-toggle",label,chosen!=null,()->{
            if(modes)modeElixir=nextElixir(p,chosen);else useElixir=nextElixir(p,chosen);
            dirty=true;
        });
        button.getLabel().setFontScale(.56f);
        return button;
    }
    private void heading(Table root, String title) {
        root.add(style.label(title, 1.18f, false)).padBottom(30).row();
    }
    private Label body(String value) {
        Label label = style.label(value, largeText ? 0.86f : 0.70f, true);
        label.setWrap(true);
        label.setAlignment(Align.left);
        return label;
    }
    private TextButton testAction(String value,Runnable open) {
        TextButton button=action(value,false,()->{dirty=true;open.run();});
        button.getLabel().setFontScale(.50f);
        return button;
    }
    private TextButton action(String value, boolean primary, Runnable callback) {
        TextButton button = style.button(value, primary);
        button.setName(value);
        button.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event, float x, float y) {
                // Ignore stale actors after an earlier event requested a route change.
                if (!dirty && displayed == navigation.destination()) callback.run();
            }
        });
        return button;
    }
    @Override public void render(float delta) {
        updateViewport();
        if (dirty || displayed != navigation.destination()) rebuild();
        updateTimer();updateStatus();
        ScreenUtils.clear(MenuStyle.BACKGROUND);
        viewport.apply();
        int region=chosenLevel==null?0:chosenLevel.crystal()?2:chosenLevel.forest()?1:0;
        style.backdrop(stage,loaded.ready()?displayed:Navigation.Destination.SETTINGS,region,delta);
        stage.act(Math.min(delta, 1f/15f));
        stage.draw();
    }
    @Override public void dispose() { stage.dispose(); }
}
