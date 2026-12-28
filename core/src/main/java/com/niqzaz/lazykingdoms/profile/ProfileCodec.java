package com.niqzaz.lazykingdoms.profile;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.CampaignLevel;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import com.niqzaz.lazykingdoms.content.Recipe;
import com.niqzaz.lazykingdoms.content.Cocoon;

/** Explicit JSON codec; no reflection, Android dependencies or silent defaults in v1. */
public final class ProfileCodec {
    public static final int MAX_BYTES=256*1024;
    public static final class UnsupportedSchema extends IllegalArgumentException {
        public UnsupportedSchema(long version){super("Unsupported save schema "+version);}
    }
    public record Decoded(Profile profile,boolean migrated){}
    private static JsonValue obj(){return new JsonValue(JsonValue.ValueType.object);}
    private static JsonValue arr(){return new JsonValue(JsonValue.ValueType.array);}
    private static JsonValue nil(){return new JsonValue(JsonValue.ValueType.nullValue);}
    private static void put(JsonValue o,String key,long value){o.addChild(key,new JsonValue(value));}
    private static void put(JsonValue o,String key,boolean value){o.addChild(key,new JsonValue(value));}
    private static void put(JsonValue o,String key,String value){o.addChild(key,new JsonValue(value));}
    private static void put(JsonValue o,String key,JsonValue value){o.addChild(key,value);}
    private static JsonValue strings(Collection<String> values){var a=arr();new TreeSet<>(values).forEach(s->a.addChild(new JsonValue(s)));return a;}
    private static JsonValue types(Collection<DefenderType> values){return strings(values.stream().map(DefenderType::id).toList());}
    private static JsonValue ints(Map<String,Integer> values){var o=obj();new TreeMap<>(values).forEach((k,v)->put(o,k,v.longValue()));return o;}
    private static JsonValue wallet(Wallet w){var o=obj();put(o,"gold",w.gold());put(o,"biomass",w.biomass());put(o,"wisdomSeeds",w.wisdomSeeds());return o;}
    private static JsonValue run(Profile.Run r){
        if(r==null)return nil();var o=obj();put(o,"runSeq",r.runSeq());put(o,"mode",r.mode().name());put(o,"levelId",r.levelId());
        put(o,"seed",r.seed());put(o,"epoch",r.epoch());put(o,"consumableUsed",r.consumableUsed());
        if(r.consumableUsed()&&r.elixir()!=Recipe.ABUNDANCE)put(o,"elixir",r.elixir().name());
        return o;
    }
    private static JsonValue receipt(Profile.Receipt r){
        if(r==null)return nil();var o=obj();put(o,"run",run(r.run()));put(o,"status",r.status().name());put(o,"credited",wallet(r.credited()));
        put(o,"overflow",wallet(r.overflow()));put(o,"firstClear",r.firstClear());put(o,"newlyUnlocked",types(r.newlyUnlocked()));put(o,"goldVein",r.goldVein());return o;
    }
    private static JsonValue payload(Profile p,long version){
        var o=obj();put(o,"schemaVersion",version);put(o,"profileId",p.profileId());put(o,"revision",p.revision());
        put(o,"epoch",p.epoch());put(o,"nextRunSeq",p.nextRunSeq());put(o,"activeRun",run(p.activeRun()));
        put(o,"lastSettledRunSeq",p.lastSettledRunSeq());put(o,"lastSettlement",receipt(p.lastSettlement()));
        put(o,"gold",p.wallet().gold());put(o,"biomass",p.wallet().biomass());put(o,"wisdomSeeds",p.wallet().wisdomSeeds());
        put(o,"unlockedSlimeIds",types(p.progress().unlocked().stream().filter(t->!t.flower()).toList()));
        put(o,"unlockedFlowerIds",types(p.progress().unlocked().stream().filter(DefenderType::flower).toList()));
        var ranks=new TreeMap<String,Integer>();p.progress().slimeLevels().forEach((k,v)->ranks.put(k.id(),v));put(o,"slimeLevels",ints(ranks));
        put(o,"clearedLevelIds",strings(p.progress().clearedLevelIds()));
        var m=p.meta();put(o,"bestEndless",ints(m.bestEndless()));put(o,"challengeBest",ints(m.challengeBest()));put(o,"legacyRanks",ints(m.legacyRanks()));
        put(o,"artifactUnlocks",strings(m.artifactUnlocks()));put(o,"tutorialFlags",strings(m.tutorialFlags()));put(o,"elixirCount",m.elixirCount());
        // Settings are written in v1 canonical order. reducedMotion is emitted only when enabled so
        // pre-0.11.0-dev v1 saves keep their exact checksum while new saves remain explicit.
        var settings=obj();put(settings,"largeText",p.largeText());
        if(p.reducedMotion())put(settings,"reducedMotion",true);
        put(o,"settings",settings);
        put(o,"incubatorCounter",m.incubatorCounter());put(o,"lastIdleHighWater",m.lastIdleHighWater());
        put(o,"backgroundIntervalStart",m.backgroundIntervalStart()==null?nil():new JsonValue(m.backgroundIntervalStart()));
        put(o,"backgroundRateSnapshot",m.backgroundRateSnapshot());put(o,"pendingIdleGold",m.pendingIdleGold());put(o,"idleRemainder",m.idleRemainder());
        if(version>=2){
            var data=obj();var items=new TreeMap<String,Integer>();
            p.incubator().stock().forEach((kind,count)->items.put(kind.name(),count));
            put(data,"stock",ints(items));
            var slot=p.incubator().slot();
            if(slot==null)put(data,"slot",nil());
            else{
                var job=obj();put(job,"recipe",slot.recipe());put(job,"kind",slot.kind().name());
                put(job,"result",slot.result().id());put(job,"endsAt",slot.endsAt());put(data,"slot",job);
            }
            put(o,"incubator",data);
        }
        if(version>=3){
            var lab=p.laboratory();var data=obj();put(data,"essence",lab.essence());
            var items=new TreeMap<String,Integer>();lab.stock().forEach((k,v)->items.put(k.name(),v));
            put(data,"stock",ints(items));
            if(lab.job()==null)put(data,"job",nil());
            else{
                var job=obj();put(job,"id",lab.job().id());put(job,"recipe",lab.job().recipe().name());
                put(job,"endsAt",lab.job().endsAt());put(data,"job",job);
            }
            put(o,"laboratory",data);
        }
        if(version>=4)put(o,"bestStars",ints(p.progress().bestStars()));
        if(version>=5)put(o,"rebirthEarnedAt",p.progress().rebirthEarnedAt()==null?nil():new JsonValue(p.progress().rebirthEarnedAt()));
        return o;
    }
    private static Laboratory readLab(JsonValue data){
        var inventory=new EnumMap<Recipe,Integer>(Recipe.class);
        intMap(data,"stock").forEach((k,n)->inventory.put(Recipe.valueOf(k),n));
        var job=req(data,"job");
        return new Laboratory(integer(data,"essence"),inventory,job.isNull()?null:new Laboratory.Job(
                number(job,"id"),Recipe.valueOf(string(job,"recipe")),number(job,"endsAt")));
    }
    private static Incubator readIncubator(JsonValue data){
        var items=new EnumMap<Cocoon,Integer>(Cocoon.class);
        intMap(data,"stock").forEach((k,n)->items.put(Cocoon.valueOf(k),n));
        var job=req(data,"slot");
        return new Incubator(items,job.isNull()?null:new Incubator.Slot(integer(job,"recipe"),
                Cocoon.valueOf(string(job,"kind")),DefenderType.fromId(string(job,"result")),number(job,"endsAt")));
    }
    private static String json(JsonValue o){return o.toJson(JsonWriter.OutputType.json);}
    private static String digest(String input){
        try{byte[] hash=MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder s=new StringBuilder(64);for(byte b:hash)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public byte[] encode(Profile p){
        var o=payload(p,Profile.SCHEMA_VERSION);String hash=digest(json(o));put(o,"checksum",hash);return json(o).getBytes(StandardCharsets.UTF_8);
    }
    public Decoded decode(byte[] bytes){
        if(bytes.length==0||bytes.length>MAX_BYTES)throw new IllegalArgumentException("Save size invalid");
        var o=new JsonReader().parse(new String(bytes,StandardCharsets.UTF_8));
        checkTree(o,0);long version=number(o,"schemaVersion");
        if(version==0)return new Decoded(migrateV0(o),true);
        if(version<1||version>Profile.SCHEMA_VERSION)throw new UnsupportedSchema(version);
        var slime=defenders(o,"unlockedSlimeIds");var flower=defenders(o,"unlockedFlowerIds");
        if(slime.stream().anyMatch(DefenderType::flower)||flower.stream().anyMatch(t->!t.flower()))throw new IllegalArgumentException("Wrong defender category");
        var all=new HashSet<>(slime);all.addAll(flower);
        var levels=new EnumMap<DefenderType,Integer>(DefenderType.class);
        intMap(o,"slimeLevels").forEach((k,v)->levels.put(DefenderType.fromId(k),v));
        var cleared=strSet(o,"clearedLevelIds");
        // V1–V4 shipped before levels beyond Thorn Front. Never infer from the live catalog's last entry.
        String earned=version<5?(cleared.contains(CampaignLevel.THORN_FRONT.id)?CampaignLevel.THORN_FRONT.id:null):
                req(o,"rebirthEarnedAt").isNull()?null:string(o,"rebirthEarnedAt");
        var progress=new Profile.Progress(all,levels,cleared,version<4?Map.of():intMap(o,"bestStars"),earned);
        var start=req(o,"backgroundIntervalStart");
        var meta=new Profile.Meta(intMap(o,"bestEndless"),intMap(o,"challengeBest"),intMap(o,"legacyRanks"),
                strSet(o,"artifactUnlocks"),strSet(o,"tutorialFlags"),integer(o,"elixirCount"),number(o,"incubatorCounter"),
                number(o,"lastIdleHighWater"),start.isNull()?null:longValue(start),integer(o,"backgroundRateSnapshot"),
                number(o,"pendingIdleGold"),number(o,"idleRemainder"));
        var settings=req(o,"settings");
        if(!settings.isObject())throw new IllegalArgumentException("Expected object settings");
        boolean reducedMotion=false;
        var reduced=settings.get("reducedMotion");
        if(reduced!=null){
            if(!reduced.isBoolean())throw new IllegalArgumentException("Expected boolean reducedMotion");
            reducedMotion=reduced.asBoolean();
        }
        var p=new Profile(string(o,"profileId"),number(o,"revision"),number(o,"epoch"),number(o,"nextRunSeq"),
                readRun(req(o,"activeRun")),readReceipt(req(o,"lastSettlement")),readWallet(o),progress,
                bool(settings,"largeText"),reducedMotion,meta,version==1?Incubator.empty():readIncubator(req(o,"incubator")),
                version<3?Laboratory.legacy(meta.elixirCount()):readLab(req(o,"laboratory")));
        if(number(o,"lastSettledRunSeq")!=p.lastSettledRunSeq()||!digest(json(payload(p,version))).equals(string(o,"checksum")))
            throw new IllegalArgumentException("Save checksum or receipt mismatch");
        return new Decoded(p,version<Profile.SCHEMA_VERSION);
    }
    /** Explicit v0 fixture/import, not an invented previous shipping save. Actual LK-04 had only largeText preferences. */
    private static Profile migrateV0(JsonValue o){
        var progress=Profile.Progress.initial();
        if(bool(o,"clearedQuietPath"))progress=progress.clear("quiet_path",Set.of(DefenderType.WATER_SLIME,DefenderType.ELECTRIC_FLOWER));
        return new Profile(string(o,"profileId"),number(o,"revision"),0,1,null,null,readWallet(o),progress,bool(o,"largeText"),false,Profile.Meta.initial());
    }
    private static Profile.Run readRun(JsonValue o){
        if(o.isNull())return null;
        return new Profile.Run(number(o,"runSeq"),Profile.Mode.valueOf(string(o,"mode")),string(o,"levelId"),number(o,"seed"),number(o,"epoch"),
                o.get("elixir")==null?Recipe.legacy(bool(o,"consumableUsed")):Recipe.valueOf(string(o,"elixir")));
    }
    private static Profile.Receipt readReceipt(JsonValue o){
        if(o.isNull())return null;
        return new Profile.Receipt(readRun(req(o,"run")),Profile.Status.valueOf(string(o,"status")),readWallet(req(o,"credited")),
                readWallet(req(o,"overflow")),bool(o,"firstClear"),defenders(o,"newlyUnlocked"),integer(o,"goldVein"));
    }
    private static Wallet readWallet(JsonValue o){return new Wallet(number(o,"gold"),number(o,"biomass"),number(o,"wisdomSeeds"));}
    private static JsonValue req(JsonValue o,String key){
        if(o==null||!o.isObject())throw new IllegalArgumentException("Object required for "+key);
        var v=o.get(key);if(v==null)throw new IllegalArgumentException("Missing "+key);return v;
    }
    private static long number(JsonValue o,String key){return longValue(req(o,key));}
    private static int integer(JsonValue o,String key){return Math.toIntExact(number(o,key));}
    private static long longValue(JsonValue v){if(!v.isLong())throw new IllegalArgumentException("Expected integer");return v.asLong();}
    private static String string(JsonValue o,String key){var v=req(o,key);if(!v.isString())throw new IllegalArgumentException("Expected string "+key);return v.asString();}
    private static boolean bool(JsonValue o,String key){var v=req(o,key);if(!v.isBoolean())throw new IllegalArgumentException("Expected boolean "+key);return v.asBoolean();}
    private static Set<String> strSet(JsonValue o,String key){
        var a=req(o,key);if(!a.isArray()||a.size>256)throw new IllegalArgumentException("Invalid array "+key);
        var s=new HashSet<String>();for(var v:a)if(!v.isString()||!s.add(v.asString()))throw new IllegalArgumentException("Invalid/duplicate "+key);return s;
    }
    private static Set<DefenderType> defenders(JsonValue o,String key){
        var result=EnumSet.noneOf(DefenderType.class);for(String s:strSet(o,key))result.add(DefenderType.fromId(s));return result;
    }
    private static Map<String,Integer> intMap(JsonValue o,String key){
        var m=req(o,key);if(!m.isObject()||m.size>256)throw new IllegalArgumentException("Invalid map "+key);
        var out=new HashMap<String,Integer>();for(var v:m)out.put(v.name(),Math.toIntExact(longValue(v)));return out;
    }
    private static void checkTree(JsonValue v,int depth){
        if(v==null||depth>16)throw new IllegalArgumentException("Invalid JSON tree");
        if(v.isObject()){var names=new HashSet<String>();for(var n:v)if(!names.add(n.name()))throw new IllegalArgumentException("Duplicate JSON key");}
        if(v.isObject()||v.isArray())for(var n:v)checkTree(n,depth+1);
    }
}
