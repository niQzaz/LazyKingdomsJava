package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.battle.*;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.profile.Profile.Status.VICTORY;

/** Plays production waves. Only the offline clock is advanced, never a balance or victory. */
public class AlphaJourneyTest {
    @Rule public TemporaryFolder folder=new TemporaryFolder();
    private final AtomicLong clock=new AtomicLong(1_800_000_000_000L);
    private ProfileService service;
    private Path dir;
    private Synergies links;
    private final Map<CampaignLevel,LevelLayout> layouts=new EnumMap<>(CampaignLevel.class);
    private final Map<CampaignLevel,WaveSource> waves=new EnumMap<>(CampaignLevel.class);
    private Profile p(){return service.snapshot();}
    private long rev(){return p().revision();}
    private void load(){
        service=new ProfileService(new SaveRepository(dir),clock::get);
        assertTrue(service.open(false,false).ready());
    }
    @Before public void setup()throws Exception{
        dir=folder.newFolder().toPath();load();
        var assets=Path.of("../assets");
        links=SynergyCatalog.parse(Files.readString(assets.resolve("content/synergies-v2.json")));
        String data=Files.readString(assets.resolve("levels/waves.json"));
        for(var level:CampaignLevel.values()){
            var map=LevelLayout.parse(Files.readString(assets.resolve("levels/"+level.id+".json")));
            assertEquals(level.id,map.id());
            layouts.put(level,map);waves.put(level,WaveSource.fixed(WaveCatalog.parse(data,map.waveIds())));
        }
    }
    enum Policy { JOURNEY, ONLY_START, FIRE, SCATTER, RANK5 }
    private record Result(BattleSimulation battle,int ticks,int count){}
    private Result play(CampaignLevel level,Era era,Policy policy,long seed,BattleLoadout roster,Recipe active){
        return play(level,era,policy,seed,roster,active,999,false);
    }
    private Result play(CampaignLevel level,Era era,Policy policy,long seed,BattleLoadout roster,Recipe active,int startCap,boolean support){
        var map=era.layout(layouts.get(level));var grid=map.grid();
        var source=era.waves(map,waves.get(level));
        // Test-only experiment. The first two wave rewards refund the exact withheld amount.
        int withheld=Math.max(0,map.startingMana()-startCap);
        if(withheld>0){
            var adjusted=new ArrayList<WaveCatalog.Wave>();
            assertTrue(source.count()>=3);
            for(int i=0;i<source.count();i++){
                var w=source.wave(i);
                int add=i==0?withheld/2:i==1?withheld-withheld/2:0;
                adjusted.add(new WaveCatalog.Wave(w.id(),w.groups(),w.manaReward()+add));
            }
            assertEquals(Era.SPRING,era);
            source=WaveSource.fixed(adjusted);
        }
        var ranks=policy==Policy.JOURNEY?p().progress().slimeLevels():Map.of(FIRE_SLIME,policy==Policy.RANK5?5:1);
        var board=new PreparationBoard(grid,map.startingMana()-withheld+Oak.mana(p()),roster.types(),ranks);
        var sim=new BattleSimulation(board,map.heartHP()+Oak.heart(p()),source,links,seed,ranks,false,active,Oak.damage(p()),Oak.aura(p()),era);
        List<Cell> cells=new ArrayList<>();
        for(int x=0;x<grid.width();x++)for(int y=0;y<grid.height();y++){
            var c=new Cell(x,y);if(grid.buildable(c))cells.add(c);
        }
        cells.sort(Comparator.comparingLong(c->-grid.routes().stream().flatMap(List::stream)
            .filter(r->Math.hypot(r.col()-c.col(),r.row()-c.row())<=FIRE_SLIME.radius()).count()));
        if(policy==Policy.SCATTER)Collections.shuffle(cells,new Random(seed));
        int ticks=0;
        if(policy==Policy.JOURNEY||support){
            Cell first=cells.get(0);
            assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,first));
            Cell flower=cells.stream().filter(c->Synergies.adjacent(c,first)).findFirst().orElseThrow();
            assertEquals(PreparationBoard.Outcome.OK,board.place(NATURE_FLOWER,flower));
            if(roster.types().contains(WATER_SLIME)){
                var water=cells.stream().filter(c->board.at(c)==null).findFirst().orElseThrow();
                assertEquals(PreparationBoard.Outcome.OK,board.place(WATER_SLIME,water));
            }
        }
        for(int i=0;i<source.count();i++){
            if(policy!=Policy.ONLY_START||i==0){
                for(var c:cells)if(board.mana()>=FIRE_SLIME.cost()&&board.at(c)==null)
                    assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,c));
            }
            assertTrue(sim.start());
            int budget=18000;
            while(sim.phase()==Phase.RUNNING&&budget-->0){sim.step();ticks++;}
            assertNotEquals(level.id,Phase.RUNNING,sim.phase());
            if(sim.phase()==Phase.DEFEAT)break;
        }
        return new Result(sim,ticks,board.snapshot().units().size());
    }
    private void victory(CampaignLevel level,Recipe active){
        var roster=new BattleLoadout(level.number()==1?Set.of(FIRE_SLIME,NATURE_FLOWER):Set.of(FIRE_SLIME,NATURE_FLOWER,WATER_SLIME));
        var run=service.beginSelected(Profile.Mode.CAMPAIGN,level.id,0,active,roster);
        var result=play(level,Era.of(run.epoch()),Policy.JOURNEY,run.seed(),roster,active);
        var sim=result.battle();assertEquals(level.id,Phase.VICTORY,sim.phase());
        var receipt=service.finishRun(run,sim);long revision=rev();
        assertEquals(receipt,service.finishRun(run,sim));assertEquals(revision,rev());
        System.out.printf("PLAY %d %s hp=%d ticks=%d units=%d gold=%d biomass=%d%n",run.epoch(),level.id,
                sim.snapshot().heart(),result.ticks(),result.count(),p().wallet().gold(),p().wallet().biomass());
    }
    private void recipe(Recipe recipe){
        service.startRecipe(rev(),recipe);var job=p().laboratory().job();
        clock.addAndGet(recipe.duration());load();service.claimRecipe(rev(),job.id());
        assertThrows(ProfileService.SaveFailure.class,()->service.claimRecipe(rev(),job.id()));
    }
    @Test public void firstLaunchToAutumnOnOneProfile(){
        String id=p().profileId();
        assertTrue(Garden.teach(p()));
        for(var level:CampaignLevel.values()){
            victory(level,level==CampaignLevel.GROVE_HEART?Recipe.POWER:null);
            switch(level){
                case QUIET_PATH -> {
                    service.claimGoal(rev(),Garden.Goal.FIRST);
                    service.buyCocoon(rev(),Cocoon.MEADOW);service.startCocoon(rev(),Cocoon.MEADOW);
                    service.upgrade(rev(),FIRE_SLIME);assertEquals(95,p().wallet().gold());
                    service.background(true);clock.addAndGet(1_800_000L);load();
                    service.claimIdle(rev());var hatch=service.claimCocoon(rev());
                    assertTrue(p().progress().unlocked().contains(hatch.type()));
                    assertThrows(ProfileService.SaveFailure.class,()->service.claimCocoon(rev()));
                    service.claimGoal(rev(),Garden.Goal.HATCH);
                }
                case TWO_TURNS,HILL_ROOTS,STONE_STREAM -> service.upgrade(rev(),FIRE_SLIME);
                case ANCIENT_GATE -> {recipe(Recipe.COMPOST);recipe(Recipe.POWER);}
                default -> {}
            }
        }
        assertEquals(5,(int)p().progress().slimeLevels().get(FIRE_SLIME));
        assertEquals(0,p().laboratory().count(Recipe.POWER));
        assertEquals(1483,p().wallet().gold());
        var owned=p().progress().unlocked();long finalRevision=rev();
        service.rebirth(finalRevision);load();
        assertThrows(ProfileService.SaveFailure.class,()->service.rebirth(finalRevision));
        assertEquals(id,p().profileId());assertEquals(owned,p().progress().unlocked());
        assertEquals(1,(int)p().progress().slimeLevels().get(FIRE_SLIME));
        assertEquals(new Wallet(150,0,20),p().wallet());
        service.learn(rev(),Oak.COMBAT);service.learn(rev(),Oak.HEART);service.learn(rev(),Oak.MAGIC);
        victory(CampaignLevel.QUIET_PATH,null);load();assertEquals(1,p().epoch());
        var challenge=service.beginChallenge(42,false);
        assertThrows(IllegalArgumentException.class,()->service.settleSpecial(challenge,VICTORY,3,24,0));
        service.settleSpecial(challenge,VICTORY,3,23,0);
        var endless=service.beginEndless("quiet_path",false);
        service.settleSpecial(endless,VICTORY,3,23,0);load();
        assertEquals(23,(int)p().meta().challengeBest().get(ChallengeGenerator.key(42)));
        assertEquals(3,(int)p().meta().bestEndless().get("quiet_path"));
    }
    @Test public void comparePlacementPolicies(){
        var roster=new BattleLoadout(Set.of(FIRE_SLIME));
        for(var era:Era.values())for(var policy:Policy.values()){
            if(policy==Policy.JOURNEY)continue;
            int wins=0,perfect=0,total=0,ticks=0;
            StringJoiner details=new StringJoiner(",");
            for(var level:CampaignLevel.values()){
                int clears=0;
                for(int i=0;i<(policy==Policy.SCATTER?12:1);i++){
                    var r=play(level,era,policy,1000+i,roster,null);
                    total++;ticks+=r.ticks();
                    if(r.battle().phase()==Phase.VICTORY){
                        clears++;wins++;if(r.battle().snapshot().leaks()==0)perfect++;
                    }
                }
                details.add(String.valueOf(clears));
            }
            System.out.printf("PROBE %s %s %d/%d perfect=%d ticks=%d perMap=%s%n",era,policy,wins,total,perfect,ticks,details);
        }
    }

    @Test public void pairedManaExperiment(){
        var roster=new BattleLoadout(Set.of(FIRE_SLIME,NATURE_FLOWER));
        for(int cap:new int[]{999,120,100,80})for(String style:List.of("HOLD","BUILD","IGNITE","SCATTER")){
            var policy=switch(style){case "HOLD"->Policy.ONLY_START;case "SCATTER"->Policy.SCATTER;default->Policy.FIRE;};
            int attempts=0,wins=0,perfect=0;var detail=new StringJoiner(",");
            for(var level:CampaignLevel.values()){
                if(level.number()<4)continue;
                int passed=0;
                for(int seed=0;seed<(policy==Policy.SCATTER?12:1);seed++){
                    var sim=play(level,Era.SPRING,policy,1000+seed,roster,null,cap,style.equals("IGNITE")).battle();
                    attempts++;
                    if(sim.phase()==Phase.VICTORY){
                        wins++;passed++;if(sim.snapshot().leaks()==0)perfect++;
                    }
                }
                detail.add(String.valueOf(passed));
            }
            System.out.printf("CAP %d %s %d/%d perfect=%d maps=%s%n",cap,style,wins,attempts,perfect,detail);
        }
    }
}
