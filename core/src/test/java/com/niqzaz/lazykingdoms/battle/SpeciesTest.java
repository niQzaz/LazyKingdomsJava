package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.content.EnemyType.*;

public class SpeciesTest {
    private static Synergies catalog()throws Exception{
        return SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
    }
    private static PreparationBoard board(){
        List<Cell> path=new ArrayList<>();
        for(int x=0;x<12;x++)path.add(new Cell(x,1));
        return new PreparationBoard(new Grid(12,3,path,Set.of()),600,Set.of(DefenderType.values()),Map.of());
    }
    private static BattleSimulation fight(DefenderType type,EnemyType enemy,int count)throws Exception{
        var b=board();assertEquals(PreparationBoard.Outcome.OK,b.place(type,new Cell(1,0)));
        var w=new WaveCatalog.Wave("test",List.of(new WaveCatalog.Group(enemy,count,0,1)),0);
        var sim=new BattleSimulation(b,20,List.of(w),catalog(),42,Map.of(),true);
        assertTrue(sim.start());sim.step();return sim;
    }
    @Test public void catalogHasDistinctStableIdsAndFiveRarities(){
        var ids=new HashSet<String>();var rarities=new HashSet<DefenderType.Rarity>();
        for(var type:DefenderType.values()){
            assertTrue(ids.add(type.id()));assertSame(type,DefenderType.fromId(type.id()));
            if(!type.flower()){
                rarities.add(type.rarity());assertFalse(type.ability().isBlank());
                assertTrue(type.projectileSpeed()>0);assertTrue(type.periodTicks()>0);
            }
        }
        assertEquals(18,ids.size());assertEquals(5,rarities.size());
    }
    @Test public void speciesShareRecipesButCannotMergeWithBase()throws Exception{
        var c=catalog();
        for(var type:DefenderType.values())if(type.specialist()){
            var b=board();b.place(type,new Cell(1,0));b.place(type.element(),new Cell(2,0));
            assertNotEquals(PreparationBoard.Outcome.OK,b.canDrop(b.at(new Cell(1,0)).id(),new Cell(2,0)));
            for(var flower:DefenderType.values())if(flower.flower()){
                var base=board();var variant=board();
                base.place(type.element(),new Cell(1,0));variant.place(type,new Cell(1,0));
                for(var grid:List.of(base,variant))grid.place(flower,new Cell(0,0));
                assertEquals(c.resolve(base.snapshot().units()).values().stream().flatMap(a->a.rules().stream()).toList(),
                        c.resolve(variant.snapshot().units()).values().stream().flatMap(a->a.rules().stream()).toList());
            }
        }
    }
    @Test public void emberFiresFasterAndBubbleSlowsAfterImpact()throws Exception{
        var a=fight(EMBER,HEAVY,1);var b=fight(BUBBLE,HEAVY,1);
        for(int i=0;i<20;i++){a.step();b.step();}
        assertEquals(2,a.snapshot().shotsFired());assertEquals(1,b.snapshot().shotsFired());
        assertTrue(b.snapshot().enemies().get(0).slowed());
        assertEquals(.65*(1+20*.75)/30,b.snapshot().enemies().get(0).distance(),1e-8);
    }
    @Test public void thornPiercesExactlyOneFollower()throws Exception{
        var sim=fight(THORN,HEAVY,3);
        for(int i=0;i<30;i++)sim.step();
        assertEquals(19*2+19*.6,sim.snapshot().damageDealt(),1e-8);
        assertEquals(180,sim.snapshot().enemies().get(2).hp(),0);
    }
    @Test public void thunderAndPrismHaveConditionalDamage()throws Exception{
        var thunder=fight(THUNDER,HEAVY,1);
        for(int i=0;i<2*THUNDER.periodTicks();i++)thunder.step();
        assertEquals(60,thunder.snapshot().damageDealt(),1e-8);
        assertEquals(18,fight(PRISM,ORDINARY,1).snapshot().damageDealt(),0);
        assertEquals(31.5,fight(PRISM,HEAVY,1).snapshot().damageDealt(),0);
        assertEquals(15.75,fight(PRISM,BOSS,1).snapshot().damageDealt(),0);
    }
    @Test public void eclipseMarksGroupEveryThirdImpact()throws Exception{
        var sim=fight(ECLIPSE,HEAVY,2);
        for(int i=0;i<2*ECLIPSE.periodTicks();i++)sim.step();
        assertEquals(66,sim.snapshot().damageDealt(),1e-8);
        assertTrue(sim.snapshot().enemies().stream().allMatch(BattleSimulation.EnemyView::exposed));
        for(int i=0;i<ECLIPSE.periodTicks();i++)sim.step();
        assertEquals(66+22*1.15,sim.snapshot().damageDealt(),1e-8);
    }
}
