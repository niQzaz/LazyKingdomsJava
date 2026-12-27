package com.niqzaz.lazykingdoms.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Immutable validated map geometry. Each route is a prescribed, orthogonal path to one heart. */
public final class Grid {
    public static final int MAX_ROUTES=3;
    private final int width, height;
    private final List<List<Cell>> routes;
    private final List<Cell> roadCells;
    private final List<RoadEdge> roadEdges;
    private final Set<Cell> road, blocked;
    private final List<Cell> entries;
    private final Cell goal;
    public record RoadEdge(Cell from,Cell to) {}

    /** Original single-route maps and generated challenges. */
    public Grid(int width,int height,List<Cell> route,Set<Cell> blocked){
        this(List.of(route),width,height,blocked);
    }
    public static Grid withRoutes(int width,int height,List<List<Cell>> routes,Set<Cell> blocked){
        return new Grid(routes,width,height,blocked);
    }
    private Grid(List<List<Cell>> paths,int width,int height,Set<Cell> blocked){
        if(width<2||height<2||width>128||height>128)
            throw new IllegalArgumentException("Invalid grid dimensions");
        if(paths==null||paths.isEmpty()||paths.size()>MAX_ROUTES)
            throw new IllegalArgumentException("Invalid route count");
        this.width=width;this.height=height;
        this.blocked=Set.copyOf(blocked);
        var copied=new ArrayList<List<Cell>>();
        var starts=new LinkedHashSet<Cell>();
        var tiles=new LinkedHashSet<Cell>();
        var edges=new LinkedHashSet<RoadEdge>();
        Cell finish=null;
        for(var path:paths){
            var route=List.copyOf(path);
            if(route.size()<2||!border(route.get(0))||!border(route.get(route.size()-1)))
                throw new IllegalArgumentException("Route must start and finish on map boundaries");
            if(!starts.add(route.get(0)))throw new IllegalArgumentException("Duplicate entry");
            var end=route.get(route.size()-1);
            if(finish==null)finish=end;
            else if(!finish.equals(end))throw new IllegalArgumentException("Routes must share one heart");
            Set<Cell> seen=new HashSet<>();
            Cell previous=null;
            for(var cell:route){
                if(!contains(cell)||!seen.add(cell)||(previous!=null&&
                        Math.abs(cell.col()-previous.col())+Math.abs(cell.row()-previous.row())!=1))
                    throw new IllegalArgumentException("Invalid route cell: "+cell);
                tiles.add(cell);
                if(previous!=null)edges.add(new RoadEdge(previous,cell));
                previous=cell;
            }
            copied.add(route);
        }
        // A route may join or branch, but must never run through a different spawn gate.
        for(var path:copied)for(int i=1;i<path.size();i++)
            if(starts.contains(path.get(i)))throw new IllegalArgumentException("Route crosses an entry");
        for(var cell:this.blocked)
            if(!contains(cell)||tiles.contains(cell))throw new IllegalArgumentException("Invalid obstacle: "+cell);
        routes=List.copyOf(copied);entries=List.copyOf(starts);goal=finish;
        road=Set.copyOf(tiles);roadCells=List.copyOf(tiles);roadEdges=List.copyOf(edges);
    }

    public int width(){return width;}
    public int height(){return height;}
    /** Compatibility accessor for single-route callers. */
    public List<Cell> route(){return route(0);}
    public List<Cell> route(int routeIndex){return routes.get(routeIndex);}
    public List<List<Cell>> routes(){return routes;}
    public int routeCount(){return routes.size();}
    public List<Cell> entries(){return entries;}
    public Cell goal(){return goal;}
    public List<Cell> roadCells(){return roadCells;}
    public List<RoadEdge> roadEdges(){return roadEdges;}
    public Set<Cell> blocked(){return blocked;}
    public boolean contains(Cell c){
        return c!=null&&c.col()>=0&&c.row()>=0&&c.col()<width&&c.row()<height;
    }
    private boolean border(Cell c){
        return contains(c)&&(c.col()==0||c.row()==0||c.col()==width-1||c.row()==height-1);
    }
    public boolean road(Cell c){return c!=null&&road.contains(c);}
    public boolean buildable(Cell c){return contains(c)&&!road(c)&&!blocked.contains(c);}

    public record RoutePoint(double col,double row){}
    public double routeLength(){return routeLength(0);}
    public double routeLength(int routeIndex){return route(routeIndex).size()-1;}
    public RoutePoint positionAt(double distance){return positionAt(0,distance);}
    /** Distance in cell lengths on the enemy's own route; clamps at its entry and the shared heart. */
    public RoutePoint positionAt(int routeIndex,double distance){
        if(!Double.isFinite(distance))throw new IllegalArgumentException("Non-finite distance");
        var route=route(routeIndex);
        double d=Math.max(0,Math.min(route.size()-1,distance));
        int index=Math.min((int)Math.floor(d),route.size()-2);
        double t=d-index;
        Cell a=route.get(index),b=route.get(index+1);
        return new RoutePoint(a.col()+0.5+(b.col()-a.col())*t,a.row()+0.5+(b.row()-a.row())*t);
    }
}
