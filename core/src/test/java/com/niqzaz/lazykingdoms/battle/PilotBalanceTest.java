package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import org.junit.Test;
import java.nio.file.*;
import java.util.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import static org.junit.Assert.*;

/** Fixed budget, real projectiles and waves; training and held-out combat seeds are separate. */
public class PilotBalanceTest {
    static final Path ASSETS=Path.of("../assets");
    enum Policy { FIRE_ONLY, FIRE_SUPPORT, SLOW_SUPPORT, MIXED }
    record Order(DefenderType type,Cell cell,int wave){}
    record Plan(List<Order> orders){Plan{orders=List.copyOf(orders);} int cost(){return orders.stream().mapToInt(o->o.type().cost()).sum();}}
    record Result(boolean won,int heart,int leaks,int waves,int manaSpent,int slowedTicks,int chains){}
    static final int CANDIDATES=120;
    static List<Cell> cells(LevelLayout map){
        var cells=new ArrayList<Cell>();
        for(int x=0;x<map.grid().width();x++)for(int y=0;y<map.grid().height();y++){
            Cell c=new Cell(x,y);if(map.grid().buildable(c))cells.add(c);
        }
        return cells;
    }
    static double coverage(LevelLayout map,Cell c,DefenderType type){
        double sum=0;
        for(var route:map.grid().routes())for(var r:route)
            if(Math.hypot(c.col()-r.col(),c.row()-r.row())<=type.radius())sum++;
        return sum;
    }
    static Plan candidate(LevelLayout map,Policy policy,int index){
        var random=new Random(41000L+index);
        var free=cells(map);var orders=new ArrayList<Order>();
        var types=new ArrayList<DefenderType>();
        DefenderType flower=null;
        DefenderType firstExtra=FIRE_SLIME,secondExtra=FIRE_SLIME;
        switch(policy){
            case FIRE_ONLY -> types.addAll(Collections.nCopies(4,FIRE_SLIME));
            case FIRE_SUPPORT -> {
                types.addAll(Collections.nCopies(3,FIRE_SLIME));
                flower=List.of(ELECTRIC_FLOWER,NATURE_FLOWER,FIRE_FLOWER,LIGHT_FLOWER).get(index%4);
            }
            case SLOW_SUPPORT -> {
                if(index%3==2){types.addAll(Collections.nCopies(3,FIRE_SLIME));firstExtra=BUBBLE;secondExtra=ELECTRIC_SLIME;}
                else types.addAll(List.of(FIRE_SLIME,BUBBLE,index%3==0?LIGHT_SLIME:ELECTRIC_SLIME));
                flower=List.of(ELECTRIC_FLOWER,FIRE_FLOWER,LIGHT_FLOWER,WATER_FLOWER).get((index/3)%4);
            }
            case MIXED -> {
                int variant=index%8;
                types.addAll(switch(variant){
                    case 0 -> List.of(FIRE_SLIME,BUBBLE,ELECTRIC_SLIME);
                    case 1 -> List.of(FIRE_SLIME,BUBBLE,LIGHT_SLIME);
                    case 2 -> List.of(FIRE_SLIME,PRISM,FIRE_SLIME);
                    case 3 -> List.of(FIRE_SLIME,THORN,ELECTRIC_SLIME);
                    case 4 -> List.of(FIRE_SLIME,DARK_SLIME,FIRE_SLIME);
                    case 5 -> List.of(FIRE_SLIME,WATER_SLIME,NATURE_SLIME);
                    default -> List.of(FIRE_SLIME,FIRE_SLIME,FIRE_SLIME);
                });
                if(variant==6)firstExtra=PRISM;
                if(variant==7){firstExtra=BUBBLE;secondExtra=ELECTRIC_SLIME;}
                flower=List.of(ELECTRIC_FLOWER,FIRE_FLOWER,LIGHT_FLOWER,WATER_FLOWER,NATURE_FLOWER).get((index/8)%5);
            }
        }
        Cell aura=null;
        if(flower!=null){
            final var ts=List.copyOf(types);
            aura=pick(free,c->free.stream().filter(other->Synergies.adjacent(c,other))
                    .mapToDouble(other->ts.stream().mapToDouble(t->coverage(map,other,t)).max().orElse(0))
                    .boxed().sorted(Comparator.reverseOrder()).limit(3).mapToDouble(d->d).sum(),random,index,4);
            orders.add(new Order(flower,aura,0));free.remove(aura);
        }
        // Identical ranking/perturbation rules in all groups, with a support adjacency bonus.
        final Cell support=aura;
        for(int i=0;i<types.size()+2;i++){
            DefenderType t=i<types.size()?types.get(i):i==types.size()?firstExtra:secondExtra;
            Cell c=pick(free,p->coverage(map,p,t)+(support!=null&&Synergies.adjacent(p,support)?4:0),
                    random,index,5);
            orders.add(new Order(t,c,i<types.size()?0:i-types.size()+1));free.remove(c);
        }
        return new Plan(orders);
    }
    private static Cell pick(List<Cell> cells,java.util.function.ToDoubleFunction<Cell> score,Random random,int index,double noise){
        Cell best=null;double max=-1;
        for(Cell c:cells){double v=score.applyAsDouble(c)+(index==0?0:random.nextDouble()*noise);
            if(v>max){max=v;best=c;}}
        return Objects.requireNonNull(best);
    }
    static Result play(LevelLayout map,WaveSource waves,Synergies links,Plan plan,long seed){
        var board=new PreparationBoard(map.grid(),map.startingMana(),PilotMap.ROSTER,Map.of());
        var sim=new BattleSimulation(board,map.heartHP(),waves,links,seed,Map.of(),false);
        int spent=0,slow=0,chains=0,cleared=0;
        for(int w=0;w<waves.count();w++){
            for(var o:plan.orders())if(o.wave()==w){
                assertEquals(o.toString(),PreparationBoard.Outcome.OK,board.place(o.type(),o.cell()));spent+=o.type().cost();
            }
            assertTrue(sim.start());
            int ticks=18000;
            while(sim.phase()==Phase.RUNNING&&ticks-->0){
                sim.step();
                if(sim.snapshot().enemies().stream().anyMatch(BattleSimulation.EnemyView::slowed))slow++;
            }
            assertNotEquals(Phase.RUNNING,sim.phase());
            if(sim.phase()==Phase.DEFEAT)break;
            cleared++;
        }
        var s=sim.snapshot();chains=s.effects().getOrDefault(Synergies.Effect.CHAIN,0);
        return new Result(sim.phase()==Phase.VICTORY,s.heart(),s.leaks(),cleared,spent,slow,chains);
    }
    static Plan best(LevelLayout map,WaveSource waves,Synergies links,Policy p){return best(map,waves,links,p,240);}
    static Plan best(LevelLayout map,WaveSource waves,Synergies links,Policy p,int cap){
        Plan best=null;double max=-1e9;
        for(int i=0;i<CANDIDATES;i++){
            Plan plan=candidate(map,p,i);
            if(plan.cost()>cap)plan=new Plan(plan.orders().stream().filter(o->o.wave()<2).toList());
            if(plan.cost()>cap)continue;var r=play(map,waves,links,plan,PilotMap.SEED);
            double score=(r.won()?1000:0)+r.heart()*10+r.waves()-r.leaks()*.1;
            if(score>max){max=score;best=plan;}
        }
        return best;
    }
    @Test public void probe()throws Exception{
        var links=SynergyCatalog.parse(Files.readString(ASSETS.resolve("content/synergies-v2.json")));
        int improved=0;
        for(var pilot:PilotMap.values()){
            String id=pilot.id;
            var setup=pilot.load(PilotBalanceTest::read);
            var map=setup.layout();var waves=setup.waves();
            var averages=new EnumMap<Policy,Double>(Policy.class);
            var victories=new EnumMap<Policy,Integer>(Policy.class);
            for(var p:Policy.values()){
                var plan=best(map,waves,links,p);
                var budget=best(map,waves,links,p,200);
                assertNotNull(budget);assertTrue(budget.cost()<=200);
                var low=play(map,waves,links,budget,PilotMap.SEED);
                System.out.printf("CAP200 %s %s %s HP=%d cost=%d%n",id,p,low.won(),low.heart(),low.manaSpent());
                assertTrue(plan.cost()<=240);
                if(p==Policy.SLOW_SUPPORT){
                    var swapped=new Plan(plan.orders().stream().map(o->o.type()==BUBBLE?new Order(WATER_SLIME,o.cell(),o.wave()):o).toList());
                    var ablation=play(map,waves,links,swapped,PilotMap.SEED);
                    var original=play(map,waves,links,plan,PilotMap.SEED);
                    System.out.printf("SWAP %s %s HP=%d cost=%d%n",id,ablation.won(),ablation.heart(),ablation.manaSpent());
                    assertTrue(original.slowedTicks()>0);
                    if(pilot==PilotMap.CONFLUENCE)assertTrue("Slow should protect more heart than same layout with ordinary water",original.heart()>ablation.heart());
                }
                int wins=0,heart=0,slow=0,chain=0,cost=0;
                for(int seed=1000;seed<1012;seed++){
                    var r=play(map,waves,links,plan,seed);
                    if(r.won())wins++;heart+=r.heart();slow+=r.slowedTicks();chain+=r.chains();cost+=r.manaSpent();
                }
                averages.put(p,heart/12d);victories.put(p,wins);
                if(p==Policy.MIXED||p==Policy.SLOW_SUPPORT){assertEquals(id+" "+p,12,wins);assertTrue(chain>0);}
                if(p==Policy.SLOW_SUPPORT)assertTrue(slow>0);
                System.out.printf("%s %s wins=%d HP=%.1f cost=%.1f slow=%d chain=%d plan=%s%n",id,p,wins,heart/12d,cost/12d,slow,chain,plan);
            }
            if(averages.get(Policy.MIXED)>averages.get(Policy.FIRE_ONLY))improved++;
            // Slow route uses only commons plus the guaranteed second-map gift.
            assertEquals(12,(int)victories.get(Policy.SLOW_SUPPORT));
        }
        assertTrue("At least two pilots need a mixed defence advantage at the same mana budget",improved>=2);
    }
    static String read(String name){
        try{return Files.readString(ASSETS.resolve(name));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    @Test public void isolatedStablePilotContent(){
        assertEquals(18,CampaignLevel.values().length);
        assertEquals(3,PilotMap.values().length);
        Set<String> waveIds=new HashSet<>();
        for(var p:PilotMap.values()){
            assertSame(p,PilotMap.find(p.id));
            assertThrows(IllegalArgumentException.class,()->CampaignLevel.byId(p.id));
            var setup=p.load(PilotBalanceTest::read);
            var level=setup.layout();var waves=setup.waves();
            assertEquals(p.id,level.id());assertEquals(160,level.startingMana());assertEquals(20,level.heartHP());
            assertEquals(2,level.grid().routeCount());assertEquals(3,waves.count());
            for(int i=0;i<waves.count();i++){
                var w=waves.wave(i);assertTrue(waveIds.add(w.id()));assertEquals(i<2?40:0,w.manaReward());
                for(var spawn:w.schedule())assertTrue(spawn.routeIndex()<level.grid().routeCount());
            }
            assertEquals(p==PilotMap.SHIELD,waves.wave(2).groups().stream().anyMatch(g->g.type().boss()));
        }
        assertNull(PilotMap.find(CampaignLevel.finale().id));
        for(var t:PilotMap.ROSTER)if(t.specialist())assertTrue(t.rewardLevel()<=CampaignLevel.values().length);
        assertEquals(2,BUBBLE.rewardLevel());assertEquals(5,PRISM.rewardLevel());
    }
}
