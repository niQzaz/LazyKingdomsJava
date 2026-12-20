package com.niqzaz.lazykingdoms.world;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Immutable validated map geometry, shared by authored and future seeded levels. */
public final class Grid {
    private final int width, height;
    private final List<Cell> route;
    private final Set<Cell> road, blocked;
    public Grid(int width, int height, List<Cell> route, Set<Cell> blocked) {
        if (width < 2 || height < 2 || width > 128 || height > 128)
            throw new IllegalArgumentException("Invalid grid dimensions");
        this.width = width;
        this.height = height;
        this.route = List.copyOf(route);
        this.blocked = Set.copyOf(blocked);
        if (this.route.size() < 2 || !border(this.route.get(0)) || !border(this.route.get(this.route.size()-1)))
            throw new IllegalArgumentException("Route must start and finish on map boundaries");
        Set<Cell> seen = new HashSet<>();
        Cell previous = null;
        for (Cell cell : this.route) {
            if (!contains(cell) || !seen.add(cell) || (previous != null &&
                    Math.abs(cell.col()-previous.col()) + Math.abs(cell.row()-previous.row()) != 1))
                throw new IllegalArgumentException("Invalid route cell: " + cell);
            previous = cell;
        }
        for (Cell cell : this.blocked)
            if (!contains(cell) || seen.contains(cell)) throw new IllegalArgumentException("Invalid obstacle: " + cell);
        road = Set.copyOf(seen);
    }
    public int width() { return width; }
    public int height() { return height; }
    public List<Cell> route() { return route; }
    public Set<Cell> blocked() { return blocked; }
    public boolean contains(Cell c) {
        return c != null && c.col() >= 0 && c.row() >= 0 && c.col() < width && c.row() < height;
    }
    private boolean border(Cell c) {
        return contains(c) && (c.col()==0 || c.row()==0 || c.col()==width-1 || c.row()==height-1);
    }
    public boolean road(Cell c) { return road.contains(c); }
    public boolean buildable(Cell c) { return contains(c) && !road(c) && !blocked.contains(c); }

    public record RoutePoint(double col, double row) {}
    public double routeLength() { return route.size()-1; }
    /** Distance in cell lengths; centred positions; clamps at entry and heart. */
    public RoutePoint positionAt(double distance) {
        if (!Double.isFinite(distance)) throw new IllegalArgumentException("Non-finite distance");
        double d = Math.max(0, Math.min(routeLength(), distance));
        int index = Math.min((int)Math.floor(d), route.size()-2);
        double t = d-index;
        Cell a = route.get(index), b = route.get(index+1);
        return new RoutePoint(a.col()+0.5+(b.col()-a.col())*t, a.row()+0.5+(b.row()-a.row())*t);
    }
}
