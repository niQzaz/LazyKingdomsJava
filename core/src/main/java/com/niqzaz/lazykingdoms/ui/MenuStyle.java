package com.niqzaz.lazykingdoms.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.niqzaz.lazykingdoms.content.DefenderType;
import java.util.EnumMap;

/**
 * Owns only the generated UI textures and optional illustrated icons. The shared font belongs to
 * AssetManager. Colours, radii and borders come from {@link DesignTokens}; when a Storybook
 * Fantasy PNG from the {@link AssetRegistry} exists it is used for the defender card icon,
 * otherwise the original procedural icon is drawn (never failing on missing art).
 */
public final class MenuStyle implements Disposable {
    public static final Color BACKGROUND = DesignTokens.BACKGROUND;
    private static final int PATCH_SIZE = 64, PATCH_RADIUS = 16;
    private final Array<Texture> textures = new Array<>();
    public final StoryAtlas story=new StoryAtlas();
    public final GardenAudio audio = new GardenAudio();
    private final BitmapFont font;
    private final Texture valley=illustration("valley.jpg"), title=illustration("title.png");
    private final NinePatchDrawable frame=panelDrawable();
    private final Texture landscapes=illustration("regions.jpg");
    private final TextureRegion[] regions={
        new TextureRegion(landscapes,0,14,940,528),
        new TextureRegion(landscapes,0,571,940,528),
        new TextureRegion(landscapes,0,1128,940,528)
    };
    private final TextureRegion cover=new TextureRegion(valley);

