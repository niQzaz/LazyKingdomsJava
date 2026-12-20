package com.niqzaz.lazykingdoms.content;

import org.junit.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.Assert.*;
import com.niqzaz.lazykingdoms.world.Cell;

public class LevelLayoutTest {
    @Test public void realCatalogMatchesApprovedFirstLevel() throws Exception {
        var layout=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        assertEquals("quiet_path",layout.id());assertEquals(140,layout.startingMana());assertEquals(20,layout.heartHP());
        assertEquals(8,layout.grid().width());assertEquals(4,layout.grid().height());
        assertEquals(9,layout.grid().route().size());assertEquals(new Cell(0,1),layout.grid().route().get(0));
        assertEquals(new Cell(7,2),layout.grid().route().get(8));assertTrue(layout.grid().blocked().isEmpty());
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsUnknownSchema() {
        LevelLayout.parse("{\"schemaVersion\":2}");
    }
}
