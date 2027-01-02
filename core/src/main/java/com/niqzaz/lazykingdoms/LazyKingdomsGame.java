package com.niqzaz.lazykingdoms;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.niqzaz.lazykingdoms.screens.FoundationScreen;
import com.niqzaz.lazykingdoms.battle.BattleLoadout;
import com.niqzaz.lazykingdoms.screens.PreparationScreen;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.profile.*;
import com.niqzaz.lazykingdoms.ui.MenuStyle;
import com.niqzaz.lazykingdoms.ui.Motion;
import java.nio.file.Path;

/** Owns assets and the single profile command service; transitions are deferred to the render thread. */
public final class LazyKingdomsGame extends Game {
    private AssetManager assets;
    private MenuStyle menuStyle;
    private ProfileService profiles;
    private SaveRepository.Loaded loaded;
    private final Path testDirectory;
    private boolean legacyLargeText,orderLab;
    private Path profileRoot;
    private enum Target { SWITCH_PROFILE, HOME, MODES_HOME, TESTS_HOME, NEXT_MAP, PREPARATION, SYNERGY_TEST, ROUTE_TEST, BOSS_TEST, PILOT_TEST, RELOAD, RESET_CORRUPT }
    private Target pending;
    private Profile.Mode selectedMode=Profile.Mode.CAMPAIGN;
    private String selectedMap;
    private long selectedSeed;
    private Recipe selectedElixir;
    private BattleLoadout selectedLoadout,lastLoadout;
    private PilotMap selectedPilot;
    public LazyKingdomsGame(){this(null);}
    /** Desktop smoke supplies an isolated temp directory, never touching real player saves. */
    public LazyKingdomsGame(Path testDirectory){this(testDirectory,System::currentTimeMillis);}
    private final java.util.function.LongSupplier clock;
    public LazyKingdomsGame(Path testDirectory,java.util.function.LongSupplier clock){
        this.testDirectory=testDirectory;this.clock=clock;
    }
    @Override public void create() {
        assets=new AssetManager();assets.load("ui/nunito.fnt",BitmapFont.class);assets.finishLoading();
        BitmapFont font=assets.get("ui/nunito.fnt",BitmapFont.class);
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        menuStyle=new MenuStyle(font);
        legacyLargeText=Gdx.app.getPreferences("lazykingdoms-ui").getBoolean("largeText",false);
        profileRoot=testDirectory==null?Gdx.files.local("lazykingdoms-profile").file().toPath():testDirectory;
        profiles=new ProfileService(new SaveRepository(profileRoot),clock);loaded=profiles.open(legacyLargeText,false);
        Motion.setReduced(loaded.ready()&&loaded.profile().reducedMotion());
        setScreen(homeScreen());
    }
    private FoundationScreen homeScreen(){
        var menu=new FoundationScreen(menuStyle,profiles,loaded,lastLoadout,
                (mode,map,seed,elixir,loadout)->{selectedMode=mode;selectedMap=map;selectedSeed=seed;selectedElixir=elixir;selectedLoadout=loadout;pending=Target.PREPARATION;},()->pending=Target.SYNERGY_TEST,()->pending=Target.ROUTE_TEST,()->pending=Target.BOSS_TEST,
                pilot->{selectedPilot=pilot;pending=Target.PILOT_TEST;},()->pending=Target.RELOAD,()->pending=Target.RESET_CORRUPT);
        if(testDirectory!=null||Gdx.files.internal("orders-lab.txt").exists())
            menu.enableOrderLab(orderLab,()->pending=Target.SWITCH_PROFILE);
        return menu;
    }
    private void accrue(boolean leaving){
        try{profiles.background(leaving);}
        catch(ProfileService.SaveFailure failure){
            if(getScreen() instanceof FoundationScreen menu)menu.showError(failure.getMessage());
            else Gdx.app.error("Garden",failure.getMessage());
        }
    }
    @Override public void pause(){if(menuStyle!=null)menuStyle.audio.pause();super.pause();accrue(true);}
    @Override public void resume(){accrue(false);super.resume();if(menuStyle!=null)menuStyle.audio.resume();}
    @Override public void render(){
        if(pending!=null){
            Target target=pending;pending=null;Screen old=getScreen();Screen next=null;
            try{
                if(target==Target.SWITCH_PROFILE){
                    var store=orderLab?new SaveRepository(profileRoot):OrderLab.repository(profileRoot);
                    var service=new ProfileService(store,clock);
                    var state=service.open(!orderLab?false:legacyLargeText,false);
                    if(!state.ready())throw new ProfileService.SaveFailure("Не удалось открыть профиль.");
                    profiles=service;loaded=state;orderLab=!orderLab;lastLoadout=null;
                    Motion.setReduced(state.profile().reducedMotion());
                    var menu=homeScreen();
                    if(orderLab)menu.openOrders();
                    next=menu;
                }else if(target==Target.RELOAD||target==Target.RESET_CORRUPT){
                    loaded=profiles.open(legacyLargeText,target==Target.RESET_CORRUPT);lastLoadout=null;next=homeScreen();
                    Motion.setReduced(loaded.ready()&&loaded.profile().reducedMotion());
                }else if(target==Target.HOME||target==Target.MODES_HOME||target==Target.TESTS_HOME||target==Target.NEXT_MAP){
                    loaded=new SaveRepository.Loaded(SaveRepository.LoadStatus.READY,profiles.snapshot(),profiles.notice());var menu=homeScreen();
                    if(target==Target.MODES_HOME)menu.restoreModes(selectedMode,selectedMap,selectedSeed);
                    if(target==Target.NEXT_MAP)menu.openNext();
                    if(target==Target.TESTS_HOME)menu.openTests();
                    next=menu;
                }else{
                    boolean routeTest=target==Target.ROUTE_TEST;
                    boolean bossTest=target==Target.BOSS_TEST;
                    boolean pilotTest=target==Target.PILOT_TEST;
                    boolean lab=routeTest||bossTest||pilotTest||target==Target.SYNERGY_TEST;
                    LevelLayout level;WaveSource waves;boolean fallback=false;
                    if(pilotTest){
                        var setup=selectedPilot.load(path->Gdx.files.internal(path).readString("UTF-8"));
                        level=setup.layout();waves=setup.waves();
                    }else if(!lab&&selectedMode==Profile.Mode.ORDER){
                        var job=RoyalOrder.find(selectedMap);
                        level=job.layout();waves=job;
                    }else if(!lab&&selectedMode==Profile.Mode.CHALLENGE){
                        var plan=ChallengeGenerator.generate(selectedSeed);level=plan.layout();waves=WaveSource.fixed(plan.waves());fallback=plan.fallback();
                    }else{
                        level=LevelLayout.parse(Gdx.files.internal(bossTest?"levels/boss_garden.json":routeTest?"levels/junction_garden.json":lab?"levels/synergy_garden.json":"levels/"+selectedMap+".json").readString("UTF-8"));
                        waves=!lab&&selectedMode==Profile.Mode.ENDLESS?new EndlessWaves(level.grid().routeCount()):
                            WaveSource.fixed(WaveCatalog.parse(Gdx.files.internal(bossTest?"levels/boss_waves.json":routeTest?"levels/junction_waves.json":"levels/waves.json").readString("UTF-8"),level.waveIds()));
                    }
                    if(!lab&&selectedMode==Profile.Mode.CAMPAIGN){
                        Era era=Era.of(profiles.snapshot().epoch());
                        var paced=CampaignPacing.prepare(era,level,waves);
                        level=paced.layout();waves=paced.waves();
                    }
                    Profile.Run run=lab?null:profiles.beginSelected(selectedMode,level.id(),selectedSeed,selectedElixir,selectedLoadout);
                    if(!lab)lastLoadout=selectedLoadout;
                    profiles.clearNotice();
                    next=new PreparationScreen(menuStyle,()->pending=pilotTest?Target.TESTS_HOME:lab||run.mode()==Profile.Mode.CAMPAIGN?Target.HOME:Target.MODES_HOME,()->pending=Target.NEXT_MAP,level,profiles,run,waves,fallback,lab?null:selectedLoadout);
                }
            }catch(ProfileService.SaveFailure e){
                if(old instanceof FoundationScreen menu)menu.showError(e.getMessage());else throw e;
            }
            if(next!=null){setScreen(next);if(old!=null)old.dispose();}
        }
        super.render();
    }
    @Override public void dispose(){
        if(getScreen()!=null){getScreen().hide();getScreen().dispose();}
        if(menuStyle!=null)menuStyle.dispose();if(assets!=null)assets.dispose();
    }
}
