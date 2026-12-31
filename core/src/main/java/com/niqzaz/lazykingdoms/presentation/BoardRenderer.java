package com.niqzaz.lazykingdoms.presentation;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.PlacementSelection;
import com.niqzaz.lazykingdoms.battle.PreparationBoard;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.EnemyType;
import com.niqzaz.lazykingdoms.ui.AssetRegistry;
import com.niqzaz.lazykingdoms.ui.DesignTokens;
import com.niqzaz.lazykingdoms.ui.Motion;
import com.niqzaz.lazykingdoms.ui.StoryAtlas;
import com.niqzaz.lazykingdoms.world.BoardCoordinates;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static com.niqzaz.lazykingdoms.battle.PreparationBoard.Outcome.OK;

/**
 * Board renderer for the battle screen (LK-ART-01.2).
 *
 * <p>The default path draws the owner-approved manner-B artwork through {@link BoardArt}
 * (SpriteBatch) and falls back to the original procedural Storybook garden shapes (ShapeRenderer)
 * for every sprite that is missing or broken. Layers are strictly ordered: background, cells/road,
 * synergy indicators under units, flowers and slimes, enemies, projectiles, hit effects, badges and
 * combat indicators, then the Stage HUD above. Synergy visuals follow LK-ART-01.1: normal units
 * carry no ring or badge, an active link draws one ground ring, one compact badge and a 360 ms
 * one-shot activation flash, a combined pair draws two rings and two badges. Forecast-only previews
 * never start a flash because {@link SynergyVisualTracker} consumes only the resolved board links.</p>
 *
 * <p>All animation timing is derived from the authoritative snapshot ticks (projectile age, pulse
 * and hit ticks) or from visual time supplied by the screen (frozen on pause/overlay), never from
 * the frame rate. The legacy diagnostic renderer ({@code artEnabled=false}, used by
 * {@code -Dlk.legacyRender=true}) keeps the pre-LK-ART-01.2 procedural look, including link lines,
 * for side-by-side comparison.</p>
 */
public final class BoardRenderer implements Disposable {
    // ---- Geometry shared with the art preview (art/tools/review_preview.py, 256 px canvases) ----
    public static final float SPRITE_SIZE = 1.25f;            // standing sprite canvas in cells (128 px @ 102.5 px cell)
    public static final float GROUND_OFFSET = 0.16f;          // ground pivot (128, 218) sits 0.16 cell below the cell centre
    public static final float PIVOT_X = 128f / 256f;
    public static final float PIVOT_Y = (256f - 218f) / 256f; // libGDX y-up: 38 / 256 of the canvas height
    public static final float RING_OUTER_RX = 102f / 256f * SPRITE_SIZE, RING_OUTER_RY = 27f / 256f * SPRITE_SIZE;
    public static final float RING_INNER_RX = 66f / 256f * SPRITE_SIZE, RING_INNER_RY = 17f / 256f * SPRITE_SIZE;
    public static final float HEART_SIZE = 0.82f, HEART_DY = -0.06f;
    public static final float PROJECTILE_SIZE = 0.45f, IMPACT_SIZE = 1.15f, BURN_ICON_SIZE = 0.19f;
    public static final float BAR_CENTER = 0.52f, BAR_WIDTH = 0.43f, BAR_HEIGHT = 0.105f;
    private static final List<Cell> QUIET_ROUTE = List.of(new Cell(0, 1), new Cell(1, 1), new Cell(2, 1), new Cell(3, 1),
            new Cell(3, 2), new Cell(4, 2), new Cell(5, 2), new Cell(6, 2), new Cell(7, 2));

    private final ShapeRenderer shapes = new ShapeRenderer();
    private final AssetRegistry registry;
    private final StoryAtlas story;
    private List<Integer> upcoming=List.of();
    private double auraStrength=1;
    public void entries(List<Integer> counts){upcoming=List.copyOf(counts);}
    public void auraStrength(double factor){auraStrength=factor;}
    private Cell suggested;
    public void suggest(Cell cell){suggested=cell;}
    private final BoardArt art;
    private final SpriteBatch batch;
    private final BitmapFont font;
    private final Color savedFontColor = new Color();
    private final boolean legacy;
    private final SynergyVisualTracker tracker = new SynergyVisualTracker();
    private final Map<Long, Float> attackStart = new HashMap<>();
    private final Set<Long> knownProjectiles = new HashSet<>();
    private PreparationBoard trackedBoard;
    private int lastWave = -1, lastTick = -1;
    private float visualTime;
    private float mergeStart;
    private Cell mergeCell;
    public void merged(Cell cell){
        mergeCell=Motion.reduced()?null:cell;
        mergeStart=visualTime;
    }
    // ---- Per-frame diagnostics (read by the desktop art smoke, never by game rules) ----
    private int lastSpriteDraws, lastBatchPasses, lastShapePasses, lastArtTextures;
    private long lastRenderMicros, maxRenderMicros, totalRenderNanos, renderedFrames;

    private static final Color GRASS = DesignTokens.GRASS, GRASS_ALT = DesignTokens.GRASS_ALT,
            EDGE = DesignTokens.GRASS_EDGE, PATH = DesignTokens.PATH, PATH_EDGE = DesignTokens.PATH_EDGE,
            AVAILABLE = DesignTokens.AVAILABLE, SELECT = DesignTokens.SELECTED, INVALID = DesignTokens.INVALID,
            FIRE = DesignTokens.FIRE, FIRE_LIGHT = DesignTokens.FIRE_LIGHT,
            FLOWER = DesignTokens.FLOWER, STEM = DesignTokens.STEM, CORE = DesignTokens.CORE,
            INK = DesignTokens.INK, CREAM = DesignTokens.PARCHMENT, NATURE = DesignTokens.NATURE,
            ELECTRIC = DesignTokens.ELECTRIC, DARK = DesignTokens.DARK, GOLD = DesignTokens.GOLD;
    public static final Color FLASH_INVALID = INVALID, FLASH_VALID = NATURE;

    /** Procedural-only renderer kept for tests and for a registry that failed to load. */
    private boolean forest,crystal;
    private int season;
    private static final Color[][] SEASONS={
        {},{Color.valueOf("AE683C"),Color.valueOf("C48148")},
        {Color.valueOf("514871"),Color.valueOf("635788")},
        {Color.valueOf("286678"),Color.valueOf("388490")}
    };
    public void season(int ordinal){season=ordinal;}
    private static final Color RUST=new Color(.83f,.26f,.16f,1);
    private static final Color MOSS=new Color(.31f,.57f,.42f,1),FERN=new Color(.37f,.64f,.48f,1);
    public void forest(boolean enabled){forest=enabled;}
    private static final Color CRYSTAL_LO=Color.valueOf("465E77"),CRYSTAL_HI=Color.valueOf("59758D");
    public void crystal(boolean enabled){crystal=enabled;}
    private Color grass(int row,int col){
        boolean even=(row+col)%2==0;
        if(season!=0)return SEASONS[season][even?0:1];
        return crystal?(even?CRYSTAL_LO:CRYSTAL_HI):forest?(even?MOSS:FERN):(even?GRASS:GRASS_ALT);
    }
    public BoardRenderer() { this(AssetRegistry.empty(), false, null); }

    /**
     * @param registry   parsed asset registry (may be empty: every lookup then falls back)
     * @param artEnabled false selects the legacy procedural renderer (diagnostic comparison only)
     * @param font       shared font for floating damage numbers; {@code null} disables the numbers
     */
    public BoardRenderer(AssetRegistry registry, boolean artEnabled, BitmapFont font) {
        this(registry,artEnabled,font,null);
    }
    public BoardRenderer(AssetRegistry registry, boolean artEnabled, BitmapFont font,StoryAtlas story) {
        this.story=artEnabled?story:null;
        this.registry = registry == null ? AssetRegistry.empty() : registry;
        this.font = font;
        this.legacy = !artEnabled || this.registry.size() == 0;
        if (legacy) {
            this.art = null;
            this.batch = null;
        } else {
            this.art = new BoardArt(this.registry);
            this.batch = new SpriteBatch();
        }
    }

    // ---- Diagnostics -------------------------------------------------------------------------
    public boolean legacy() { return legacy; }
    public int lastSpriteDraws() { return lastSpriteDraws; }
    public int lastBatchPasses() { return lastBatchPasses; }
    public int lastShapePasses() { return lastShapePasses; }
    public int artTextures() { return art == null ? 0 : art.loadedTextureCount(); }
    public int artSprites() { return art == null ? 0 : art.loadedSpriteCount(); }
    public int artAnimations() { return art == null ? 0 : art.loadedAnimationCount(); }
    public long lastRenderMicros() { return lastRenderMicros; }
    public long maxRenderMicros() { return maxRenderMicros; }
    public double averageRenderMicros() { return renderedFrames == 0 ? 0 : totalRenderNanos / 1000.0 / renderedFrames; }
    public void resetMetrics() {
        lastRenderMicros = 0; maxRenderMicros = 0; totalRenderNanos = 0; renderedFrames = 0;
        lastSpriteDraws = lastBatchPasses = lastShapePasses = 0;
    }
    /** Activation flash state currently tracked for a unit (0..5 while playing, -1 otherwise). */
    int flashFrame(long unitId) { return tracker.flashFrame(unitId); }
    /** Diagnostics for the desktop art smoke: frames of the 360 ms one-shot still playing (0..5) or -1. */
    public int activationFlashFrame(long unitId) { return tracker.flashFrame(unitId); }
    /** Diagnostics: {@code NONE}, {@code IGNITE} or {@code COMBINED_IGNITE_CRITICAL} currently tracked. */
    public String activationFlashKind(long unitId) { return tracker.flash(unitId).name(); }
    /** Diagnostics: number of units whose activation one-shot is still playing. */
    public int activeActivationFlashes() { return tracker.activeFlashes(); }
    /** Diagnostics: attack one-shot frame shown for a firing slime right now, or -1 when idle. */
    public int attackFrameOf(long unitId) {
        if (legacy || art == null) return -1;
        Float start = attackStart.get(unitId);
        if (start == null) return -1;
        int n = frames("attack_once7").length;
        if (n == 0) return -1;
        float elapsed = visualTime - start;
        return elapsed >= SynergyVisual.attackSeconds(n) || elapsed < 0f ? -1 : SynergyVisual.attackFrame(elapsed, n);
    }
    /** Visual clock in seconds; advances only by the delta passed to {@link #draw}. */
    float visualTime() { return visualTime; }
    /** Forgets per-battle visual state (activation flashes, attack one-shots, projectile ids). */
    public void clearTransientVisuals() {
        tracker.clear(); attackStart.clear(); knownProjectiles.clear();
        trackedBoard = null; lastWave = -1; lastTick = -1; visualTime = 0f;
    }

