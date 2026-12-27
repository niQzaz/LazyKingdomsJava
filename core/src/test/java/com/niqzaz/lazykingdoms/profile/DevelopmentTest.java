package com.niqzaz.lazykingdoms.profile;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.battle.*;
import com.niqzaz.lazykingdoms.world.Cell;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.profile.Profile.Status.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

public class DevelopmentTest {
    @Rule public TemporaryFolder folder=new TemporaryFolder();
    Path dir;ProfileService s;
    @Before public void start()throws Exception{dir=folder.newFolder().toPath();s=new ProfileService(new SaveRepository(dir));assertTrue(s.open(false,false).ready());}
    Profile p(){return s.snapshot();}
    long rev(){return p().revision();}
    void win(CampaignLevel level){var r=s.beginCampaign(level.id);s.settle(r,VICTORY,0);}
    void winThrough(int count){for(var l:CampaignLevel.values())if(l.number()<=count)win(l);}
    void fund(long gold,long biomass)throws Exception{
        var old=p();var next=old.develop(new Wallet(gold,biomass,0),old.progress(),old.meta());
        assertEquals(SaveRepository.CommitStatus.SUCCESS,new SaveRepository(dir).commit(old,next));assertTrue(s.open(false,false).ready());
    }
    @Test public void sequentialAccessAndGoldRewards(){
        assertThrows(ProfileService.SaveFailure.class,()->s.beginCampaign(CampaignLevel.TWO_TURNS.id));
        for(var level:CampaignLevel.values()){
            long balance=p().wallet().gold();var run=s.beginCampaign(level.id);var receipt=s.settle(run,VICTORY,0);
            assertEquals(level.gold(true),receipt.credited().gold());assertEquals(balance+level.gold(true),p().wallet().gold());
            assertTrue(p().progress().unlocked().containsAll(level.unlocks));
            assertEquals(receipt,s.settle(run,VICTORY,0));
        }
        assertEquals(12,p().progress().unlocked().size());assertEquals(15,p().wallet().biomass());
        var retry=s.beginCampaign(CampaignLevel.STONE_STREAM.id);var receipt=s.settle(retry,VICTORY,0);
        assertEquals(35,receipt.credited().gold());assertEquals(0,receipt.credited().biomass());
    }
    @Test public void upgradeSpendsGoldAndPersistsRank(){
        assertThrows(ProfileService.SaveFailure.class,()->s.upgrade(rev(),FIRE_SLIME));winThrough(1);
        long before=rev();s.upgrade(before,FIRE_SLIME);
        assertEquals(170,p().wallet().gold());assertEquals(Integer.valueOf(2),p().progress().slimeLevels().get(FIRE_SLIME));
        assertEquals(25.92,DevelopmentRules.damage(FIRE_SLIME,2),1e-9);
        assertThrows(ProfileService.SaveFailure.class,()->s.upgrade(before,FIRE_SLIME));
        assertTrue(s.open(false,false).ready());assertEquals(Integer.valueOf(2),p().progress().slimeLevels().get(FIRE_SLIME));
    }
    @Test public void exactPricesCapsAndNoNegativeBalance()throws Exception{
        winThrough(1);fund(1_000_000,0);
        assertEquals(60,DevelopmentRules.upgradeCost(1));assertEquals(75,DevelopmentRules.upgradeCost(2));assertEquals(94,DevelopmentRules.upgradeCost(3));
        for(int rank=1;rank<10;rank++){long before=p().wallet().gold();s.upgrade(rev(),FIRE_SLIME);assertEquals(before-DevelopmentRules.upgradeCost(rank),p().wallet().gold());}
        assertThrows(ProfileService.SaveFailure.class,()->s.upgrade(rev(),FIRE_SLIME));
        assertThrows(ProfileService.SaveFailure.class,()->s.upgrade(rev(),NATURE_FLOWER));
        assertThrows(ProfileService.SaveFailure.class,()->s.upgrade(rev(),DARK_SLIME));
        assertEquals(41.28,DevelopmentRules.damage(FIRE_SLIME,10),1e-8);
        fund(0,0);assertThrows(ProfileService.SaveFailure.class,()->s.upgrade(rev(),WATER_SLIME));
        assertEquals(0,p().wallet().gold());assertNotNull(s.beginCampaign(CampaignLevel.TWO_TURNS.id));
    }
    @Test public void optionalPurchaseOnlyUpcomingAndGuaranteedUnlockStillFree(){
        winThrough(1);var old=rev();s.unlock(old,ELECTRIC_SLIME);
        assertEquals(130,p().wallet().gold());assertTrue(p().progress().unlocked().contains(ELECTRIC_SLIME));
        assertThrows(ProfileService.SaveFailure.class,()->s.unlock(old,ELECTRIC_SLIME));
        assertThrows(ProfileService.SaveFailure.class,()->s.unlock(rev(),DARK_SLIME));
        var r=s.beginCampaign(CampaignLevel.TWO_TURNS.id);var receipt=s.settle(r,VICTORY,0);
        assertEquals(Set.of(LIGHT_FLOWER),receipt.newlyUnlocked());assertEquals(90,receipt.credited().gold());
    }
    @Test public void incubatorUnlockAndStableRollWithStaleCommandGuard()throws Exception{
        assertThrows(ProfileService.SaveFailure.class,()->s.incubate(rev()));winThrough(2);fund(1000,0);
        var pool=DevelopmentRules.pool(p());assertEquals(6,pool.size());assertTrue(pool.containsAll(CampaignLevel.HILL_ROOTS.unlocks));
        long old=rev();var h=s.incubate(old);
        assertTrue(pool.contains(h.type()));assertEquals(920,p().wallet().gold());assertEquals(1,p().meta().incubatorCounter());
        assertEquals(h.duplicate()?10:0,p().wallet().biomass());assertTrue(p().progress().unlocked().contains(h.type()));
        assertThrows(ProfileService.SaveFailure.class,()->s.incubate(old));var actual=p();
        assertTrue(s.open(false,false).ready());assertEquals(actual,p());
    }
    @Test public void fullyUnlockedPoolShowsGuaranteedDuplicate()throws Exception{
        winThrough(5);fund(160,0);assertTrue(DevelopmentRules.pool(p()).stream().allMatch(p().progress().unlocked()::contains));
        assertTrue(s.incubate(rev()).duplicate());assertTrue(s.incubate(rev()).duplicate());assertEquals(20,p().wallet().biomass());assertEquals(0,p().wallet().gold());
        assertThrows(ProfileService.SaveFailure.class,()->s.incubate(rev()));
    }
    @Test public void elixirCraftConsumeOnRunAndNoRefund()throws Exception{
        assertThrows(ProfileService.SaveFailure.class,()->s.craftElixir(rev()));
        winThrough(3);fund(0,40);
        for(int i=0;i<3;i++)s.craftElixir(rev());
        assertEquals(10,p().wallet().biomass());assertThrows(ProfileService.SaveFailure.class,()->s.craftElixir(rev()));
        var plain=s.beginCampaign(CampaignLevel.STONE_STREAM.id);assertFalse(plain.consumableUsed());assertEquals(3,p().meta().elixirCount());s.abandon(plain);
        var boosted=s.beginCampaign(CampaignLevel.STONE_STREAM.id,true);assertTrue(boosted.consumableUsed());assertEquals(2,p().meta().elixirCount());
        assertThrows(ProfileService.SaveFailure.class,()->s.craftElixir(rev()));assertTrue(s.open(false,false).ready());
        assertEquals(2,p().meta().elixirCount());assertEquals(ABANDONED,p().lastSettlement().status());assertEquals(0,p().wallet().gold());
    }
    @Test public void faultBeforeCommitPreservesGoldAndRoll()throws Exception{
        winThrough(2);var fault=new AtomicReference<SaveRepository.Checkpoint>(SaveRepository.Checkpoint.TEMP_FLUSHED);
        var service=new ProfileService(new SaveRepository(dir,point->{if(fault.get()==point)throw new IOException("Injected");}));
        assertTrue(service.open(false,false).ready());var old=service.snapshot();
        assertThrows(ProfileService.SaveFailure.class,()->service.incubate(old.revision()));assertEquals(old,service.snapshot());
        fault.set(null);var result=service.incubate(old.revision());assertEquals(old.wallet().gold()-80,service.snapshot().wallet().gold());
        assertEquals(1,service.snapshot().meta().incubatorCounter());assertTrue(service.snapshot().progress().unlocked().contains(result.type()));
    }
    @Test public void boostedAttackAndBurnAreRealSimulationValues()throws Exception{
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var synergies=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        var board=new PreparationBoard(level.grid(),140,Set.of(FIRE_SLIME,NATURE_FLOWER));
        board.place(FIRE_SLIME,new Cell(1,0));board.place(NATURE_FLOWER,new Cell(2,0));
        var wave=new WaveCatalog.Wave("fixture",List.of(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)),0);
        var sim=new BattleSimulation(board,20,List.of(wave),synergies,42,Map.of(FIRE_SLIME,2));
        assertTrue(sim.start());sim.step();
        // LK-07A.3a: launch books no damage; step fixed ticks until the first impact.
        assertEquals(180,sim.snapshot().enemies().get(0).hp(),1e-8);
        for(int i=0;i<40&&sim.snapshot().impacts()==0;i++)sim.step();
        assertEquals(1,sim.snapshot().impacts());
        assertEquals(180-25.92,sim.snapshot().enemies().get(0).hp(),1e-8);
        sim.step();assertEquals(180-25.92-25.92*.35/30,sim.snapshot().enemies().get(0).hp(),1e-8);
    }
    @Test public void allSixLevelsActuallyWinnableWithNoPermanentSpending()throws Exception{
        String waveData=Files.readString(Path.of("../assets/levels/waves.json"));
        var synergy=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        for(var level:CampaignLevel.values()){
            var layout=LevelLayout.parse(Files.readString(Path.of("../assets/levels/"+level.id+".json")));
            assertEquals(level.id,layout.id());var waves=WaveCatalog.parse(waveData,layout.waveIds());
            var run=s.beginCampaign(level.id);var board=new PreparationBoard(layout.grid(),layout.startingMana(),p().progress().unlocked());
            var sim=new BattleSimulation(board,layout.heartHP(),waves,synergy,run.seed(),p().progress().slimeLevels());
            // Deterministic coverage heuristic; no upgrade, no elixir and no grinding.
            var candidates=new ArrayList<Cell>();
            for(int x=0;x<layout.grid().width();x++)for(int y=0;y<layout.grid().height();y++){var c=new Cell(x,y);if(layout.grid().buildable(c))candidates.add(c);}
            candidates.sort(Comparator.<Cell>comparingLong(c->-layout.grid().route().stream().filter(r->Math.hypot(c.col()-r.col(),c.row()-r.row())<=FIRE_SLIME.radius()).count()).thenComparingInt(Cell::col).thenComparingInt(Cell::row));
            for(int wave=0;wave<waves.size();wave++){
                for(var c:candidates)if(board.mana()>=40&&board.at(c)==null)assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,c));
                assertTrue(level.id,sim.start());for(int i=0;i<12000&&sim.phase()==PreparationBoard.Phase.RUNNING;i++)sim.step();
                assertNotEquals(level.id,PreparationBoard.Phase.DEFEAT,sim.phase());assertNotEquals(PreparationBoard.Phase.RUNNING,sim.phase());
            }
            assertEquals(level.id,PreparationBoard.Phase.VICTORY,sim.phase());
            System.out.println(level.id+" HP "+sim.snapshot().heart()+" kills "+sim.snapshot().kills()+"/"+(sim.snapshot().kills()+sim.snapshot().leaks()));
            s.finishCampaign(run,sim);
        }
        assertEquals(6,p().progress().clearedLevelIds().size());assertEquals(780,p().wallet().gold());assertEquals(15,p().wallet().biomass());
    }

    @Test public void retroactiveSpeciesClaimsAreFreeAndSurviveReload()throws Exception{
        assertThrows(ProfileService.SaveFailure.class,()->s.claimSpecies(rev(),EMBER));
        winThrough(6);
        var original=p();var restored=new ProfileService(new SaveRepository(dir));
        assertTrue(restored.open(false,false).ready());assertEquals(original,restored.snapshot());
        for(var type:DefenderType.values())if(type.specialist()){
            var before=rev();s.claimSpecies(before,type);
            assertEquals(1,(int)p().progress().slimeLevels().get(type));
            assertThrows(ProfileService.SaveFailure.class,()->s.claimSpecies(before,type));
            assertThrows(ProfileService.SaveFailure.class,()->s.claimSpecies(rev(),type));
        }
        assertEquals(original.wallet(),p().wallet());assertEquals(original.lastSettlement(),p().lastSettlement());
        assertEquals(18,p().progress().unlocked().size());
        var expected=p();assertTrue(s.open(false,false).ready());assertEquals(expected,p());
        assertEquals(original.progress().clearedLevelIds(),p().progress().clearedLevelIds());
    }
    @Test public void claimRequiresStoryProgressAndNoActiveRun(){
        winThrough(1);assertThrows(ProfileService.SaveFailure.class,()->s.claimSpecies(rev(),BUBBLE));
        assertThrows(ProfileService.SaveFailure.class,()->s.claimSpecies(rev(),FIRE_SLIME));
        var run=s.beginCampaign("quiet_path");assertThrows(ProfileService.SaveFailure.class,()->s.claimSpecies(rev(),EMBER));
        s.abandon(run);s.claimSpecies(rev(),EMBER);s.upgrade(rev(),EMBER);
        assertEquals(2,(int)p().progress().slimeLevels().get(EMBER));
        assertEquals(1,(int)p().progress().slimeLevels().get(FIRE_SLIME));
    }
}
