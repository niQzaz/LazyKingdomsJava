package com.niqzaz.lazykingdoms;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.assets.AssetManager;
import com.niqzaz.lazykingdoms.screens.FoundationScreen;

/** Owns application-wide resources. The battle domain is deliberately not implemented yet. */
public final class LazyKingdomsGame extends Game {
    private AssetManager assets;
    @Override
    public void create() {
        assets = new AssetManager();
        setScreen(new FoundationScreen());
    }
    @Override
    public void dispose() {
        if (getScreen() != null) {
            getScreen().hide();
            getScreen().dispose();
        }
        if (assets != null) assets.dispose();
    }
}
