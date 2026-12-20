package com.niqzaz.lazykingdoms;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.niqzaz.lazykingdoms.screens.FoundationScreen;
import com.niqzaz.lazykingdoms.ui.MenuStyle;

/** Owns shared resources. The battle domain starts at LK-02. */
public final class LazyKingdomsGame extends Game {
    private AssetManager assets;
    private MenuStyle menuStyle;
    @Override public void create() {
        assets = new AssetManager();
        assets.load("ui/nunito.fnt", BitmapFont.class);
        assets.finishLoading();
        BitmapFont font = assets.get("ui/nunito.fnt", BitmapFont.class);
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        menuStyle = new MenuStyle(font);
        setScreen(new FoundationScreen(menuStyle));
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
