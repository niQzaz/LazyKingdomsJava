import com.niqzaz.lazykingdoms.battle.*;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.*;
import java.util.*;
import java.io.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/** Reuse the purchase and simulation loop of G. Choose each next tile with the buyer's own reach. */
public class OrderBench extends ReplayBench {
    static final class Reach extends Placement {
        final Grid grid;
        final List<Cell> shuffled;
        Cell flower;
        Reach(Grid g,Plan p,long seed){
            super(g,p,seed);
            grid=g;cells.clear();
            for(int x=0;x<g.width();x++)for(int y=0;y<g.height();y++){
                var c=new Cell(x,y);if(g.buildable(c))cells.add(c);
            }
            Collections.shuffle(cells,new Random(seed));
            shuffled=List.copyOf(cells);
            if(p.flower!=null){
                flower=Collections.max(cells,Comparator.comparingInt(c->cells.stream()
                    .filter(o->!o.equals(c)&&Synergies.adjacent(c,o)).mapToInt(o->-score(o,p.order[0]))
                    .sorted().limit(3).sum()*-1));
                cells.remove(flower);
            }
            cells.sort(Comparator.comparingInt(c->-score(c,p.order[0])));
            if(flower!=null)cells.add(0,flower);
        }
        int score(Cell c,DefenderType type){
            int n=0;
            double radius=type.radius();
            if(flower!=null&&Synergies.adjacent(c,flower))
                for(var rule:links.rules())if(rule.slime()==type.element()&&rule.flower()==plan.flower)
                    radius*=1+rule.params().radiusBonus();
            for(var path:grid.routes())for(var r:path)
                if(Math.hypot(r.col()-c.col(),r.row()-c.row())<=radius)n++;
            return n+(flower!=null&&Synergies.adjacent(c,flower)?6:0);
        }
        @Override Cell slot(PreparationBoard board,DefenderType type){
            if(plan.order.length==1)return super.slot(board,type);
            return shuffled.stream().filter(c->board.at(c)==null).max(Comparator.comparingInt(c->score(c,type))).orElse(null);
        }
    }
    static void run(PrintWriter out,String profile,RoyalOrder.Mission job,long seed,boolean ordinary,int extra){
        var source=new WaveSource(){
            public WaveCatalog.Wave wave(int i){return job.wave(i);}
            public double hpMultiplier(int i){return job.hpMultiplier(i);}
            public int count(){return job.count();}
        };
        var setup=new CampaignPacing.Setup(new LevelLayout(job.id(),ChallengeGenerator.generate(seed).grid(),165,20,
                job.layout().waveIds()),ordinary?source:job);
        var ranks=ranks(switch(profile){case "reset","solo"->1;case "max"->10;case "six"->6;case "seven"->7;case "eight"->8;case "nine"->9;default->5;});
        if(profile.equals("solo"))ranks.put(FIRE_SLIME,10);
        var power=RoyalOrder.power(ranks);
        for(var plan:Plan.values()){
            boolean common=plan.roster.types().stream().noneMatch(DefenderType::specialist);
            var placement=new Reach(setup.layout().grid(),plan,seed);
            var result=play(setup,Era.SPRING,plan,seed,ranks,null,extra,3,null,placement,power);
            out.printf(Locale.ROOT,"%s,%s,%s,%d,%s,%s,%s,%s,%d,%.2f,%s,%s%n",profile,job.road(),
                job.second()?"B":"A",seed,ordinary?"NORMAL":job.ward(),plan,common,plans().contains(plan),
                extra,result.battle().blockedDamage(),result.csv(),result.trace());
        }
    }
    public static void main(String[] args)throws Exception{
        load();
        try(var out=new PrintWriter(args[0])){
            out.println("profile,road,side,seed,ward,plan,common,original,extra,blocked,win,waves,hp,leaks,firstLeaks,ticks,spent,merges,changes,fatal,opening,trace");
            for(var road:RoyalOrder.values())for(var job:List.of(road.first(),road.second())){
                for(var profile:List.of("equal","reset","solo","max")){
                    run(out,profile,job,road.seed,false,0);
                    if(job.ward()!=WaveSource.Ward.NORMAL)run(out,profile,job,road.seed,true,0);
                }
                if(args.length>1)continue;
                for(var profile:List.of("six","seven","eight","nine"))run(out,profile,job,road.seed,false,0);
                run(out,"equal",job,road.seed,false,-5);
                for(long code=242000;code<242012;code++)run(out,"equal",job,code,false,0);
            }
        }
    }
}
