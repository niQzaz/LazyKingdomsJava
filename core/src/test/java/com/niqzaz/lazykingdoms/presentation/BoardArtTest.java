package com.niqzaz.lazykingdoms.presentation;

import com.niqzaz.lazykingdoms.ui.AssetRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * BoardArt never invents artwork: unknown IDs and missing/broken files degrade to null/empty so the
 * renderer keeps its procedural fallback. GL textures cannot be created in a plain JVM test, so the
 * "file exists but cannot be loaded" case also proves the try/catch fallback path.
 */
public class BoardArtTest {
    private static final String TWO_FRAMES = """
            {"schemaVersion":1,"entries":[
              {"id":"frame_a","category":"vfx","kind":"animation_frame","file":"art/anim/a_01.png","status":"INTEGRATED","fallback":"procedural:a","animation":"anim_once2"},
              {"id":"frame_b","category":"vfx","kind":"animation_frame","file":"art/anim/a_02.png","status":"INTEGRATED","fallback":"procedural:a","animation":"anim_once2"},
              {"id":"other","category":"slimes","kind":"sprite","file":"art/slimes/o.png","status":"INTEGRATED","fallback":"procedural:o"}
            ]}""";

    @Test public void emptyRegistryAndUnknownIdsNeverThrow() {
        var art = new BoardArt(AssetRegistry.empty(), path -> true);
        assertNull(art.sprite("anything"));
        assertNull(art.sprite(null));
        assertFalse(art.has("anything"));
        assertEquals(0, art.animation("anim_once2").length);
        assertEquals(0, art.animation(null).length);
        assertEquals(0, art.loadedSpriteCount());
        assertEquals(0, art.loadedAnimationCount());
        assertEquals(0, art.loadedTextureCount());
        art.dispose();
    }

    @Test public void missingAnimationFrameMakesTheWholeAnimationUnavailable() {
        var registry = AssetRegistry.parse(TWO_FRAMES);
        var none = new BoardArt(registry, path -> false);
        assertNull(none.sprite("frame_a"));
        assertEquals(0, none.animation("anim_once2").length);   // all-or-nothing
        // Only frame_b "exists": still incomplete, so the animation must not be played partially.
        var partial = new BoardArt(registry, path -> path.endsWith("a_02.png"));
        assertNull(partial.sprite("frame_a"));
        assertEquals(0, partial.animation("anim_once2").length);
        // Repeated lookup is cached as missing.
        assertNull(partial.sprite("frame_a"));
        assertEquals(0, partial.loadedSpriteCount());
        partial.dispose();
    }

    @Test public void unreadableFileDegradesToFallbackInsteadOfCrashing() {
        var registry = AssetRegistry.parse(TWO_FRAMES);
        // Both files claim to exist, but there is no GL context to create a Texture: load must fail soft.
        var broken = new BoardArt(registry, path -> true);
        assertNull(broken.sprite("other"));
        assertEquals(0, broken.animation("anim_once2").length);
        assertEquals(0, broken.loadedAnimationCount());
        assertEquals(0, broken.loadedTextureCount());
        assertTrue(broken.animation("unknown").length == 0);
        broken.dispose();
    }
}
