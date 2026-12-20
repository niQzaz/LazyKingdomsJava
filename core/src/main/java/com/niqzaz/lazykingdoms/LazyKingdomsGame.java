package com.niqzaz.lazykingdoms;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.niqzaz.lazykingdoms.screens.FoundationScreen;
import com.niqzaz.lazykingdoms.screens.PreparationScreen;
import com.niqzaz.lazykingdoms.content.LevelLayout;
import com.niqzaz.lazykingdoms.ui.MenuStyle;

/** Owns shared resources. The battle domain starts at LK-02. */
public final class LazyKingdomsGame extends Game {
    private AssetManager assets;
    private MenuStyle menuStyle;
    private enum Target { HOME, PREPARATION, SYNERGY_TEST }
    private Target pending;
    @Override public void create() {
        assets = new AssetManager();
        assets.load("ui/nunito.fnt", BitmapFont.class);
        assets.finishLoading();
        BitmapFont font = assets.get("ui/nunito.fnt", BitmapFont.class);
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        menuStyle = new MenuStyle(font);
        setScreen(new FoundationScreen(menuStyle, () -> pending=Target.PREPARATION, () -> pending=Target.SYNERGY_TEST));
    }
    @Override public void render() {
        if (pending != null) {
            Target target=pending; pending=null;
            Screen old=getScreen();
            Screen next=target==Target.HOME
                    ?new FoundationScreen(menuStyle, () -> pending=Target.PREPARATION, () -> pending=Target.SYNERGY_TEST)
                    :new PreparationScreen(menuStyle, () -> pending=Target.HOME,
                            LevelLayout.parse(Gdx.files.internal(target==Target.SYNERGY_TEST?"levels/synergy_garden.json":"levels/quiet_path.json").readString("UTF-8")));
            setScreen(next);
            if (old!=null) old.dispose();
        }
        super.render();
    }
    @Override public void dispose() {
        if (getScreen() != null) {
            getScreen().hide();
            getScreen().dispose();
        }
        if (menuStyle != null) menuStyle.dispose();
        if (assets != null) assets.dispose();
    }
}
