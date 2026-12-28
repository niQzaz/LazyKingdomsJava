package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;

/** Actual paced campaign waves, fixed legal budget, held-out combat seeds. No purchased inventory or temporary stat buffs. */
public class ExpansionBalanceTest {
    private static final Path LEVELS=Path.of("../assets/levels");
    private enum Policy { FIRE, CHAIN, MIXED }
    private record Result(boolean won,int hp,int waves,int spent,double specialistDamage,int slowSamples){}
    private static LevelLayout map(CampaignLevel level)throws Exception{
        return LevelLayout.parse(Files.readString(LEVELS.resolve(level.id+".json")));
    }
    private static Synergies links()throws Exception{
        return SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
    }
    private static DefenderType specialist(CampaignLevel l){
        return switch(l){case ECHO_GARDENS->THORN;case SHIELD_GORGE->PRISM;default->BUBBLE;};
    }
    private static Result play(CampaignLevel level,CampaignPacing.Setup setup,WaveSource waves,Synergies links,
                               Policy policy,int candidate,long seed,int rank,int maxWaves){
        var map=setup.layout();var special=specialist(level);
        var roster=new BattleLoadout(policy==Policy.FIRE?Set.of(FIRE_SLIME):
                policy==Policy.CHAIN?Set.of(FIRE_SLIME,ELECTRIC_FLOWER):Set.of(FIRE_SLIME,ELECTRIC_FLOWER,special));
        assertTrue(special.rewardLevel()<=5);
        var ranks=Map.of(FIRE_SLIME,rank,special,1);
        var board=new PreparationBoard(map.grid(),map.startingMana(),roster.types(),ranks);
        var sim=new BattleSimulation(board,map.heartHP(),waves,links,seed,ranks,false);
        var free=PilotBalanceTest.cells(map);var random=new Random(41400L+candidate);
        var scores=new HashMap<Cell,Double>();
        for(var c:free)scores.put(c,PilotBalanceTest.coverage(map,c,FIRE_SLIME)+(candidate==0?0:random.nextDouble()*3));
        Cell aura=null;
        int spent=0,slow=0;
        if(policy!=Policy.FIRE){
            aura=free.stream().max(Comparator.comparingDouble(c->free.stream()
                    .filter(o->!c.equals(o)&&Synergies.adjacent(c,o))
                    .map(scores::get).sorted(Comparator.reverseOrder()).limit(3).mapToDouble(Double::doubleValue).sum())).orElseThrow();
            assertEquals(PreparationBoard.Outcome.OK,board.place(ELECTRIC_FLOWER,aura));
            free.remove(aura);spent+=ELECTRIC_FLOWER.cost();
        }
        final Cell hub=aura;
        free.sort(Comparator.<Cell>comparingDouble(c->scores.get(c)+(hub!=null&&Synergies.adjacent(c,hub)?6:0)).reversed());
        boolean placedSpecial=false;
        for(int wave=0;wave<Math.min(waves.count(),maxWaves)&&sim.phase()==Phase.PREP;wave++){
            // Leave the opener affordable, then put a guaranteed specialist into the fight.
            if(policy==Policy.MIXED&&!placedSpecial&&wave>0&&board.mana()>=special.cost()&&!free.isEmpty()){
                var c=free.stream().max(Comparator.comparingDouble(o->PilotBalanceTest.coverage(map,o,special)
                        +(hub!=null&&Synergies.adjacent(o,hub)?2:0)+scores.get(o)*.05)).orElseThrow();
                assertEquals(PreparationBoard.Outcome.OK,board.place(special,c));free.remove(c);spent+=special.cost();placedSpecial=true;
            }
            while(board.mana()>=FIRE_SLIME.cost()&&!free.isEmpty()){
                assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,free.remove(0)));spent+=FIRE_SLIME.cost();
            }
            assertTrue(sim.start());
            int budget=18000;
            while(sim.phase()==Phase.RUNNING&&budget-->0){
                sim.step();
                if(budget%30==0&&sim.snapshot().enemies().stream().anyMatch(BattleSimulation.EnemyView::slowed))slow++;
            }
            assertNotEquals(level.id,Phase.RUNNING,sim.phase());
        }
                var s=sim.snapshot();
        return new Result(sim.phase()==Phase.VICTORY,s.heart(),sim.clearedWaves(),spent,s.damageByDefender().getOrDefault(special,0d),slow);
    }
    @Test public void sixMapsHaveReproducibleMixedAndBaseRosterStrategies()throws Exception{
        var ls=links();var data=Files.readString(LEVELS.resolve("waves.json"));int mixedAdvantages=0;
        for(var level:CampaignLevel.values())if(level.crystal()){
            var map=map(level);var source=WaveSource.fixed(WaveCatalog.parse(data,map.waveIds()));
            var setup=CampaignPacing.prepare(Era.SPRING,map,source);
            double plain=0,mixed=0;
            for(var policy:Policy.values()){
                int best=0;double score=-1;
                for(int candidate=0;candidate<32;candidate++){
                    var r=play(level,setup,setup.waves(),ls,policy,candidate,42,5,10);
                    double value=(r.won?1000:0)+r.hp*10+r.waves-r.spent*.0001;
                    if(value>score){best=candidate;score=value;}
                }
                double hp=0,cost=0,damage=0,slow=0;int wins=0;
                for(int seed=1000;seed<1006;seed++){
                    var r=play(level,setup,setup.waves(),ls,policy,best,seed,5,10);
                    hp+=r.hp;cost+=r.spent;damage+=r.specialistDamage;slow+=r.slowSamples;if(r.won)wins++;
                }
                System.out.printf("EXPANSION %s %s %d/6 hp=%.1f mana=%.1f specialistDamage=%.0f slowSamples=%.0f candidate=%d%n",
                        level.id,policy,wins,hp/6,cost/6,damage/6,slow/6,best);
                if(policy!=Policy.FIRE)assertEquals(level.id+" "+policy,6,wins);
                if(policy==Policy.MIXED){assertTrue(level.id,damage>0);mixed=hp;}
                if(policy==Policy.FIRE)plain=hp;
            }
            if(mixed>plain)mixedAdvantages++;
        }
        System.out.println("EXPANSION mixed HP advantage maps = "+mixedAdvantages);
        assertTrue("At least two new maps benefit from mixed roles",mixedAdvantages>=2);
    }
}
