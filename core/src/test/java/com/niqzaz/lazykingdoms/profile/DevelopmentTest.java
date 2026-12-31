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
    @Test public void biomassAlternativeIsAtomicAndOnlyBuysEarlyRanks()throws Exception{
        winThrough(1);fund(0,69);
        var old=p();
        s.upgradeWithBiomass(rev(),FIRE_SLIME);
        assertThrows(ProfileService.SaveFailure.class,()->s.upgradeWithBiomass(old.revision(),FIRE_SLIME));
        assertEquals(new Wallet(0,59,0),p().wallet());
        s.upgradeWithBiomass(rev(),FIRE_SLIME);s.upgradeWithBiomass(rev(),FIRE_SLIME);
        var before=p();assertEquals(24,p().wallet().biomass());
        assertThrows(ProfileService.SaveFailure.class,()->s.upgradeWithBiomass(rev(),FIRE_SLIME));
        assertEquals(before,p());fund(0,100);s.upgradeWithBiomass(rev(),FIRE_SLIME);
        assertTrue(s.open(false,false).ready());assertEquals(75,p().wallet().biomass());
        assertThrows(ProfileService.SaveFailure.class,()->s.upgradeWithBiomass(rev(),FIRE_SLIME));
        assertEquals(5,(int)p().progress().slimeLevels().get(FIRE_SLIME));
    }
    @Test public void diversityUsesDistinctSpeciesAndResetsExactlyOnce(){
        winThrough(CampaignLevel.values().length);
        assertEquals(20,Oak.seeds(p()));
        for(int i=1;i<5;i++)s.upgradeWithBiomass(rev(),FIRE_SLIME);
        assertEquals(new Wallet(3270,5,0),p().wallet());
        int count=1;
        for(var type:List.of(WATER_SLIME,ELECTRIC_SLIME,NATURE_SLIME,LIGHT_SLIME)){
            for(int i=1;i<5;i++)s.upgrade(rev(),type);
            assertEquals(20+Math.min(3,count++),Oak.seeds(p()));
        }
        long last=rev();s.rebirth(last);
        assertTrue(s.open(false,false).ready());
        assertEquals(new Wallet(150,0,23),p().wallet());assertEquals(0,Oak.diversityBonus(p()));
        assertThrows(ProfileService.SaveFailure.class,()->s.rebirth(last));
    }
    @Test public void seedPreviewRespectsRemainingSpace(){
        winThrough(CampaignLevel.values().length);
        for(var type:List.of(FIRE_SLIME,WATER_SLIME,NATURE_SLIME))for(int i=1;i<5;i++)s.upgrade(rev(),type);
        var capped=p().develop(new Wallet(0,0,999),p().progress(),p().meta());
        assertEquals(1,Oak.seeds(capped));
    }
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
        assertEquals(12,p().progress().unlocked().size());assertEquals(75,p().wallet().biomass());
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
    @Test public void exactTierTicketsAndAllSpecies(){
        var all=EnumSet.noneOf(DefenderType.class);
        for(var tier:DefenderType.Rarity.values()){
            var pool=Cocoon.pool(tier);assertFalse(pool.isEmpty());
            for(var t:pool){assertFalse(t.flower());assertTrue(all.add(t));}
        }
        assertEquals(12,all.size());
        for(var kind:Cocoon.values()){
            var counts=new EnumMap<DefenderType.Rarity,Integer>(DefenderType.Rarity.class);
            for(int i=0;i<100;i++){
                final int ticket=i;
                var result=kind.roll(new Random(){public int nextInt(int n){return n==100?ticket:0;}});
                counts.merge(result.rarity(),1,Integer::sum);
            }
            for(var tier:DefenderType.Rarity.values())assertEquals(kind.percent(tier),counts.get(tier).intValue());
        }
    }
    @Test public void inventoryAndStaleBuy()throws Exception{
        assertThrows(ProfileService.SaveFailure.class,()->s.buyCocoon(rev(),Cocoon.MEADOW));
        winThrough(1);fund(950,0);var owned=p().progress();
        for(var kind:Cocoon.values()){
            long before=rev();s.buyCocoon(before,kind);
            assertThrows(ProfileService.SaveFailure.class,()->s.buyCocoon(before,kind));
            assertEquals(1,p().incubator().count(kind));
        }
        assertEquals(0,p().wallet().gold());assertEquals(owned,p().progress());var saved=p();
        assertThrows(ProfileService.SaveFailure.class,()->s.buyCocoon(rev(),Cocoon.MEADOW));
        assertTrue(s.open(false,false).ready());assertEquals(saved,p());
    }
    @Test public void slotBusyClockRollbackReloadAndSingleClaim()throws Exception{
        winThrough(1);fund(1000,0);var clock=new java.util.concurrent.atomic.AtomicLong(9000000);
        s=new ProfileService(new SaveRepository(dir),clock::get);assertTrue(s.open(false,false).ready());
        assertThrows(ProfileService.SaveFailure.class,()->s.startCocoon(rev(),Cocoon.MAGIC));
        s.buyCocoon(rev(),Cocoon.MAGIC);s.startCocoon(rev(),Cocoon.MAGIC);
        var slot=p().incubator().slot();assertEquals(7200,slot.secondsLeft(clock.get()));
        assertEquals(1,p().meta().incubatorCounter());s.buyCocoon(rev(),Cocoon.MEADOW);
        var before=p();
        assertThrows(ProfileService.SaveFailure.class,()->s.startCocoon(rev(),Cocoon.MEADOW));
        clock.set(1);assertThrows(ProfileService.SaveFailure.class,()->s.claimCocoon(rev()));assertEquals(before,p());
        clock.set(slot.endsAt()-1);assertThrows(ProfileService.SaveFailure.class,()->s.claimCocoon(rev()));
        s.setReducedMotion(true);winThrough(1);clock.incrementAndGet();
        assertTrue(s.open(false,false).ready());assertEquals(slot,p().incubator().slot());
        long old=rev();var h=s.claimCocoon(old);assertEquals(slot.result(),h.type());
        assertTrue(p().progress().unlocked().contains(h.type()));assertEquals(1,p().incubator().count(Cocoon.MEADOW));
        assertThrows(ProfileService.SaveFailure.class,()->s.claimCocoon(old));
        assertTrue(s.open(false,false).ready());assertThrows(ProfileService.SaveFailure.class,()->s.claimCocoon(rev()));
    }
    private void readySlot(DefenderType result){
        var old=p();var slot=new Incubator.Slot(1,Cocoon.ROYAL,result,21600000);
        var next=old.transact(old.wallet(),old.progress(),old.meta(),new Incubator(Map.of(),slot));
        assertEquals(SaveRepository.CommitStatus.SUCCESS,new SaveRepository(dir).commit(old,next));assertTrue(s.open(false,false).ready());
    }
    @Test public void newSpeciesAndDuplicateRespectCap()throws Exception{
        winThrough(1);fund(250,0);
        for(var type:List.of(WATER_SLIME,BUBBLE,THORN,THUNDER,ECLIPSE)){
            if(!p().progress().unlocked().contains(type)){
                readySlot(type);assertFalse(s.claimCocoon(rev()).duplicate());
                assertEquals(Integer.valueOf(1),p().progress().slimeLevels().get(type));
            }
            readySlot(type);var h=s.claimCocoon(rev());assertTrue(h.duplicate());
            assertEquals(Cocoon.biomass(type.rarity()),h.creditedBiomass());
        }
        assertEquals(225,p().wallet().biomass());
        fund(0,9999);readySlot(ECLIPSE);var last=s.claimCocoon(rev());
        assertEquals(1,last.creditedBiomass());assertEquals(99,last.overflow());
    }
    @Test public void earlyCocoonKeepsStoryReward(){
        winThrough(1);readySlot(ELECTRIC_SLIME);s.claimCocoon(rev());
        var r=s.beginCampaign(CampaignLevel.TWO_TURNS.id);var receipt=s.settle(r,VICTORY,0);
        assertEquals(Set.of(LIGHT_FLOWER),receipt.newlyUnlocked());assertEquals(90,receipt.credited().gold());
    }
    @Test public void migrateCanonicalV1()throws Exception{
        winThrough(1);s.setReducedMotion(true);s.claimSpecies(rev(),EMBER);var old=p();
        var file=dir.resolve("profile.json");String v2=Files.readString(file);
        String body=v2.substring(0,v2.indexOf(",\"incubator\":")).replace("\"schemaVersion\":5","\"schemaVersion\":1")+"}";
        byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Files.writeString(file,body.substring(0,body.length()-1)+",\"checksum\":\""+HexFormat.of().formatHex(hash)+"\"}");
        assertTrue(s.open(false,false).ready());assertEquals(old.migrated(),p());
        assertTrue(new ProfileCodec().decode(Files.readAllBytes(dir.resolve("profile.bak"))).migrated());
        assertTrue(s.open(false,false).ready());assertEquals(old.migrated(),p());
    }
    private final java.util.concurrent.atomic.AtomicLong now=new java.util.concurrent.atomic.AtomicLong(8000000);
    void timed(){
        s=new ProfileService(new SaveRepository(dir),now::get);assertTrue(s.open(false,false).ready());
    }
    void produce(Recipe recipe){
        long expected=DevelopmentRules.recipeMinutes(p(),recipe)*60000L;
        s.startRecipe(rev(),recipe);var job=p().laboratory().job();
        assertEquals(expected,job.endsAt()-now.get());now.set(job.endsAt());
        s.claimRecipe(rev(),job.id());
    }
    @Test public void compostOfflineAndDoubleClaim()throws Exception{
        assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),Recipe.COMPOST));
        winThrough(3);fund(100,20);timed();
        s.buyCocoon(rev(),Cocoon.MEADOW);s.startCocoon(rev(),Cocoon.MEADOW);
        var slot=p().incubator();long before=rev();s.startRecipe(before,Recipe.COMPOST);
        var job=p().laboratory().job();assertEquals(10,p().wallet().biomass());assertEquals(60,job.secondsLeft(now.get()));
        assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(before,Recipe.COMPOST));
        assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),Recipe.POWER));
        now.set(1);assertThrows(ProfileService.SaveFailure.class,()->s.claimRecipe(rev(),job.id()));
        now.set(job.endsAt()-1);assertThrows(ProfileService.SaveFailure.class,()->s.claimRecipe(rev(),job.id()));
        s.setLargeText(true);winThrough(1);now.incrementAndGet();timed();assertEquals(job,p().laboratory().job());
        assertThrows(ProfileService.SaveFailure.class,()->s.claimRecipe(rev(),job.id()+1));
        long ready=rev();s.claimRecipe(ready,job.id());
        assertThrows(ProfileService.SaveFailure.class,()->s.claimRecipe(ready,job.id()));
        timed();assertThrows(ProfileService.SaveFailure.class,()->s.claimRecipe(rev(),job.id()));
        assertEquals(5,p().laboratory().essence());assertEquals(slot,p().incubator());
    }
    @Test public void lockedAndInsufficientInputsPreserveSave()throws Exception{
        winThrough(3);fund(0,9);timed();var before=p();
        for(var r:Recipe.values())assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),r));
        assertEquals(before,p());fund(0,20);produce(Recipe.COMPOST);before=p();
        assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),Recipe.RESONANCE));assertEquals(before,p());
        produce(Recipe.POWER);assertEquals(2,p().laboratory().essence());assertEquals(1,p().laboratory().count(Recipe.POWER));
        assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),Recipe.HEART));
    }
    @Test public void singleElixirPerAttemptAndNoRefund()throws Exception{
        winThrough(3);fund(0,40);timed();produce(Recipe.COMPOST);produce(Recipe.COMPOST);
        for(var recipe:List.of(Recipe.ABUNDANCE,Recipe.POWER,Recipe.HEART))produce(recipe);
        assertEquals(0,p().laboratory().essence());timed();
        var plain=s.beginCampaign(CampaignLevel.STONE_STREAM.id);assertFalse(plain.consumableUsed());s.abandon(plain);
        for(var type:List.of(Recipe.POWER,Recipe.HEART,Recipe.ABUNDANCE)){
            var old=p();var run=s.beginCampaign("quiet_path",type);assertEquals(type,run.elixir());
            assertEquals(0,p().laboratory().count(type));assertEquals(old.laboratory().stock().size()-1,p().laboratory().stock().size());
            assertThrows(ProfileService.SaveFailure.class,()->s.beginCampaign("quiet_path",Recipe.ABUNDANCE));
            assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),Recipe.COMPOST));
            timed();assertEquals(ABANDONED,p().lastSettlement().status());assertEquals(type,p().lastSettlement().run().elixir());
            assertThrows(ProfileService.SaveFailure.class,()->s.beginCampaign("quiet_path",type));
        }
        assertTrue(p().laboratory().stock().isEmpty());
    }
    @Test public void capacityAndAlchemy()throws Exception{
        winThrough(3);fund(0,80);timed();
        for(int i=0;i<4;i++)produce(Recipe.COMPOST);
        for(int i=0;i<3;i++)produce(Recipe.ABUNDANCE);
        var old=p();assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),Recipe.ABUNDANCE));assertEquals(old,p());
        var m=old.meta();var unlocked=new Profile.Meta(m.bestEndless(),m.challengeBest(),Map.of("alchemy",1),
            m.artifactUnlocks(),m.tutorialFlags(),m.elixirCount(),m.incubatorCounter(),0,null,0,0,0);
        assertEquals(SaveRepository.CommitStatus.SUCCESS,new SaveRepository(dir).commit(old,old.develop(old.wallet(),old.progress(),unlocked)));
        timed();produce(Recipe.RESONANCE);assertEquals(4,p().laboratory().essence());
        assertEquals(Recipe.RESONANCE,s.beginCampaign("quiet_path",Recipe.RESONANCE).elixir());
    }
    @Test public void failedLabWritesCanRetry()throws Exception{
        winThrough(3);fund(0,20);
        var fault=new AtomicReference<>(SaveRepository.Checkpoint.TEMP_FLUSHED);
        s=new ProfileService(new SaveRepository(dir,point->{if(point==fault.get())throw new IOException("lab fault");}),now::get);
        assertTrue(s.open(false,false).ready());var old=p();
        assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),Recipe.COMPOST));assertEquals(old,p());
        fault.set(null);s.startRecipe(rev(),Recipe.COMPOST);var job=p().laboratory().job();now.set(job.endsAt());
        fault.set(SaveRepository.Checkpoint.TEMP_FLUSHED);
        assertThrows(ProfileService.SaveFailure.class,()->s.claimRecipe(rev(),job.id()));assertEquals(job,p().laboratory().job());
        fault.set(SaveRepository.Checkpoint.PRIMARY_REPLACED);s.claimRecipe(rev(),job.id());timed();
        assertEquals(5,p().laboratory().essence());assertEquals(10,p().wallet().biomass());
    }
    @Test public void migrateV2PreservesManaAndGrowingCocoon()throws Exception{
        winThrough(3);fund(100,20);timed();produce(Recipe.COMPOST);produce(Recipe.ABUNDANCE);
        s.buyCocoon(rev(),Cocoon.MEADOW);s.startCocoon(rev(),Cocoon.MEADOW);
        var old=p();var file=dir.resolve("profile.json");String raw=Files.readString(file);
        String body=raw.substring(0,raw.indexOf(",\"laboratory\":")).replace("\"schemaVersion\":5","\"schemaVersion\":2")+"}";
        byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Files.writeString(file,body.substring(0,body.length()-1)+",\"checksum\":\""+HexFormat.of().formatHex(hash)+"\"}");
        timed();assertEquals(old.revision()+1,rev());assertEquals(old.incubator(),p().incubator());
        assertEquals(1,p().laboratory().count(Recipe.ABUNDANCE));assertEquals(0,p().laboratory().essence());
        assertTrue(s.beginCampaign("quiet_path",true).consumableUsed());
    }
    @Test public void fullBoostedHeartCanSettleChallengeAndEndless()throws Exception{
        winThrough(6);fund(0,40);timed();
        for(int i=0;i<2;i++){produce(Recipe.COMPOST);produce(Recipe.HEART);}
        var challenge=s.beginChallenge(42,Recipe.HEART);
        assertThrows(IllegalArgumentException.class,()->s.settleSpecial(challenge,VICTORY,ChallengeGenerator.WAVE_COUNT,23,0));
        assertEquals(45,s.settleSpecial(challenge,VICTORY,ChallengeGenerator.WAVE_COUNT,22,0).credited().gold());
        timed();assertEquals(Integer.valueOf(22),p().meta().challengeBest().get(ChallengeGenerator.key(42)));
        var endless=s.beginEndless("quiet_path",Recipe.HEART);
        assertEquals(VICTORY,s.settleSpecial(endless,VICTORY,EndlessWaves.MIN_FINISH,22,0).status());
        var plain=s.beginChallenge(42,false);
        assertThrows(IllegalArgumentException.class,()->s.settleSpecial(plain,VICTORY,ChallengeGenerator.WAVE_COUNT,21,0));
        s.abandon(plain);
    }
    @Test public void powerHeartAndResonanceInCombat()throws Exception{
        var layout=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var synergies=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        for(var recipe:List.of(Recipe.POWER,Recipe.HEART,Recipe.RESONANCE)){
            var board=new PreparationBoard(layout.grid(),140,Set.of(FIRE_SLIME,NATURE_FLOWER));
            board.place(FIRE_SLIME,new Cell(1,0));board.place(NATURE_FLOWER,new Cell(2,0));
            var wave=new WaveCatalog.Wave("fixture",List.of(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)),0);
            var sim=new BattleSimulation(board,20,WaveSource.fixed(List.of(wave)),synergies,42,Map.of(),false,recipe);
            assertTrue(sim.start());assertEquals(recipe==Recipe.HEART?22:20,sim.snapshot().heart());
            for(int i=0;i<40&&sim.snapshot().impacts()==0;i++)sim.step();
            double damage=recipe==Recipe.POWER?26.4:24;
            assertEquals(180-damage,sim.snapshot().enemies().get(0).hp(),1e-7);
            sim.step();assertEquals(180-damage-damage*.35/30*(recipe==Recipe.RESONANCE?1.25:1),sim.snapshot().enemies().get(0).hp(),1e-7);
        }
    }
    @Test public void faultBeforeCommitPreservesGoldAndRoll()throws Exception{
        winThrough(2);var fault=new AtomicReference<SaveRepository.Checkpoint>(SaveRepository.Checkpoint.TEMP_FLUSHED);
        var service=new ProfileService(new SaveRepository(dir,point->{if(fault.get()==point)throw new IOException("Injected");}));
        assertTrue(service.open(false,false).ready());var old=service.snapshot();
        assertThrows(ProfileService.SaveFailure.class,()->service.buyCocoon(old.revision(),Cocoon.MEADOW));
        assertEquals(old,service.snapshot());fault.set(null);service.buyCocoon(old.revision(),Cocoon.MEADOW);
        assertEquals(old.wallet().gold()-100,service.snapshot().wallet().gold());
        var paid=service.snapshot();fault.set(SaveRepository.Checkpoint.TEMP_FLUSHED);
        assertThrows(ProfileService.SaveFailure.class,()->service.startCocoon(paid.revision(),Cocoon.MEADOW));
        assertEquals(paid,service.snapshot());fault.set(null);service.startCocoon(paid.revision(),Cocoon.MEADOW);
        assertEquals(1,service.snapshot().meta().incubatorCounter());
    }
    @Test public void failedClaimCanRetryWithoutLosingReward()throws Exception{
        winThrough(1);readySlot(WATER_SLIME);var old=p();
        var fault=new AtomicReference<>(SaveRepository.Checkpoint.TEMP_FLUSHED);
        var service=new ProfileService(new SaveRepository(dir,point->{if(fault.get()==point)throw new IOException("Injected");}));
        assertTrue(service.open(false,false).ready());
        assertThrows(ProfileService.SaveFailure.class,()->service.claimCocoon(old.revision()));
        assertEquals(old,service.snapshot());fault.set(SaveRepository.Checkpoint.PRIMARY_REPLACED);
        assertEquals(10,service.claimCocoon(old.revision()).creditedBiomass());
        assertTrue(s.open(false,false).ready());assertEquals(10,p().wallet().biomass());
        assertThrows(ProfileService.SaveFailure.class,()->s.claimCocoon(rev()));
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
    @Test public void previousProfileKeepsOrdersAndUnlocksSeventhLevel()throws Exception{
        winThrough(6);fund(300,40);timed();
        s.buyCocoon(rev(),Cocoon.MEADOW);s.startCocoon(rev(),Cocoon.MEADOW);s.startRecipe(rev(),Recipe.COMPOST);
        var old=p();var file=dir.resolve("profile.json");String raw=Files.readString(file);
        String body=raw.substring(0,raw.indexOf(",\"bestStars\":")).replace("\"schemaVersion\":5","\"schemaVersion\":3")+"}";
        byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Files.writeString(file,body.substring(0,body.length()-1)+",\"checksum\":\""+HexFormat.of().formatHex(hash)+"\"}");
        timed();assertEquals(old.migrated(),p());assertEquals(CampaignLevel.ANCIENT_GATE,CampaignLevel.next(p().progress().clearedLevelIds()));
        assertEquals(1,p().progress().stars("grove_depths"));
        assertThrows(ProfileService.SaveFailure.class,()->s.beginCampaign("grove_heart"));
        win(CampaignLevel.ANCIENT_GATE);assertEquals(35,p().wallet().biomass());
        assertEquals(CampaignLevel.GROVE_HEART,CampaignLevel.next(p().progress().clearedLevelIds()));
    }
    @Test public void fifthFirstClearFundsIntroCompostWithoutHatching(){
        winThrough(4);assertEquals(5,p().wallet().biomass());
        assertThrows(ProfileService.SaveFailure.class,()->s.startRecipe(rev(),Recipe.COMPOST));
        win(CampaignLevel.TWILIGHT_GARDEN);assertEquals(10,p().wallet().biomass());
        s.startRecipe(rev(),Recipe.COMPOST);assertEquals(0,p().wallet().biomass());
        win(CampaignLevel.TWILIGHT_GARDEN);assertEquals(0,p().wallet().biomass());
    }
    @Test public void prismFormationDefendsTheFinalHeartAndKeepsItsRecord()throws Exception{
        winThrough(11);s.claimSpecies(rev(),PRISM);s.upgrade(rev(),PRISM);s.upgrade(rev(),PRISM);
        var layout=LevelLayout.parse(Files.readString(Path.of("../assets/levels/thorn_front.json")));
        var waves=WaveCatalog.parse(Files.readString(Path.of("../assets/levels/waves.json")),layout.waveIds());
        var links=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        var run=s.beginCampaign(layout.id());
        var board=new PreparationBoard(layout.grid(),layout.startingMana(),Set.of(PRISM,FIRE_SLIME,NATURE_FLOWER));
        var sim=new BattleSimulation(board,20,waves,links,42,p().progress().slimeLevels());
        for(var c:List.of(new Cell(3,2),new Cell(4,4),new Cell(6,2),new Cell(7,4)))
            assertEquals(PreparationBoard.Outcome.OK,board.place(PRISM,c));
        board.place(FIRE_SLIME,new Cell(5,4));
        for(int i=0;i<waves.size();i++){
            if(i==1)board.place(NATURE_FLOWER,new Cell(5,5));
            if(i==3)board.place(PRISM,new Cell(5,1));
            if(i==4)board.place(PRISM,new Cell(8,2));
            if(i==5)board.place(FIRE_SLIME,new Cell(6,1));
            assertTrue(sim.start());
            for(int tick=0;tick<12000&&sim.phase()==PreparationBoard.Phase.RUNNING;tick++)sim.step();
            assertEquals("leaks in wave "+(i+1),0,sim.snapshot().leaks());
        }
        assertEquals(PreparationBoard.Phase.VICTORY,sim.phase());
        var receipt=s.finishCampaign(run,sim);assertEquals(240,receipt.credited().gold());
        assertEquals(receipt,s.finishCampaign(run,sim));win(CampaignLevel.THORN_FRONT);
        assertTrue(s.open(false,false).ready());assertEquals(3,p().progress().stars(layout.id()));
    }
    @Test public void starsOnlyImproveAndCannotUnlockContent(){
        assertEquals(3,CampaignLevel.stars(0));assertEquals(2,CampaignLevel.stars(2));assertEquals(1,CampaignLevel.stars(3));
        winThrough(1);var best=p().progress().rate("quiet_path",3);
        assertEquals(3,best.rate("quiet_path",2).upgrade(FIRE_SLIME).stars("quiet_path"));
        assertThrows(IllegalArgumentException.class,()->best.rate("grove_depths",3));
    }
    @Test public void allTwelveLevelsActuallyWinnableWithNoPermanentSpending()throws Exception{
        String waveData=Files.readString(Path.of("../assets/levels/waves.json"));
        var synergy=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        for(var level:CampaignLevel.values()){
            if(level.number()>12)break; // Keep the original no-upgrade, pure-fire benchmark.
            var layout=LevelLayout.parse(Files.readString(Path.of("../assets/levels/"+level.id+".json")));
            assertEquals(level.id,layout.id());var waves=WaveCatalog.parse(waveData,layout.waveIds());
            var run=s.beginCampaign(level.id);var board=new PreparationBoard(layout.grid(),layout.startingMana(),p().progress().unlocked());
            var sim=new BattleSimulation(board,layout.heartHP(),waves,synergy,run.seed(),p().progress().slimeLevels());
            // Deterministic coverage heuristic; no upgrade, no elixir and no grinding.
            var candidates=new ArrayList<Cell>();
            for(int x=0;x<layout.grid().width();x++)for(int y=0;y<layout.grid().height();y++){var c=new Cell(x,y);if(layout.grid().buildable(c))candidates.add(c);}
            candidates.sort(Comparator.<Cell>comparingLong(c->-layout.grid().routes().stream().flatMap(List::stream).filter(r->Math.hypot(c.col()-r.col(),c.row()-r.row())<=FIRE_SLIME.radius()).count()).thenComparingInt(Cell::col).thenComparingInt(Cell::row));
            for(int wave=0;wave<waves.size();wave++){
                for(var c:candidates)if(board.mana()>=40&&board.at(c)==null)assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,c));
                assertTrue(level.id,sim.start());for(int i=0;i<12000&&sim.phase()==PreparationBoard.Phase.RUNNING;i++)sim.step();
                assertNotEquals(level.id,PreparationBoard.Phase.DEFEAT,sim.phase());assertNotEquals(PreparationBoard.Phase.RUNNING,sim.phase());
            }
            assertEquals(level.id,PreparationBoard.Phase.VICTORY,sim.phase());
            System.out.println(level.id+" HP "+sim.snapshot().heart()+" kills "+sim.snapshot().kills()+"/"+(sim.snapshot().kills()+sim.snapshot().leaks()));
            s.finishCampaign(run,sim);
            assertEquals(CampaignLevel.stars(sim.snapshot().leaks()),p().progress().stars(level.id));
        }
        assertEquals(12,p().progress().clearedLevelIds().size());assertEquals(1870,p().wallet().gold());assertEquals(45,p().wallet().biomass());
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
    @Test public void oakRequiresFinalAndResetsOnlyRunProgress()throws Exception{
        assertThrows(ProfileService.SaveFailure.class,()->s.rebirth(rev()));
        assertThrows(ProfileService.SaveFailure.class,()->s.learn(rev(),Oak.COMBAT));
        winThrough(CampaignLevel.values().length);s.claimSpecies(rev(),PRISM);s.upgrade(rev(),PRISM);
        s.buyCocoon(rev(),Cocoon.MEADOW);s.startCocoon(rev(),Cocoon.MEADOW);
        s.startRecipe(rev(),Recipe.COMPOST);s.setReducedMotion(true);s.setLargeText(true);
        var run=s.beginCampaign("quiet_path");
        assertThrows(ProfileService.SaveFailure.class,()->s.rebirth(rev()));
        s.abandon(run);
        var old=p();s.rebirth(old.revision());
        assertThrows(ProfileService.SaveFailure.class,()->s.rebirth(old.revision()));
        assertThrows(ProfileService.SaveFailure.class,()->s.rebirth(rev()));
        assertEquals(old.nextRunSeq(),p().nextRunSeq());assertEquals(1,p().epoch());
        assertEquals(old.progress().unlocked(),p().progress().unlocked());
        assertEquals(1,p().progress().slimeLevels().get(PRISM).intValue());
        assertTrue(p().progress().clearedLevelIds().isEmpty());assertTrue(p().progress().bestStars().isEmpty());
        assertEquals(new Wallet(150,0,20),p().wallet());assertTrue(p().largeText()&&p().reducedMotion());
        assertEquals(Incubator.empty(),p().incubator());assertEquals(Laboratory.legacy(0),p().laboratory());
        assertTrue(ProfileService.endlessUnlocked(p())&&ProfileService.challengeUnlocked(p()));
        assertTrue(DevelopmentRules.elixir(p())&&DevelopmentRules.upgrades(p()));
        assertEquals(p(),new SaveRepository(dir).open(false).profile());
    }
    @Test public void prerequisitesAndOneTimePurchasesPersist(){
        winThrough(CampaignLevel.values().length);s.rebirth(rev());
        assertThrows(ProfileService.SaveFailure.class,()->s.learn(rev(),Oak.ALCHEMY));
        long before=rev();s.learn(before,Oak.MAGIC);
        assertThrows(ProfileService.SaveFailure.class,()->s.learn(before,Oak.COMBAT));
        assertThrows(ProfileService.SaveFailure.class,()->s.learn(rev(),Oak.MAGIC));
        s.learn(rev(),Oak.ALCHEMY);assertTrue(DevelopmentRules.alchemy(p()));
        assertFalse(Oak.MASTERY.available(p()));s.learn(rev(),Oak.AURA);
        assertTrue(Oak.MASTERY.available(p()));assertEquals(7,p().wallet().wisdomSeeds());
        assertThrows(ProfileService.SaveFailure.class,()->s.learn(rev(),Oak.MASTERY));
        s.learn(rev(),Oak.COMBAT);assertEquals(4,p().wallet().wisdomSeeds());
        assertEquals(p(),new SaveRepository(dir).open(false).profile());
        winThrough(CampaignLevel.values().length);s.rebirth(rev());s.learn(rev(),Oak.MASTERY);
        assertEquals(57,Oak.upgrade(p(),1));s.upgrade(rev(),FIRE_SLIME);
        assertEquals(93,p().wallet().gold());assertEquals(12,p().wallet().wisdomSeeds());
    }
    @Test public void allOakBranchesReachableAndEconomyUsesQuotedValues(){
        for(int i=0;i<6;i++){winThrough(CampaignLevel.values().length);s.rebirth(rev());}
        for(var node:Oak.values())s.learn(rev(),node);
        assertEquals(15,p().meta().legacyRanks().size());
        assertEquals(175,p().wallet().gold());assertEquals(20,Oak.mana(p()));assertEquals(3,Oak.heart(p()));
        assertEquals(1.1,Oak.damage(p()),.00001);assertEquals(1.05,Oak.aura(p()),.00001);
        win(CampaignLevel.QUIET_PATH);assertEquals(263,p().wallet().gold());assertEquals(1,p().wallet().biomass());
        s.buyCocoon(rev(),Cocoon.MEADOW);assertEquals(173,p().wallet().gold());
        winThrough(5);assertEquals(15,p().wallet().biomass());s.startRecipe(rev(),Recipe.COMPOST);
        assertEquals(0,p().wallet().biomass());assertEquals(p(),new SaveRepository(dir).open(false).profile());
    }
    @Test public void everyEraMapAndWaveHasValidRoutes()throws Exception{
        String data=Files.readString(Path.of("../assets/levels/waves.json"));
        for(var level:CampaignLevel.values()){
            var base=LevelLayout.parse(Files.readString(Path.of("../assets/levels/"+level.id+".json")));
            var original=WaveSource.fixed(WaveCatalog.parse(data,base.waveIds()));
            for(var era:Era.values()){
                var layout=era.layout(base);var source=era.waves(layout,original);
                assertTrue(layout.grid().routeCount()>=(era==Era.MAGIC||era==Era.DUSK&&level.number()>=4?3:era==Era.SPRING?1:2));
                for(int i=0;i<source.count();i++){
                    var schedule=source.wave(i).schedule();
                    assertEquals(original.wave(i).schedule().size()+era.ordinal(),schedule.size());
                    for(var spawn:schedule)assertTrue(spawn.routeIndex()<layout.grid().routeCount());
                }
            }
        }
    }
    @Test public void completeCampaignThenActuallyWinAutumnOpener()throws Exception{
        allTwelveLevelsActuallyWinnableWithNoPermanentSpending();
        for(var level:CampaignLevel.values())if(level.number()>12)win(level); // Full real-play extension covered by AlphaJourneyTest.
        s.rebirth(rev());s.learn(rev(),Oak.COMBAT);s.learn(rev(),Oak.DMG1);
        var run=s.beginCampaign("quiet_path");var era=Era.of(run.epoch());assertEquals(Era.AUTUMN,era);
        var layout=era.layout(LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json"))));
        var source=era.waves(layout,WaveSource.fixed(WaveCatalog.parse(Files.readString(Path.of("../assets/levels/waves.json")),layout.waveIds())));
        var board=new PreparationBoard(layout.grid(),layout.startingMana()+Oak.mana(p()),p().progress().unlocked());
        var links=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        var sim=new BattleSimulation(board,layout.heartHP(),source,links,42,p().progress().slimeLevels(),false,null,Oak.damage(p()),Oak.aura(p()),era);
        assertEquals(1.2,source.hpMultiplier(0),.001);
        assertEquals(FIRE_SLIME.damage()*1.05,sim.damage(FIRE_SLIME),.001);
        for(var c:List.of(new Cell(3,0),new Cell(4,1),new Cell(5,3)))assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,c));
        for(int i=0;i<source.count();i++){
            assertTrue(sim.start());
            for(int tick=0;tick<12000&&sim.phase()==PreparationBoard.Phase.RUNNING;tick++)sim.step();
        }
        assertEquals(PreparationBoard.Phase.VICTORY,sim.phase());
        s.finishCampaign(run,sim);assertEquals(1,p().progress().clearedLevelIds().size());
    }
    @Test public void goalsPayOnlyOnceAcrossReloadAndRebirth(){
        var goal=Garden.Goal.FIRST;
        assertThrows(ProfileService.SaveFailure.class,()->s.claimGoal(rev(),goal));
        winThrough(1);long balance=p().wallet().gold(),before=rev();
        s.claimGoal(before,goal);assertEquals(balance+25,p().wallet().gold());
        assertThrows(ProfileService.SaveFailure.class,()->s.claimGoal(before,goal));
        assertTrue(s.open(false,false).ready());
        assertThrows(ProfileService.SaveFailure.class,()->s.claimGoal(rev(),goal));
        winThrough(CampaignLevel.values().length);s.rebirth(rev());assertTrue(goal.claimed(p()));
        assertTrue(Garden.Goal.FOREST.claimed(p()));assertTrue(Garden.Goal.REBIRTH.ready(p()));
        assertTrue(Garden.Goal.TEAM.claimed(p()));assertFalse(Garden.Goal.HATCH.ready(p()));
        s.buyCocoon(rev(),Cocoon.MEADOW);s.startCocoon(rev(),Cocoon.MEADOW);
        assertTrue(Garden.Goal.HATCH.ready(p()));assertFalse(Garden.Goal.ENDLESS.ready(p()));
    }
    @Test public void claimAllBeforeResetIsAtomicAndCannotBeDelayedForProfit(){
        winThrough(CampaignLevel.values().length);long gold=p().wallet().gold();int goals=Garden.readyGold(p());assertTrue(goals>0);
        var old=p();s.claimReadyGoals(rev());assertEquals(gold+goals,p().wallet().gold());
        assertThrows(ProfileService.SaveFailure.class,()->s.claimReadyGoals(old.revision()));
        assertEquals(0,Garden.readyGold(p()));
        s.rebirth(rev());assertEquals(Oak.initialGold(p()),p().wallet().gold());
        assertTrue(Garden.Goal.REBIRTH.ready(p()));
        assertEquals(75,Garden.readyGold(p()));
    }
    @Test public void discountedIntroTimersPersistAndNormalOrdersDoNotRepeat()throws Exception{
        winThrough(5);fund(500,40);timed();
        s.buyCocoon(rev(),Cocoon.MEADOW);s.startCocoon(rev(),Cocoon.MEADOW);
        var slot=p().incubator().slot();assertEquals(180,slot.secondsLeft(now.get()));
        s.startRecipe(rev(),Recipe.COMPOST);var job=p().laboratory().job();
        assertEquals(60,job.secondsLeft(now.get()));assertEquals(30,p().wallet().biomass());
        timed();assertEquals(slot,p().incubator().slot());assertEquals(job,p().laboratory().job());
        now.set(job.endsAt());s.claimRecipe(rev(),job.id());
        assertEquals(20,Oak.compost(p()));
        produce(Recipe.POWER);
        assertEquals(30,DevelopmentRules.recipeMinutes(p(),Recipe.HEART));
        now.set(slot.endsAt());s.claimCocoon(rev());
        s.buyCocoon(rev(),Cocoon.MEADOW);s.startCocoon(rev(),Cocoon.MEADOW);
        assertEquals(1800,p().incubator().slot().secondsLeft(now.get()));
        s.startRecipe(rev(),Recipe.COMPOST);assertEquals(1200,p().laboratory().job().secondsLeft(now.get()));
    }
    @Test public void skipAndRestoreTipsBeforeFirstVictory(){
        assertTrue(Garden.teach(p()));s.tips(rev(),false);s.open(false,false);
        assertFalse(Garden.teach(p()));s.tips(rev(),true);assertTrue(Garden.teach(p()));
        winThrough(1);assertFalse(Garden.teach(p()));
    }
    @Test public void awayGoldSurvivesColdStartAndCapsAtEightHours(){
        var clock=new java.util.concurrent.atomic.AtomicLong(10000L);
        s=new ProfileService(new SaveRepository(dir),clock::get);s.open(false,false);
        long before=rev();s.background(true);assertEquals(before,rev());
        winThrough(1);s.background(true);clock.addAndGet(36000000L);s.background(true);
        s.open(false,false);assertEquals(80,p().meta().pendingIdleGold());long ready=rev();
        s.background(false);assertEquals(ready,rev());s.claimIdle(ready);
        assertEquals(310,p().wallet().gold());assertThrows(ProfileService.SaveFailure.class,()->s.claimIdle(ready));
        assertThrows(ProfileService.SaveFailure.class,()->s.claimIdle(rev()));
    }
    @Test public void clockRollbackAndFractionalMinutesCannotMintExtraGold(){
        var clock=new java.util.concurrent.atomic.AtomicLong(10000000L);
        s=new ProfileService(new SaveRepository(dir),clock::get);s.open(false,false);winThrough(1);
        s.background(true);clock.set(0);s.background(false);
        s.background(true);clock.set(10000000L);s.background(false);assertEquals(0,p().meta().pendingIdleGold());
        for(int i=0;i<2;i++){s.background(true);clock.addAndGet(180000L);s.background(false);}
        assertEquals(1,p().meta().pendingIdleGold());
    }
    @Test public void cappedWalletRetainsUnpaidIncomeAndQuest()throws Exception{
        var clock=new java.util.concurrent.atomic.AtomicLong(5000L);
        s=new ProfileService(new SaveRepository(dir),clock::get);s.open(false,false);winThrough(1);
        fund(Wallet.GOLD_CAP-1,0);s.background(true);clock.addAndGet(3600000L);s.background(false);
        s.claimIdle(rev());assertEquals(9,p().meta().pendingIdleGold());
        assertThrows(ProfileService.SaveFailure.class,()->s.claimGoal(rev(),Garden.Goal.FIRST));
        assertTrue(Garden.Goal.FIRST.ready(p()));
        s.upgrade(rev(),FIRE_SLIME);s.claimIdle(rev());assertEquals(0,p().meta().pendingIdleGold());
    }
    @Test public void activeBattleRetainsItsIdentityAcrossAwayInterval(){
        var clock=new java.util.concurrent.atomic.AtomicLong(5000L);
        s=new ProfileService(new SaveRepository(dir),clock::get);s.open(false,false);winThrough(1);
        var run=s.beginCampaign("quiet_path");s.background(true);clock.addAndGet(3600000L);s.background(false);
        assertThrows(ProfileService.SaveFailure.class,()->s.claimIdle(rev()));
        assertThrows(ProfileService.SaveFailure.class,()->s.claimGoal(rev(),Garden.Goal.FIRST));
        assertEquals(run,p().activeRun());s.abandon(run);assertEquals(10,p().meta().pendingIdleGold());
    }
}
