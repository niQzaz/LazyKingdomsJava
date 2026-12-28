package com.niqzaz.lazykingdoms.profile;

import java.util.*;
import com.niqzaz.lazykingdoms.content.Recipe;
import static com.niqzaz.lazykingdoms.content.DevelopmentRules.ELIXIR_CAP;

/** A lab job is independent of the cocoon slot. All counts are immutable. */
public record Laboratory(int essence, Map<Recipe,Integer> stock, Job job) {
    public record Job(long id,Recipe recipe,long endsAt){
        public Job {
            if(id<1||recipe==null||endsAt<(recipe==Recipe.COMPOST?1:recipe==Recipe.RESONANCE?recipe.minutes:2)*60000L)throw new IllegalArgumentException("Invalid job");
        }
        public long secondsLeft(long now){
            return (Math.min(recipe.duration(),Math.max(0,endsAt-Math.max(0,now)))+999)/1000;
        }
    }
    public Laboratory {
        stock=Map.copyOf(stock);
        if(essence<0||stock.containsKey(Recipe.COMPOST)||stock.values().stream().anyMatch(n->n<1||n>ELIXIR_CAP))
            throw new IllegalArgumentException("Invalid lab inventory");
        if(job!=null&&full(essence,stock,job.recipe()))throw new IllegalArgumentException("No room for output");
    }
    static Laboratory legacy(int mana){
        return new Laboratory(0,mana==0?Map.of():Map.of(Recipe.ABUNDANCE,mana),null);
    }
    public int count(Recipe recipe){return recipe==null?0:stock.getOrDefault(recipe,0);}
    private static boolean full(int essence,Map<Recipe,Integer> stock,Recipe recipe){
        return recipe==Recipe.COMPOST?essence>Integer.MAX_VALUE-5:stock.getOrDefault(recipe,0)>=ELIXIR_CAP;
    }
    public boolean full(Recipe recipe){return full(essence,stock,recipe);}
    Laboratory start(Job next){
        return new Laboratory(essence-(next.recipe()==Recipe.COMPOST?0:next.recipe().cost),stock,next);
    }
    Laboratory collect(){
        return job.recipe()==Recipe.COMPOST?new Laboratory(essence+5,stock,null):change(job.recipe(),1,null);
    }
    Laboratory consume(Recipe type){return type==null?this:change(type,-1,job);}
    private Laboratory change(Recipe type,int delta,Job next){
        var items=new EnumMap<Recipe,Integer>(Recipe.class);items.putAll(stock);
        int n=count(type)+delta;
        if(n==0)items.remove(type);else items.put(type,n);
        return new Laboratory(essence,items,next);
    }
}
