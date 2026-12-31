import com.niqzaz.lazykingdoms.content.*;
import java.util.*;
import java.io.*;
import static com.niqzaz.lazykingdoms.content.EnemyType.*;
import static com.niqzaz.lazykingdoms.content.WaveCatalog.*;

/** Second design pass after the first armor template left the score saturated. */
public class ReplaySiege extends ReplayBench {
    public static void main(String[] args)throws Exception{
        load();
        try(var out=new PrintWriter(args[0])){
            out.println(HEADER);
            for(int n=0;n<64;n++){
                long seed=240600+n;
                var c=ChallengeGenerator.generate(seed);
                var source=WaveSource.fixed(List.of(
                    new Wave("roots",List.of(new Group(BOSS,1,0,1)),35),
                    new Wave("thorns",List.of(new Group(GOLEM,1,0,1)),35),
                    new Wave("gate",List.of(new Group(WARDEN,1,0,1)),0)));
                var setup=new CampaignPacing.Setup(c.layout(),source);
                for(var plan:plans()){
                    int extra=Integer.parseInt(args[1]);
                    var r=play(setup,Era.SPRING,plan,seed,ranks(5),null,extra,3,null);
                    out.println("SIEGE,0,"+c.grid().route().size()+","+seed+","+plan+","+extra+",5,1,"+r.csv());
                }
            }
        }
    }
}