    // ---- Synergy resolver cache -------------------------------------------------------------
    private Synergies cachedCatalog;
    private PreparationBoard cachedBoard;
    private Synergies.RevisionCache auraCache;
    /** Per-frame reads reuse the resolver cache until the board layout or phase revision changes. */
    private Map<Long, Synergies.ActiveAuras> resolved(Synergies synergies, PreparationBoard board) {
        if (auraCache == null || synergies != cachedCatalog || board != cachedBoard) {
            cachedCatalog = synergies; cachedBoard = board; auraCache = new Synergies.RevisionCache(synergies);
        }
        return auraCache.resolve(board);
    }

    /** The approved background only fits the quiet_path layout (8×4, same route, no blocked cells). */
    public static boolean supportsArtBackground(Grid grid) {
        return grid != null && grid.width() == 8 && grid.height() == 4 && grid.blocked().isEmpty()
                && grid.routeCount()==1 && grid.route().equals(QUIET_ROUTE);
    }

    // ---- Public draw entry points -----------------------------------------------------------
    public void draw(Viewport viewport, PreparationBoard board, PlacementSelection selection,
                     Cell candidate, BattleSimulation.Snapshot battle, Synergies synergies) {
        draw(viewport, board, selection, candidate, battle, synergies, null, false, 0f);
    }
    public void draw(Viewport viewport, PreparationBoard board, PlacementSelection selection,
                     Cell candidate, BattleSimulation.Snapshot battle, Synergies synergies,
                     Cell flashCell, boolean flashValid) {
        draw(viewport, board, selection, candidate, battle, synergies, flashCell, flashValid, 0f);
    }
    /**
     * @param delta seconds of visual time since the previous frame; the screen passes 0 while the
     *              battle is paused, finished, or covered by a confirmation overlay, so idle loops,
     *              attack one-shots and the 360 ms activation flash freeze with the simulation.
     */
    public void draw(Viewport viewport, PreparationBoard board, PlacementSelection selection,
                     Cell candidate, BattleSimulation.Snapshot battle, Synergies synergies,
                     Cell flashCell, boolean flashValid, float delta) {
        long start = System.nanoTime();
        lastSpriteDraws = 0; lastBatchPasses = 0; lastShapePasses = 0;
        if (legacy) drawLegacy(viewport, board, selection, candidate, battle, synergies, flashCell, flashValid);
        else drawArt(viewport, board, selection, candidate, battle, synergies, flashCell, flashValid, delta);
        long elapsed = System.nanoTime() - start;
        lastRenderMicros = elapsed / 1000L;
        if (lastRenderMicros > maxRenderMicros) maxRenderMicros = lastRenderMicros;
        totalRenderNanos += elapsed; renderedFrames++;
        lastArtTextures = art == null ? 0 : art.loadedTextureCount();
    }

