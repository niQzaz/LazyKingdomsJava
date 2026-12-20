package com.niqzaz.lazykingdoms.lwjgl3;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.niqzaz.lazykingdoms.LazyKingdomsGame;

public final class Lwjgl3Launcher {
    private Lwjgl3Launcher() {}
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("LazyKingdoms");
        config.setWindowedMode(1280, 720);
        config.useVsync(true);
        config.setForegroundFPS(60);
        new Lwjgl3Application(java.util.Arrays.asList(args).contains("--smoke") ? new FoundationSmoke() : new LazyKingdomsGame(), config);
    }
}
