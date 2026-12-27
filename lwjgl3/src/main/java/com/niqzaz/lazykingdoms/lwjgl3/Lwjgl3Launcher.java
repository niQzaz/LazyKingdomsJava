package com.niqzaz.lazykingdoms.lwjgl3;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.niqzaz.lazykingdoms.LazyKingdomsGame;
import java.util.Arrays;
import java.util.List;

public final class Lwjgl3Launcher {
    private Lwjgl3Launcher() {}
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("LazyKingdoms");
        config.setWindowedMode(1280, 720);
        config.useVsync(true);
        config.setForegroundFPS(60);
        List<String> arguments = Arrays.asList(args);
        boolean smoke = arguments.contains("--smoke");
        boolean artSmoke = arguments.contains("--art-smoke");
        if (smoke || artSmoke) config.disableAudio(true);
        if (artSmoke) {
            // LK-ART-01.2 art evidence run: --legacy selects the diagnostic procedural renderer and
            // --evidence=<dir> redirects the screenshot/metrics output (default ../evidence/lk_art_01_2).
            if (arguments.contains("--legacy")) System.setProperty("lk.legacyRender", "true");
            for (String arg : args) if (arg.startsWith("--evidence=")) System.setProperty("lk.evidenceDir", arg.substring("--evidence=".length()));
        }
        new Lwjgl3Application(artSmoke ? new ArtSmoke() : smoke ? new FoundationSmoke() : new LazyKingdomsGame(), config);
    }
}
