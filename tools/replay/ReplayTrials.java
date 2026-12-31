import com.niqzaz.lazykingdoms.content.*;
import java.util.*;
import java.io.*;
import static com.niqzaz.lazykingdoms.content.EnemyType.*;
import static com.niqzaz.lazykingdoms.content.WaveCatalog.*;

/** Offline design experiments. No changes to the challenge generator, profiles or production waves. */
public class ReplayTrials extends ReplayBench {
    enum Trial { HP, RUSH, ARMOR }
    static WaveSource prototype(ChallengeGenerator.Plan c,Trial t){
        if(t==Trial.HP)return new WaveSource(){
            public int count(){return c.waves().size();}
            public Wave wave(int i){return c.waves().get(i);}
            public double hpMultiplier(int i){return 2;}
        };
        var result=new ArrayList<Wave>();
        for(int i=0;i<3;i++){
            int stagger=(int)(c.seed()%3);
            List<Group> groups=t==Trial.RUSH?
                List.of(new Group(FAST,14+4*i+stagger,0,10),new Group(ORDINARY,3+i,200+i*50,18)):
                List.of(new Group(HEAVY,3+i,0,63),new Group(ELITE,1+i,240+i*66+stagger*6,72));
            result.add(new Wave("trial_"+i,groups,i<2?35:0));
        }
        return WaveSource.fixed(result);
    }
    public static void main(String[] args)throws Exception{
        load();
        try(var out=new PrintWriter(args[0])){
            out.println(HEADER);
            for(int n=0;n<64;n++){
                long seed=240600+n;
                var c=ChallengeGenerator.generate(seed);
                for(var t:args.length==1?new Trial[]{Trial.RUSH}:Trial.values()){
                    var setup=new CampaignPacing.Setup(c.layout(),prototype(c,t));
                    for(var plan:plans()){
                        int extra=args.length==1?25:0;
                        var r=play(setup,Era.SPRING,plan,seed,ranks(5),null,extra,3,null);
                        out.println(t+",0,"+c.grid().route().size()+","+seed+","+plan+","+extra+",5,1,"+r.csv());
                    }
                }
            }
        }
        if(args.length==1)return;
        // Rank sensitivity with no Oak or elixirs.
        try(var out=new PrintWriter(args[1])){
            out.println(HEADER);
            for(int n=0;n<8;n++)for(var l:CampaignLevel.values()){
                var setup=campaign(l,Era.MAGIC);
                for(var plan:plans()){
                    var r=play(setup,Era.MAGIC,plan,1701+n,ranks(10),null,0,999,null);
                    out.println("max,4,"+l.number()+","+(1701+n)+","+plan+",0,10,"+setup.layout().grid().routeCount()+","+r.csv());
                }
            }
        }
    }
}
