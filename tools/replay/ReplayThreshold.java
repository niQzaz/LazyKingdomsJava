import com.niqzaz.lazykingdoms.content.*;
import java.io.*;

/** Investigate the only map where every tested plan failed at equal rank 5. */
public class ReplayThreshold extends ReplayBench {
    public static void main(String[] args)throws Exception{
        load();
        var setup=campaign(CampaignLevel.CROSSWIND,Era.MAGIC);
        try(var out=new PrintWriter(args[0])){
            out.println(HEADER);
            for(int rank=6;rank<10;rank++)for(long seed=1701;seed<=1708;seed++)
                for(var plan:new Plan[]{Plan.CHAIN,Plan.DUAL}){
                    var r=play(setup,Era.MAGIC,plan,seed,ranks(rank),null,0,999,null);
                    out.println("threshold,4,13,"+seed+","+plan+",0,"+rank+","+setup.layout().grid().routeCount()+","+r.csv());
                }
        }
    }
}