    // =========================================================================================
    // LK-ART-01.2 art path
    // =========================================================================================
    private void drawArt(Viewport viewport, PreparationBoard board, PlacementSelection selection,
                         Cell candidate, BattleSimulation.Snapshot battle, Synergies synergies,
                         Cell flashCell, boolean flashValid, float delta) {
        boolean reduced = Motion.reduced();
        float dt = Math.max(0f, Math.min(delta, 0.1f));
        visualTime += dt;
        if (trackedBoard != board) {
            trackedBoard = board; attackStart.clear(); knownProjectiles.clear(); lastWave = -1; lastTick = -1;
        }
        Grid grid = board.grid();
        int rows = grid.height();
        var units = board.snapshot().units();
        var resolved = resolved(synergies, board);
        boolean prep = board.snapshot().phase() == PreparationBoard.Phase.PREP;
        boolean selecting = selection.mode() == PlacementSelection.Mode.SELECTED || selection.movingSelection();
        boolean moving = selection.movingSelection();
        boolean dragging = selection.mode() == PlacementSelection.Mode.DRAGGING;
        long movingId = moving ? selection.unitId() : -1;
        var previewQuote = selecting && candidate != null && !moving ? board.quote(selection.type(), candidate) : null;
        boolean combining = moving && board.fieldMerges() && candidate != null && board.canDrop(movingId, candidate) == OK;
        boolean mergePreview = combining || (previewQuote != null && previewQuote.merge());
        boolean validPreview = selecting && candidate != null && (moving ? board.canDrop(movingId, candidate) == OK : previewQuote.outcome() == OK);
        var previews = validPreview && !combining ? synergies.preview(units, selection.type(), candidate, movingId) : List.<Synergies.Link>of();
        var projected = validPreview && !combining ? synergies.hypothetical(units, selection.type(), candidate, movingId) : null;
        long ghostId = validPreview ? ghostId(units, selection.type(), candidate, movingId) : -1;
        List<Synergies.Link> ghostLinks = validPreview && projected != null && projected.get(ghostId) != null
                ? projected.get(ghostId).links() : List.of();
        boolean ghostRingVisible = validPreview && !mergePreview && !selection.type().flower() && !ghostLinks.isEmpty();
        float ghostX = validPreview ? BoardCoordinates.centerX(candidate) : 0f;
        float ghostY = validPreview ? BoardCoordinates.centerY(candidate, grid) : 0f;
        var movingNow = moving ? board.byId(movingId) : null;
        boolean ghostOnOrigin = movingNow != null && candidate != null && movingNow.cell().equals(candidate);
        boolean ghostVisible = validPreview && !mergePreview && !ghostOnOrigin;
        float ghostAlpha = moving ? 0.78f : 1f;

        tracker.update(resolved, dt);
        updateAttacks(board, battle, reduced);

        viewport.apply();
        shapes.setProjectionMatrix(viewport.getCamera().combined);
        batch.setProjectionMatrix(viewport.getCamera().combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        // ---------------------------------------------------------------- Layer 1: background
        TextureRegion background = sprite("terrain_board_quiet_path");
        boolean artBackground = background != null && supportsArtBackground(grid);
        if (artBackground) {
            batch.begin(); lastBatchPasses++;
            batch.setColor(1f, 1f, 1f, 1f);
            batch.draw(background, 0f, 0f, grid.width(), grid.height());
            lastSpriteDraws++;
            batch.end();
            beginShapes(ShapeRenderer.ShapeType.Filled);
            if (selection.mode() == PlacementSelection.Mode.SELECTED || selection.movingSelection()) {
                for (int row = 0; row < rows; row++) for (int col = 0; col < grid.width(); col++) {
                    Cell cell = new Cell(col, row);
                    boolean allowed = selection.mode() == PlacementSelection.Mode.SELECTED
                            ? board.canPlace(selection.type(), cell) == OK
                            : selection.movingSelection() && board.canDrop(selection.unitId(), cell) == OK;
                    if (!allowed) continue;
                    float y = rows - 1 - row;
                    shapes.setColor(AVAILABLE.r, AVAILABLE.g, AVAILABLE.b, 0.32f);
                    shapes.rect(col + 0.04f, y + 0.04f, 0.92f, 0.92f);
                }
            }
            if (suggested != null && candidate == null) {
                float x=suggested.col()+.5f, y=rows-suggested.row()-.5f;
                shapes.setColor(INK);shapes.circle(x,y,.245f,28);
                shapes.setColor(GOLD);shapes.circle(x,y,.205f,28);
                shapes.setColor(INK);shapes.rect(x-.13f,y-.033f,.26f,.066f);
                shapes.rect(x-.033f,y-.13f,.066f,.26f);
            }
            if (selecting && candidate != null && grid.contains(candidate)) {
                float cy = rows - 1 - candidate.row();
                shapes.setColor(validPreview ? DesignTokens.VALID_TINT : DesignTokens.INVALID_TINT);
                shapes.rect(candidate.col() + 0.05f, cy + 0.05f, 0.90f, 0.90f);
            }
            endShapes();
        } else {
            beginShapes(ShapeRenderer.ShapeType.Filled);
            shapes.setColor(story==null?EDGE:DesignTokens.BACKGROUND); shapes.rect(0, 0, grid.width(), grid.height());
            for (int row = 0; row < rows; row++) for (int col = 0; col < grid.width(); col++) {
                Cell cell = new Cell(col, row);
                float y = rows - 1 - row;
                boolean allowed = selection.mode() == PlacementSelection.Mode.SELECTED
                        ? board.canPlace(selection.type(), cell) == OK
                        : selection.movingSelection() && board.canDrop(selection.unitId(), cell) == OK;
                shapes.setColor(allowed ? AVAILABLE : grass(row,col));
                if(story==null)shapes.rect(col + 0.025f, y + 0.025f, 0.95f, 0.95f);
                else gardenTile(col,y);
                if (story==null && grid.blocked().contains(cell)) { shapes.setColor(INK); shapes.rect(col + .21f, y + .21f, .58f, .58f); }
            }
            if(story!=null){
                endShapes();
                batch.begin();lastBatchPasses++;
                batch.setColor(1,1,1,forest||crystal||season!=0?.18f:.39f);
                batch.draw(story.turf,0,0,grid.width(),grid.height());
                for(Cell rock:grid.blocked())drawCentered(story.rocks(),rock.col()+.5f,rows-rock.row()-.5f,.92f,1);
                batch.setColor(Color.WHITE);
                batch.end();
                beginShapes(ShapeRenderer.ShapeType.Filled);
            }
            if (suggested != null && candidate == null) {
                float x=suggested.col()+.5f, y=rows-suggested.row()-.5f;
                shapes.setColor(INK);shapes.circle(x,y,.245f,28);
                shapes.setColor(GOLD);shapes.circle(x,y,.205f,28);
                shapes.setColor(INK);shapes.rect(x-.13f,y-.033f,.26f,.066f);
                shapes.rect(x-.033f,y-.13f,.066f,.26f);
            }
            if (selecting && candidate != null && grid.contains(candidate)) {
                float cy = rows - 1 - candidate.row();
                shapes.setColor(validPreview ? DesignTokens.VALID_TINT : DesignTokens.INVALID_TINT);
                shapes.rect(candidate.col() + 0.05f, cy + 0.05f, 0.90f, 0.90f);
            }
            road(grid, PATH_EDGE, .82f);
            road(grid, CREAM, .74f);
            road(grid, PATH, .69f);
            if(story!=null){
                for(Cell c:grid.roadCells()){
                    float cx=c.col()+.5f,cy=rows-c.row()-.5f;
                    float side=(c.col()+c.row())%2==0?1:-1;
                    shapes.setColor(.57f,.36f,.18f,.34f);
                    shapes.ellipse(cx-.25f,cy+.18f*side,.10f,.048f,8);
                    shapes.ellipse(cx+.18f,cy-.21f*side,.064f,.042f,8);
                    shapes.setColor(1f,.91f,.65f,.7f);
                    shapes.ellipse(cx-.25f,cy+.18f*side+.016f,.085f,.038f,8);
                }
            }
            drawRoadArrows(grid);
            endShapes();
        }
        // Kingdom heart in the finish cell.
        Cell finish = grid.goal();
        float fx = BoardCoordinates.centerX(finish), fy = BoardCoordinates.centerY(finish, grid);
        TextureRegion heart = sprite("heart_kingdom_idle");
        if (heart != null) {
            batch.begin(); lastBatchPasses++;
            drawCentered(heart, fx, fy + HEART_DY, HEART_SIZE, 1f);
            batch.end();
        } else {
            beginShapes(ShapeRenderer.ShapeType.Filled);
            shapes.setColor(INK); shapes.circle(fx, fy, .35f, 28);
            shapes.setColor(CORE);
            shapes.circle(fx - .1f, fy + .08f, .16f, 20);
            shapes.circle(fx + .1f, fy + .08f, .16f, 20);
            shapes.triangle(fx - .25f, fy + .08f, fx + .25f, fy + .08f, fx, fy - .24f);
            endShapes();
        }

        if(prep)drawEntryMarkers(grid);

        // ------------------------------------------- Layer 2: synergy indicators under units
        beginShapes(ShapeRenderer.ShapeType.Filled);
        if (prep) drawFlowerFootprints(grid, units);
        for (var unit : units) {
            if (unit.type().flower() || unit.id() == movingId) continue;
            var auras = resolved.get(unit.id());
            if (auras == null || auras.links().isEmpty()) continue;
            var links = auras.links();
            String ringId = SynergyVisual.ringSpriteId(links);
            if (ringId != null && sprite(ringId) != null) continue; // approved ring sprite, drawn in the batch pass
            drawProceduralRings(BoardCoordinates.centerX(unit.cell()), BoardCoordinates.centerY(unit.cell(), grid) - GROUND_OFFSET, links);
        }
        if (ghostRingVisible) {
            String ringId = SynergyVisual.ringSpriteId(ghostLinks);
            if (ringId == null || sprite(ringId) == null) drawProceduralRings(ghostX, ghostY - GROUND_OFFSET, ghostLinks);
        }
        endShapes();
        batch.begin(); lastBatchPasses++;
        for (var unit : units) {
            if (unit.type().flower() || unit.id() == movingId) continue;
            var auras = resolved.get(unit.id());
            if (auras == null || auras.links().isEmpty()) continue;
            String ringId = SynergyVisual.ringSpriteId(auras.links());
            TextureRegion ring = ringId == null ? null : sprite(ringId);
            if (ring != null) drawGrounded(ring, BoardCoordinates.centerX(unit.cell()), BoardCoordinates.centerY(unit.cell(), grid) - GROUND_OFFSET, SPRITE_SIZE, 1f, 1f);
        }
        if (ghostRingVisible) {
            String ringId = SynergyVisual.ringSpriteId(ghostLinks);
            TextureRegion ring = ringId == null ? null : sprite(ringId);
            if (ring != null) drawGrounded(ring, ghostX, ghostY - GROUND_OFFSET, SPRITE_SIZE, ghostAlpha, 1f);
        }
        if (!reduced) {
            for (var unit : units) {
                if (unit.type().flower() || unit.id() == movingId) continue;
                int frame = tracker.flashFrame(unit.id());
                if (frame < 0) continue;
                String animation = tracker.flash(unit.id()) == SynergyVisualTracker.Flash.IGNITE
                        ? "activation_ignite_once6" : "activation_combined_once6";
                TextureRegion[] flash = frames(animation);
                if (flash.length == 0) continue; // no approved activation art: permanent ring/badge remain
                drawGrounded(flash[Math.min(frame, flash.length - 1)], BoardCoordinates.centerX(unit.cell()),
                        BoardCoordinates.centerY(unit.cell(), grid) - GROUND_OFFSET, SPRITE_SIZE, 1f, 1f);
            }
        }
        batch.end();

        // ------------------------------------------------------- Layer 3: flowers and slimes
        boolean liftedAny = false;
        beginShapes(ShapeRenderer.ShapeType.Filled);
        for (var unit : units) {
            float x = BoardCoordinates.centerX(unit.cell()), y = BoardCoordinates.centerY(unit.cell(), grid);
            boolean focused = selection.unitId() == unit.id() && (selection.mode() == PlacementSelection.Mode.INSPECT || selection.movingSelection());
            boolean lifted = unit.id() == movingId;
            if (lifted) {
                liftedAny = true;
                shapes.setColor(DesignTokens.SHADOW); shapes.circle(x, y - .12f, .34f, 26);
                shapes.setColor(dragging ? DesignTokens.CARD_SELECTED : SELECT); shapes.circle(x, y + .06f, .385f, 30);
                continue;
            }
            int shownLevel = mergePreview && unit.cell().equals(candidate) ? unit.battleLevel() + 1 : unit.battleLevel();
            TextureRegion region = unitRegion(unit, shownLevel, resolved, reduced);
            if(story!=null){
                shapes.setColor(DesignTokens.SHADOW);
                shapes.ellipse(x-.29f,y-.37f,.58f,.135f,20);
            }
            if (region == null) {
                shapes.setColor(focused ? SELECT : INK); shapes.circle(x, y, .37f, 30);
                drawUnitBody(x, y, unit.type(), shownLevel, 1f, 1f);
            } else if (focused) {
                shapes.setColor(SELECT); shapes.circle(x, y, .40f, 30);
            }
        }
        if (ghostVisible) {
            if (moving) { shapes.setColor(DesignTokens.SHADOW); shapes.circle(ghostX, ghostY - .12f, .33f, 24); }
            shapes.setColor(previews.isEmpty() ? INK : effectColor(previews.get(0).rule().effect())); shapes.circle(ghostX, ghostY, .40f, 30);
            int ghostLevel = moving && board.byId(movingId) != null ? board.byId(movingId).battleLevel() : 1;
            if (ghostRegion(selection.type(), ghostLevel, reduced) == null) {
                drawUnitBody(ghostX, ghostY, selection.type(), ghostLevel, ghostAlpha, 1f);
            }
        }
        endShapes();
        batch.begin(); lastBatchPasses++;
        for (var unit : units) {
            if (unit.id() == movingId) continue;
            float x = BoardCoordinates.centerX(unit.cell()), y = BoardCoordinates.centerY(unit.cell(), grid);
            int shownLevel = mergePreview && unit.cell().equals(candidate) ? unit.battleLevel() + 1 : unit.battleLevel();
            TextureRegion region = unitRegion(unit, shownLevel, resolved, reduced);
            if (story != null && !unit.type().flower()) {
                // Anchor the new silhouette at its base during breathing and recoil.
                int frame = reduced ? -1 : attackFrameOf(unit.id());
                float pulse = reduced ? 0f : frame < 0 ? .018f * (float)Math.sin(visualTime * 4f + unit.id()*1.7f)
                        : .085f * (float)Math.sin((frame - 2) * Math.PI / 4);
                float size = .75f + .065f * (shownLevel - 1);
                float width = size * (1f - pulse);
                batch.setColor(1f, 1f, 1f, 1f);
                batch.draw(region, x - width / 2f, y - size / 2f, width, size * (1f + pulse));
                lastSpriteDraws++;
            } else if (region != null) drawGrounded(region, x, y - GROUND_OFFSET, SPRITE_SIZE, 1f, 1f);
        }
        if (liftedAny) {
            var liftedUnit = board.byId(movingId);
            if (liftedUnit != null) {
                float x = BoardCoordinates.centerX(liftedUnit.cell()), y = BoardCoordinates.centerY(liftedUnit.cell(), grid);
                TextureRegion region = unitRegion(liftedUnit, liftedUnit.battleLevel(), resolved, reduced);
                if (region != null) drawGrounded(region, x, y + .07f - GROUND_OFFSET, SPRITE_SIZE, 1f, 1.06f);
            }
        }
        if (ghostVisible) {
            int ghostLevel = moving && board.byId(movingId) != null ? board.byId(movingId).battleLevel() : 1;
            TextureRegion region = ghostRegion(selection.type(), ghostLevel, reduced);
            if (region != null) drawGrounded(region, ghostX, ghostY - GROUND_OFFSET, SPRITE_SIZE, ghostAlpha, 1f);
        }
        batch.end();

        // --------------------------------------------------------------- Layer 4: enemies
        TextureRegion enemyArt = sprite("enemy_ordinary_idle");
        beginShapes(ShapeRenderer.ShapeType.Filled);
        for (var e : battle.enemies()) {
            Grid.RoutePoint point = grid.positionAt(e.routeIndex(),e.distance());
            if(story!=null){
                float x=(float)point.col(), y=rows-(float)point.row();
                shapes.setColor(DesignTokens.SHADOW);
                shapes.ellipse(x-.27f,y-.27f,.54f,.16f,18);
                if(e.boss()!=null&&e.boss().shielded()){
                    shapes.setColor(.18f,.58f,.88f,.8f);shapes.circle(x,y,.48f,36);
                    shapes.setColor(.77f,1f,1f,1f);shapes.circle(x,y,.445f,36);
                    shapes.setColor(.18f,.43f,.58f,1f);shapes.circle(x,y,.41f,36);
                }
                continue;
            }
            if (e.type() == EnemyType.ORDINARY && enemyArt != null) continue;
            drawProceduralEnemy(e, (float) point.col(), rows - (float) point.row());
        }
        endShapes();
        if (story!=null || enemyArt != null) {
            batch.begin(); lastBatchPasses++;
            for (var e : battle.enemies()) {
                Grid.RoutePoint point = grid.positionAt(e.routeIndex(),e.distance());
                float x = (float) point.col(), y = rows - (float) point.row();
                if(story!=null){
                    float size=e.boss()!=null?.91f:e.type()==EnemyType.HEAVY||e.type()==EnemyType.ELITE?.72f:.59f;
                    float cadence=e.type()==EnemyType.FAST?15:e.boss()!=null?5:9;
                    float bob=reduced?0f:(e.boss()!=null?.013f:.032f)*(float)Math.sin(visualTime*cadence+e.id()*2);
                    drawCentered(story.enemy(e.type()),x,y+bob,size,1f);
                }else if (e.type() == EnemyType.ORDINARY) drawGrounded(enemyArt, x, y - GROUND_OFFSET, SPRITE_SIZE, 1f, 1f);
            }
            batch.end();
        }

        // ----------------------------------------------------------- Layer 5: projectiles
        TextureRegion[] projectileFrames = frames("projectile_loop4");
        beginShapes(ShapeRenderer.ShapeType.Filled);
        for (var p : battle.projectiles()) {
            if (p.type() == DefenderType.FIRE_SLIME && projectileFrames.length > 0) continue;
            drawProceduralProjectile(p.type(), (float) p.x(), rows - (float) p.y());
        }
        endShapes();
        if (projectileFrames.length > 0) {
            batch.begin(); lastBatchPasses++;
            for (var p : battle.projectiles()) {
                if (p.type() != DefenderType.FIRE_SLIME) continue;
                int age = Math.max(0, BattleSimulation.PROJECTILE_LIFETIME_TICKS - p.ticksLeft());
                int frame = reduced ? 0 : SynergyVisual.projectileFrame(age, projectileFrames.length);
                drawCentered(projectileFrames[frame], (float) p.x(), rows - (float) p.y(), PROJECTILE_SIZE, 1f);
            }
            batch.end();
        }

        // ------------------------------------------------- Layer 6: hit effects and pulses
        TextureRegion[] impactFrames = frames("impact_once6");
        if (impactFrames.length > 0) {
            batch.begin(); lastBatchPasses++;
            for (var h : battle.hits()) {
                if (h.source() != DefenderType.FIRE_SLIME) continue;
                int frame = reduced ? 0 : SynergyVisual.impactFrame(h.ticks(), impactFrames.length);
                drawCentered(impactFrames[frame], (float) h.col(), rows - (float) h.row() - 0.05f, IMPACT_SIZE, 1f);
            }
            for (var p : battle.pulses()) {
                if (p.effect() != Synergies.Effect.IGNITE || pairedWithFireHit(battle, p)) continue;
                int frame = reduced ? 0 : SynergyVisual.impactFrame(p.ticks(), impactFrames.length);
                drawCentered(impactFrames[frame], (float) p.col(), rows - (float) p.row() - 0.05f, IMPACT_SIZE, 1f);
            }
            batch.end();
        }
        beginShapes(ShapeRenderer.ShapeType.Line);
        for (var p : battle.pulses()) {
            if (p.effect() == Synergies.Effect.IGNITE && impactFrames.length > 0) continue; // approved impact art covers it
            float x = (float) p.col(), y = rows - (float) p.row();
            float radius = .23f + (12 - p.ticks()) * .035f;
            shapes.setColor(effectColor(p.effect()));
            shapes.circle(x, y, radius, 24); shapes.circle(x, y, radius + .03f, 24);
        }
        endShapes();

        // ------------------------------------- Layer 7: badges, HP bars and combat numbers
        float badgeSize = SPRITE_SIZE * SynergyVisual.BADGE_TO_SPRITE;
        TextureRegion burnIcon = sprite("icon_element_fire");
        beginShapes(ShapeRenderer.ShapeType.Filled);
        // Level pips under the base of every slime (art and procedural alike) and of a ghost slime.
        for (var unit : units) {
            if (unit.type().flower()) continue;
            float x = BoardCoordinates.centerX(unit.cell()), y = BoardCoordinates.centerY(unit.cell(), grid);
            int shownLevel = mergePreview && unit.cell().equals(candidate) ? unit.battleLevel() + 1 : unit.battleLevel();
            if (unit.id() == movingId) { y += .07f; }
            drawLevelPips(x, y, shownLevel, 1f);
        }
        if (ghostVisible && !selection.type().flower()) drawLevelPips(ghostX, ghostY, 1, ghostAlpha);
        // Only a committed merge plays this flourish. Forecast and failed drops stay quiet.
        if(mergeCell!=null){
            float t=(visualTime-mergeStart)/.36f;
            if(reduced||t>=1||!grid.contains(mergeCell))mergeCell=null;
            else{
                float cx=BoardCoordinates.centerX(mergeCell),cy=BoardCoordinates.centerY(mergeCell,grid);
                float radius=.28f+.31f*t, size=.091f*(1-t*t);
                shapes.setColor(1,.91f,.52f,1-t*t);
                for(int i=0;i<8;i++){
                    double a=i*Math.PI/4+.4*t;
                    float x=cx+radius*(float)Math.cos(a),y=cy+radius*(float)Math.sin(a)+.11f*t;
                    shapes.triangle(x-size*.46f,y,x+size*.46f,y,x,y+size);
                    shapes.triangle(x-size*.46f,y,x+size*.46f,y,x,y-size);
                }
            }
        }
        // Static warning for the last two cells, also readable with motion disabled.
        for(var enemy:battle.enemies()){
            if(grid.routeLength(enemy.routeIndex())-enemy.distance()<=2){
                shapes.setColor(INK);shapes.circle(fx+.29f,fy+.26f,.19f,20);
                shapes.setColor(GOLD);shapes.circle(fx+.29f,fy+.26f,.16f,20);
                shapes.setColor(INK);shapes.rect(fx+.267f,fy+.25f,.046f,.12f);
                shapes.circle(fx+.29f,fy+.185f,.028f,10);
                break;
            }
        }
        if (!reduced && story!=null){
            for(var h:battle.hits()){
                if(h.source()==DefenderType.FIRE_SLIME || h.ticks()<5)continue;
                float age=(12-h.ticks())/8f;
                float size=.045f*(1-age);
                for(int i=0;i<5;i++){
                    double angle=i*1.256637+h.id();
                    float x=(float)h.col()+(.14f+.26f*age)*(float)Math.cos(angle);
                    float y=rows-(float)h.row()+(.14f+.26f*age)*(float)Math.sin(angle);
                    shapes.setColor(element(h.source()));shapes.circle(x,y,size,6);
                    shapes.setColor(CREAM);shapes.circle(x,y,size*.55f,5);
                }
            }
        }
        // HP bars and burning markers for every enemy.
        for (var e : battle.enemies()) {
            Grid.RoutePoint point = grid.positionAt(e.routeIndex(),e.distance());
            float x = (float) point.col(), y = rows - (float) point.row();
            float frac = e.maxHp() <= 0 ? 0 : (float) Math.max(0, Math.min(1, e.hp() / e.maxHp()));
            drawStatuses(e,x,y);
            if(e.boss()!=null){drawBossBars(e,x,y);continue;}
            shapes.setColor(INK); shapes.rect(x - BAR_WIDTH / 2f, y + BAR_CENTER - BAR_HEIGHT / 2f, BAR_WIDTH, BAR_HEIGHT);
            if (frac > 0.004f) {
                shapes.setColor(CORE); shapes.rect(x - BAR_WIDTH / 2f + .024f, y + BAR_CENTER - .025f, (BAR_WIDTH - .05f) * frac, .05f);
            }
            if (e.burning() && burnIcon == null) { shapes.setColor(FIRE_LIGHT); shapes.circle(x + 0.335f, y + BAR_CENTER, .06f, 14); }
        }
        // Procedural fallback badges (effect colour disc) only when the approved badge file is absent.
        for (var unit : units) {
            if (unit.type().flower() || unit.id() == movingId) continue;
            var auras = resolved.get(unit.id());
            if (auras == null || auras.links().isEmpty()) continue;
            float gx = BoardCoordinates.centerX(unit.cell()), gy = BoardCoordinates.centerY(unit.cell(), grid) - GROUND_OFFSET;
            drawMissingBadges(gx, gy, auras.links(), badgeSize, 1f);
        }
        if (ghostRingVisible) drawMissingBadges(ghostX, ghostY - GROUND_OFFSET, ghostLinks, badgeSize, ghostAlpha);
        endShapes();
        batch.begin(); lastBatchPasses++;
        // Compact badges flanking the front of the ground ring; combined pairs show one per link.
        for (var unit : units) {
            if (unit.type().flower() || unit.id() == movingId) continue;
            var auras = resolved.get(unit.id());
            if (auras == null || auras.links().isEmpty()) continue;
            float gx = BoardCoordinates.centerX(unit.cell()), gy = BoardCoordinates.centerY(unit.cell(), grid) - GROUND_OFFSET;
            drawBadges(gx, gy, auras.links(), badgeSize, 1f);
        }
        if (ghostRingVisible) drawBadges(ghostX, ghostY - GROUND_OFFSET, ghostLinks, badgeSize, ghostAlpha);
        if (burnIcon != null) {
            for (var e : battle.enemies()) {
                if (!e.burning()||e.boss()!=null) continue;
                Grid.RoutePoint point = grid.positionAt(e.routeIndex(),e.distance());
                drawCentered(burnIcon, (float) point.col() + 0.335f, rows - (float) point.row() + BAR_CENTER, BURN_ICON_SIZE, 1f);
            }
        }
        drawDamageNumbers(battle, rows);
        batch.end();

        // ------------------------------------------- Placement overlay (range, candidate, flash)
        if (candidate != null && grid.contains(candidate) && selection.mode() != PlacementSelection.Mode.IDLE
                && selection.type() != null) {
            float x=BoardCoordinates.centerX(candidate), y=BoardCoordinates.centerY(candidate,grid);
            var border=!selecting?GOLD:!validPreview?INVALID:mergePreview?GOLD:SELECT;
            beginShapes(ShapeRenderer.ShapeType.Filled);
            // Corners extend beyond the finger and remain visible over pale terrain.
            for(int i=0;i<4;i++){
                float sx=i<2?1:-1, sy=i%2==0?1:-1;
                float px=x+sx*.51f, py=y+sy*.51f;
                shapes.setColor(INK);
                shapes.rect(px-sx*.26f,py-sy*.085f,sx*.26f,sy*.085f);
                shapes.rect(px-sx*.085f,py-sy*.26f,sx*.085f,sy*.26f);
                shapes.setColor(border);
                shapes.rect(px-sx*.24f,py-sy*.062f,sx*.22f,sy*.042f);
                shapes.rect(px-sx*.062f,py-sy*.24f,sx*.042f,sy*.22f);
            }
            endShapes();
            if(validPreview || !selecting){
                var target=board.at(candidate);
                var auras=projected!=null?projected.get(ghostId):target==null?null:resolved.get(target.id());
                double radius=selection.type().radius()*(1+(Synergies.radiusMultiplier(auras)-1)*auraStrength);
                beginShapes(ShapeRenderer.ShapeType.Line);
                shapes.setColor(border);
                range(x,y,selection.type(),(float)radius);
                endShapes();
            }
        }
        if (flashCell != null && grid.contains(flashCell)) {
            beginShapes(ShapeRenderer.ShapeType.Line);
            shapes.setColor(flashValid ? FLASH_VALID : FLASH_INVALID);
            float x = BoardCoordinates.centerX(flashCell), y = BoardCoordinates.centerY(flashCell, grid);
            for (int i = 0; i < 3; i++) shapes.rect(x - .45f - i * .02f, y - .45f - i * .02f, .90f + i * .04f, .90f + i * .04f);
            endShapes();
        }
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    // ---- Art helpers ------------------------------------------------------------------------
    private void beginShapes(ShapeRenderer.ShapeType type) { shapes.begin(type); lastShapePasses++; }
    private void endShapes() { shapes.end(); }
    private TextureRegion sprite(String id) { return art == null ? null : art.sprite(id); }
    private TextureRegion[] frames(String animation) {
        if (art == null || animation == null) return new TextureRegion[0];
        return art.animation(animation);
    }
    private void drawGrounded(TextureRegion region, float groundX, float groundY, float sizeCells, float alpha, float scale) {
        if(story!=null && story.isHero(region)){
            drawCentered(region,groundX,groundY+GROUND_OFFSET,.79f*scale,alpha);
            return;
        }
        float w = sizeCells * scale;
        batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(region, groundX - PIVOT_X * w, groundY - PIVOT_Y * w, w, w);
        lastSpriteDraws++;
    }
    private void drawCentered(TextureRegion region, float cx, float cy, float sizeCells, float alpha) {
        batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(region, cx - sizeCells / 2f, cy - sizeCells / 2f, sizeCells, sizeCells);
        lastSpriteDraws++;
    }

    private TextureRegion unitRegion(PreparationBoard.Unit unit, int shownLevel, Map<Long, Synergies.ActiveAuras> resolved, boolean reduced) {
        if (unit.type().flower()) {
            if (story != null) return story.hero(unit.type());
            if (unit.type() != DefenderType.NATURE_FLOWER) return null;
            boolean combined = false, active = false;
            for (var auras : resolved.values()) {
                if (auras == null) continue;
                var links = auras.links();
                boolean mine = false;
                for (var l : links) if (l.flower().id() == unit.id()) { mine = true; break; }
                if (!mine) continue;
                if (SynergyVisual.stateOf(links) == SynergyVisual.State.COMBINED_IGNITE_CRITICAL) combined = true;
                else if (auras.has(Synergies.Effect.IGNITE)) active = true;
            }
            if (combined) {
                TextureRegion accent = sprite("flower_nature_combined_ignite_critical");
                if (accent != null) return accent;
            }
            if (combined || active) {
                TextureRegion accent = sprite("flower_nature_active_ignite");
                if (accent != null) return accent;
            }
            return sprite("flower_nature_idle");
        }
        return slimeRegion(unit.type(), unit.id(), shownLevel, reduced);
    }

    private TextureRegion ghostRegion(DefenderType type, int level, boolean reduced) {
        if (type == null) return null;
        if (story != null) return story.hero(type);
        if (type.flower()) return type == DefenderType.NATURE_FLOWER ? sprite("flower_nature_idle") : null;
        return slimeRegion(type, -1, level, reduced);
    }

    private TextureRegion slimeRegion(DefenderType type, long unitId, int level, boolean reduced) {
        if (story != null) return story.hero(type);
        if (type != DefenderType.FIRE_SLIME) return null;
        if (level <= 1) {
            TextureRegion[] attack = frames("attack_once7");
            Float start = unitId > 0 ? attackStart.get(unitId) : null;
            if (start != null) {
                if (reduced || attack.length == 0 || visualTime - start >= SynergyVisual.attackSeconds(attack.length)) {
                    attackStart.remove(unitId);
                } else {
                    return attack[Math.min(attack.length - 1, SynergyVisual.attackFrame(visualTime - start, attack.length))];
                }
            }
            TextureRegion[] idle = frames("idle_loop6");
            if (idle.length > 0) return idle[reduced ? 0 : SynergyVisual.idleFrame(visualTime, idle.length)];
            return sprite("slime_fire_lv01_idle");
        }
        return sprite(level == 2 ? "slime_fire_lv02_idle" : "slime_fire_lv03_idle");
    }

    /** Starts the shooter attack one-shot exactly once per new projectile fired by that unit. */
    private void updateAttacks(PreparationBoard board, BattleSimulation.Snapshot battle, boolean reduced) {
        int wave = battle.wave(), tick = battle.tick();
        boolean reset = wave != lastWave || tick < lastTick;
        if (reset) {
            knownProjectiles.clear(); attackStart.clear();
            // At low FPS the first rendered snapshot can already contain the opening volley.
            // Let the normal pass register these shots and start their attack animations.
            lastWave = wave; lastTick = tick;
        }
        if (!reduced && frames("attack_once7").length > 0) {
            for (var p : battle.projectiles()) {
                if (!knownProjectiles.add(p.id())) continue;
                if (p.sourceId() <= 0 || (story==null && p.type()!=DefenderType.FIRE_SLIME)) continue;
                var unit = board.byId(p.sourceId());
                if (unit != null && (story!=null || unit.battleLevel()==1)) {
                    attackStart.put(unit.id(), visualTime);
                }
            }
        } else {
            for (var p : battle.projectiles()) knownProjectiles.add(p.id());
        }
        lastTick = tick;
        attackStart.keySet().removeIf(id -> board.byId(id) == null);
    }

    private static boolean pairedWithFireHit(BattleSimulation.Snapshot battle, BattleSimulation.Pulse pulse) {
        for (var h : battle.hits()) {
            if (h.source() == DefenderType.FIRE_SLIME && h.ticks() == pulse.ticks()
                    && Math.abs(h.col() - pulse.col()) < 0.02 && Math.abs(h.row() - pulse.row()) < 0.02) return true;
        }
        return false;
    }

    private void drawFlowerFootprints(Grid grid, List<PreparationBoard.Unit> units) {
        for (var unit : units) if (unit.type().flower()) {
            shapes.setColor(element(unit.type()));
            for (int row = unit.cell().row() - 1; row <= unit.cell().row() + 1; row++) for (int col = unit.cell().col() - 1; col <= unit.cell().col() + 1; col++) {
                Cell c = new Cell(col, row);
                if (!grid.buildable(c) || c.equals(unit.cell())) continue;
                float y = grid.height() - 1 - row;
                shapes.rect(col + .10f, y + .10f, .10f, .035f); shapes.rect(col + .10f, y + .10f, .035f, .10f);
            }
        }
    }

    /**
     * Temporary procedural ring fallback for effects without approved ring art (chain, explosion,
     * vampirism, gold_vein, pure_resonance and non ignite+critical combined pairs). It follows the
     * approved contour: outer 102×27 px, inner 66×17 px on the 256 px canvas; one ring per link.
     */
    private void drawProceduralRings(float gx, float gyGround, List<Synergies.Link> links) {
        int count = Math.min(2, links.size());
        for (int i = 0; i < count; i++) {
            Color color = effectColor(links.get(i).rule().effect());
            shapes.setColor(color.r, color.g, color.b, 0.92f);
            if (count == 1) {
                ellipseRing(gx, gyGround, RING_OUTER_RX, RING_OUTER_RY, 0.030f);
            } else if (i == 0) {
                ellipseRing(gx, gyGround, RING_OUTER_RX, RING_OUTER_RY, 0.032f);
            } else {
                ellipseRing(gx, gyGround, RING_INNER_RX, RING_INNER_RY, 0.024f);
            }
        }
    }

    private void ellipseRing(float cx, float cy, float rx, float ry, float thickness) {
        int segments = 44;
        float innerX = rx - thickness, innerY = ry - thickness * (ry / rx);
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2 / segments, a1 = (i + 1) * Math.PI * 2 / segments;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float ox0 = cx + rx * c0, oy0 = cy + ry * s0, ox1 = cx + rx * c1, oy1 = cy + ry * s1;
            float ix0 = cx + innerX * c0, iy0 = cy + innerY * s0, ix1 = cx + innerX * c1, iy1 = cy + innerY * s1;
            shapes.triangle(ix0, iy0, ox0, oy0, ox1, oy1);
            shapes.triangle(ix0, iy0, ox1, oy1, ix1, iy1);
        }
    }

    /** Centre of badge {@code index} for {@code count} links (LK-ART-01.1: 58° flanking the front). */
    public static float[] badgeCentre(float gx, float gyGround, int index, int count, float badgeSize) {
        float angle = (float) Math.toRadians(SynergyVisual.BADGE_ANGLE_DEGREES);
        float side = (count == 1 || index == 0) ? 1f : -1f;
        float cx = gx + side * (RING_OUTER_RX * (float) Math.cos(angle) + badgeSize * SynergyVisual.BADGE_GAP);
        float cy = gyGround - (RING_OUTER_RY * (float) Math.sin(angle) + badgeSize * SynergyVisual.BADGE_GAP);
        return new float[]{cx, cy};
    }

    private void drawMissingBadges(float gx, float gyGround, List<Synergies.Link> links, float badgeSize, float alpha) {
        int count = Math.min(2, links.size());
        for (int i = 0; i < count; i++) {
            Synergies.Effect effect = links.get(i).rule().effect();
            if (SynergyVisual.badgeSpriteId(effect) != null && sprite(SynergyVisual.badgeSpriteId(effect)) != null) continue;
            float[] c = badgeCentre(gx, gyGround, i, count, badgeSize);
            Color color = effectColor(effect);
            shapes.setColor(INK.r, INK.g, INK.b, INK.a * alpha); shapes.circle(c[0], c[1], badgeSize * .44f, 18);
            shapes.setColor(color.r, color.g, color.b, color.a * alpha); shapes.circle(c[0], c[1], badgeSize * .32f, 18);
        }
    }

    private void drawBadges(float gx, float gyGround, List<Synergies.Link> links, float badgeSize, float alpha) {
        int count = Math.min(2, links.size());
        for (int i = 0; i < count; i++) {
            String id = SynergyVisual.badgeSpriteId(links.get(i).rule().effect());
            TextureRegion region = id == null ? null : sprite(id);
            if (region == null) continue;
            float[] c = badgeCentre(gx, gyGround, i, count, badgeSize);
            drawCentered(region, c[0], c[1], badgeSize, alpha);
        }
    }

    private void drawLevelPips(float x, float y, int level, float alpha) {
        int count = Math.max(1, Math.min(level, 3));
        float step = .095f, start = x - (count - 1) * step / 2f, py = y - .395f;
        for (int i = 0; i < count; i++) {
            float px = start + i * step;
            shade(INK, alpha); shapes.circle(px, py, .078f, 16);
            shade(GOLD, alpha); shapes.circle(px, py, .050f, 16);
        }
    }

    private void drawDamageNumbers(BattleSimulation.Snapshot battle, int rows) {
        if (font == null || battle.hits().isEmpty()) return;
        // The batch uses cells, while the shared UI font is measured in pixels.
        float oldX = font.getScaleX(), oldY = font.getScaleY();
        float capHeight = font.getCapHeight() / oldY;
        if (capHeight <= 0f) return;
        boolean integerPositions = font.usesIntegerPositions();
        savedFontColor.set(font.getColor());
        try {
            font.setUseIntegerPositions(false);
            for (var h : battle.hits()) {
                if (h.damage() <= 0.5) continue;
                String text = Long.toString(Math.round(h.damage())) + (h.crit() ? "!" : "");
                float alpha = Motion.reduced()?1f:SynergyVisual.damageAlpha(h.ticks());
                float scale = (h.crit() ? 0.32f : 0.25f) / capHeight;
                float x = (float) h.col() + 0.10f, y = rows - (float) h.row() + 0.39f + (Motion.reduced()?0f:SynergyVisual.damageRise(h.ticks()));
                font.getData().setScale(scale);
                font.setColor(INK.r, INK.g, INK.b, alpha);
                font.draw(batch, text, x + 0.02f, y - 0.02f);
                if (h.crit()) font.setColor(1f, 0.78f, 0.30f, alpha); else font.setColor(1f, 0.953f, 0.769f, alpha);
                font.draw(batch, text, x, y);
                lastSpriteDraws++;
            }
        } finally {
            font.getData().setScale(oldX, oldY);
            font.setUseIntegerPositions(integerPositions);
            font.setColor(savedFontColor);
        }
    }

    private void drawProceduralEnemy(BattleSimulation.EnemyView e, float x, float y) {
        if(e.boss()!=null){drawBossEnemy(e,x,y);return;}
        float radius = e.type() == EnemyType.HEAVY ? .27f : .19f;
        shapes.setColor(INK); shapes.circle(x, y, radius + .035f, 20);
        shapes.setColor(switch (e.type()) {
            case ORDINARY -> CREAM; case FAST -> GOLD; case HEAVY -> DesignTokens.MUTED_VIOLET; case SPECIALIST -> DARK; case BOSS,GOLEM,WARDEN -> GOLD; case ELITE -> RUST;
        });
        shapes.circle(x, y, radius, 20);
        shapes.setColor(INK); shapes.circle(x - .065f, y + .035f, .028f, 10); shapes.circle(x + .065f, y + .035f, .028f, 10);
    }

    // Distinct procedural fallback for the root giant; the shield changes silhouette, not just colour.
    private void drawBossEnemy(BattleSimulation.EnemyView e,float x,float y){
        if(e.boss().shielded()){
            shapes.setColor(.16f,.31f,.37f,.92f);shapes.circle(x,y,.455f,32);
            shapes.setColor(.68f,.84f,.90f,.8f);shapes.circle(x,y,.418f,32);
            shapes.setColor(.24f,.44f,.50f,.85f);shapes.circle(x,y,.378f,32);
        }
        shapes.setColor(INK);
        shapes.triangle(x-.30f,y+.08f,x-.43f,y+.32f,x-.12f,y+.21f);
        shapes.triangle(x+.30f,y+.08f,x+.43f,y+.32f,x+.12f,y+.21f);
        shapes.triangle(x-.29f,y-.10f,x-.34f,y-.34f,x-.06f,y-.26f);
        shapes.triangle(x+.29f,y-.10f,x+.34f,y-.34f,x+.06f,y-.26f);
        shapes.circle(x,y,.315f,30);
        boolean thorn=e.type()==EnemyType.GOLEM,warden=e.type()==EnemyType.WARDEN;
        if(thorn){
            shapes.setColor(INK);
            for(int side=-1;side<=1;side+=2){
                shapes.triangle(x+side*.16f,y+.16f,x+side*.36f,y+.43f,x+side*.30f,y+.04f);
                shapes.triangle(x+side*.19f,y-.06f,x+side*.44f,y-.12f,x+side*.23f,y-.21f);
            }
        }
        if(warden)shapes.setColor(.21f,.31f,.48f,1f);else if(thorn)shapes.setColor(.18f,.34f,.28f,1f);else shapes.setColor(.47f,.29f,.19f,1f);
        shapes.circle(x,y,.28f,28);
        if(warden)shapes.setColor(.53f,.73f,.87f,1f);else if(thorn)shapes.setColor(.47f,.62f,.35f,1f);else shapes.setColor(.72f,.49f,.24f,1f);
        shapes.circle(x,y+.045f,.21f,26);
        shapes.setColor(warden?CRYSTAL_HI:NATURE);
        shapes.triangle(x-.05f,y+.19f,x-.27f,y+.36f,x+.06f,y+.31f);
        shapes.triangle(x+.05f,y+.19f,x+.27f,y+.36f,x-.06f,y+.31f);
        shapes.setColor(INK);shapes.circle(x-.10f,y+.065f,.048f,12);shapes.circle(x+.10f,y+.065f,.048f,12);
        shapes.setColor(GOLD);shapes.circle(x-.10f,y+.065f,.025f,10);shapes.circle(x+.10f,y+.065f,.025f,10);
        if(e.boss().shielded()){
            // A solid shield-shaped plate below the eyes.
            shapes.setColor(INK);shapes.rect(x-.107f,y-.14f,.214f,.12f);
            shapes.triangle(x-.107f,y-.14f,x+.107f,y-.14f,x,y-.245f);
            shapes.setColor(CREAM);shapes.rect(x-.077f,y-.135f,.154f,.092f);
            shapes.triangle(x-.077f,y-.135f,x+.077f,y-.135f,x,y-.211f);
        }else{
            // Exposed core: outlined diamond rather than a plate.
            shapes.setColor(INK);shapes.triangle(x-.105f,y-.12f,x,y+.005f,x+.105f,y-.12f);
            shapes.triangle(x-.105f,y-.12f,x,y-.245f,x+.105f,y-.12f);
            shapes.setColor(GOLD);shapes.triangle(x-.077f,y-.12f,x,y-.031f,x+.077f,y-.12f);
            shapes.triangle(x-.077f,y-.12f,x,y-.209f,x+.077f,y-.12f);
        }
    }
    private void drawStatuses(BattleSimulation.EnemyView enemy,float x,float y){
        if(enemy.slowed()){
            shapes.setColor(INK);shapes.circle(x-.29f,y+.20f,.105f,15);
            shapes.setColor(SELECT);shapes.circle(x-.29f,y+.20f,.078f,15);
            shapes.setColor(CREAM);shapes.circle(x-.31f,y+.23f,.025f,10);
        }
        if(enemy.exposed()){
            shapes.setColor(DARK);shapes.circle(x+.29f,y+.20f,.12f,15);
            shapes.setColor(GOLD);shapes.circle(x+.29f,y+.20f,.08f,15);
            shapes.setColor(DARK);shapes.circle(x+.31f,y+.22f,.065f,15);
        }
    }
    private void drawBossBars(BattleSimulation.EnemyView e,float x,float y){
        float hp=(float)(e.hp()/e.maxHp());
        shapes.setColor(INK);shapes.rect(x-.38f,y+.385f,.76f,.105f);
        shapes.setColor(CORE);shapes.rect(x-.355f,y+.410f,.71f*hp,.055f);
        // Separate phase countdown: four segments represent the four seconds.
        shapes.setColor(INK);shapes.rect(x-.34f,y-.49f,.68f,.085f);
        float remaining=e.boss().ticksRemaining()/(float)BattleSimulation.bossPhaseTicks(e.type())*4f;
        shapes.setColor(e.boss().shielded()?CREAM:GOLD);
        for(int i=0;i<4;i++){
            float fraction=Math.max(0,Math.min(1,remaining-i));
            if(fraction>0)shapes.rect(x-.32f+i*.166f,y-.47f,.14f*fraction,.045f);
        }
        if(e.burning()){shapes.setColor(FIRE_LIGHT);shapes.circle(x+.35f,y+.30f,.065f,14);}
    }

    private void drawProceduralProjectile(DefenderType type, float x, float y) {
        shapes.setColor(INK);shapes.circle(x,y,.10f,14);
        shapes.setColor(element(type));shapes.circle(x,y,.082f,14);
        shapes.setColor(CREAM);shapes.circle(x-.018f,y+.02f,.042f,10);
    }

    // =========================================================================================
    // Legacy procedural renderer (pre-LK-ART-01.2 look, diagnostic comparison only)
    // =========================================================================================
    private void drawLegacy(Viewport viewport, PreparationBoard board, PlacementSelection selection,
                            Cell candidate, BattleSimulation.Snapshot battle, Synergies synergies,
                            Cell flashCell, boolean flashValid) {
        Grid grid = board.grid();
        var units = board.snapshot().units();
        var resolved = resolved(synergies, board);
        boolean selecting = selection.mode() == PlacementSelection.Mode.SELECTED || selection.movingSelection();
        boolean moving = selection.movingSelection();
        boolean dragging = selection.mode() == PlacementSelection.Mode.DRAGGING;
        long movingId = moving ? selection.unitId() : -1;
        var previewQuote = selecting && candidate != null && !moving ? board.quote(selection.type(), candidate) : null;
        boolean combining = moving && board.fieldMerges() && candidate != null && board.canDrop(movingId, candidate) == OK;
        boolean mergePreview = combining || (previewQuote != null && previewQuote.merge());
        boolean validPreview = selecting && candidate != null && (moving ? board.canDrop(movingId, candidate) == OK : previewQuote.outcome() == OK);
        var previews = validPreview && !combining ? synergies.preview(units, selection.type(), candidate, movingId) : java.util.List.<Synergies.Link>of();
        var projected = validPreview && !combining ? synergies.hypothetical(units, selection.type(), candidate, movingId) : null;
        var changes = validPreview && !combining ? synergies.changes(units, selection.type(), candidate, movingId) : java.util.List.<Synergies.Change>of();
        var gained = new HashSet<String>(); var lostKeys = new HashSet<String>();
        for (var change : changes) {
            var before = new HashSet<String>(); for (var l : change.before()) before.add(key(l));
            var after = new HashSet<String>(); for (var l : change.after()) after.add(key(l));
            for (var l : change.after()) if (!before.contains(key(l))) gained.add(key(l));
            for (var l : change.before()) if (!after.contains(key(l))) lostKeys.add(key(l));
        }
        viewport.apply();
        shapes.setProjectionMatrix(viewport.getCamera().combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        beginShapes(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(EDGE); shapes.rect(0, 0, grid.width(), grid.height());
        for (int row = 0; row < grid.height(); row++) for (int col = 0; col < grid.width(); col++) {
            Cell cell = new Cell(col, row);
            float y = grid.height() - 1 - row;
            boolean allowed = selection.mode() == PlacementSelection.Mode.SELECTED
                    ? board.canPlace(selection.type(), cell) == OK
                    : selection.movingSelection() && board.canDrop(selection.unitId(), cell) == OK;
            shapes.setColor(allowed ? AVAILABLE : grass(row,col));
            shapes.rect(col + 0.025f, y + 0.025f, 0.95f, 0.95f);
            if (grid.blocked().contains(cell)) {
                shapes.setColor(INK); shapes.rect(col + .21f, y + .21f, .58f, .58f);
            }
        }
        if (selecting && candidate != null && grid.contains(candidate)) {
            float cy = grid.height() - 1 - candidate.row();
            shapes.setColor(validPreview ? DesignTokens.VALID_TINT : DesignTokens.INVALID_TINT);
            shapes.rect(candidate.col() + 0.05f, cy + 0.05f, 0.90f, 0.90f);
        }
        road(grid, PATH_EDGE, .82f);
        road(grid, PATH, .69f);
        drawRoadArrows(grid);
        Cell finish = grid.goal();
        float fx = BoardCoordinates.centerX(finish), fy = BoardCoordinates.centerY(finish, grid);
        shapes.setColor(INK); shapes.circle(fx, fy, .35f, 28);
        shapes.setColor(CORE);
        shapes.circle(fx - .1f, fy + .08f, .16f, 20);
        shapes.circle(fx + .1f, fy + .08f, .16f, 20);
        shapes.triangle(fx - .25f, fy + .08f, fx + .25f, fy + .08f, fx, fy - .24f);
        if (board.snapshot().phase() == PreparationBoard.Phase.PREP) {
            for (var unit : units) if (unit.type().flower()) {
                shapes.setColor(element(unit.type()));
                for (int row = unit.cell().row() - 1; row <= unit.cell().row() + 1; row++) for (int col = unit.cell().col() - 1; col <= unit.cell().col() + 1; col++) {
                    Cell c = new Cell(col, row); if (!grid.buildable(c) || c.equals(unit.cell())) continue;
                    float y = grid.height() - 1 - row;
                    shapes.rect(col + .10f, y + .10f, .10f, .035f); shapes.rect(col + .10f, y + .10f, .035f, .10f);
                }
            }
        }
        if (validPreview && !combining) {
            for (var auras : projected.values()) for (var link : auras.links()) drawLink(grid, link, gained.contains(key(link)));
            for (var auras : resolved.values()) for (var link : auras.links()) if (lostKeys.contains(key(link))) drawLostLink(grid, link);
        } else for (var auras : resolved.values()) for (var link : auras.links()) drawLink(grid, link, false);
        for (var unit : units) {
            float x = BoardCoordinates.centerX(unit.cell()), y = BoardCoordinates.centerY(unit.cell(), grid);
            boolean focused = selection.unitId() == unit.id() && (selection.mode() == PlacementSelection.Mode.INSPECT || selection.movingSelection());
            boolean lifted = unit.id() == movingId;
            var auras = resolved.get(unit.id());
            if (auras != null && !auras.links().isEmpty()) {
                for (int i = auras.links().size() - 1; i >= 0; i--) {
                    shapes.setColor(effectColor(auras.links().get(i).rule().effect()));
                    shapes.circle(x, y, i == 0 ? .445f : .475f, 30);
                }
            }
            if (lifted) {
                shapes.setColor(DesignTokens.SHADOW); shapes.circle(x, y - .12f, .34f, 26);
                shapes.setColor(dragging ? DesignTokens.CARD_SELECTED : SELECT); shapes.circle(x, y + .06f, .385f, 30);
                drawUnit(x, y + .07f, unit.type(), unit.battleLevel(), 1f, 1.06f);
            } else {
                shapes.setColor(focused ? SELECT : INK); shapes.circle(x, y, .37f, 30);
                int shownLevel = mergePreview && unit.cell().equals(candidate) ? unit.battleLevel() + 1 : unit.battleLevel();
                drawUnit(x, y, unit.type(), shownLevel);
            }
        }
        var movingNow = moving ? board.byId(movingId) : null;
        boolean ghostOnOrigin = movingNow != null && candidate != null && movingNow.cell().equals(candidate);
        if (validPreview && !mergePreview && !ghostOnOrigin) {
            float x = BoardCoordinates.centerX(candidate), y = BoardCoordinates.centerY(candidate, grid);
            if (moving) { shapes.setColor(DesignTokens.SHADOW); shapes.circle(x, y - .12f, .33f, 24); }
            shapes.setColor(previews.isEmpty() ? INK : effectColor(previews.get(0).rule().effect())); shapes.circle(x, y, .40f, 30);
            float alpha = moving ? .78f : 1f;
            drawUnit(x, y, selection.type(), moving && board.byId(selection.unitId()) != null ? board.byId(selection.unitId()).battleLevel() : 1, alpha, 1f);
        }
        for (var e : battle.enemies()) {
            Grid.RoutePoint point = grid.positionAt(e.routeIndex(),e.distance());
            float x = (float) point.col(), y = grid.height() - (float) point.row();
            drawStatuses(e,x,y);
            if(e.boss()!=null){drawBossEnemy(e,x,y);drawBossBars(e,x,y);continue;}
            float radius = e.type() == EnemyType.HEAVY ? .27f : .19f;
            shapes.setColor(INK); shapes.circle(x, y, radius + .035f, 20);
            shapes.setColor(switch (e.type()) {
                case ORDINARY -> CREAM; case FAST -> GOLD; case HEAVY -> DesignTokens.MUTED_VIOLET; case SPECIALIST -> DARK; case BOSS,GOLEM,WARDEN -> GOLD; case ELITE -> RUST;
            });
            shapes.circle(x, y, radius, 20);
            shapes.setColor(INK); shapes.circle(x - .065f, y + .035f, .028f, 10); shapes.circle(x + .065f, y + .035f, .028f, 10);
            if (e.burning()) { shapes.setColor(FIRE_LIGHT); shapes.circle(x, y - radius, .075f, 14); }
            shapes.setColor(INK); shapes.rect(x - .22f, y + radius + .07f, .44f, .055f);
            shapes.setColor(CORE); shapes.rect(x - .21f, y + radius + .08f, .42f * (float) (e.hp() / e.maxHp()), .035f);
        }
        for (var p : battle.projectiles()) drawProceduralProjectile(p.type(), (float) p.x(), grid.height() - (float) p.y());
        endShapes();
        if(board.phase()==PreparationBoard.Phase.PREP)drawEntryMarkers(grid);
        if (!battle.pulses().isEmpty()) {
            beginShapes(ShapeRenderer.ShapeType.Line);
            for (var p : battle.pulses()) {
                float x = (float) p.col(), y = grid.height() - (float) p.row();
                float radius = .23f + (12 - p.ticks()) * .035f;
                shapes.setColor(effectColor(p.effect()));
                shapes.circle(x, y, radius, 24); shapes.circle(x, y, radius + .03f, 24);
            }
            endShapes();
        }
        if (candidate != null && grid.contains(candidate) && selection.mode() != PlacementSelection.Mode.IDLE
                && selection.type() != null) {
            beginShapes(ShapeRenderer.ShapeType.Line);
            shapes.setColor(validPreview || !selecting ? SELECT : INVALID);
            float x = BoardCoordinates.centerX(candidate), y = BoardCoordinates.centerY(candidate, grid);
            for (int i = 0; i < 2; i++) shapes.rect(x - .47f + i * .015f, y - .47f + i * .015f, .94f - i * .03f, .94f - i * .03f);
            if (selection.mode() == PlacementSelection.Mode.SELECTED || selection.movingSelection()) {
                double radius = selection.type().flower() ? 1.5 : selection.type().radius();
                if (!selection.type().flower() && validPreview) {
                    var auras = projected == null ? null : projected.get(ghostId(units, selection.type(), candidate, movingId));
                    radius *= Synergies.radiusMultiplier(auras);
                }
                range(x, y, selection.type(), (float) radius);
            }
            endShapes();
        }
        if (flashCell != null && grid.contains(flashCell)) {
            beginShapes(ShapeRenderer.ShapeType.Line);
            shapes.setColor(flashValid ? FLASH_VALID : FLASH_INVALID);
            float x = BoardCoordinates.centerX(flashCell), y = BoardCoordinates.centerY(flashCell, grid);
            for (int i = 0; i < 3; i++) shapes.rect(x - .45f - i * .02f, y - .45f - i * .02f, .90f + i * .04f, .90f + i * .04f);
            endShapes();
        }
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private static String key(Synergies.Link l) { return l.slime().id() + ":" + l.flower().id() + ":" + l.flower().cell() + ":" + l.rule().id(); }
    private static long ghostId(List<PreparationBoard.Unit> units, DefenderType type, Cell cell, long movingId) {
        if (movingId > 0) return movingId;
        if (type == null || type.flower()) return -1;
        for (var u : units) if (u.cell().equals(cell) && u.type() == type) return u.id();
        return -2;
    }
    private void drawLink(Grid grid, Synergies.Link link, boolean ghost) {
        float x = BoardCoordinates.centerX(link.slime().cell()), y = BoardCoordinates.centerY(link.slime().cell(), grid);
        float fx = BoardCoordinates.centerX(link.flower().cell()), fy = BoardCoordinates.centerY(link.flower().cell(), grid);
        shapes.setColor(INK); shapes.rectLine(x, y, fx, fy, ghost ? .105f : .074f);
        shapes.setColor(effectColor(link.rule().effect())); shapes.rectLine(x, y, fx, fy, ghost ? .075f : .041f);
        shapes.circle((x + fx) / 2, (y + fy) / 2, ghost ? .1f : .065f, 18);
    }
    private void drawLostLink(Grid grid, Synergies.Link link) {
        float x = BoardCoordinates.centerX(link.slime().cell()), y = BoardCoordinates.centerY(link.slime().cell(), grid);
        float fx = BoardCoordinates.centerX(link.flower().cell()), fy = BoardCoordinates.centerY(link.flower().cell(), grid);
        shapes.setColor(INVALID); shapes.rectLine(x, y, fx, fy, .055f);
        shapes.setColor(CREAM); shapes.circle((x + fx) / 2, (y + fy) / 2, .07f, 14);
    }
    private static Color element(DefenderType type) {
        return switch (type.element()) {
            case FIRE_SLIME, FIRE_FLOWER -> FIRE_LIGHT;
            case WATER_SLIME, WATER_FLOWER -> SELECT;
            case NATURE_SLIME, NATURE_FLOWER -> NATURE;
            case ELECTRIC_SLIME, ELECTRIC_FLOWER -> ELECTRIC;
            case LIGHT_SLIME, LIGHT_FLOWER -> CREAM;
            case DARK_SLIME, DARK_FLOWER -> DARK;
            default -> throw new IllegalArgumentException("Unknown element "+type);
        };
    }
    private static Color effectColor(Synergies.Effect e) {
        return switch (e) {
            case IGNITE -> FIRE_LIGHT; case CHAIN -> Color.SKY; case CRITICAL -> GOLD; case EXPLOSION -> FIRE;
            case VAMPIRISM -> Color.LIME; case GOLD_VEIN -> GOLD; case PURE_RESONANCE -> Color.WHITE;
            case STEAM -> Color.CYAN; case ASH -> Color.GRAY; case PRISM -> Color.VIOLET; case WHIRLPOOL -> Color.TEAL;
            case WILDFIRE -> Color.ORANGE; case GROVE -> Color.LIME; case SPORE -> Color.OLIVE; case STORM -> Color.ROYAL;
            case PLASMA -> Color.MAGENTA; case SOLAR_FLARE -> Color.YELLOW; case WITHER -> Color.BROWN; case SHADOW_BIND -> Color.PURPLE;
        };
    }
    // The inset changes only the paint. Touch targets still occupy the full cell.
    private void gardenTile(float x,float y){
        shapes.rect(x+.125f,y+.032f,.75f,.936f);
        shapes.rect(x+.032f,y+.125f,.936f,.75f);
        for(int i=0;i<4;i++){
            float cx=x+((i&1)==0?.125f:.875f);
            float cy=y+(i<2?.125f:.875f);
            shapes.circle(cx,cy,.093f,12);
        }
        shapes.setColor(1f,.97f,.78f,.23f);
        shapes.rect(x+.13f,y+.93f,.74f,.028f);
        shapes.setColor(.05f,.09f,.14f,.19f);
        shapes.rect(x+.13f,y+.04f,.74f,.04f);
    }
    private void road(Grid grid, Color color, float width) {
        shapes.setColor(color);
        for(var edge:grid.roadEdges())
            shapes.rectLine(BoardCoordinates.centerX(edge.from()),BoardCoordinates.centerY(edge.from(),grid),
                    BoardCoordinates.centerX(edge.to()),BoardCoordinates.centerY(edge.to(),grid),width);
        for(var cell:grid.roadCells())
            shapes.circle(BoardCoordinates.centerX(cell),BoardCoordinates.centerY(cell,grid),width/2,24);
    }
    private void drawRoadArrows(Grid grid){
        shapes.setColor(PATH_EDGE);
        for(var edge:grid.roadEdges()){
            Cell a=edge.from(),b=edge.to();
            float x=BoardCoordinates.centerX(a),y=BoardCoordinates.centerY(a,grid);
            float dx=b.col()-a.col(),dy=a.row()-b.row();
            // The arrows in shared segments have the same appearance as a single path.
            shapes.triangle(x+dx*.22f,y+dy*.22f,x-dx*.08f-dy*.13f,y-dy*.08f+dx*.13f,
                    x-dx*.08f+dy*.13f,y-dy*.08f-dx*.13f);
        }
    }
    /** Preparation-only entry badges. Legacy renderer uses pips, art renderer numerals. */
    private void drawEntryMarkers(Grid grid){
        if(grid.routeCount()<2)return;
        beginShapes(ShapeRenderer.ShapeType.Filled);
        for(int i=0;i<grid.routeCount();i++){
            var entry=grid.entries().get(i);
            float x=BoardCoordinates.centerX(entry),y=BoardCoordinates.centerY(entry,grid);
            shapes.setColor(INK);shapes.circle(x,y,.30f,24);
            boolean idle=i<upcoming.size() && upcoming.get(i)==0;
            shapes.setColor(idle?DesignTokens.MUTED_TEXT:GOLD);shapes.circle(x,y,.25f,24);
            if(batch==null||font==null){
                shapes.setColor(INK);
                for(int j=0;j<=i;j++)shapes.circle(x+(j-i*.5f)*.13f,y,.045f,12);
            }
        }
        endShapes();
        if(batch==null||font==null)return;
        float oldX=font.getScaleX(),oldY=font.getScaleY(),cap=font.getCapHeight()/oldY;
        if(cap<=0)return;
        boolean integers=font.usesIntegerPositions();savedFontColor.set(font.getColor());
        batch.begin();lastBatchPasses++;
        try{
            font.setUseIntegerPositions(false);font.getData().setScale(.29f/cap);font.setColor(INK);
            for(int i=0;i<grid.routeCount();i++){
                var cell=grid.entries().get(i);
                float x=BoardCoordinates.centerX(cell),y=BoardCoordinates.centerY(cell,grid);
                font.draw(batch,Integer.toString(i+1),x-.25f,y+.145f,.5f,com.badlogic.gdx.utils.Align.center,false);
            }
        }finally{
            batch.end();font.getData().setScale(oldX,oldY);font.setUseIntegerPositions(integers);font.setColor(savedFontColor);
        }
    }
    private void drawUnit(float x, float y, DefenderType type, int level) { drawUnit(x, y, type, level, 1f, 1f); }
    /** Legacy unit drawing including level pips (procedural look only). */
    private void drawUnit(float x, float y, DefenderType type, int level, float alpha, float s) {
        drawUnitWithPips(x, y, type, level, alpha, s);
    }
    /** Procedural Storybook unit body (flowers, slimes); pips are drawn separately in the art path. */
    private void drawUnitBody(float x, float y, DefenderType type, int level, float alpha, float s) {
        if (type.flower()) {
            shade(STEM, alpha); shapes.rect(x - .055f * s, y - .30f * s, .11f * s, .45f * s);
            shade(type == DefenderType.NATURE_FLOWER ? FLOWER : element(type), alpha);
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3;
                shapes.circle(x + (float) Math.cos(a) * .18f * s, y + (.03f + (float) Math.sin(a) * .18f) * s, .13f * s, 16);
            }
            shade(FIRE_LIGHT, alpha); shapes.circle(x, y + .03f * s, .13f * s, 20);
        } else {
            shade(type == DefenderType.FIRE_SLIME ? FIRE : element(type), alpha); shapes.circle(x, y - .06f * s, .31f * s, 28);
            shapes.triangle(x - .25f * s, y + .08f * s, x + .25f * s, y + .08f * s, x, y + .35f * s);
            shade(FIRE_LIGHT, alpha); shapes.circle(x, y + .10f * s, .13f * s, 20);
            if(type.specialist()){
                shade(INK,alpha);
                switch(type){
                    case BUBBLE -> {
                        shapes.circle(x-.17f*s,y+.21f*s,.115f*s,18);
                        shapes.circle(x+.13f*s,y+.30f*s,.095f*s,16);
                        shade(SELECT,alpha);shapes.circle(x-.17f*s,y+.21f*s,.08f*s,16);
                        shapes.circle(x+.13f*s,y+.30f*s,.06f*s,16);
                    }
                    case ECLIPSE -> {
                        shapes.circle(x,y+.22f*s,.18f*s,24);
                        shade(GOLD,alpha);shapes.circle(x,y+.22f*s,.14f*s,24);
                        shade(DARK,alpha);shapes.circle(x+.04f*s,y+.25f*s,.118f*s,24);
                    }
                    case PRISM -> {
                        shapes.triangle(x-.16f*s,y+.20f*s,x,y+.40f*s,x+.16f*s,y+.20f*s);
                        shapes.triangle(x-.16f*s,y+.20f*s,x,y,x+.16f*s,y+.20f*s);
                        shade(SELECT,alpha);shapes.triangle(x-.10f*s,y+.20f*s,x,y+.34f*s,x+.10f*s,y+.20f*s);
                    }
                    case THUNDER -> {
                        shapes.triangle(x-.15f*s,y+.15f*s,x+.09f*s,y+.40f*s,x+.02f*s,y+.15f*s);
                        shapes.triangle(x+.15f*s,y+.22f*s,x-.09f*s,y-.02f*s,x-.02f*s,y+.22f*s);
                    }
                    case THORN,EMBER -> {
                        if(type==DefenderType.EMBER)shade(FIRE,alpha);
                        for(int side:new int[]{-1,1})
                            shapes.triangle(x+side*.07f*s,y+.12f*s,x+side*.28f*s,y+.11f*s,
                                    x+side*(type==DefenderType.THORN?.35f:.16f)*s,y+.34f*s);
                    }
                    default -> {}
                }
            }
            shade(INK, alpha); shapes.circle(x - .10f * s, y - .10f * s, .035f * s, 12); shapes.circle(x + .10f * s, y - .10f * s, .035f * s, 12);
        }
    }
    /** Legacy procedural body: adds the level pips under slimes (the art path draws pips separately). */
    private void drawUnitWithPips(float x, float y, DefenderType type, int level, float alpha, float s) {
        drawUnitBody(x, y, type, level, alpha, s);
        if (!type.flower()) {
            int count = Math.max(1, Math.min(level, 3)); float step = .095f * s, start = x - (count - 1) * step / 2f;
            for (int i = 0; i < count; i++) {
                float px = start + i * step, py = y - .395f * s;
                shade(INK, alpha); shapes.circle(px, py, .078f * s, 16);
                shade(GOLD, alpha); shapes.circle(px, py, .050f * s, 16);
            }
        }
    }
    private void shade(Color color, float alpha) { shapes.setColor(color.r, color.g, color.b, color.a * alpha); }
    private void range(float x, float y, DefenderType type, float radius) {
        if (type.flower()) shapes.rect(x - 1.5f, y - 1.5f, 3, 3);
        else shapes.circle(x, y, radius, 64);
    }
    @Override public void dispose() {
        shapes.dispose();
        if (batch != null) batch.dispose();
        if (art != null) art.dispose();
    }
}
