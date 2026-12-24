package com.niqzaz.lazykingdoms.ui;

import org.junit.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

/**
 * LK-07A.3a.1 asset foundation: registry schema, the committed registry content and honest
 * present-vs-fallback resolution. Figma PNGs are absent in this stage, so every committed entry
 * must resolve to its procedural fallback and must not claim an available/integrated status.
 */
public class AssetRegistryTest {
    private static final Path REGISTRY=Path.of("../assets/content/asset-registry.json");

    @Test public void committedRegistryParsesAndCoversAllCategories() throws Exception {
        var registry=AssetRegistry.parse(Files.readString(REGISTRY));
        assertEquals(AssetRegistry.SCHEMA_VERSION,1);
        assertEquals(83,registry.size());
        var categories=EnumSet.noneOf(Category.class);
        for(var entry:registry.entries())categories.add(Category.of(entry.category()));
        assertEquals(EnumSet.allOf(Category.class),categories);
        for(String id:registry.entries().stream().map(AssetRegistry.Entry::id).toList()){
            assertTrue("duplicate id "+id,registry.find(id).isPresent());
        }
        // Stable, documented representative IDs other code/tests refer to.
        for(String id:new String[]{
                "slime_fire_lv01_idle","slime_nature_lv03_idle","flower_fire_idle","flower_nature_idle",
                "enemy_ordinary_idle","enemy_crow_idle","heart_kingdom_idle","terrain_grass","terrain_path",
                "deco_lantern_post","projectile_fire","vfx_impact_fire","vfx_chain","ui_button_primary_default",
                "ui_card_slime_default","ui_cell_drag_valid","ui_cell_drag_invalid","icon_element_fire",
                "font_heading_cormorant","font_body_inter"}){
            assertTrue("missing registry id "+id,registry.find(id).isPresent());
        }
        assertEquals(18,registry.entries().stream().filter(e->e.category().equals("slimes")).count());
        assertEquals(6,registry.entries().stream().filter(e->e.category().equals("flowers")).count());
    }

    @Test public void absentFigmaArtworkIsNeverMarkedAvailableAndAlwaysFallsBack() throws Exception {
        var registry=AssetRegistry.parse(Files.readString(REGISTRY));
        Set<String> claimed=Set.of("AVAILABLE","INTEGRATED","VERIFIED","ACCEPTED");
        for(var entry:registry.entries()){
            assertFalse("Figma PNG/TTF is absent, status must not claim "+entry.status()+" for "+entry.id(),
                    claimed.contains(entry.status()));
            assertTrue(Set.of("AWAITING_EXPORT","PLACEHOLDER","PROPOSED").contains(entry.status()));
            assertTrue(entry.file().startsWith("art/"));
            assertFalse(entry.fallback().isBlank());
            assertFalse("no committed art file should exist yet: "+entry.file(),
                    Files.exists(Path.of("../assets").resolve(entry.file())));
        }
        // Resolution checks the real filesystem: nothing exists, so every lookup is FALLBACK.
        var resolved=registry.resolveAll(file->Files.exists(Path.of("../assets").resolve(file)));
        assertEquals(registry.size(),resolved.size());
        assertTrue(resolved.stream().noneMatch(AssetRegistry.Resolved::present));
        assertEquals(0,registry.presentCount(file->Files.exists(Path.of("../assets").resolve(file))));
        for(var r:resolved){
            assertEquals(AssetRegistry.State.FALLBACK,r.state());
            assertEquals(r.entry().fallback(),r.source());
        }
        var fire=registry.resolve("slime_fire_lv01_idle",file->false).orElseThrow();
        assertEquals("procedural:slime:fire:lv01",fire.source());
        assertTrue(registry.resolve("unknown_asset",file->true).isEmpty());
    }

