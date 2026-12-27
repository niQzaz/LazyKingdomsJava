package com.niqzaz.lazykingdoms.content;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.niqzaz.lazykingdoms.battle.Synergies;
import java.util.*;

/** libGDX JSON is confined to the content boundary. Supports the legacy v1 catalog and the validated v2 M2 catalog. */
public final class SynergyCatalog {
    private SynergyCatalog(){}
    private static boolean isActiveKind(String kind){return "graft".equals(kind)||"affinity".equals(kind);}
    public static Synergies parse(String json){
        var root=new JsonReader().parse(json);
        if(root==null)throw new IllegalArgumentException("Empty synergy catalog");
        int version=root.getInt("schemaVersion",-1);
        if(version==1)return parseV1(root);
        if(version==2)return parseV2(root);
        throw new IllegalArgumentException("Unsupported synergy schema");
    }
    private static Synergies.Params params(JsonValue p,Synergies.Params fallback){
        if(p==null)return fallback;
        return new Synergies.Params(
                p.getDouble("ratio",fallback==null?0:fallback.ratio()),
                p.getInt("durationTicks",fallback==null?0:fallback.durationTicks()),
                p.getDouble("radius",fallback==null?0:fallback.radius()),
                p.getInt("maxTargets",fallback==null?0:fallback.maxTargets()),
                p.getDouble("chance",fallback==null?0:fallback.chance()),
                p.getDouble("multiplier",fallback==null?0:fallback.multiplier()),
                p.getInt("intervalTicks",fallback==null?0:fallback.intervalTicks()),
                p.getInt("cap",fallback==null?0:fallback.cap()),
                p.getDouble("damageBonus",fallback==null?0:fallback.damageBonus()),
                p.getDouble("radiusBonus",fallback==null?0:fallback.radiusBonus()));
    }
    private static Synergies parseV1(JsonValue root){
        var rules=new ArrayList<Synergies.Rule>();
        for(var r:root.get("rules")){
            var p=r.get("params");
            var params=new Synergies.Params(p.getDouble("ratio",0),p.getInt("durationTicks",0),p.getDouble("radius",0),
                    p.getInt("maxTargets",0),p.getDouble("chance",0),p.getDouble("multiplier",0),p.getInt("intervalTicks",0),p.getInt("cap",0));
            // The legacy v1 file omitted maxTargets for explosion; preserve its v1 radius cap of four.
            if("explosion".equals(r.getString("effectId"))&&params.maxTargets()==0)
                params=new Synergies.Params(params.ratio(),params.durationTicks(),params.radius(),4,params.chance(),params.multiplier(),params.intervalTicks(),params.cap());
            rules.add(new Synergies.Rule(r.getString("id"),DefenderType.fromId(r.getString("slime")),DefenderType.fromId(r.getString("flower")),
                    Synergies.Effect.valueOf(r.getString("effectId").toUpperCase(Locale.ROOT)),r.getInt("priority"),params));
        }
        return new Synergies(rules);
    }
    private static Synergies parseV2(JsonValue root){
        String ruleSetId=root.getString("ruleSetId");
        if(ruleSetId==null||!ruleSetId.matches("[a-z][a-z0-9_\\-]{0,63}"))throw new IllegalArgumentException("Invalid ruleSetId");
        int maxActive=root.getInt("maxActive");
        if(maxActive<1||maxActive>2)throw new IllegalArgumentException("Invalid maxActive");
        // Validate the declared groups and build effect defaults.
        var groups=new LinkedHashMap<String,String>();
        var groupsNode=root.get("groups");
        if(groupsNode!=null)for(var g:groupsNode){
            if(g.name()==null||!g.name().matches("[a-z][a-z0-9_]*")||!g.isArray())throw new IllegalArgumentException("Invalid group "+g.name());
            for(var id:g)groups.put(id.asString(),g.name());
        }
        var effectGroup=new HashMap<String,String>();
        var effectParams=new HashMap<String,Synergies.Params>();
        var effects=root.get("effects");
        if(effects==null||effects.size==0)throw new IllegalArgumentException("Missing effects");
        for(var e:effects){
            String id=e.getString("id");
            Synergies.Effect effect;
            try{effect=Synergies.Effect.valueOf(id.toUpperCase(Locale.ROOT));}
            catch(IllegalArgumentException ex){throw new IllegalArgumentException("Unknown effect "+id);}
            if(effect.form())throw new IllegalArgumentException("Form effect not active in LK-07A.3a: "+id);
            String group=e.getString("group");
            if(group==null||!group.matches("[a-z][a-z0-9_]*"))throw new IllegalArgumentException("Invalid effect group "+id);
            String declared=groups.get(id);
            if(declared==null||!declared.equals(group))throw new IllegalArgumentException("Group declaration mismatch for "+id);
            effectGroup.put(id,group);
            Synergies.Params fallback=null;
            if(e.get("params")!=null){
                fallback=params(e.get("params"),null);
                if(id.equals("pure_resonance")&&(fallback.damageBonus()<=0))throw new IllegalArgumentException("Invalid resonance params");
            }
            effectParams.put(id,fallback);
        }
        var rules=new ArrayList<Synergies.Rule>();
        for(var r:root.get("rules")){
            String id=r.getString("id");
            String effectId=r.getString("effectId");
            if(effectId==null||!effectGroup.containsKey(effectId))throw new IllegalArgumentException("Unknown effectId for "+id);
            String group=r.getString("group",effectGroup.get(effectId));
            if(!group.equals(effectGroup.get(effectId)))throw new IllegalArgumentException("Rule group mismatch for "+id);
            Synergies.Effect effect=Synergies.Effect.valueOf(effectId.toUpperCase(Locale.ROOT));
            int tier=r.getInt("tier",0);
            String kind=r.getString("kind","graft");
            if(tier!=0||!SynergyCatalog.isActiveKind(kind))
                throw new IllegalArgumentException("Rule "+id+" is deferred or a form and inactive in LK-07A.3a");
            Synergies.Params p=params(r.get("params"),effectParams.get(effectId));
            if(p==null)throw new IllegalArgumentException("Missing params for "+id);
            rules.add(new Synergies.Rule(id,DefenderType.fromId(r.getString("slime")),DefenderType.fromId(r.getString("flower")),
                    effectId,group,effect,r.getInt("priority"),p,tier,r.getBoolean("legacy",false)));
        }
        var declaredGroups=new LinkedHashMap<String,String>();
        for(String group:groups.values())declaredGroups.put(group,group);
        return new Synergies(rules,maxActive,declaredGroups,ruleSetId);
    }
}
