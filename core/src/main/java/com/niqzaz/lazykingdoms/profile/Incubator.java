package com.niqzaz.lazykingdoms.profile;

import java.util.*;
import com.niqzaz.lazykingdoms.content.*;

/** Unstarted inventory and the single offline slot. A null slot means idle. */
public record Incubator(Map<Cocoon,Integer> stock,Slot slot) {
    public record Slot(int recipe,Cocoon kind,DefenderType result,long endsAt){
        public Slot {
            if(recipe!=1||kind==null||result==null||result.flower()||endsAt<(kind==Cocoon.MEADOW?3:kind.minutes)*60000L)
                throw new IllegalArgumentException("Invalid incubation");
        }
        public boolean ready(long now){return now>=endsAt;}
        public long secondsLeft(long now){
            long duration=kind.minutes*60000L;
            return (Math.min(duration,Math.max(0,endsAt-Math.max(0,now)))+999)/1000;
        }
    }
    public Incubator {
        stock=Map.copyOf(stock);
        if(stock.values().stream().anyMatch(n->n<1))throw new IllegalArgumentException("Invalid inventory");
    }
    public static Incubator empty(){return new Incubator(Map.of(),null);}
    public int count(Cocoon kind){return stock.getOrDefault(kind,0);}
    Incubator change(Cocoon kind,int delta,Slot next){
        var items=new EnumMap<Cocoon,Integer>(Cocoon.class);items.putAll(stock);
        int quantity=Math.addExact(count(kind),delta);
        if(quantity==0)items.remove(kind);else items.put(kind,quantity);
        return new Incubator(items,next);
    }
}
