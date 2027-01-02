import com.niqzaz.lazykingdoms.battle.*;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.profile.*;
import com.niqzaz.lazykingdoms.world.*;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase.*;

/** Standalone QA. Run from repo root with core on the classpath. Never touches a player save. */
public class ReplayBench {
    enum Plan {
        FIRE(null,FIRE_SLIME), BURN(NATURE_FLOWER,FIRE_SLIME), CHAIN(ELECTRIC_FLOWER,FIRE_SLIME),
        CONTROL(ELECTRIC_FLOWER,BUBBLE,FIRE_SLIME), MIX(ELECTRIC_FLOWER,FIRE_SLIME,WATER_SLIME,ELECTRIC_SLIME),
        MERGE(ELECTRIC_FLOWER,FIRE_SLIME), SAVE(ELECTRIC_FLOWER,FIRE_SLIME),
        DUAL(ELECTRIC_FLOWER,FIRE_SLIME), PRISM_ONLY(null,PRISM),
        WATER_CHAIN(ELECTRIC_FLOWER,WATER_SLIME), SPARKS(FIRE_FLOWER,ELECTRIC_SLIME),
        LIGHT_CRIT(WATER_FLOWER,LIGHT_SLIME), RAIN(ELECTRIC_FLOWER,WATER_SLIME,NATURE_SLIME,ELECTRIC_SLIME),
        FIRE_CRIT(LIGHT_FLOWER,FIRE_SLIME), WATER_CRIT(NATURE_FLOWER,WATER_SLIME),
        SPARK_CRIT(LIGHT_FLOWER,ELECTRIC_SLIME), LEAVES(ELECTRIC_FLOWER,NATURE_SLIME),
        WATER(null,WATER_SLIME), SPARK(null,ELECTRIC_SLIME), DARK(null,DARK_SLIME), LIGHT(null,LIGHT_SLIME),
        FIRE_RESONANCE(FIRE_FLOWER,FIRE_SLIME), WATER_RESONANCE(WATER_FLOWER,WATER_SLIME),
        LIGHT_RESONANCE(LIGHT_FLOWER,LIGHT_SLIME), SPARK_RESONANCE(ELECTRIC_FLOWER,ELECTRIC_SLIME),
        WATER_BURN(FIRE_FLOWER,WATER_SLIME), SHADOW(FIRE_FLOWER,DARK_SLIME), EMBERS(null,EMBER),
        LANTERNS(WATER_FLOWER,LIGHT_SLIME,WATER_SLIME), THORN_CHAIN(ELECTRIC_FLOWER,THORN),
        STEAM(null,FIRE_SLIME,WATER_SLIME), FLOOD(null,WATER_SLIME,FIRE_SLIME,WATER_SLIME),
        TWILIGHT(LIGHT_FLOWER,DARK_SLIME), GROVE(DARK_FLOWER,NATURE_SLIME),
        FOUR_SEASONS(ELECTRIC_FLOWER,WATER_SLIME,NATURE_SLIME,FIRE_SLIME,WATER_SLIME),
        SPARK_BURN(FIRE_FLOWER,ELECTRIC_SLIME,WATER_SLIME);
        final DefenderType flower;
        final DefenderType[] order;
        final BattleLoadout roster;
        Plan(DefenderType f,DefenderType... types){
            flower=f;order=types;
            var set=EnumSet.copyOf(Arrays.asList(types));if(f!=null)set.add(f);
            if(name().equals("DUAL"))set.add(FIRE_FLOWER);
            roster=new BattleLoadout(set);
        }
    }
    static List<Plan> plans(){
        return Arrays.stream(Plan.values()).takeWhile(p->p.ordinal()<=Plan.PRISM_ONLY.ordinal()).filter(p->switch(System.getProperty("subset","all")){
            case "extra" -> p==Plan.DUAL||p==Plan.PRISM_ONLY;
            case "base" -> p!=Plan.DUAL&&p!=Plan.PRISM_ONLY;
            default -> true;
        }).toList();
    }
    static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static String read(String path)throws IOException{return Files.readString(Path.of("assets/"+path));}
    static Synergies links;
    static final Map<CampaignLevel,LevelLayout> maps=new EnumMap<>(CampaignLevel.class);
    static final Map<CampaignLevel,WaveSource> waves=new EnumMap<>(CampaignLevel.class);
    static void load()throws IOException {
        links=SynergyCatalog.parse(read("content/synergies-v2.json"));
        String data=read("levels/waves.json");
        for(var l:CampaignLevel.values()){
            var m=LevelLayout.parse(read("levels/"+l.id+".json"));
            maps.put(l,m);waves.put(l,WaveSource.fixed(WaveCatalog.parse(data,m.waveIds())));
        }
    }
    static CampaignPacing.Setup campaign(CampaignLevel l,Era era){
        return CampaignPacing.prepare(era,maps.get(l),waves.get(l));
    }
    // Same visible information for every plan. Randomness only breaks ties in tile coverage.
    static class Placement {
        final List<Cell> cells=new ArrayList<>();
        final Plan plan;
        int next,merges;
        Cell slot(PreparationBoard board,DefenderType type){
            return cells.stream().filter(c->board.at(c)==null).findFirst().orElse(null);
        }
        Placement(Grid g,Plan plan,long seed){
            this.plan=plan;
            Map<Cell,Integer> score=new HashMap<>();
            for(int x=0;x<g.width();x++)for(int y=0;y<g.height();y++){
                var c=new Cell(x,y);if(!g.buildable(c))continue;
                cells.add(c);
                int n=0;
                for(var path:g.routes())for(var r:path)
                    if(Math.hypot(r.col()-x,r.row()-y)<=FIRE_SLIME.radius())n++;
                score.put(c,n);
            }
            Collections.shuffle(cells,new Random(seed));
            if(plan.flower!=null){
                Cell flower=Collections.max(cells,Comparator.comparingInt(c->cells.stream()
                    .filter(o->!o.equals(c)&&Synergies.adjacent(c,o)).map(score::get)
                    .sorted(Comparator.reverseOrder()).limit(3).mapToInt(Integer::intValue).sum()));
                cells.remove(flower);
                cells.sort(Comparator.comparingInt(c->-score.get(c)-(Synergies.adjacent(c,flower)?6:0)));
                cells.add(0,flower);
            }else cells.sort(Comparator.comparingInt(c->-score.get(c)));
        }
        void buy(PreparationBoard board,int wave){
            if(wave==1&&plan.flower!=null){
                var flower=cells.remove(0);
                put(board,plan.flower,flower);
                if(plan==Plan.DUAL){
                    var main=cells.stream().filter(c->Synergies.adjacent(c,flower)&&cells.stream()
                        .anyMatch(o->!o.equals(c)&&Synergies.adjacent(c,o))).findFirst().orElseThrow();
                    var second=cells.stream().filter(o->!o.equals(main)&&Synergies.adjacent(main,o))
                        .reduce((a,b)->b).orElseThrow();
                    put(board,FIRE_FLOWER,second);
                    cells.remove(second);cells.remove(main);cells.add(0,main);
                }
            }
            while(true){
                var type=plan.order[next%plan.order.length];
                if(board.mana()<type.cost()||plan==Plan.SAVE&&wave==1&&next>=1)return;
                if(plan==Plan.MERGE||plan==Plan.DUAL){
                    var target=cells.stream().filter(c->board.at(c)!=null&&board.quote(type,c).merge()).findFirst();
                    if(target.isPresent()){put(board,type,target.get());merges++;continue;}
                }
                Cell slot=slot(board,type);
                if(slot==null)return;
                put(board,type,slot);next++;
            }
        }
        void put(PreparationBoard b,DefenderType t,Cell c){
            require(b.place(t,c)==PreparationBoard.Outcome.OK,"Invalid placement "+t+" "+c);
        }
    }
    record Result(BattleSimulation battle,int ticks,int spent,int merges,int changes,int firstLeaks,String first,String trace){
        boolean win(){return battle.phase()==VICTORY;}
        String csv(){
            var s=battle.snapshot();var f=battle.fatalBreach();
            return (win()?1:0)+","+battle.clearedWaves()+","+s.heart()+","+s.leaks()+","+firstLeaks+","+ticks+","+spent+","+merges+","+changes+","+
                (f==null?"-":f.type()+"/"+(1+f.routeIndex())+"/"+s.wave())+","+first;
        }
    }
    static Result play(CampaignPacing.Setup setup,Era era,Plan plan,long seed,Map<DefenderType,Integer> ranks,
                       Profile p,int extra,int limit,PrintWriter log){
        return play(setup,era,plan,seed,ranks,p,extra,limit,log,new Placement(setup.layout().grid(),plan,seed),ranks);
    }
    static Result play(CampaignPacing.Setup setup,Era era,Plan plan,long seed,Map<DefenderType,Integer> ranks,
                       Profile p,int extra,int limit,PrintWriter log,Placement placement,Map<DefenderType,Integer> power){
        var m=setup.layout();
        var board=new PreparationBoard(m.grid(),m.startingMana()+extra+(p==null?0:Oak.mana(p)),plan.roster.types(),ranks);
        var battle=new BattleSimulation(board,m.heartHP()+(p==null?0:Oak.heart(p)),setup.waves(),links,seed,power,
                false,null,p==null?1:Oak.damage(p),p==null?1:Oak.aura(p),era);

        int ticks=0,changes=0,spent=0,firstLeaks=0;
        String first="";
        StringBuilder trace=new StringBuilder();
        for(int i=1;i<=Math.min(limit,setup.waves().count());i++){
            int before=board.mana();
            placement.buy(board,i);
            int cost=before-board.mana();
            if(cost>0)changes++;spent+=cost;
            if(i==1)for(var u:board.snapshot().units())first+=u.type().name()+"@"+u.cell().col()+":"+u.cell().row()+"x"+u.battleLevel()+"|";
            require(battle.start(),"Cannot start wave "+i);
            int elapsed=0;
            while(battle.phase()==RUNNING){
                require(++elapsed<=18000,"Timeout "+m.id()+" "+i);battle.step();
            }
            ticks+=elapsed;
            var s=battle.snapshot();if(i==1)firstLeaks=s.leaks();
            trace.append(s.heart()).append('/').append(s.leaks()).append('/').append(elapsed).append('|');
            if(log!=null)log.println(m.id()+","+plan+","+seed+","+i+","+s.heart()+","+battle.waveLeaks()+","+cost+","+board.mana()+","+elapsed+","+EndlessWaves.award(battle.clearedWaves()));
            if(battle.phase()==DEFEAT)break;
        }
        if(battle.canFinishEndless())require(battle.finishEndless(),"Endless payout");
        require((battle.phase()==VICTORY)||(battle.phase()==DEFEAT&&battle.fatalBreach()!=null),"Non-terminal");
        return new Result(battle,ticks,spent,placement.merges,changes,firstLeaks,first,trace.toString());
    }
    static Map<DefenderType,Integer> ranks(int level){
        var ranks=new EnumMap<DefenderType,Integer>(DefenderType.class);
        for(var t:DefenderType.values())if(!t.flower())ranks.put(t,level);
        return ranks;
    }
    static final String HEADER="mode,era,map,seed,plan,extra,rank,routes,win,cleared,hp,leaks,firstLeaks,ticks,spent,merges,buys,fatalTypeEntryWave,opening";
    static void matrix(PrintWriter out,int seeds){
        out.println(HEADER);
        for(var era:Era.values())for(var l:CampaignLevel.values()){
            var setup=campaign(l,era);
            for(int n=0;n<seeds;n++)for(int extra:new int[]{0,-5})for(var plan:plans()){
                long seed=1701+n;
                var r=play(setup,era,plan,seed,ranks(5),null,extra,999,null);
                out.println("campaign,"+(era.ordinal()+1)+","+l.number()+","+seed+","+plan+","+extra+",5,"+setup.layout().grid().routeCount()+","+r.csv());
            }
            out.flush();
        }
    }
    static void modes(PrintWriter out,PrintWriter log){
        out.println(HEADER);
        log.println("map,plan,seed,wave,hp,leaks,spent,manaAfterWave,ticks,baseReward");
        for(int n=0;n<64;n++){
            long code=240600+n;
            var c=ChallengeGenerator.generate(code);
            var setup=new CampaignPacing.Setup(c.layout(),WaveSource.fixed(c.waves()));
            for(int rank:new int[]{1,5})for(var plan:plans()){
                var r=play(setup,Era.SPRING,plan,code,ranks(rank),null,0,3,null);
                out.println("challenge,0,"+c.grid().route().size()+","+code+","+plan+",0,"+rank+",1,"+r.csv());
            }
        }
        for(var l:CampaignLevel.values()){
            var m=maps.get(l);
            var setup=new CampaignPacing.Setup(m,new EndlessWaves(m.grid().routeCount()));
            for(var plan:plans()){
                var r=play(setup,Era.SPRING,plan,1701,ranks(5),null,0,35,log);
                out.println("endless,0,"+l.number()+",1701,"+plan+",0,5,"+m.grid().routeCount()+","+r.csv());
            }
        }
    }
    public static void main(String[] args)throws Exception{
        load();
        try(var out=new PrintWriter(args[1])){
            if(args[0].equals("matrix"))matrix(out,Integer.parseInt(args[2]));
            else if(args[0].equals("modes"))try(var log=new PrintWriter(args[2])){modes(out,log);}
            else throw new IllegalArgumentException(args[0]);
        }
    }
}
