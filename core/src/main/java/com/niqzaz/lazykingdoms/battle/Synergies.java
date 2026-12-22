package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.DevelopmentRules;
import com.niqzaz.lazykingdoms.world.Cell;
import java.util.*;

/** Immutable directed recipes. Resolve exactly one aura for a slime, without list-order dependence. */
public final class Synergies {
    public enum Effect {
        IGNITE("Поджог","Урон огнём в течение 3 сек."),
        CHAIN("Цепь","До двух дополнительных целей."),
        CRITICAL("Критический удар","30% шанс двойного урона."),
        EXPLOSION("Взрыв","Урон врагам рядом с целью."),
        VAMPIRISM("Исцеление","До 3 HP сердца за волну."),
        GOLD_VEIN("Золотая жила","Бонус за добивание, только при победе.");
        private final String title,description;
        Effect(String title,String description){this.title=title;this.description=description;}
        public String title(){return title;}
        public String description(){return description;}
    }
    public record Params(double ratio,int durationTicks,double radius,int maxTargets,double chance,double multiplier,int intervalTicks,int cap) {
        public Params {
            if(!Double.isFinite(ratio)||ratio<0||ratio>1||!Double.isFinite(radius)||radius<0||radius>10||
                    !Double.isFinite(chance)||chance<0||chance>1||!Double.isFinite(multiplier)||multiplier<0||multiplier>5||
                    durationTicks<0||durationTicks>1800||maxTargets<0||maxTargets>80||intervalTicks<0||intervalTicks>1800||cap<0||cap>999)
                throw new IllegalArgumentException("Invalid effect parameters");
        }
    }
    public record Rule(String id,DefenderType slime,DefenderType flower,Effect effect,int priority,Params params) {
        public Rule {
            if(id==null||!id.matches("[a-z][a-z0-9_]*")||slime==null||flower==null||slime.flower()||!flower.flower()||effect==null||params==null||priority<0||priority>1000)
                throw new IllegalArgumentException("Invalid recipe");
            boolean valid=switch(effect){
                case IGNITE -> params.ratio()>0&&params.durationTicks()>0;
                case CHAIN -> params.ratio()>0&&params.radius()>0&&params.maxTargets()>0&&params.maxTargets()<=2;
                case CRITICAL -> params.chance()>0&&params.multiplier()>1;
                case EXPLOSION -> params.ratio()>0&&params.radius()>0;
                case VAMPIRISM -> params.ratio()>0&&params.intervalTicks()>0&&params.cap()>0&&params.cap()<=3;
                case GOLD_VEIN -> params.ratio()>0&&params.cap()>0&&params.cap()<=50;
            };
            if(!valid)throw new IllegalArgumentException("Missing/invalid parameters for "+id);
        }
    }
    public record Link(PreparationBoard.Unit slime,PreparationBoard.Unit flower,Rule rule) {}
    private final List<Rule> rules;
    private final Map<DefenderType,Map<DefenderType,Rule>> byPair;
    public Synergies(List<Rule> rules) {
        this.rules=List.copyOf(rules);
        if(rules.isEmpty())throw new IllegalArgumentException("Empty synergy catalog");
        Set<String> ids=new HashSet<>();byPair=new EnumMap<>(DefenderType.class);
        for(var r:rules){
            if(!ids.add(r.id())||byPair.computeIfAbsent(r.slime(),k->new EnumMap<>(DefenderType.class)).putIfAbsent(r.flower(),r)!=null)
                throw new IllegalArgumentException("Duplicate recipe "+r.id());
        }
    }
    public List<Rule> rules(){return rules;}
    public static boolean adjacent(Cell a,Cell b) {
        return Math.max(Math.abs(a.col()-b.col()),Math.abs(a.row()-b.row()))==1;
    }
    private static int squared(Cell a,Cell b){int x=a.col()-b.col(),y=a.row()-b.row();return x*x+y*y;}
    private static final Comparator<Link> ORDER=Comparator.<Link>comparingInt(l->l.rule().priority()).reversed()
            .thenComparingInt(l->squared(l.slime().cell(),l.flower().cell()))
            .thenComparingInt(l->l.flower().cell().row()).thenComparingInt(l->l.flower().cell().col()).thenComparing(l->l.rule().id());
    public Map<Long,Link> resolve(List<PreparationBoard.Unit> units) {
        Map<Long,Link> result=new TreeMap<>();
        for(var slime:units) {
            if(slime.type().flower())continue;
            var pairs=byPair.get(slime.type());if(pairs==null)continue;
            Link best=null;
            for(var flower:units) {
                Rule rule=pairs.get(flower.type());
                if(rule==null||!adjacent(slime.cell(),flower.cell()))continue;
                Link link=new Link(slime,flower,rule);
                if(best==null||ORDER.compare(link,best)<0)best=link;
            }
            if(best!=null)result.put(slime.id(),best);
        }
        return Collections.unmodifiableMap(result);
    }
    /** The existing slime at a cell owns the preview link when a same-type copy upgrades it in place. */
    private static long previewId(List<PreparationBoard.Unit> units,DefenderType type,Cell cell,long movingId) {
        if(movingId>0) return movingId;
        if(type==null||type.flower()) return Long.MAX_VALUE;
        for(var u:units) if(u.cell().equals(cell)&&u.type()==type&&u.battleLevel()<DevelopmentRules.MAX_BATTLE_LEVEL) return u.id();
        return Long.MAX_VALUE;
    }
    /** Hypothetical board, never mutates mana or placement. */
    public Map<Long,Link> hypothetical(List<PreparationBoard.Unit> units,DefenderType type,Cell cell,long movingId) {
        if(type==null||cell==null)return resolve(units);
        long ghost=previewId(units,type,cell,movingId);
        PreparationBoard.Unit moved=movingId>0?units.stream().filter(u->u.id()==movingId).findFirst().orElse(null):null;
        var hypothetical=new ArrayList<PreparationBoard.Unit>();
        boolean replaced=false;
        for(var u:units) {
            if(u.id()==movingId) continue;
            if(movingId<=0&&!type.flower()&&u.id()==ghost&&u.cell().equals(cell)&&u.type()==type) {
                hypothetical.add(new PreparationBoard.Unit(u.id(),u.type(),u.cell(),u.paidMana()+type.cost(),
                        Math.min(DevelopmentRules.MAX_BATTLE_LEVEL,u.battleLevel()+1)));
                replaced=true;
            }else hypothetical.add(u);
        }
        if(!replaced) {
            // Moving keeps the unit's local level and cumulative investment; a new copy starts at level one.
            hypothetical.add(moved!=null?new PreparationBoard.Unit(ghost,moved.type(),cell,moved.paidMana(),moved.battleLevel())
                    :new PreparationBoard.Unit(ghost,type,cell,type.cost()));
        }
        return resolve(hypothetical);
    }
    public List<Link> preview(List<PreparationBoard.Unit> units,DefenderType type,Cell cell,long movingId) {
        if(type==null||cell==null)return List.of();
        long ghost=previewId(units,type,cell,movingId);
        return hypothetical(units,type,cell,movingId).values().stream().filter(l->l.slime().id()==ghost||l.flower().id()==ghost).toList();
    }
    public record Change(PreparationBoard.Unit slime,Link before,Link after) {}
    public List<Change> changes(List<PreparationBoard.Unit> units,DefenderType type,Cell cell,long movingId){
        var before=resolve(units);var after=hypothetical(units,type,cell,movingId);
        var keys=new TreeSet<Long>(before.keySet());keys.addAll(after.keySet());
        var result=new ArrayList<Change>();
        for(long id:keys){
            var old=before.get(id);var next=after.get(id);
            if(old!=null&&next!=null&&old.rule().equals(next.rule())&&old.flower().id()==next.flower().id()&&old.flower().cell().equals(next.flower().cell())&&old.slime().cell().equals(next.slime().cell()))continue;
            result.add(new Change(next!=null?next.slime():old.slime(),old,next));
        }
        return List.copyOf(result);
    }
}
