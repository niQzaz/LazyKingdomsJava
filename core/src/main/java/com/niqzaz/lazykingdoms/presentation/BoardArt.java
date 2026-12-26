package com.niqzaz.lazykingdoms.presentation;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.niqzaz.lazykingdoms.ui.AssetRegistry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Lazy, owner-disposable store of the approved board artwork (LK-ART-01.2).
 *
 * <p>Every lookup goes through the {@link AssetRegistry}: an unknown id, a missing file or an
 * unreadable PNG resolves to {@code null} and the renderer keeps its procedural fallback, so art
 * can never crash or block the battle. An animation is all-or-nothing: if any registered frame is
 * missing, {@link #animation(String)} returns an empty array. Textures use linear filtering and
 * clamped edges (the approved frames have fully transparent borders, so no padding/extrusion is
 * needed and no mipmaps are generated: the sprites are drawn at 0.55–1.5× their authoring size).</p>
 */
public final class BoardArt implements Disposable {
    private static final TextureRegion[] NO_FRAMES = new TextureRegion[0];

    private final AssetRegistry registry;
    private final Predicate<String> exists;
    private final Map<String, TextureRegion> sprites = new HashMap<>();
    private final Map<String, TextureRegion[]> animations = new HashMap<>();
    private final Set<String> missing = new HashSet<>();
    private final Array<Texture> textures = new Array<>();

    public BoardArt(AssetRegistry registry) { this(registry, BoardArt::internalExists); }

    public BoardArt(AssetRegistry registry, Predicate<String> exists) {
        this.registry = registry == null ? AssetRegistry.empty() : registry;
        this.exists = exists == null ? path -> false : exists;
    }

    private static boolean internalExists(String path) {
        try { return Gdx.files.internal(path).exists(); } catch (RuntimeException ignored) { return false; }
    }

    /** Region of a registry sprite, or {@code null} when absent/broken (result is cached). */
    public TextureRegion sprite(String id) {
        if (id == null) return null;
        TextureRegion cached = sprites.get(id);
        if (cached != null) return cached;
        if (missing.contains(id)) return null;
        var entry = registry.find(id);
        if (entry.isEmpty()) { missing.add(id); return null; }
        var resolved = registry.resolve(id, exists).orElse(null);
        if (resolved == null || !resolved.present()) { missing.add(id); return null; }
        Texture texture = null;
        try {
            texture = new Texture(Gdx.files.internal(resolved.source()));
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            TextureRegion region = new TextureRegion(texture);
            textures.add(texture);
            sprites.put(id, region);
            return region;
        } catch (RuntimeException unreadable) {
            if (texture != null) texture.dispose();
            missing.add(id);
            return null;
        }
    }

    public boolean has(String id) { return sprite(id) != null; }

    /**
     * Frames of every registry entry carrying {@code animation} (sorted by id, i.e. frame order).
     * Returns an empty array unless the animation is declared and every frame loads.
     */
    public TextureRegion[] animation(String animation) {
        if (animation == null || animation.isBlank()) return NO_FRAMES;
        TextureRegion[] cached = animations.get(animation);
        if (cached != null) return cached;
        List<AssetRegistry.Entry> frames = new ArrayList<>();
        for (var entry : registry.entries()) if (animation.equals(entry.animation())) frames.add(entry);
        TextureRegion[] result = NO_FRAMES;
        if (!frames.isEmpty()) {
            frames.sort(Comparator.comparing(AssetRegistry.Entry::id));
            TextureRegion[] loaded = new TextureRegion[frames.size()];
            boolean complete = true;
            for (int i = 0; i < frames.size(); i++) {
                loaded[i] = sprite(frames.get(i).id());
                if (loaded[i] == null) { complete = false; break; }
            }
            if (complete) result = loaded;
        }
        animations.put(animation, result);
        return result;
    }

    public int loadedSpriteCount() { return sprites.size(); }
    public int loadedAnimationCount() { int n = 0; for (var frames : animations.values()) if (frames.length > 0) n++; return n; }
    public int loadedTextureCount() { return textures.size; }

    @Override public void dispose() {
        for (Texture texture : textures) texture.dispose();
        textures.clear();
        sprites.clear();
        animations.clear();
        missing.clear();
    }
}
