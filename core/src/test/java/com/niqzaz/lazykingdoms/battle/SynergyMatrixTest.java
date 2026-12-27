package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import org.junit.Test;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.Synergies.Effect.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase.*;

/** Parameterised LK-07A.3a matrix: all 24 cells, M2 conflicts, forecast == actual and lifecycle. */
public class SynergyMatrixTest {
    private static Synergies catalog() throws Exception {return BattleSimulationTest.catalog();}
    private static LevelLayout quiet() throws Exception {return LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));}
    private static PreparationBoard board(int mana) throws Exception {
        return new PreparationBoard(quiet().grid(),mana,Set.of(DefenderType.values()));
    }
    private static PreparationBoard.Unit u(long id,DefenderType type,int col,int row){
        return new PreparationBoard.Unit(id,type,new Cell(col,row),type.cost());
    }
    private static List<String> signature(Map<Long,Synergies.ActiveAuras> map){
        var out=new ArrayList<String>();
        for(var e:map.entrySet())for(var l:e.getValue().links())
            out.add(e.getKey()+":"+l.rule().id()+"@"+l.flower().cell().col()+","+l.flower().cell().row());
        Collections.sort(out);return out;
    }
    private static List<String> rejections(Map<Long,Synergies.ActiveAuras> map,long slime){
        var a=map.get(slime);return a==null?List.of():a.reasons().stream().map(Enum::name).sorted().toList();
    }

    @Test public void allTwentyFourCellsResolveIndividuallyOnARealBoard() throws Exception {
        var cat=catalog();var rules=cat.rules();assertEquals(24,rules.size());
        var pairs=new HashSet<String>();var effects=new HashSet<Synergies.Effect>();
        for(var r:rules){
            assertTrue(pairs.add(r.slime()+"+"+r.flower()));
            effects.add(r.effect());
            var b=board(500);var sId=b.place(r.slime(),new Cell(1,0));var fId=b.place(r.flower(),new Cell(0,0));
            assertEquals(PreparationBoard.Outcome.OK,sId);assertEquals(PreparationBoard.Outcome.OK,fId);
            var resolved=cat.resolve(b.snapshot().units());
            var slime=b.at(new Cell(1,0));
            var a=resolved.get(slime.id());
            assertNotNull("missing slime entry for "+r.id(),a);
            assertEquals("wrong link count for "+r.id(),1,a.links().size());
            assertEquals(r.id(),a.links().get(0).rule().id());
            assertTrue(a.rejections().isEmpty());
            // Diagonal and all 8 neighbours are adjacent for a recipe; distance two is not.
            var far=cat.resolve(List.of(u(1,r.slime(),2,2),u(2,r.flower(),4,2)));
            assertTrue(far.isEmpty()||far.get(1L)==null||far.get(1L).links().isEmpty());
            // Only expected priority buckets are present in the catalog.
            int expected=r.effect()==PURE_RESONANCE?0:r.legacy()?10:5;
            assertEquals("priority for "+r.id(),expected,r.priority());
        }
        // Unique 6x6 directed cells: 24 active + 12 deferred forms.
        assertEquals(24,pairs.size());
        assertEquals(Set.of(IGNITE,CHAIN,CRITICAL,EXPLOSION,VAMPIRISM,GOLD_VEIN,PURE_RESONANCE),effects);
        assertEquals(6,effects.stream().filter(e->e!=PURE_RESONANCE).count());
    }

    @Test public void legacySixAndResonancePrioritiesAreCataloguedCorrectly() throws Exception {
        var cat=catalog();
        assertEquals(6,cat.rules().stream().filter(Synergies.Rule::legacy).count());
        assertEquals(6,cat.rules().stream().filter(r->r.effect()==PURE_RESONANCE).count());
        assertEquals(12,cat.rules().stream().filter(r->!r.legacy()&&r.effect()!=PURE_RESONANCE).count());
        assertTrue(cat.rules().stream().filter(Synergies.Rule::legacy).allMatch(r->r.priority()==10));
        assertTrue(cat.rules().stream().filter(r->r.effect()==PURE_RESONANCE).allMatch(r->r.priority()==0));
        assertTrue(cat.rules().stream().filter(r->!r.legacy()&&r.effect()!=PURE_RESONANCE).allMatch(r->r.priority()==5));
        assertTrue(cat.groups().containsAll(Set.of("burn","secondary","crit","heal","gold","affinity")));
        assertEquals(Set.of("burn","secondary","crit","heal","gold","affinity"),cat.rules().stream().map(Synergies.Rule::group).collect(java.util.stream.Collectors.toSet()));
        // All higher-priority legacy effects choose their legacy flower over an equal-distance lower-priority one.
        var fire=List.of(u(1,FIRE_SLIME,4,0),u(2,ELECTRIC_FLOWER,5,0),u(3,NATURE_FLOWER,3,0));
        var aur=cat.resolve(fire).get(1L);
        assertEquals(List.of("fire_nature","fire_electric"),aur.rules().stream().map(Synergies.Rule::id).toList());
    }

    @Test public void twoAuraCapDuplicateEffectGroupConflictAndNoRecipe() throws Exception {
        var cat=catalog();var hub=u(1,FIRE_SLIME,4,0);
        // 4 adjacent flowers at equal-ish distances: cap 2 keeps only highest priority and rejects with reason.
        var many=List.of(hub,u(2,NATURE_FLOWER,3,0),u(3,ELECTRIC_FLOWER,5,0),u(4,LIGHT_FLOWER,4,1),u(5,FIRE_FLOWER,5,1));
        var a=cat.resolve(many).get(1L);
        assertEquals(2,a.links().size());
        assertEquals("fire_nature",a.links().get(0).rule().id());
        assertEquals(2,a.rejections().stream().filter(x->x.reason()==Synergies.Reason.CAP_REACHED).count());
        assertFalse(a.has(PURE_RESONANCE));
        // Duplicate effectId: two water+nature flowers both grant critical, only the tie-break winner stays.
        var wu=u(10,WATER_SLIME,2,2);var w1=u(11,NATURE_FLOWER,1,1);var w2=u(12,NATURE_FLOWER,3,3);
        var dup=cat.resolve(List.of(wu,w2,w1)).get(10L);
        assertEquals(1,dup.links().size());assertEquals(11,dup.links().get(0).flower().id());
        assertEquals(List.of(Synergies.Reason.DUPLICATE_EFFECT),dup.reasons());
        // No recipe: adjacent flower with no rule yields NO_RECIPE and no link.
        var no=cat.resolve(List.of(u(20,FIRE_SLIME,2,2),u(21,WATER_FLOWER,3,3))).get(20L);
        assertNotNull(no);assertTrue(no.links().isEmpty());assertEquals(List.of(Synergies.Reason.NO_RECIPE),no.reasons());
        // Non-adjacent flower (Chebyshev distance 2) produces neither link nor rejection.
        var far=cat.resolve(List.of(u(30,FIRE_SLIME,2,2),u(31,NATURE_FLOWER,4,2)));
        assertTrue(far.isEmpty()||far.get(30L)==null);
        // Diagonals are adjacent.
        assertEquals(1,cat.resolve(List.of(u(40,FIRE_SLIME,2,2),u(41,NATURE_FLOWER,3,3))).get(40L).links().size());
        // Mutually exclusive secondary group: custom catalog with chain + explosion on one slime.
        var chain=new Synergies.Rule("t_chain",FIRE_SLIME,ELECTRIC_FLOWER,"chain","secondary",CHAIN,10,
                new Synergies.Params(0.5,0,2,2,0,0,0,0),0,false);
        var boom=new Synergies.Rule("t_boom",FIRE_SLIME,FIRE_FLOWER,"explosion","secondary",EXPLOSION,5,
                new Synergies.Params(0.4,0,1.5,4,0,0,0,0),0,false);
        var custom=new Synergies(List.of(chain,boom),2,Map.of(),"conflict-test");
        var c=List.of(u(50,FIRE_SLIME,2,2),u(51,ELECTRIC_FLOWER,3,2),u(52,FIRE_FLOWER,2,3));
        var ca=custom.resolve(c).get(50L);
        assertEquals(1,ca.links().size());assertEquals("t_chain",ca.links().get(0).rule().id());
        assertEquals(List.of(Synergies.Reason.GROUP_CONFLICT),ca.reasons());
        // Same custom catalog with cap 1 rejects second by cap before group check.
        var one=new Synergies(List.of(chain,boom),1,Map.of(),"cap1-test");
        var oa=one.resolve(c).get(50L);
        assertEquals(1,oa.links().size());assertEquals(List.of(Synergies.Reason.CAP_REACHED),oa.reasons());
        assertThrows(IllegalArgumentException.class,()->new Synergies(List.of(chain),3,Map.of(),"bad"));
    }

    @Test public void eightNeighboursTieBreakAndPlacementOrderIndependence() throws Exception {
        var cat=catalog();var hub=u(1,FIRE_SLIME,2,2);
        var units=new ArrayList<PreparationBoard.Unit>();
        units.add(hub);int id=2;
        for(int dr=-1;dr<=1;dr++)for(int dc=-1;dc<=1;dc++)if(dc!=0||dr!=0){
            // Rotate between a valid recipe flower and two invalid ones; every neighbour must be examined.
            units.add(u(id++,dc==1?NATURE_FLOWER:dc==0?ELECTRIC_FLOWER:WATER_FLOWER,2+dc,2+dr));
        }
        var expected=signature(cat.resolve(units));var expectedAuras=cat.resolve(units).get(1L);
        assertEquals(2,expectedAuras.links().size());
        // A flower with a recipe is always considered from all eight positions, never from a ninth ring cell.
        for(int seed=0;seed<20;seed++){
            var shuffled=new ArrayList<>(units);Collections.shuffle(shuffled,new Random(seed));
            assertEquals(expected,signature(cat.resolve(shuffled)));
            assertEquals(cat.resolve(units),cat.resolve(shuffled));
        }
        // Tie: two nature flowers at equal squared distance (diagonal); smaller row then column wins.
        var tieA=cat.resolve(List.of(u(1,FIRE_SLIME,2,2),u(2,NATURE_FLOWER,3,3),u(3,NATURE_FLOWER,1,1))).get(1L);
        assertEquals(3,tieA.links().get(0).flower().id());
        var tieB=cat.resolve(List.of(u(1,FIRE_SLIME,2,2),u(2,NATURE_FLOWER,3,1),u(3,NATURE_FLOWER,1,1))).get(1L);
        assertEquals(3,tieB.links().get(0).flower().id());
        // Squared distance beats row tie-break (cardinal row 2 is closer than diagonal row 1).
        var closer=cat.resolve(List.of(u(1,FIRE_SLIME,2,2),u(2,NATURE_FLOWER,1,1),u(3,NATURE_FLOWER,1,2))).get(1L);
        assertEquals(3,closer.links().get(0).flower().id());
    }

    @Test public void resonanceAddsTwentyFivePercentDamageAndTenPercentRadiusInRealCombat() throws Exception {
        var cat=catalog();
        var grid=new Grid(8,4,List.of(new Cell(0,2),new Cell(1,2),new Cell(2,2),new Cell(3,2),
                new Cell(4,2),new Cell(5,2),new Cell(6,2),new Cell(7,2)),Set.of());
        var plain=new PreparationBoard(grid,500,Set.of(DefenderType.values()));
        var boosted=new PreparationBoard(grid,500,Set.of(DefenderType.values()));
        assertEquals(PreparationBoard.Outcome.OK,plain.place(FIRE_SLIME,new Cell(2,0)));
        assertEquals(PreparationBoard.Outcome.OK,boosted.place(FIRE_SLIME,new Cell(2,0)));
        assertEquals(PreparationBoard.Outcome.OK,boosted.place(FIRE_FLOWER,new Cell(3,0)));
        var res=cat.resolve(boosted.snapshot().units()).get(boosted.at(new Cell(2,0)).id());
        assertEquals(1,res.links().size());
        assertEquals(1.25,Synergies.damageMultiplier(res),1e-12);
        assertEquals(1.10,Synergies.radiusMultiplier(res),1e-12);
        var wave=new WaveCatalog.Wave("fixture",List.of(new WaveCatalog.Group(EnemyType.HEAVY,1,0,1)),0);
        var pSim=new BattleSimulation(plain,20,List.of(wave),cat,42);
        var bSim=new BattleSimulation(boosted,20,List.of(wave),cat,42);
        assertTrue(pSim.start());assertTrue(bSim.start());
        assertEquals(2.5,pSim.effectiveRadius(plain.at(new Cell(2,0))),1e-12);
        assertEquals(2.75,bSim.effectiveRadius(boosted.at(new Cell(2,0))),1e-12);
        assertEquals(24,pSim.effectiveDamage(plain.at(new Cell(2,0))),1e-12);
        assertEquals(30,bSim.effectiveDamage(boosted.at(new Cell(2,0))),1e-12);
        BattleSimulationTest.stepUntil(pSim,()->pSim.snapshot().impacts()>0,60);
        BattleSimulationTest.stepUntil(bSim,()->bSim.snapshot().impacts()>0,60);
        assertEquals(24,180-BattleSimulationTest.sumHP(pSim),1e-9);
        assertEquals(30,180-BattleSimulationTest.sumHP(bSim),1e-9);
        // Radius: boosted fires earlier while the enemy is outside the base 2.5 radius.
        var nWave=new WaveCatalog.Wave("fixture",List.of(new WaveCatalog.Group(EnemyType.ORDINARY,1,0,1)),0);
        var p2=new PreparationBoard(grid,500,Set.of(DefenderType.values()));p2.place(FIRE_SLIME,new Cell(2,0));
        var b2=new PreparationBoard(grid,500,Set.of(DefenderType.values()));b2.place(FIRE_SLIME,new Cell(2,0));b2.place(FIRE_FLOWER,new Cell(3,0));
        var ps=new BattleSimulation(p2,20,List.of(nWave),cat,1);var bs=new BattleSimulation(b2,20,List.of(nWave),cat,1);
        ps.start();bs.start();
        int pFirst=-1,bFirst=-1;
        for(int t=0;t<20&&ps.phase()==RUNNING&&bs.phase()==RUNNING;t++){
            ps.step();bs.step();
            if(pFirst<0&&ps.snapshot().shotsFired()>0)pFirst=t;
            if(bFirst<0&&bs.snapshot().shotsFired()>0)bFirst=t;
        }
        assertTrue("boosted first shot tick "+bFirst+" should precede base "+pFirst,pFirst>0&&bFirst>=0&&bFirst<pFirst);
        assertEquals(1,(int)bs.snapshot().effects().getOrDefault(PURE_RESONANCE,0));
    }

    @Test public void forecastMatchesActualAcrossReserveRemovalMoveSellUpgradeAndCancel() throws Exception {
        var cat=catalog();var b=board(500);var s=new PlacementSelection(b);
        Cell hub=new Cell(4,0),nature=new Cell(3,0),electric=new Cell(5,0),light=new Cell(4,1),out=new Cell(7,3);
        b.place(FIRE_SLIME,hub);long hubId=b.at(hub).id();b.place(NATURE_FLOWER,nature);b.place(ELECTRIC_FLOWER,electric);
        assertEquals(List.of("fire_nature","fire_electric"),cat.resolve(b.snapshot().units()).get(hubId).rules().stream().map(Synergies.Rule::id).toList());
        // Reserve: a third flower cannot displace two accepted links; preview forecast equals actual.
        var forecastThird=cat.hypothetical(b.snapshot().units(),LIGHT_FLOWER,light,-1);
        assertEquals(2,forecastThird.get(hubId).links().size());
        assertEquals(List.of("CAP_REACHED"),rejections(forecastThird,hubId));
        s.select(LIGHT_FLOWER);assertEquals(PreparationBoard.Outcome.OK,s.preview(light));
        assertEquals(PreparationBoard.Outcome.OK,s.commitPreview());
        var actual=cat.resolve(b.snapshot().units());
        assertEquals(signature(forecastThird),signature(actual));
        assertEquals(List.of("fire_nature","fire_electric"),actual.get(hubId).rules().stream().map(Synergies.Rule::id).toList());
        // Cancel never mutates board and forecast after cancel stays identical.
        var snap=b.snapshot();s.select(FIRE_FLOWER);assertEquals(PreparationBoard.Outcome.OK,s.preview(out));s.cancel();
        assertEquals(snap,b.snapshot());assertEquals(signature(actual),signature(cat.resolve(b.snapshot().units())));
        // Upgrade (in-place merge) keeps the same aura links; forecast equals actual.
        long lightH=hubId;var beforeUpgrade=cat.resolve(b.snapshot().units());
        var forecastUpgrade=cat.hypothetical(b.snapshot().units(),FIRE_SLIME,hub,-1);
        assertEquals(signature(beforeUpgrade),signature(forecastUpgrade));
        s.select(FIRE_SLIME);assertEquals(PreparationBoard.Outcome.OK,s.preview(hub));
        assertEquals(PreparationBoard.Outcome.OK,s.commitPreview());
        assertEquals(2,b.at(hub).battleLevel());assertEquals(lightH,b.at(hub).id());
        assertEquals(signature(forecastUpgrade),signature(cat.resolve(b.snapshot().units())));
        // Move forecast == actual, including losing the hub's electric link when moved away.
        long electricId=b.at(electric).id();
        var forecastMove=cat.hypothetical(b.snapshot().units(),ELECTRIC_FLOWER,out,electricId);
        assertEquals(2,forecastMove.get(hubId).links().size());
        assertEquals(List.of("fire_nature","fire_light"),forecastMove.get(hubId).rules().stream().map(Synergies.Rule::id).toList());
        s.tap(electric);assertTrue(s.moveSelected());assertEquals(PreparationBoard.Outcome.OK,s.preview(out));
        assertEquals(PreparationBoard.Outcome.OK,s.commitPreview());
        assertEquals(signature(forecastMove),signature(cat.resolve(b.snapshot().units())));
        assertEquals(electricId,b.at(out).id());
        // Move it back; forecast and actual both restore two links.
        var forecastBack=cat.hypothetical(b.snapshot().units(),ELECTRIC_FLOWER,electric,electricId);
        s.tap(out);assertTrue(s.moveSelected());assertEquals(PreparationBoard.Outcome.OK,s.preview(electric));
        assertEquals(PreparationBoard.Outcome.OK,s.commitPreview());
        assertEquals(signature(forecastBack),signature(cat.resolve(b.snapshot().units())));
        assertEquals(2,cat.resolve(b.snapshot().units()).get(hubId).links().size());
        // Removal / sell forecast: remove a flower and compare resolve without it to actual after inspector removal.
        long natureId=b.at(nature).id();
        var removedUnits=new ArrayList<>(b.snapshot().units());removedUnits.removeIf(x->x.id()==natureId);
        var forecastRemoved=cat.resolve(removedUnits);
        s.tap(nature);assertEquals(PlacementSelection.Mode.INSPECT,s.mode());
        int manaBefore=b.mana();assertEquals(PreparationBoard.Outcome.OK,s.removeSelected());
        assertEquals(manaBefore+25,b.mana());
        assertEquals(signature(forecastRemoved),signature(cat.resolve(b.snapshot().units())));
        // Removing hub loses its links; sale before wave 1 refunds cumulative price.
        var noHub=new ArrayList<>(b.snapshot().units());noHub.removeIf(x->x.id()==hubId);
        var forecastNoHub=cat.resolve(noHub);
        s.tap(hub);assertEquals(PreparationBoard.Outcome.OK,s.removeSelected());
        assertEquals(signature(forecastNoHub),signature(cat.resolve(b.snapshot().units())));
        assertTrue(cat.resolve(b.snapshot().units()).get(hubId)==null);
    }

    @Test public void forecastMatchesActualForTwoAuraTieAndRejectionsOnCommit() throws Exception {
        var cat=catalog();var b=board(500);var s=new PlacementSelection(b);
        Cell hub=new Cell(4,0);
        b.place(FIRE_SLIME,hub);
        // Order of commits changes unit IDs but not selected auras; compare every commit's changed slime.
        for(var step:List.of(Map.entry(ELECTRIC_FLOWER,new Cell(5,0)),Map.entry(NATURE_FLOWER,new Cell(3,0)),
                Map.entry(LIGHT_FLOWER,new Cell(4,1)),Map.entry(FIRE_FLOWER,new Cell(5,1)))){
            s.select(step.getKey());assertEquals(PreparationBoard.Outcome.OK,s.preview(step.getValue()));
            var projected=cat.hypothetical(b.snapshot().units(),step.getKey(),step.getValue(),-1);
            assertEquals(PreparationBoard.Outcome.OK,s.commitPreview());
            var actual=cat.resolve(b.snapshot().units());
            var hubId=b.at(hub).id();
            assertEquals(projected.get(hubId).rules().stream().map(Synergies.Rule::id).toList(),
                    actual.get(hubId).rules().stream().map(Synergies.Rule::id).toList());
            assertEquals(projected.get(hubId).reasons(),actual.get(hubId).reasons());
            assertEquals(signature(projected),signature(actual));
            assertEquals(PlacementSelection.Mode.IDLE,s.mode());
        }
        var finalAuras=cat.resolve(b.snapshot().units()).get(b.at(hub).id());
        assertEquals(List.of("fire_nature","fire_electric"),finalAuras.rules().stream().map(Synergies.Rule::id).toList());
        assertEquals(2,finalAuras.links().size());
        assertTrue(finalAuras.reasons().contains(Synergies.Reason.CAP_REACHED));
        assertEquals(PREP,b.phase());
    }
}
