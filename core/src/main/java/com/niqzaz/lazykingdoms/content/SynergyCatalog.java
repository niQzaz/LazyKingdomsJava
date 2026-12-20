package com.niqzaz.lazykingdoms.content;

import com.badlogic.gdx.utils.JsonReader;
import com.niqzaz.lazykingdoms.battle.Synergies;
import java.util.*;

/** libGDX JSON is confined to the content boundary. */
public final class SynergyCatalog {
    private SynergyCatalog(){}
    public static Synergies parse(String json){
        var root=new JsonReader().parse(json);
        if(root.getInt("schemaVersion")!=1)throw new IllegalArgumentException("Unsupported synergy schema");
        var rules=new ArrayList<Synergies.Rule>();
        for(var r:root.get("rules")){
            var p=r.get("params");
            var params=new Synergies.Params(p.getDouble("ratio",0),p.getInt("durationTicks",0),p.getDouble("radius",0),
                    p.getInt("maxTargets",0),p.getDouble("chance",0),p.getDouble("multiplier",0),p.getInt("intervalTicks",0),p.getInt("cap",0));
            rules.add(new Synergies.Rule(r.getString("id"),DefenderType.fromId(r.getString("slime")),DefenderType.fromId(r.getString("flower")),
                    Synergies.Effect.valueOf(r.getString("effectId").toUpperCase(Locale.ROOT)),r.getInt("priority"),params));
        }
        return new Synergies(rules);
    }
}