    private Texture illustration(String file){
        Texture texture=new Texture(Gdx.files.internal("story/"+file));
        texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        textures.add(texture);
        return texture;
    }
    public Image title(){return new Image(new TextureRegionDrawable(new TextureRegion(title)),com.badlogic.gdx.utils.Scaling.fit);}
    public enum Emblem {
        SCROLL, BOOK, OAK, GEAR, CHEST, MAP, SPROUT, CROWN,
        MEADOW, MAGIC, ROYAL, POTION, GOLD, BERRIES, ESSENCE, SEED
    }
    private final TextureRegion[][] emblems=TextureRegion.split(illustration("emblems.png"),96,96);
    private final Texture sanctuary=illustration("sanctuary.jpg");
    private final TextureRegion grove=new TextureRegion(sanctuary,0,2,1120,556);
    private final TextureRegion workshop=new TextureRegion(sanctuary,0,562,1120,556);
    private final NinePatchDrawable page=patch(Color.valueOf("102D36DF"),Color.valueOf("B59458CE"),18,2);
    private final NinePatchDrawable strip=patch(Color.valueOf("173B43DC"),Color.valueOf("446366B0"),14,1);
    private final Texture spark=sparkTexture();
    private float clock;
    private float epochAge=2f;
    public void celebrateEpoch(){if(!Motion.reduced())epochAge=0;}
    private Texture sparkTexture(){
        Pixmap pix=new Pixmap(32,32,Pixmap.Format.RGBA8888);
        try{
            for(int y=0;y<32;y++)for(int x=0;x<32;x++){
                float a=Math.abs(x-15.5f)/16,b=Math.abs(y-15.5f)/16;
                float cross=Math.max(0,1-Math.min(a,b)*12-Math.max(a,b));
                pix.drawPixel(x,y,Color.rgba8888(1,.86f,.45f,Math.min(1,cross*2+.7f*Math.max(0,1-(float)Math.hypot(a,b)*2))));
            }
            Texture t=new Texture(pix);
            textures.add(t);t.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);return t;
        }finally{pix.dispose();}
    }
    public Image emblem(Emblem e){
        int n=e.ordinal();
        Image icon=new Image(emblems[n/4][n%4]);
        icon.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
        return icon;
    }
    public void frame(com.badlogic.gdx.scenes.scene2d.ui.Table table,boolean subtle){
        table.setBackground(subtle?strip:page);
        table.pad(0);
    }
    /** Keep the button's own label and listener so touch and accessibility still share one target. */
    public TextButton illustrated(TextButton button,Image icon,float size,float scale){
        Label label=button.getLabel();
        label.setFontScale(scale);
        label.setAlignment(com.badlogic.gdx.utils.Align.center);
        icon.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
        button.clearChildren();button.pad(5,9,7,9);
        button.add(icon).size(size).padRight(5);
        button.add(label).expandX().fillX().minWidth(0);
        return button;
    }
    public static Color rarity(DefenderType.Rarity tier){
        return Color.valueOf(switch(tier){
            case COMMON -> "E4EBDA"; case UNCOMMON -> "9FE7A7"; case RARE -> "88D6FF";
            case EPIC -> "EDB1FF"; case LEGENDARY -> "FFD169";
        });
    }
    public void backdrop(com.badlogic.gdx.scenes.scene2d.Stage stage,Navigation.Destination screen,int region,float delta){
        if(!Motion.reduced())clock+=Math.min(.06f,delta);
        if(screen!=Navigation.Destination.OAK||Motion.reduced())epochAge=2;
        else if(epochAge<1.4f)epochAge+=Math.min(.06f,delta);
        var scene=switch(screen){
            case OAK, REBIRTH -> grove;
            case COLLECTION, WORKSHOP, GUIDE, LESSON, JOURNAL -> workshop;
            case MAP,LOADOUT,MODES,ORDERS -> regions[region];
            default -> cover;
        };
        float light=switch(screen){
            case HOME -> 1f;case MAP -> .86f;case OAK -> .97f;case MODES,ORDERS -> .68f;case REBIRTH -> .72f;
            case WORKSHOP,COLLECTION -> .60f;case LESSON,JOURNAL,GUIDE,LOADOUT -> .47f;
            default -> .24f;
        };
        paint(stage,scene,light);
        if(screen!=Navigation.Destination.HOME && screen!=Navigation.Destination.REBIRTH && screen!=Navigation.Destination.OAK)return;
        if(Motion.reduced())return;
        var batch=stage.getBatch();
        batch.begin();
        for(int i=1;i<=27;i++){
            float phase=i*2.4f+clock*(.7f+(i%5)*.16f);
            float a=(float)Math.sin(phase);
            if(a<=0)continue;
            float size=7+(i%5)*4;
            float x=(i*179)%1280+7*(float)Math.sin(phase*.6);
            float y=60+(i*137)%600+12*(float)Math.cos(phase*.8);
            batch.setColor(1,1,1,.85f*a*a);batch.draw(spark,x,y,size,size);
        }
        if(epochAge<1.4f){
            float t=epochAge/1.4f;
            for(int i=0;i<32;i++){
                double angle=i*2.4+t*.38;
                float radius=(55+(i%6)*29)*(1-(1-t)*(1-t));
                float size=(18+i%4*7)*(1-t*t);
                float x=865+radius*(float)Math.cos(angle)-size*.5f;
                float y=448+radius*.64f*(float)Math.sin(angle)+54*t-size*.5f;
                batch.setColor(1,1,1,1-t*t);
                batch.draw(spark,x,y,size,size);
            }
        }
        batch.setColor(Color.WHITE);batch.end();
    }
    public void landscape(com.badlogic.gdx.scenes.scene2d.Stage stage,int region){
        paint(stage,regions[region],.63f);
    }
    private void paint(com.badlogic.gdx.scenes.scene2d.Stage stage, TextureRegion art,float tint){
        var batch=stage.getBatch();
        batch.setProjectionMatrix(stage.getCamera().combined);
        batch.begin();
        float w=stage.getWidth(),h=stage.getHeight();
        float scale=Math.max(w/art.getRegionWidth(),h/art.getRegionHeight());
        float width=scale*art.getRegionWidth(),height=scale*art.getRegionHeight();

        batch.setColor(tint,tint,tint,1);
        batch.draw(art,(w-width)/2,(h-height)/2,width,height);
        batch.setColor(Color.WHITE);
        batch.end();
    }
    private final EnumMap<DefenderType,TextureRegionDrawable> icons=new EnumMap<>(DefenderType.class);
    private final TextButton.TextButtonStyle primary;
    private final TextButton.TextButtonStyle secondary;
    private final TextButton.TextButtonStyle selected;
    private final TextButton.TextButtonStyle disabled;
    private final AssetRegistry registry;
    private final int artworkTotal;

    public MenuStyle(BitmapFont font) {
        this.font = font;
        primary = button(DesignTokens.CTA, DesignTokens.CTA_PRESSED, DesignTokens.CTA_HOVER, DesignTokens.CTA_EDGE, DesignTokens.INK);
        secondary = button(DesignTokens.SECONDARY, DesignTokens.SECONDARY_PRESSED, DesignTokens.SECONDARY_HOVER, DesignTokens.SECONDARY_EDGE, DesignTokens.PARCHMENT);
        selected = button(DesignTokens.CARD_SELECTED, DesignTokens.CARD_SELECTED_PRESSED, DesignTokens.CARD_SELECTED_HOVER, DesignTokens.CARD_SELECTED_EDGE, DesignTokens.INK);
        disabled = button(DesignTokens.DISABLED, DesignTokens.DISABLED, DesignTokens.DISABLED, DesignTokens.DISABLED_EDGE, DesignTokens.DISABLED_TEXT);
        registry = loadRegistry();
        artworkTotal = registry.size();
    }

    private static AssetRegistry loadRegistry() {
        try {
            FileHandle file = Gdx.files.internal("content/asset-registry.json");
            if (!file.exists()) return AssetRegistry.empty();
            return AssetRegistry.parse(file.readString("UTF-8"));
        } catch (RuntimeException broken) {
            // A corrupt or missing registry must never prevent the game from starting.
            return AssetRegistry.empty();
        }
    }

    public Label label(String value, float scale, boolean muted) {
        Label label = new Label(value, new Label.LabelStyle(font,
                muted ? DesignTokens.MUTED_TEXT : DesignTokens.PARCHMENT));
        label.setFontScale(scale);
        return label;
    }
    public TextButton button(String value, boolean main) {
        return styled(value, main ? primary : secondary, DesignTokens.FONT_BUTTON);
    }
    /** Card button: selected = teal fill + cream edge + caption; locked/unaffordable = muted wood. */
    public TextButton card(String value, boolean isSelected, boolean enabled, float fontScale) {
        TextButton.TextButtonStyle style = isSelected ? selected : enabled ? primary : disabled;
        return styled(value, style, fontScale);
    }
    private TextButton styled(String value, TextButton.TextButtonStyle style, float scale) {
        TextButton button = new TextButton(value, style);
        button.getLabel().setFontScale(scale);
        button.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ClickListener(){
            @Override public void clicked(com.badlogic.gdx.scenes.scene2d.InputEvent event,float x,float y){
                if(!button.isDisabled())audio.play(GardenAudio.Cue.CLICK);
            }
        });
        return button;
    }
    /** Rounded dark-wood panel drawn behind HUD and bottom action bars. */
    public Image panel() {
        Image image = new Image(frame);
        image.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
        return image;
    }

    public AssetRegistry registry() { return registry; }
    /** Shared font owned by the AssetManager; used by the board renderer for floating damage numbers. */
    public BitmapFont font() { return font; }
    private static boolean internalExists(String path) {
        try { return Gdx.files.internal(path).exists(); } catch (RuntimeException ignored) { return false; }
    }
    /** Human-readable status for the lab screen: how many registered PNG/TTF files actually exist. */
    public String assetStatus() {
        if (artworkTotal == 0) return "Арт: процедурный fallback\nРеестр ассетов недоступен";
        long present = registry.presentCount(MenuStyle::internalExists);
        if (present == 0) return "Арт: процедурный fallback\nPNG: 0 / " + artworkTotal + " (реестр v" + AssetRegistry.SCHEMA_VERSION + ")";
        return "Арт: PNG " + present + " / " + artworkTotal + " + fallback\nРеестр v" + AssetRegistry.SCHEMA_VERSION;
    }
    public static String defenderAssetId(DefenderType type) {
        if(type.specialist())return "slime_"+type.id()+"_lv01_idle";
        return switch (type) {
            case FIRE_SLIME -> "slime_fire_lv01_idle"; case FIRE_FLOWER -> "flower_fire_idle";
            case WATER_SLIME -> "slime_water_lv01_idle"; case WATER_FLOWER -> "flower_water_idle";
            case NATURE_SLIME -> "slime_nature_lv01_idle"; case NATURE_FLOWER -> "flower_nature_idle";
            case ELECTRIC_SLIME -> "slime_electric_lv01_idle"; case ELECTRIC_FLOWER -> "flower_lightning_idle";
            case DARK_SLIME -> "slime_dark_lv01_idle"; case DARK_FLOWER -> "flower_dark_idle";
            default -> throw new IllegalArgumentException("Unmapped defender "+type);
            case LIGHT_SLIME -> "slime_light_lv01_idle"; case LIGHT_FLOWER -> "flower_light_idle";
        };
    }

    public Image defenderIcon(DefenderType type){
        var drawable=icons.computeIfAbsent(type,t->{
            if(story.hero(t)!=null)return new TextureRegionDrawable(story.hero(t));
            String assetId = defenderAssetId(t);
            var resolved = registry.resolve(assetId, MenuStyle::internalExists);
            if (resolved.isPresent() && resolved.get().present()) {
                try {
                    Texture texture = new Texture(Gdx.files.internal(resolved.get().source()));
                    texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                    textures.add(texture);
                    return new TextureRegionDrawable(new TextureRegion(texture));
                } catch (RuntimeException unreadable) {
                    // Fall through to the procedural icon: a broken PNG must not crash the menu.
                }
            }
            return new TextureRegionDrawable(new TextureRegion(proceduralIcon(t)));
        });
        return new Image(drawable);
    }

    /** Procedural fallback icon: matte element disc with a dark-wood rim, flower or slime face. */
    private Texture proceduralIcon(DefenderType t) {
        Color color = elementColor(t);
        Pixmap pixels = new Pixmap(48, 48, Pixmap.Format.RGBA8888);
        try {
            pixels.setBlending(Pixmap.Blending.None);
            pixels.setColor(0, 0, 0, 0);
            pixels.fill();
            pixels.setColor(DesignTokens.INK);
            pixels.fillCircle(24, 24, 23);
            pixels.setColor(color);
            pixels.fillCircle(24, 24, 19);
            pixels.setColor(color.cpy().lerp(Color.WHITE, 0.25f));
            pixels.fillCircle(18, 17, 7);
            if (t.flower()) {
                for (int i = 0; i < 5; i++) {
                    double a = i * Math.PI * 2 / 5 - Math.PI / 2;
                    pixels.setColor(DesignTokens.INK);
                    pixels.fillCircle(24 + (int) (11 * Math.cos(a)), 24 + (int) (11 * Math.sin(a)), 8);
                    pixels.setColor(color);
                    pixels.fillCircle(24 + (int) (11 * Math.cos(a)), 24 + (int) (11 * Math.sin(a)), 6);
                }
                pixels.setColor(DesignTokens.INK);
                pixels.fillCircle(24, 24, 7);
                pixels.setColor(DesignTokens.FIRE_LIGHT);
                pixels.fillCircle(24, 24, 5);
            } else {
                pixels.setColor(DesignTokens.INK);
                pixels.fillCircle(18, 24, 3);
                pixels.fillCircle(30, 24, 3);
                pixels.setColor(DesignTokens.FIRE_LIGHT);
                pixels.fillCircle(17, 23, 1);
                pixels.fillCircle(29, 23, 1);
                pixels.setColor(DesignTokens.INK);
                pixels.fillRectangle(20, 31, 8, 2);
                if(t.specialist()){
                    pixels.setColor(DesignTokens.INK);pixels.fillCircle(24,11,7);
                    pixels.setColor(DesignTokens.GOLD);pixels.fillTriangle(19,11,24,5,29,11);
                    pixels.fillTriangle(19,11,24,16,29,11);
                }
            }
            Texture texture = new Texture(pixels);
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            textures.add(texture);
            return texture;
        } finally { pixels.dispose(); }
    }
    private static Color elementColor(DefenderType t) {
        return switch (t.element()) {
            case FIRE_SLIME, FIRE_FLOWER -> DesignTokens.FIRE_LIGHT;
            case WATER_SLIME, WATER_FLOWER -> DesignTokens.SOFT_TEAL;
            case NATURE_SLIME, NATURE_FLOWER -> DesignTokens.NATURE;
            case ELECTRIC_SLIME, ELECTRIC_FLOWER -> DesignTokens.ELECTRIC;
            case DARK_SLIME, DARK_FLOWER -> DesignTokens.MUTED_VIOLET;
            default -> throw new IllegalArgumentException("Unknown element "+t);
            case LIGHT_SLIME, LIGHT_FLOWER -> DesignTokens.PARCHMENT;
        };
    }

    private TextButton.TextButtonStyle button(Color normal, Color down, Color hover, Color edge, Color textColor) {
        TextButton.TextButtonStyle style = new TextButton.TextButtonStyle();
        style.font = font;
        style.fontColor = textColor;
        style.up = rounded(normal, edge);
        style.down = rounded(down, edge);
        style.over = rounded(hover, edge);
        style.disabled = rounded(normal, edge);
        style.disabledFontColor = textColor;
        return style;
    }

    private NinePatchDrawable rounded(Color fill, Color edge) {
        return patch(fill, edge, PATCH_RADIUS, 2);
    }

    private NinePatchDrawable patch(Color fill, Color edge, int radius, int border) {
        int size = PATCH_SIZE;
        Pixmap pixels = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        try {
            pixels.setBlending(Pixmap.Blending.None);
            pixels.setColor(0, 0, 0, 0);
            pixels.fill();
            fillRoundRect(pixels, 0, 0, size, size, radius, edge);
            fillRoundRect(pixels, border, border, size-2*border,size-2*border,radius-border,fill.cpy().lerp(Color.BLACK,.42f));
            fillRoundRect(pixels, 3,3,size-6,size-10,radius-3,fill.cpy().lerp(Color.WHITE,.19f));
            fillRoundRect(pixels, 4,5,size-8,size-13,radius-4,fill);
            for(int y=6;y<size-9;y++){
                float amount=(y-6f)/(size-15);
                for(int x=4;x<size-4;x++)if(pixels.getPixel(x,y)==Color.rgba8888(fill)){
                    pixels.drawPixel(x,y,Color.rgba8888(fill.cpy().lerp(amount<.5f?Color.WHITE:Color.BLACK,
                        amount<.5f?.15f*(1-amount*2):.15f*(amount*2-1))));
                }
            }
            Texture texture = new Texture(pixels);
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            textures.add(texture);
            int split = radius + border + 1;
            NinePatch nine = new NinePatch(new TextureRegion(texture), split, split, split, split);
            return new NinePatchDrawable(nine);
        } finally { pixels.dispose(); }
    }

    private NinePatchDrawable panelDrawable() {
        return patch(DesignTokens.PANEL, DesignTokens.PANEL_EDGE, 22, 2);
    }

    private static void fillRoundRect(Pixmap pixels, int x, int y, int w, int h, int radius, Color color) {
        pixels.setColor(color);
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        pixels.fillRectangle(x + r, y, w - 2 * r, h);
        pixels.fillRectangle(x, y + r, w, h - 2 * r);
        if (r > 0) {
            pixels.fillCircle(x + r, y + r, r);
            pixels.fillCircle(x + w - r - 1, y + r, r);
            pixels.fillCircle(x + r, y + h - r - 1, r);
            pixels.fillCircle(x + w - r - 1, y + h - r - 1, r);
        }
    }

    @Override public void dispose() {
        story.dispose();
        audio.dispose();
        for (Texture texture : textures) texture.dispose();
        textures.clear();
    }
}