    @Test public void presentVsFallbackIsDrivenByExistenceNotByStatus() {
        String json="""
            {"schemaVersion":1,"entries":[
              {"id":"slime_fire_lv01_idle","category":"slimes","kind":"sprite","file":"art/slimes/a.png","status":"AWAITING_EXPORT","fallback":"procedural:a"},
              {"id":"flower_fire_idle","category":"flowers","kind":"sprite","file":"art/flowers/b.png","status":"AWAITING_EXPORT","fallback":"procedural:b"}
            ]}""";
        var registry=AssetRegistry.parse(json);
        Set<String> onDisk=Set.of("art/slimes/a.png");
        var a=registry.resolve("slime_fire_lv01_idle",onDisk::contains).orElseThrow();
        var b=registry.resolve("flower_fire_idle",onDisk::contains).orElseThrow();
        assertTrue(a.present());assertEquals(AssetRegistry.State.PRESENT,a.state());assertEquals("art/slimes/a.png",a.source());
        assertFalse(b.present());assertEquals(AssetRegistry.State.FALLBACK,b.state());assertEquals("procedural:b",b.source());
        assertEquals(1,registry.presentCount(onDisk::contains));
        // A lookup that throws or a null predicate degrades to FALLBACK instead of crashing the menu.
        var broken=registry.resolve("slime_fire_lv01_idle",file->{throw new IllegalStateException("io");}).orElseThrow();
        assertEquals(AssetRegistry.State.FALLBACK,broken.state());
        assertEquals(AssetRegistry.State.FALLBACK,registry.resolve("slime_fire_lv01_idle",null).orElseThrow().state());
        assertEquals(0,registry.presentCount(null));
    }

    @Test public void anchorAndOriginPositioningMathMatchesLibGdxYAxis() {
        var defaults=AssetRegistry.parse("""
            {"schemaVersion":1,"entries":[
              {"id":"slime_fire_lv01_idle","category":"slimes","kind":"sprite","file":"art/slimes/a.png","status":"AWAITING_EXPORT","fallback":"procedural:a"},
              {"id":"flower_fire_idle","category":"flowers","kind":"sprite","file":"art/flowers/b.png","status":"AWAITING_EXPORT","fallback":"procedural:b","size":[512,512],"anchor":[256,440],"scale":0.5}
            ]}""");
        var d=defaults.find("slime_fire_lv01_idle").orElseThrow();
        assertEquals(256,d.width());assertEquals(256,d.height());
        assertEquals(128f,d.anchorX(),0f);assertEquals(218f,d.anchorY(),0f);
        // Figma anchor is measured from the top-left (128,218). libGDX y is bottom-up: 256-218=38.
        assertEquals(38f,d.anchorYLibGdx(),0f);
        assertEquals(100f-128f,d.originX(100f),1e-4f);
        assertEquals(50f-38f,d.originY(50f),1e-4f);
        assertEquals(256f,d.scaledWidth(),0f);assertEquals(256f,d.scaledHeight(),0f);
        // The anchor lands exactly on the supplied cell centre.
        float cx=340f,cy=210f;
        assertEquals(cx,d.originX(cx)+d.anchorX()*d.scale(),1e-4f);
        assertEquals(cy,d.originY(cy)+d.anchorYLibGdx()*d.scale(),1e-4f);

        var c=defaults.find("flower_fire_idle").orElseThrow();
        assertEquals(512,c.width());assertEquals(512,c.height());
        assertEquals(72f,c.anchorYLibGdx(),0f);          // 512-440
        assertEquals(-28f,c.originX(100f),1e-4f);     // 100 - 256*0.5
        assertEquals(50f-36f,c.originY(50f),1e-4f);    // 50 - 72*0.5
        assertEquals(256f,c.scaledWidth(),0f);assertEquals(256f,c.scaledHeight(),0f);
        assertEquals("idle",c.state());assertEquals("flower_fire_idle",c.region());assertEquals("",c.animation());
    }

    @Test public void registrySupportsFontsAndOptionalMetadata() {
        var registry=AssetRegistry.parse("""
            {"schemaVersion":1,"entries":[
              {"id":"font_heading_cormorant","category":"fonts","kind":"font","file":"art/fonts/CormorantGaramond-SemiBold.ttf","status":"PROPOSED","fallback":"assets/ui/nunito.fnt","state":"semibold","region":"h1"},
              {"id":"vfx_chain","category":"vfx","kind":"effect","file":"art/vfx/vfx_chain.png","status":"AWAITING_EXPORT","fallback":"procedural:vfx:chain","animation":"chain_loop","region":"chain"}
            ]}""");
        var font=registry.find("font_heading_cormorant").orElseThrow();
        assertEquals("fonts",font.category());assertEquals("PROPOSED",font.status());
        assertEquals("semibold",font.state());assertEquals("h1",font.region());
        var vfx=registry.find("vfx_chain").orElseThrow();
        assertEquals("chain_loop",vfx.animation());assertEquals("chain",vfx.region());
    }

