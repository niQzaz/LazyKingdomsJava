package com.niqzaz.lazykingdoms.content;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Loader for the geometry and initial resources of CONTENT_SCHEMA v1/v2.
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
        int version=root.getInt("schemaVersion");
        List<List<Cell>> routes=new ArrayList<>();
        if(version==1){
            if(root.has("routes"))throw new IllegalArgumentException("v1 requires one route");
            routes.add(cells(root.get("route")));
        }else if(version==2){
            var value=root.get("routes");
            if(root.has("route")||value==null||!value.isArray())throw new IllegalArgumentException("v2 requires routes array");
            for(var route:value)routes.add(cells(route));
        }else throw new IllegalArgumentException("Unsupported level schema");
        List<Cell> obstacles = cells(root.get("blocked"));
        Set<Cell> blocked = new HashSet<>(obstacles);
        if (blocked.size() != obstacles.size()) throw new IllegalArgumentException("Duplicate obstacles");
        return new LevelLayout(root.getString("id"),
                Grid.withRoutes(root.getInt("width"), root.getInt("height"), routes, blocked),
                root.getInt("startingMana"), root.getInt("heartHP"), List.of(root.get("waveIds").asStringArray()));
    }
    private static List<Cell> cells(JsonValue values) {
        if (values == null || !values.isArray()) throw new IllegalArgumentException("Expected cells array");
        List<Cell> cells = new ArrayList<>();
        for (JsonValue value : values) cells.add(new Cell(value.getInt("col"), value.getInt("row")));
        return cells;
    }
}
