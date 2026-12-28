package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.battle.*;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.profile.Profile.Status.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;

public class ModesTest {
    @Rule public TemporaryFolder folder=new TemporaryFolder();
    private ProfileService service;private Path dir;
    @Before public void setup()throws Exception{dir=folder.newFolder().toPath();service=new ProfileService(new SaveRepository(dir));assertTrue(service.open(false,false).ready());}
    void unlock(int count){for(var l:CampaignLevel.values())if(l.number()<=count&&!service.snapshot().progress().clearedLevelIds().contains(l.id)){var r=service.beginCampaign(l.id);service.settle(r,VICTORY,0);}}
    static List<Cell> coverage(Grid grid){
        List<Cell> cells=new ArrayList<>();
        for(int x=0;x<grid.width();x++)for(int y=0;y<grid.height();y++){var c=new Cell(x,y);if(grid.buildable(c))cells.add(c);}
        cells.sort(Comparator.<Cell>comparingLong(c->-grid.route().stream().filter(r->Math.hypot(c.col()-r.col(),c.row()-r.row())<=FIRE_SLIME.radius()).count()).thenComparingInt(Cell::col).thenComparingInt(Cell::row));
        return cells;
    }
    record Fight(PreparationBoard board,BattleSimulation sim){}
    Fight fight(LevelLayout layout,WaveSource waves,long seed)throws Exception{
        var board=new PreparationBoard(layout.grid(),layout.startingMana(),service.snapshot().progress().unlocked());
        var synergy=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        return new Fight(board,new BattleSimulation(board,layout.heartHP(),waves,synergy,seed,service.snapshot().progress().slimeLevels()));
    }
    Fight endless(Profile.Run run)throws Exception{return fight(LevelLayout.parse(Files.readString(Path.of("../assets/levels/"+run.levelId()+".json"))),new EndlessWaves(),run.seed());}
    Fight challenge(Profile.Run run)throws Exception{var p=ChallengeGenerator.generate(run.seed());return fight(p.layout(),WaveSource.fixed(p.waves()),run.seed());}
    void wave(Fight f,boolean buy){
        if(buy)for(var c:coverage(f.board.grid()))if(f.board.mana()>=FIRE_SLIME.cost()&&f.board.at(c)==null)assertEquals(PreparationBoard.Outcome.OK,f.board.place(FIRE_SLIME,c));
        assertTrue(f.sim.start());for(int i=0;i<20000&&f.sim.phase()==Phase.RUNNING;i++)f.sim.step();
        assertNotEquals(Phase.RUNNING,f.sim.phase());
    }
    @Test public void thousandSeedsReproduceAndValidate(){
        Set<List<Cell>> routes=new HashSet<>();int fallback=0;
        for(long seed=0;seed<1000;seed++){
            var a=ChallengeGenerator.generate(seed);var b=ChallengeGenerator.generate(seed);
            assertTrue(ChallengeGenerator.valid(a.grid()));assertEquals(a.grid().route(),b.grid().route());
            assertEquals(a.grid().blocked(),b.grid().blocked());assertEquals(a.waves(),b.waves());assertEquals(a.fallback(),b.fallback());
            assertEquals(3,a.waves().size());routes.add(a.grid().route());if(a.fallback())fallback++;
        }
        assertTrue(routes.size()>100);assertTrue(fallback<10);
        var forced=ChallengeGenerator.generate(42,0);assertTrue(forced.fallback());assertTrue(ChallengeGenerator.valid(forced.grid()));
        assertEquals(forced.waves(),ChallengeGenerator.generate(42).waves());
        assertTrue(ChallengeGenerator.valid(ChallengeGenerator.generate(999_999_999L).grid()));
        assertThrows(IllegalArgumentException.class,()->ChallengeGenerator.generate(-1));assertThrows(IllegalArgumentException.class,()->ChallengeGenerator.generate(1_000_000_000L));
        System.out.println("1000 seed validation: "+routes.size()+" unique routes; "+fallback+" natural fallbacks; forced fallback verified");
    }
    @Test public void endlessCapAndLazySchedule(){
        var w=new EndlessWaves();assertEquals(1000,w.count());double prev=0;
        for(int i=0;i<w.count();i++){
            var wave=w.wave(i);double hp=w.hpMultiplier(i);assertTrue(hp>=prev&&hp<=8);prev=hp;
            for(var g:wave.groups())assertTrue(g.count()<=40&&g.count()>0);
            assertTrue(wave.schedule().size()<=120);
        }
        assertEquals(8,prev,0);assertEquals(0,EndlessWaves.award(2));assertEquals(15,EndlessWaves.award(3));assertEquals(100,EndlessWaves.award(1000));
        assertThrows(IllegalArgumentException.class,()->w.wave(1000));
    }
    @Test public void unlockGatesAndVoluntaryEndlessSettlement()throws Exception{
        assertThrows(ProfileService.SaveFailure.class,()->service.beginEndless("quiet_path",false));
        unlock(5);assertThrows(ProfileService.SaveFailure.class,()->service.beginChallenge(42,false));
        assertThrows(ProfileService.SaveFailure.class,()->service.beginEndless("grove_depths",false));
        long gold=service.snapshot().wallet().gold();var run=service.beginEndless("quiet_path",false);var f=endless(run);
        assertFalse(f.sim.finishEndless());
        for(int i=0;i<3;i++){wave(f,true);assertEquals(i+1,f.sim.clearedWaves());assertEquals(Phase.PREP,f.sim.phase());assertEquals(i==2,f.sim.canFinishEndless());}
        assertTrue(f.sim.finishEndless());assertFalse(f.sim.finishEndless());var r=service.finishRun(run,f.sim);
        assertEquals(15,r.credited().gold());assertEquals(gold+15,service.snapshot().wallet().gold());assertEquals(Integer.valueOf(3),service.snapshot().meta().bestEndless().get("quiet_path"));
        assertEquals(r,service.finishRun(run,f.sim));assertTrue(service.open(false,false).ready());assertEquals(r,service.snapshot().lastSettlement());
    }
    @Test public void endlessDefeatCountsOnlyClearedAndColdAbortPaysNothing()throws Exception{
        unlock(5);var run=service.beginEndless("quiet_path",false);var f=endless(run);
        for(int i=0;i<3;i++)wave(f,true);
        for(var u:f.board.snapshot().units())assertEquals(PreparationBoard.Outcome.OK,f.board.remove(u.id()));
        assertEquals(PreparationBoard.Outcome.OK,f.board.place(NATURE_FLOWER,coverage(f.board.grid()).get(0)));
        for(int i=0;i<20&&f.sim.phase()==Phase.PREP;i++)wave(f,false);
        assertEquals(Phase.DEFEAT,f.sim.phase());int cleared=f.sim.clearedWaves();assertEquals(cleared+1,f.sim.snapshot().wave());
        var r=service.finishRun(run,f.sim);assertEquals(EndlessWaves.award(cleared),r.credited().gold());
        long gold=service.snapshot().wallet().gold();service.beginEndless("quiet_path",false);assertTrue(service.open(false,false).ready());
        assertEquals(gold,service.snapshot().wallet().gold());assertEquals(Integer.valueOf(cleared),service.snapshot().meta().bestEndless().get("quiet_path"));
        assertEquals(ABANDONED,service.snapshot().lastSettlement().status());
    }
    @Test public void crystalEndlessTwentyFiveWavesSettlesAndPersistsOnlyOnce()throws Exception{
        unlock(CampaignLevel.values().length);var p=service.snapshot();
        while(p.progress().slimeLevels().get(FIRE_SLIME)<DevelopmentRules.MAX_RANK){
            service.upgrade(p.revision(),FIRE_SLIME);p=service.snapshot();
        }
        var map=CampaignLevel.CRYSTAL_CASCADE;
        long gold=p.wallet().gold();
        var run=service.beginEndless(map.id,false);
        var layout=LevelLayout.parse(Files.readString(Path.of("../assets/levels/"+map.id+".json")));
        var source=new EndlessWaves(layout.grid().routeCount());
        var f=fight(layout,source,run.seed());var grid=layout.grid();var cells=coverage(grid);
        java.util.function.ToDoubleFunction<Cell> score=c->grid.routes().stream().flatMap(List::stream)
                .filter(r->Math.hypot(r.col()-c.col(),r.row()-c.row())<=FIRE_SLIME.radius()).count();
        var aura=cells.stream().max(Comparator.comparingDouble(c->cells.stream()
                .filter(other->!other.equals(c)&&Synergies.adjacent(c,other))
                .mapToDouble(score).boxed().sorted(Comparator.reverseOrder()).limit(3).mapToDouble(n->n).sum())).orElseThrow();
        assertEquals(PreparationBoard.Outcome.OK,f.board.place(ELECTRIC_FLOWER,aura));
        cells.remove(aura);
        cells.sort(Comparator.<Cell>comparingDouble(c->score.applyAsDouble(c)+(Synergies.adjacent(c,aura)?6:0)).reversed());
        for(int i=0;i<25;i++){
            for(var c:cells)if(f.board.mana()>=FIRE_SLIME.cost()&&f.board.at(c)==null)
                assertEquals(PreparationBoard.Outcome.OK,f.board.place(FIRE_SLIME,c));
            wave(f,false);assertEquals(Phase.PREP,f.sim.phase());
        }
        assertTrue(f.sim.finishEndless());assertEquals(25,f.sim.clearedWaves());
        System.out.printf("EXPANSION endless actual cleared=%d hp=%d rank=%d%n",f.sim.clearedWaves(),f.sim.snapshot().heart(),p.progress().slimeLevels().get(FIRE_SLIME));
        var receipt=service.finishRun(run,f.sim);assertEquals(100,receipt.credited().gold());
        assertEquals(receipt,service.finishRun(run,f.sim));assertEquals(gold+100,service.snapshot().wallet().gold());
        assertTrue(service.open(false,false).ready());
        assertEquals(Integer.valueOf(25),service.snapshot().meta().bestEndless().get(map.id));
        assertEquals(gold+100,service.snapshot().wallet().gold());
    }
    @Test public void belowThresholdAndChallengeReplay()throws Exception{
        unlock(6);var e=service.beginEndless("quiet_path",false);assertEquals(0,service.settleSpecial(e,DEFEAT,2,0,0).credited().gold());assertTrue(service.snapshot().meta().bestEndless().isEmpty());
        var run=service.beginChallenge(42,false);var f=challenge(run);
        for(int i=0;i<3;i++)wave(f,true);assertEquals(Phase.VICTORY,f.sim.phase());
        int hp=f.sim.snapshot().heart();var r=service.finishRun(run,f.sim);assertEquals(45,r.credited().gold());assertEquals(Integer.valueOf(hp),service.snapshot().meta().challengeBest().get(ChallengeGenerator.key(42)));
        var replay=service.beginChallenge(42,false);assertNotEquals(run.runSeq(),replay.runSeq());assertEquals(run.seed(),replay.seed());assertEquals(0,service.settleSpecial(replay,DEFEAT,1,0,0).credited().gold());
        assertEquals(Integer.valueOf(hp),service.snapshot().meta().challengeBest().get(ChallengeGenerator.key(42)));
        var next=service.beginChallenge(42,false);assertEquals(45,service.settleSpecial(next,VICTORY,3,20,0).credited().gold());assertEquals(Integer.valueOf(20),service.snapshot().meta().challengeBest().get(ChallengeGenerator.key(42)));
    }
    @Test public void recordCapAndAtomicRetry()throws Exception{
        var meta=Profile.Meta.initial();for(int i=0;i<300;i++)meta=meta.recordChallenge(ChallengeGenerator.key(i),1+i%20);
        assertEquals(256,meta.challengeBest().size());meta=meta.recordChallenge(ChallengeGenerator.key(300),20);assertEquals(256,meta.challengeBest().size());
        assertEquals(Integer.valueOf(20),meta.challengeBest().get(ChallengeGenerator.key(300)));
        unlock(6);var fault=new AtomicReference<SaveRepository.Checkpoint>();
        var s=new ProfileService(new SaveRepository(dir,point->{if(fault.get()==point)throw new IOException("injected");}));
        assertTrue(s.open(false,false).ready());var run=s.beginChallenge(42,false);var old=s.snapshot();
        fault.set(SaveRepository.Checkpoint.TEMP_FLUSHED);assertThrows(ProfileService.SaveFailure.class,()->s.settleSpecial(run,VICTORY,3,19,0));assertEquals(old,s.snapshot());
        fault.set(null);var r=s.settleSpecial(run,VICTORY,3,19,0);assertEquals(45,r.credited().gold());assertEquals(Integer.valueOf(19),s.snapshot().meta().challengeBest().get(ChallengeGenerator.key(42)));
        assertEquals(r,s.settleSpecial(run,VICTORY,3,19,0));assertTrue(s.open(false,false).ready());assertEquals(old.wallet().gold()+45,s.snapshot().wallet().gold());
    }
}
