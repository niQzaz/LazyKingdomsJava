package com.niqzaz.lazykingdoms.ui;

import org.junit.Test;
import static org.junit.Assert.*;

public class FoundationTest {
    @Test public void opensHomeThenPreviewAndBack() {
        Navigation nav = new Navigation();
        assertEquals(Navigation.Destination.HOME, nav.destination());
        nav.start();
        assertEquals(Navigation.Destination.LEVEL_PREVIEW, nav.destination());
        nav.start(); nav.settings();
        assertEquals(Navigation.Destination.LEVEL_PREVIEW, nav.destination());
        nav.back();
        assertEquals(Navigation.Destination.HOME, nav.destination());
    }
    @Test public void loadoutBackReturnsToOrigin() {
        var nav=new Navigation();
        nav.loadout();nav.loadout();nav.back();assertEquals(Navigation.Destination.HOME,nav.destination());
        nav.map();nav.loadout();nav.back();assertEquals(Navigation.Destination.MAP,nav.destination());
        nav.modes();nav.loadout();nav.back();assertEquals(Navigation.Destination.MODES,nav.destination());
    }
    @Test public void settingsReturnToHome() {
        Navigation nav = new Navigation();
        nav.settings();
        assertEquals(Navigation.Destination.SETTINGS, nav.destination());
        nav.back();
        assertEquals(Navigation.Destination.HOME, nav.destination());
    }
    @Test public void exitRequiresConfirmationAndBackCancels() {
        Navigation nav = new Navigation();
        assertFalse(nav.canExit());
        nav.back();
        assertTrue(nav.canExit());
        nav.back();
        assertFalse(nav.canExit());
        assertEquals(Navigation.Destination.HOME, nav.destination());
    }
    @Test public void insetsAreAsymmetricAndBottomOrigin() {
        assertEquals(new SafeBounds(100,24,1170,680),
                SafeBounds.of(1280,720,100,16,10,24));
    }
    @Test public void standardAndWideBounds() {
        assertEquals(new SafeBounds(0,0,1280,720), SafeBounds.of(1280,720,0,0,0,0));
        assertEquals(new SafeBounds(40,0,1520,720), SafeBounds.of(1600,720,40,0,40,0));
    }
    @Test public void invalidInsetsAreClamped() {
        assertEquals(new SafeBounds(9,0,1,1), SafeBounds.of(10,10,40,40,-5,-5));
    }
    @Test(expected=IllegalArgumentException.class)
    public void emptyDisplayRejected() { SafeBounds.of(0,0,0,0,0,0); }
}
