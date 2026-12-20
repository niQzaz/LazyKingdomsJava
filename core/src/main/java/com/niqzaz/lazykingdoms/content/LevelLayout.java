package com.niqzaz.lazykingdoms.content;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Loader for the geometry and initial resources of CONTENT_SCHEMA v1.
 * Wave/unlock references are validated when their catalogs arrive in later milestones.
 */
public record LevelLayout(String id, Grid grid, int startingMana, int heartHP, List<String> waveIds) {
    public LevelLayout {
        waveIds=List.copyOf(waveIds);
        if (waveIds.isEmpty() || id == null || !id.matches("[a-z][a-z0-9_]*") || grid == null
                || startingMana < 0 || startingMana > 999 || heartHP <= 0)
            throw new IllegalArgumentException("Invalid level setup");
    }
    public static LevelLayout parse(String json) {
        JsonValue root = new JsonReader().parse(json);
        if (root.getInt("schemaVersion") != 1) throw new IllegalArgumentException("Unsupported level schema");
        List<Cell> route = cells(root.get("route"));
        List<Cell> obstacles = cells(root.get("blocked"));
        Set<Cell> blocked = new HashSet<>(obstacles);
        if (blocked.size() != obstacles.size()) throw new IllegalArgumentException("Duplicate obstacles");
        return new LevelLayout(root.getString("id"),
                new Grid(root.getInt("width"), root.getInt("height"), route, blocked),
                root.getInt("startingMana"), root.getInt("heartHP"), List.of(root.get("waveIds").asStringArray()));
    }
    private static List<Cell> cells(JsonValue values) {
        if (values == null || !values.isArray()) throw new IllegalArgumentException("Expected cells array");
        List<Cell> cells = new ArrayList<>();
        for (JsonValue value : values) cells.add(new Cell(value.getInt("col"), value.getInt("row")));
        return cells;
    }
}
