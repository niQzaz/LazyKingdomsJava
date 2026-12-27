package com.niqzaz.lazykingdoms.ui;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import org.junit.Test;
import static org.junit.Assert.*;

public class FontCoverageTest {
    @Test public void russianAlphabetAndLatinAndPunctuationCovered() {
        BitmapFont.BitmapFontData font = new BitmapFont.BitmapFontData(
                new FileHandle("../assets/ui/nunito.fnt"), false);
        for (char c : ("АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ" +
                "абвгдеёжзийклмнопрстуфхцчшщъыьэюя" +
                "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789 —:!?.,").toCharArray()) {
            assertNotNull("Missing glyph: " + c, font.getGlyph(c));
        }
    }
}
