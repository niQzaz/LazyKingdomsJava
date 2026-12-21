package com.niqzaz.lazykingdoms.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.niqzaz.lazykingdoms.content.DefenderType;
import java.util.EnumMap;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.Array;

/** Owns only the generated UI textures. The shared font belongs to AssetManager. */
public final class MenuStyle implements Disposable {
    public static final Color BACKGROUND = Color.valueOf("263B2D");
    private static final Color PARCHMENT = Color.valueOf("F5E8CA");
    private static final Color INK = Color.valueOf("263B2D");
    private final Array<Texture> textures = new Array<>();
    private final BitmapFont font;
    private final EnumMap<DefenderType,TextureRegionDrawable> icons=new EnumMap<>(DefenderType.class);
    private final TextButton.TextButtonStyle primary;
    private final TextButton.TextButtonStyle secondary;

    public MenuStyle(BitmapFont font) {
        this.font = font;
        primary = button("D5A64D", "B88A37", "E6BB68", INK);
        secondary = button("405F42", "304B33", "52754C", PARCHMENT);
    }

    public Label label(String value, float scale, boolean muted) {
        Label label = new Label(value, new Label.LabelStyle(font,
                muted ? Color.valueOf("D3C8A9") : PARCHMENT));
        label.setFontScale(scale);
        return label;
    }
    public TextButton button(String value, boolean main) {
        TextButton button = new TextButton(value, main ? primary : secondary);
        button.getLabel().setFontScale(0.78f);
        return button;
    }

    public Image defenderIcon(DefenderType type){
        var drawable=icons.computeIfAbsent(type,t->{
            Color color=Color.valueOf(switch(t){
                case FIRE_SLIME,FIRE_FLOWER->"F7B55D";
                case WATER_SLIME,WATER_FLOWER->"78BCEB";
                case NATURE_SLIME,NATURE_FLOWER->"72B77A";
                case ELECTRIC_SLIME,ELECTRIC_FLOWER->"EACA54";
                case DARK_SLIME,DARK_FLOWER->"B69BDA";
                case LIGHT_SLIME,LIGHT_FLOWER->"F5E8CA";
            });
            Pixmap pixels=new Pixmap(48,48,Pixmap.Format.RGBA8888);
            try{
                pixels.setColor(0,0,0,0);pixels.fill();
                pixels.setColor(INK);pixels.fillCircle(24,24,22);
                pixels.setColor(color);
                if(t.flower()){
                    for(int i=0;i<5;i++){double a=i*Math.PI*2/5;pixels.fillCircle(24+(int)(11*Math.cos(a)),24+(int)(11*Math.sin(a)),8);}
                    pixels.setColor(Color.valueOf("F2AF54"));pixels.fillCircle(24,24,7);
                }else{
                    pixels.fillCircle(24,25,17);pixels.fillRectangle(7,25,34,8);
                    pixels.setColor(INK);pixels.fillCircle(18,22,2);pixels.fillCircle(30,22,2);
                }
                Texture texture=new Texture(pixels);texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
                textures.add(texture);return new TextureRegionDrawable(new TextureRegion(texture));
            }finally{pixels.dispose();}
        });
        return new Image(drawable);
    }

    private TextButton.TextButtonStyle button(String normal, String down, String hover, Color color) {
        TextButton.TextButtonStyle style = new TextButton.TextButtonStyle();
        style.font = font;
        style.fontColor = color;
        style.up = rounded(normal);
        style.down = rounded(down);
        style.over = rounded(hover);
        return style;
    }

    private NinePatchDrawable rounded(String hex) {
        int size = 64, radius = 16;
        Pixmap pixels = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        try {
            pixels.setBlending(Pixmap.Blending.None);
            pixels.setColor(0, 0, 0, 0);
            pixels.fill();
            pixels.setColor(Color.valueOf(hex));
            pixels.fillRectangle(radius, 0, size-2*radius, size);
            pixels.fillRectangle(0, radius, size, size-2*radius);
            pixels.fillCircle(radius, radius, radius);
            pixels.fillCircle(size-radius-1, radius, radius);
            pixels.fillCircle(radius, size-radius-1, radius);
            pixels.fillCircle(size-radius-1, size-radius-1, radius);
            Texture texture = new Texture(pixels);
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            textures.add(texture);
            NinePatch patch = new NinePatch(new TextureRegion(texture), radius+1, radius+1, radius+1, radius+1);
            return new NinePatchDrawable(patch);
        } finally { pixels.dispose(); }
    }
    @Override public void dispose() {
        for (Texture texture : textures) texture.dispose();
        textures.clear();
    }
}

