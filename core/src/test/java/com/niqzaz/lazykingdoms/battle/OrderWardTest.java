package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.*;
import org.junit.Test;
import java.util.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.content.WaveSource.Ward.*;
import static org.junit.Assert.*;

public class OrderWardTest {
    private BattleSimulation trial(DefenderType flower,DefenderType slime,boolean escort)throws Exception{
        List<Cell> path=new ArrayList<>();
        for(int i=0;i<14;i++)path.add(new Cell(i,0));
        var b=new PreparationBoard(new Grid(14,4,path,Set.of()),165,Set.of(slime,flower));
        assertEquals(PreparationBoard.Outcome.OK,b.place(slime,new Cell(1,1)));
        assertEquals(PreparationBoard.Outcome.OK,b.place(flower,new Cell(1,2)));
        var source=new WaveSource(){
            public int count(){return 1;}
            public Ward ward(){return ASH;}
            public WaveCatalog.Wave wave(int index){
                var boss=new WaveCatalog.Group(EnemyType.WARDEN,1,escort?1:0,1);
                var group=new WaveCatalog.Group(EnemyType.HEAVY,1,0,1);
                return new WaveCatalog.Wave("ash",escort?List.of(group,boss):List.of(boss),0);
            }
        };
        var battle=new BattleSimulation(b,20,source,BattleSimulationTest.catalog(),42,Map.of(slime,1));
        assertTrue(battle.start());return battle;
    }

    @Test public void fireChainHitsOnlyBossAtFortyPercent()throws Exception{
        var fire=trial(ELECTRIC_FLOWER,FIRE_SLIME,true);
        BattleSimulationTest.stepUntil(fire,()->fire.snapshot().impacts()==1,30);
        var enemies=fire.snapshot().enemies();
        assertEquals(180-24,enemies.get(0).hp(),1e-8);
        assertEquals(1250-12*.4,enemies.get(1).hp(),1e-8);
        var water=trial(ELECTRIC_FLOWER,WATER_SLIME,true);
        BattleSimulationTest.stepUntil(water,()->water.snapshot().impacts()==1,30);
        assertEquals(1250-7.5,water.snapshot().enemies().get(1).hp(),1e-8);
        assertEquals(0,water.blockedDamage(),1e-8);
    }

    @Test public void existingBurnUsesLivePhaseAndFixedClock()throws Exception{
        var a=trial(NATURE_FLOWER,FIRE_SLIME,false);
        var b=trial(NATURE_FLOWER,FIRE_SLIME,false);
        for(int i=0;i<119;i++){
            a.advance(1.0/30,1);b.advance(1.0/60,2);
        }
        assertEquals(a.snapshot(),b.snapshot());
        assertEquals(1,a.snapshot().enemies().get(0).boss().ticksRemaining());
        a.pause();var before=a.snapshot();a.advance(.25,2);assertEquals(before,a.snapshot());a.resume();
        double hp=before.enemies().get(0).hp();
        a.step();var opened=a.snapshot().enemies().get(0);
        assertFalse(opened.boss().shielded());
        assertEquals(24*.35/30*.4,hp-opened.hp(),1e-8);
        a.step();
        assertEquals(24*.35/30,opened.hp()-a.snapshot().enemies().get(0).hp(),1e-8);
        while(a.snapshot().tick()<240)a.step();
        assertTrue(a.snapshot().enemies().get(0).boss().shielded());
    }

    @Test public void rankFactorLeavesFormsAndBaseDamageIntact(){
        for(int form=1;form<=3;form++)for(int rank=1;rank<=10;rank++){
            double factor=BattleSimulation.shieldFactor(SMALL,EnemyType.WARDEN,FIRE_SLIME,rank);
            assertEquals(DevelopmentRules.damage(FIRE_SLIME,Math.min(rank,3),form),
                    DevelopmentRules.damage(FIRE_SLIME,rank,form)*factor,1e-9);
        }
        assertEquals(.4,BattleSimulation.shieldFactor(ASH,EnemyType.WARDEN,EMBER,10),0);
        assertEquals(.35,BattleSimulation.shieldFactor(NORMAL,EnemyType.WARDEN,FIRE_SLIME,10),1e-9);
    }
}
