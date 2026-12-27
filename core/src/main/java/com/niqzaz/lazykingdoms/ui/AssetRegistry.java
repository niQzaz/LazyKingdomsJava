package com.niqzaz.lazykingdoms.ui;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Versioned metadata for optional illustration assets (LK-07A.3a.1).
 *
 * <p>The registry is not proof that art exists. {@code status} is the workflow state recorded in
 * the JSON file (PROPOSED / PLACEHOLDER / AWAITING_EXPORT / AVAILABLE / INTEGRATED / VERIFIED /
 * ACCEPTED), while {@link #resolve(String, Predicate)} checks the real asset source (Gdx internal
 * files in the app, a test predicate in JVM tests). A missing or broken file always resolves to
 * {@link State#FALLBACK} together with the declared procedural fallback; no lookup throws.</p>
 *
 * <p>Sprite coordinates: Figma/PNG anchors are measured from the top-left of the source image.
 * libGDX texture coordinates start at the bottom-left, so the anchor's libGDX Y is
 * {@code height - anchorY}; {@link Entry#originX(float)} / {@link Entry#originY(float)} convert a
 * cell centre into the bottom-left draw origin of the scaled sprite.</p>
 */
public final class AssetRegistry {
    public static final int SCHEMA_VERSION=1;
    public static final Set<String> STATUSES=Set.of("PROPOSED","PLACEHOLDER","AWAITING_EXPORT","AVAILABLE","INTEGRATED","VERIFIED","ACCEPTED");
    public static final Set<String> CATEGORIES=Set.of("slimes","flowers","enemies","heart","terrain","decorations","projectiles","vfx","ui","icons","fonts");
    public enum State { PRESENT, FALLBACK }
    public record Entry(String id,String category,String kind,String file,String fallback,String status,String state,
                        int width,int height,float anchorX,float anchorY,float scale,String region,String animation) {
        /** Anchor Y measured from the bottom of the image, as libGDX expects. */
        public float anchorYLibGdx(){return height-anchorY;}
        /** Bottom-left X of the sprite when its anchor is placed at {@code centreX}. */
        public float originX(float centreX){return centreX-anchorX*scale;}
        /** Bottom-left Y of the sprite when its anchor is placed at {@code centreY} (y up). */
        public float originY(float centreY){return centreY-(height-anchorY)*scale;}
        public float scaledWidth(){return width*scale;}
        public float scaledHeight(){return height*scale;}
    }
    public record Resolved(Entry entry,State state,String source) {
        public String id(){return entry.id();}
        public boolean present(){return state==State.PRESENT;}
    }
    private static final AssetRegistry EMPTY=new AssetRegistry(List.of());
    private final List<Entry> entries;
    private final Map<String,Entry> byId;
    private AssetRegistry(List<Entry> values){
        entries=List.copyOf(values);
        var map=new LinkedHashMap<String,Entry>();
        values.forEach(e->map.put(e.id(),e));
        byId=Map.copyOf(map);
    }
    public static AssetRegistry empty(){return EMPTY;}
    public List<Entry> entries(){return entries;}
    public int size(){return entries.size();}
    public Optional<Entry> find(String id){return Optional.ofNullable(id==null?null:byId.get(id));}
    /** Resolves one registry record; unknown IDs are reported as absent, never invented. */
    public Optional<Resolved> resolve(String id,Predicate<String> exists) {
        var entry=find(id);
        if(entry.isEmpty())return Optional.empty();
        return Optional.of(resolveEntry(entry.get(),exists));
    }
    public List<Resolved> resolveAll(Predicate<String> exists) {
        var out=new ArrayList<Resolved>(entries.size());
        for(var entry:entries)out.add(resolveEntry(entry,exists));
        return List.copyOf(out);
    }
    public long presentCount(Predicate<String> exists){return resolveAll(exists).stream().filter(Resolved::present).count();}
    private static Resolved resolveEntry(Entry entry,Predicate<String> exists){
        boolean present=false;
        try{present=exists!=null&&exists.test(entry.file());}catch(RuntimeException ignored){present=false;}
        return new Resolved(entry,present?State.PRESENT:State.FALLBACK,present?entry.file():entry.fallback());
    }
    /**
     * Parses schemaVersion 1. IDs must be unique lower_snake_case; files must be relative,
     * forward-slash paths under {@code art/} with a supported extension (no absolute paths, no
     * parent traversal). Optional metadata: state, size, anchor, scale, region, animation.
     */
    public static AssetRegistry parse(String json) {
        if(json==null||json.isBlank())throw new IllegalArgumentException("Empty asset registry");
        try { return parseValidated(json); }
        catch (IllegalArgumentException invalid) { throw invalid; }
        catch (RuntimeException malformed) {
            throw new IllegalArgumentException("Malformed asset registry JSON: "+malformed.getMessage(),malformed);
        }
    }
    private static AssetRegistry parseValidated(String json) {
        JsonValue root=new JsonReader().parse(json);
        if(root==null||!root.isObject())throw new IllegalArgumentException("Asset registry root must be an object");
        JsonValue version=root.get("schemaVersion");
        if(version==null||!version.isLong()||version.asLong()!=SCHEMA_VERSION)
            throw new IllegalArgumentException("Unsupported asset registry schemaVersion");
        JsonValue array=root.get("entries");
        if(array==null||!array.isArray()||array.size>512)
            throw new IllegalArgumentException("Asset registry entries must be an array (max 512)");
        var values=new ArrayList<Entry>();var seen=new HashSet<String>();
        for(JsonValue node:array){
            if(!node.isObject())throw new IllegalArgumentException("Asset entry must be an object");
            String id=required(node,"id"),category=required(node,"category"),kind=required(node,"kind");
            String file=required(node,"file"),fallback=required(node,"fallback"),status=required(node,"status");
            if(!id.matches("[a-z][a-z0-9_]{1,63}"))throw new IllegalArgumentException("Invalid asset id: "+id);
            if(!seen.add(id))throw new IllegalArgumentException("Duplicate asset id: "+id);
            if(!CATEGORIES.contains(category))throw new IllegalArgumentException("Unknown asset category: "+category+" ("+id+")");
            if(!kind.matches("[a-z][a-z0-9_]{0,31}"))throw new IllegalArgumentException("Invalid asset kind: "+id);
            if(!STATUSES.contains(status))throw new IllegalArgumentException("Invalid asset status: "+status+" ("+id+")");
            if(!file.matches("[A-Za-z0-9][A-Za-z0-9_.\\-/]{0,127}\\.(png|ttf|otf)")||file.contains("..")||file.contains("//")||file.startsWith("/")||file.contains("\\"))
                throw new IllegalArgumentException("Invalid asset path: "+id);
            if(fallback.length()>160||fallback.isBlank())throw new IllegalArgumentException("Invalid fallback: "+id);
            String state=optionalString(node,"state","idle");
            String region=optionalString(node,"region",id);
            String animation=optionalString(node,"animation","");
            int width=256,height=256;float anchorX=128,anchorY=218,scale=1f;
            JsonValue size=node.get("size");
            if(size!=null){
                if(!size.isArray()||size.size!=2)throw new IllegalArgumentException("Invalid size: "+id);
                width=size.get(0).asInt();height=size.get(1).asInt();
                if(width<8||width>4096||height<8||height>4096)throw new IllegalArgumentException("Size out of range: "+id);
            }
            JsonValue anchor=node.get("anchor");
            if(anchor!=null){
                if(!anchor.isArray()||anchor.size!=2)throw new IllegalArgumentException("Invalid anchor: "+id);
                anchorX=anchor.get(0).asFloat();anchorY=anchor.get(1).asFloat();
            }
            JsonValue scaleNode=node.get("scale");
            if(scaleNode!=null)scale=scaleNode.asFloat();
            if(!(scale>0f)||scale>8f)throw new IllegalArgumentException("Invalid scale: "+id);
            if(anchorX<0||anchorX>width||anchorY<0||anchorY>height)throw new IllegalArgumentException("Anchor outside image: "+id);
            if(state.isBlank()||state.length()>32)throw new IllegalArgumentException("Invalid state: "+id);
            if(region.isBlank()||region.length()>64)throw new IllegalArgumentException("Invalid region: "+id);
            values.add(new Entry(id,category,kind,file,fallback,status,state,width,height,anchorX,anchorY,scale,region,animation));
        }
        return new AssetRegistry(values);
    }
    private static String required(JsonValue node,String key){
        JsonValue value=node.get(key);
        if(value==null||!value.isString()||value.asString().isBlank())
            throw new IllegalArgumentException("Missing asset registry field: "+key);
        return value.asString();
    }
    private static String optionalString(JsonValue node,String key,String fallback){
        JsonValue value=node.get(key);
        if(value==null||value.isNull())return fallback;
        if(!value.isString())throw new IllegalArgumentException("Field "+key+" must be a string");
        return value.asString();
    }
}
