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
    enum Policy { CHAIN, BURN, JOURNEY, ONLY_START, FIRE, SCATTER, RANK5 }
    private record Result(BattleSimulation battle,int ticks,int count){}
    private Result play(CampaignLevel level,Era era,Policy policy,long seed,BattleLoadout roster,Recipe active){
        return play(level,era,policy,seed,roster,active,-1,false);
    }
    private Result play(CampaignLevel level,Era era,Policy policy,long seed,BattleLoadout roster,Recipe active,int startCap,boolean support){
        var map=era.layout(layouts.get(level));var grid=map.grid();
        var source=era.waves(map,waves.get(level));
        // Test-only experiment. The first two wave rewards refund the exact withheld amount.
        if(startCap<0){
            var setup=CampaignPacing.prepare(era,layouts.get(level),waves.get(level));
            map=setup.layout();source=setup.waves();
        }
        int withheld=startCap<0?0:Math.max(0,map.startingMana()-startCap);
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
        var ranks=policy==Policy.JOURNEY?p().progress().slimeLevels():Map.of(FIRE_SLIME,policy==Policy.RANK5||policy==Policy.CHAIN||policy==Policy.BURN?5:1);
        var board=new PreparationBoard(grid,map.startingMana()-withheld+Oak.mana(p())+(active==Recipe.ABUNDANCE?DevelopmentRules.ELIXIR_MANA:0),roster.types(),ranks);
        var sim=new BattleSimulation(board,map.heartHP()+Oak.heart(p()),source,links,seed,ranks,false,active,Oak.damage(p()),Oak.aura(p()),era);
        List<Cell> cells=new ArrayList<>();
        for(int x=0;x<grid.width();x++)for(int y=0;y<grid.height();y++){
            var c=new Cell(x,y);if(grid.buildable(c))cells.add(c);
        }
        cells.sort(Comparator.comparingLong(c->-grid.routes().stream().flatMap(List::stream)
            .filter(r->Math.hypot(r.col()-c.col(),r.row()-c.row())<=FIRE_SLIME.radius()).count()));
        if(policy==Policy.SCATTER)Collections.shuffle(cells,new Random(seed));
        int ticks=0;
        if((policy==Policy.JOURNEY&&level.crystal())||policy==Policy.CHAIN||policy==Policy.BURN){
            // Late region teaches a chain hub. Place a flower next to the two best firing cells.
            var aura=cells.stream().max(Comparator.comparingDouble(c->cells.stream()
                    .filter(other->!other.equals(c)&&Synergies.adjacent(c,other))
                    .mapToDouble(other->grid.routes().stream().flatMap(List::stream)
                        .filter(r->Math.hypot(r.col()-other.col(),r.row()-other.row())<=FIRE_SLIME.radius()).count())
                    .boxed().sorted(Comparator.reverseOrder()).limit(3).mapToDouble(n->n).sum())).orElseThrow();
            assertEquals(PreparationBoard.Outcome.OK,board.place(policy==Policy.BURN?NATURE_FLOWER:ELECTRIC_FLOWER,aura));
            cells.sort(Comparator.comparingLong(c->-grid.routes().stream().flatMap(List::stream)
                    .filter(r->Math.hypot(r.col()-c.col(),r.row()-c.row())<=FIRE_SLIME.radius()).count()
                    -(Synergies.adjacent(c,aura)?6:0)));
        }else if(policy==Policy.JOURNEY||support){
            Cell first=cells.stream().filter(c->cells.stream().anyMatch(other->!other.equals(c)&&Synergies.adjacent(c,other))).findFirst().orElse(cells.get(0));
            assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,first));
            Cell flower=cells.stream().filter(c->!c.equals(first)&&Synergies.adjacent(c,first)).findFirst().orElse(null);
            if(flower!=null)assertEquals(PreparationBoard.Outcome.OK,board.place(NATURE_FLOWER,flower));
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
        var roster=new BattleLoadout(level.number()==1?Set.of(FIRE_SLIME,NATURE_FLOWER):level.crystal()?Set.of(FIRE_SLIME,ELECTRIC_FLOWER,WATER_SLIME):Set.of(FIRE_SLIME,NATURE_FLOWER,WATER_SLIME));
        var run=service.beginSelected(Profile.Mode.CAMPAIGN,level.id,0,active,roster);
        var result=play(level,Era.of(run.epoch()),Policy.JOURNEY,run.seed(),roster,active);
        var sim=result.battle();assertEquals(level.id+" "+Era.of(run.epoch())+" HP="+sim.snapshot().heart()+" wave="+sim.snapshot().wave()+" leaks="+sim.snapshot().leaks(),Phase.VICTORY,sim.phase());
        var receipt=service.finishRun(run,sim);long revision=rev();
        System.out.printf("JOURNEY %s %02d %s HP=%d gold=%d rank=%d seed=%d%n",Era.of(run.epoch()),level.number(),
                level.id,sim.snapshot().heart(),p().wallet().gold(),p().progress().slimeLevels().get(FIRE_SLIME),run.seed());
        assertEquals(receipt,service.finishRun(run,sim));assertEquals(revision,rev());
        clock.addAndGet(result.ticks()*1000L/30);
        System.out.printf("PLAY %d %s hp=%d ticks=%d units=%d gold=%d biomass=%d%n",run.epoch(),level.id,
                sim.snapshot().heart(),result.ticks(),result.count(),p().wallet().gold(),p().wallet().biomass());
    }
    private void recipe(Recipe recipe){
        service.startRecipe(rev(),recipe);var job=p().laboratory().job();
        clock.set(job.endsAt());load();service.claimRecipe(rev(),job.id());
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
                case THORN_FRONT -> assertEquals(1483,p().wallet().gold());
                default -> {}
            }
        }
        assertEquals(5,(int)p().progress().slimeLevels().get(FIRE_SLIME));
        assertEquals(0,p().laboratory().count(Recipe.POWER));
        assertEquals(2883,p().wallet().gold());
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
    @Test public void introductoryProductionRunsDuringNormalCampaignWithoutWaiting(){
        boolean hatched=false,used=false;
        for(var level:CampaignLevel.values()){
            Recipe active=level==CampaignLevel.FOREST_POST?Recipe.POWER:null;
            if(active!=null){assertEquals(1,p().laboratory().count(active));used=true;}
            victory(level,active);
            if(level==CampaignLevel.QUIET_PATH){
                service.claimGoal(rev(),Garden.Goal.FIRST);
                service.buyCocoon(rev(),Cocoon.MEADOW);
                service.startCocoon(rev(),Cocoon.MEADOW);
                assertEquals(180,p().incubator().slot().secondsLeft(clock.get()));
                service.upgrade(rev(),FIRE_SLIME);
            }
            if(!hatched&&p().incubator().slot()!=null&&p().incubator().slot().ready(clock.get())){
                load();service.claimCocoon(rev());hatched=true;
            }
            if(level==CampaignLevel.TWILIGHT_GARDEN){
                assertTrue(hatched);assertEquals(10,Oak.compost(p()));
                service.startRecipe(rev(),Recipe.COMPOST);
                assertEquals(60,p().laboratory().job().secondsLeft(clock.get()));
            }
            if(level==CampaignLevel.GROVE_DEPTHS){
                var job=p().laboratory().job();assertEquals(0,job.secondsLeft(clock.get()));
                service.claimRecipe(rev(),job.id());
                service.startRecipe(rev(),Recipe.POWER);
                assertEquals(120,p().laboratory().job().secondsLeft(clock.get()));
            }
            if(level==CampaignLevel.GROVE_HEART){
                load();var job=p().laboratory().job();assertEquals(0,job.secondsLeft(clock.get()));
                service.claimRecipe(rev(),job.id());
            }
            if(level.number()>1&&p().progress().slimeLevels().get(FIRE_SLIME)<5
                    &&p().wallet().gold()>=Oak.upgrade(p(),p().progress().slimeLevels().get(FIRE_SLIME)))
                service.upgrade(rev(),FIRE_SLIME);
        }
        assertTrue(hatched&&used);assertEquals(0,p().laboratory().count(Recipe.POWER));
        assertEquals(20,Oak.compost(p()));assertEquals(30,DevelopmentRules.recipeMinutes(p(),Recipe.POWER));
        assertEquals(30,DevelopmentRules.cocoonMinutes(p(),Cocoon.MEADOW));
        assertTrue(Oak.finished(p()));
    }

    @Test public void campaignPacingConservesManaAndChangesOnlySpringCampaign(){
        for(var era:Era.values())for(var level:CampaignLevel.values()){
            var base=layouts.get(level);var ordinary=era.layout(base);var original=era.waves(ordinary,waves.get(level));
            var paced=CampaignPacing.prepare(era,base,waves.get(level));
            assertEquals(ordinary.grid().routes(),paced.layout().grid().routes());
            assertEquals(original.count(),paced.waves().count());
            int before=ordinary.startingMana(),after=paced.layout().startingMana();
            assertEquals(era==Era.SPRING&&level.number()>=4?Math.min(120,before):before,after);
            int withheld=before-after;
            for(int i=0;i<original.count();i++){
                var a=original.wave(i);var b=paced.waves().wave(i);
                assertEquals(a.id(),b.id());
                boolean springOpening=era==Era.SPRING && i==0;
                WaveCatalog.Group expected=springOpening?switch(level){
                    case GROVE_DEPTHS -> new WaveCatalog.Group(EnemyType.FAST,18,0,9,0);
                    case THREE_BROOKS -> new WaveCatalog.Group(EnemyType.ELITE,4,0,90,0);
                    case MIST_GLADE -> new WaveCatalog.Group(EnemyType.FAST,24,0,8,0);
                    case ECHO_GARDENS,MOON_TERRACES -> new WaveCatalog.Group(EnemyType.ELITE,5,0,90,0);
                    default -> null;
                }:null;
                assertEquals(expected==null?a.groups():List.of(expected),b.groups());
                double scale=springOpening&&level==CampaignLevel.MOON_TERRACES?1.1:1;
                assertEquals(original.hpMultiplier(i)*scale,paced.waves().hpMultiplier(i),0);
                assertEquals(i==0?withheld/2:i==1?withheld-withheld/2:0,b.manaReward()-a.manaReward());
                if(i<original.count()-1){before+=a.manaReward();after+=b.manaReward();}
            }
            assertEquals(before,after);
        }
    }

    @Test public void activePolicyPassesAllFourEpochsWithoutReplays(){
        for(var era:Era.values()){
            assertEquals(era,Era.of(p().epoch()));
            for(var level:CampaignLevel.values()){
                victory(level,null);
                // Spend on real upgrades (not injected stats); diversify spare budget into water.
                for(var t:List.of(FIRE_SLIME,WATER_SLIME)){
                    Integer rank=p().progress().slimeLevels().get(t);
                    if(rank!=null&&rank<DevelopmentRules.MAX_RANK&&p().wallet().gold()>=Oak.upgrade(p(),rank))
                        service.upgrade(rev(),t);
                }
            }
            assertTrue(Oak.finished(p()));
            // Permanent perks bought in priority order with earned seeds only.
            if(Garden.readyGold(p())>0)service.claimReadyGoals(rev());
            service.rebirth(rev());load();
            for(var node:List.of(Oak.COMBAT,Oak.DMG1,Oak.HEART,Oak.MANA,Oak.DMG2,Oak.MAGIC,Oak.AURA))
                if(node.available(p())&&p().wallet().wisdomSeeds()>=node.cost)service.learn(rev(),node);
        }
        assertEquals(4,p().epoch());
    }
    @Test public void sameCellsRewardDifferentFlowersForRushAndSpacedElites(){
        var roster=new BattleLoadout(Set.of(FIRE_SLIME,NATURE_FLOWER,ELECTRIC_FLOWER));
        for(var level:List.of(CampaignLevel.GROVE_DEPTHS,CampaignLevel.THREE_BROOKS,
                CampaignLevel.MIST_GLADE,CampaignLevel.MOON_TERRACES)){
            var chain=play(level,Era.SPRING,Policy.CHAIN,1000,roster,null).battle();
            var burn=play(level,Era.SPRING,Policy.BURN,1000,roster,null).battle();
            assertEquals(level.id,Phase.VICTORY,chain.phase());
            assertEquals(level.id,Phase.VICTORY,burn.phase());
            int advantage=chain.snapshot().heart()-burn.snapshot().heart();
            boolean rush=level==CampaignLevel.GROVE_DEPTHS||level==CampaignLevel.MIST_GLADE;
            assertTrue(level.id,rush?advantage>0:advantage<0);
        }
    }

    @Test public void comparePlacementPolicies(){
        var roster=new BattleLoadout(Set.of(FIRE_SLIME));
        for(var era:Era.values())for(var policy:Policy.values()){
            if(policy==Policy.JOURNEY||policy==Policy.CHAIN||policy==Policy.BURN)continue;
            int wins=0,perfect=0,total=0,ticks=0;
            StringJoiner details=new StringJoiner(",");
            for(var level:CampaignLevel.values()){
                if(level.number()>12)break;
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
            if(era==Era.SPRING&&policy==Policy.ONLY_START)assertTrue(wins<12);
            if(era==Era.SPRING&&policy==Policy.FIRE)assertEquals(12,wins);
            if(policy==Policy.RANK5)assertEquals(12,wins);
            System.out.printf("PROBE %s %s %d/%d perfect=%d ticks=%d perMap=%s%n",era,policy,wins,total,perfect,ticks,details);
        }
    }

    @Test public void pairedManaExperiment(){
        var roster=new BattleLoadout(Set.of(FIRE_SLIME,NATURE_FLOWER));
        for(int cap:new int[]{999,120,100,80})for(String style:List.of("HOLD","BUILD","IGNITE","SCATTER")){
            var policy=switch(style){case "HOLD"->Policy.ONLY_START;case "SCATTER"->Policy.SCATTER;default->Policy.FIRE;};
            int attempts=0,wins=0,perfect=0;var detail=new StringJoiner(",");
            for(var level:CampaignLevel.values()){
                if(level.number()<4||level.number()>12)continue;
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
