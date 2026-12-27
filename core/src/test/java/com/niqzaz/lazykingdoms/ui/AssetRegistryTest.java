package com.niqzaz.lazykingdoms.ui;

import org.junit.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

/**
 * Asset registry: schema, committed registry content and honest present-vs-fallback resolution.
 * LK-ART-01.2 integrated 57 approved manner-B PNGs (status INTEGRATED, never ACCEPTED before the
 * owner's manual check); every other entry is still awaiting export and must stay on fallback.
 */
public class AssetRegistryTest {
    private static final Path REGISTRY=Path.of("../assets/content/asset-registry.json");
    private static final Path ASSETS=Path.of("../assets");
    private static final java.util.function.Predicate<String> ON_DISK=file->Files.exists(ASSETS.resolve(file));

    @Test public void committedRegistryParsesAndCoversAllCategories() throws Exception {
        var registry=AssetRegistry.parse(Files.readString(REGISTRY));
        assertEquals(AssetRegistry.SCHEMA_VERSION,1);
        assertEquals(131,registry.size());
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
                "font_heading_cormorant","font_body_inter",
                // LK-ART-01.2 additions: 8 main IDs + frames, rings, badges, flower states, background.
                "ring_aura_ignite","ring_aura_critical","ring_combined_ignite_critical",
                "badge_ignite","badge_critical","badge_chain","badge_explosion","badge_vampirism","badge_gold_vein","badge_pure_resonance",
                "flower_nature_active_ignite","flower_nature_combined_ignite_critical","terrain_board_quiet_path",
                "slime_fire_lv01_idle_01","slime_fire_lv01_attack_07","projectile_fire_04","vfx_impact_fire_06",
                "synergy_activation_ignite_06","synergy_activation_combined_ignite_critical_06"}){
            assertTrue("missing registry id "+id,registry.find(id).isPresent());
        }
        assertEquals(31,registry.entries().stream().filter(e->e.category().equals("slimes")).count());
        assertEquals(8,registry.entries().stream().filter(e->e.category().equals("flowers")).count());
        // Animation frame groups are complete and in registration order.
        assertEquals(6,frames(registry,"idle_loop6"));assertEquals(7,frames(registry,"attack_once7"));
        assertEquals(4,frames(registry,"projectile_loop4"));assertEquals(6,frames(registry,"impact_once6"));
        assertEquals(6,frames(registry,"activation_ignite_once6"));assertEquals(6,frames(registry,"activation_combined_once6"));
    }
    private static long frames(AssetRegistry registry,String animation){
        return registry.entries().stream().filter(e->animation.equals(e.animation())&&e.status().equals("INTEGRATED")).count();
    }

    /** Every registered file that exists on disk is an approved LK-ART-01.2 PNG with matching dimensions. */
    @Test public void integratedArtworkExistsMatchesPngSizeAndNeverClaimsAcceptance() throws Exception {
        var registry=AssetRegistry.parse(Files.readString(REGISTRY));
        long present=registry.presentCount(ON_DISK);
        assertEquals(57,present);
        for(var entry:registry.entries()){
            Path file=ASSETS.resolve(entry.file());
            assertTrue(entry.file().startsWith("art/"));
            assertFalse(entry.fallback().isBlank());
            assertTrue(entry.scale()>0f);
            if(ON_DISK.test(entry.file())){
                assertEquals("present file must be INTEGRATED: "+entry.id(),"INTEGRATED",entry.status());
                assertTrue("file dimensions must be declared: "+entry.id(),Files.size(file)>100);
                var image=javax.imageio.ImageIO.read(file.toFile());
                assertNotNull("unreadable PNG: "+entry.file(),image);
                assertEquals("width of "+entry.file(),entry.width(),image.getWidth());
                assertEquals("height of "+entry.file(),entry.height(),image.getHeight());
                assertTrue("RGBA expected: "+entry.file(),image.getColorModel().hasAlpha());
                var resolved=registry.resolve(entry.id(),ON_DISK).orElseThrow();
                assertTrue(resolved.present());assertEquals(AssetRegistry.State.PRESENT,resolved.state());
                assertEquals(entry.file(),resolved.source());
            }else{
                assertTrue("missing file must not claim "+entry.status()+": "+entry.id(),
                        Set.of("AWAITING_EXPORT","PLACEHOLDER","PROPOSED").contains(entry.status()));
                var resolved=registry.resolve(entry.id(),ON_DISK).orElseThrow();
                assertFalse(resolved.present());assertEquals(AssetRegistry.State.FALLBACK,resolved.state());
                assertEquals(entry.fallback(),resolved.source());
            }
        }
        // The 8 principal approved IDs (slimes I/II/III, nature flower, ordinary enemy, heart, fire icon, fire projectile/impact).
        for(String id:new String[]{"slime_fire_lv01_idle","slime_fire_lv02_idle","slime_fire_lv03_idle",
                "flower_nature_idle","enemy_ordinary_idle","heart_kingdom_idle","icon_element_fire",
                "projectile_fire","vfx_impact_fire"}){
            var entry=registry.find(id).orElseThrow();
            assertEquals(id,"INTEGRATED",entry.status());
            assertTrue(id+" file must exist",ON_DISK.test(entry.file()));
        }
        // Anchors used by BoardRenderer: standing sprites on the ground pivot [128,218], centred effects on [128,128].
        for(String id:new String[]{"slime_fire_lv01_idle","slime_fire_lv01_idle_01","slime_fire_lv01_attack_01",
                "flower_nature_idle","flower_nature_active_ignite","enemy_ordinary_idle","ring_aura_ignite",
                "ring_combined_ignite_critical","synergy_activation_ignite_01"})
            assertEquals(id,218f,registry.find(id).orElseThrow().anchorY(),0f);
        for(String id:new String[]{"projectile_fire","projectile_fire_01","vfx_impact_fire","vfx_impact_fire_01",
                "badge_ignite","badge_critical","icon_element_fire"})
            assertEquals(id,128f,registry.find(id).orElseThrow().anchorY(),0f);
        assertEquals(820,registry.find("terrain_board_quiet_path").orElseThrow().width());
        assertEquals(410,registry.find("terrain_board_quiet_path").orElseThrow().height());
    }

    /** With no files on disk (or a broken predicate) every lookup resolves to its declared fallback. */
    @Test public void everyLookupFallsBackWhenArtworkIsUnavailable() throws Exception {
        var registry=AssetRegistry.parse(Files.readString(REGISTRY));
        var resolved=registry.resolveAll(file->false);
        assertEquals(registry.size(),resolved.size());
        assertEquals(0,registry.presentCount(file->false));
        for(var r:resolved){
            assertEquals(AssetRegistry.State.FALLBACK,r.state());
            assertEquals(r.entry().fallback(),r.source());
        }
        var fire=registry.resolve("slime_fire_lv01_idle",file->false).orElseThrow();
        assertEquals("procedural:slime:fire:lv01",fire.source());
        var ring=registry.resolve("ring_aura_ignite",file->false).orElseThrow();
        assertEquals("procedural:synergy:ring:ignite:outer",ring.source());
        assertTrue(registry.resolve("unknown_asset",file->true).isEmpty());
        // A missing file for an INTEGRATED entry still degrades to FALLBACK (status is not proof).
        var absent=registry.resolve("slime_fire_lv01_idle",file->false).orElseThrow();
        assertFalse(absent.present());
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