    private static void rejects(String label,String json){
        try{AssetRegistry.parse(json);fail("Expected rejection: "+label);}
        catch(IllegalArgumentException expected){assertFalse(expected.getMessage()==null||expected.getMessage().isBlank());}
    }
    private static String entry(String extra){
        return "{\"schemaVersion\":1,\"entries\":[{\"id\":\"slime_fire_lv01_idle\",\"category\":\"slimes\",\"kind\":\"sprite\",\"file\":\"art/slimes/a.png\",\"status\":\"AWAITING_EXPORT\",\"fallback\":\"procedural:a\""+extra+"}]}";
    }

    @Test public void malformedRegistriesAreRejectedWithUsefulErrors() {
        rejects("empty","");
        rejects("blank","   ");
        rejects("not object","[]");
        rejects("bad json","{");
        rejects("missing version","{\"entries\":[]}");
        rejects("future version","{\"schemaVersion\":2,\"entries\":[]}");
        rejects("string version","{\"schemaVersion\":\"1\",\"entries\":[]}");
        rejects("missing entries","{\"schemaVersion\":1}");
        rejects("entries not array","{\"schemaVersion\":1,\"entries\":{}}");
        rejects("entry not object","{\"schemaVersion\":1,\"entries\":[1]}");
        rejects("missing id","{\"schemaVersion\":1,\"entries\":[{\"category\":\"slimes\",\"kind\":\"sprite\",\"file\":\"art/a.png\",\"status\":\"AWAITING_EXPORT\",\"fallback\":\"x\"}]}");
        rejects("missing status","{\"schemaVersion\":1,\"entries\":[{\"id\":\"slime_fire_lv01_idle\",\"category\":\"slimes\",\"kind\":\"sprite\",\"file\":\"art/a.png\",\"fallback\":\"x\"}]}");
        rejects("bad status",entry(",\"status\":\"DONE\"}"));
        rejects("null status","{\"schemaVersion\":1,\"entries\":[{\"id\":\"slime_fire_lv01_idle\",\"category\":\"slimes\",\"kind\":\"sprite\",\"file\":\"art/a.png\",\"status\":null,\"fallback\":\"x\"}]}");
        rejects("bad id","{\"schemaVersion\":1,\"entries\":[{\"id\":\"Slime\",\"category\":\"slimes\",\"kind\":\"sprite\",\"file\":\"art/a.png\",\"status\":\"PROPOSED\",\"fallback\":\"x\"}]}");
        rejects("bad category",entry("").replace("\"slimes\"","\"monsters\""));
        rejects("bad kind",entry("").replace("\"sprite\"","\"Sprite!\""));
        rejects("empty fallback",entry("").replace("procedural:a",""));
        rejects("traversal dotdot",entry("").replace("art/slimes/a.png","art/../secret.png"));
        rejects("absolute path",entry("").replace("art/slimes/a.png","/art/slimes/a.png"));
        rejects("windows backslash prefix",entry("").replace("art/slimes/a.png","c:/art/slimes/a.png"));
        rejects("double slash",entry("").replace("art/slimes/a.png","art//slimes/a.png"));
        rejects("bad extension",entry("").replace("a.png","a.exe"));
        rejects("uppercase extension",entry("").replace("a.png","a.PNG"));
        rejects("trailing newline injection",entry("").replace("a.png","a.png\\n"));
        rejects("bad size",entry(",\"size\":[256]}"));
        rejects("size too small",entry(",\"size\":[4,4]}"));
        rejects("anchor outside image",entry(",\"anchor\":[300,100]}"));
        rejects("negative anchor",entry(",\"anchor\":[-1,100]}"));
        rejects("zero scale",entry(",\"scale\":0}"));
        rejects("huge scale",entry(",\"scale\":99}"));
        rejects("non-string state",entry(",\"state\":5}"));
        rejects("blank region",entry(",\"region\":\"\"}"));
        // Duplicate IDs (including across different categories) are rejected.
        String one=entry("").replace("{\"schemaVersion\":1,\"entries\":[","").replace("]}","");
        rejects("duplicate id","{\"schemaVersion\":1,\"entries\":["+one+","+one+"]}");
    }

    private enum Category {
        SLIMES("slimes"),FLOWERS("flowers"),ENEMIES("enemies"),HEART("heart"),TERRAIN("terrain"),
        DECORATIONS("decorations"),PROJECTILES("projectiles"),VFX("vfx"),UI("ui"),ICONS("icons"),FONTS("fonts");
        private final String id;
        Category(String id){this.id=id;}
        static Category of(String id){
            for(var c:values())if(c.id.equals(id))return c;
            throw new AssertionError("Unknown category "+id);
        }
    }
}
