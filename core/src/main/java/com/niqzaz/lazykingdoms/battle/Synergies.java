package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.DevelopmentRules;
import com.niqzaz.lazykingdoms.world.Cell;
import java.util.*;

/**
 * Immutable directed recipes and the M2 dual-aura resolver.
 *
 * <p>For every slime the nearest eight-neighbour flowers are ranked by
 * priority descending, distance squared ascending, flower row, flower column and rule id.
 * At most {@code maxActive} auras are accepted. An accepted aura must have a unique effect id
 * and must not share a group with an already accepted aura (for example {@code chain} and
 * {@code explosion} both live in the {@code secondary} group). The resolver never depends on
 * the order of the input unit list.</p>
 */
public final class Synergies {
    public enum Effect {
        IGNITE("Поджог","Урон огнём в течение 3 сек."),
        CHAIN("Цепь","До двух дополнительных целей."),
        CRITICAL("Критический удар","30% шанс двойного урона."),
        EXPLOSION("Взрыв","Урон врагам рядом с целью."),
        VAMPIRISM("Исцеление","До 3 HP сердца за волну."),
        GOLD_VEIN("Золотая жила","Бонус за добивание, только при победе."),
        PURE_RESONANCE("Чистый резонанс","+25% базового урона и +10% радиуса."),
        // Form effects are catalogued for LK-07A.3b; the .3a resolver never activates them.
        STEAM("Кипение","Перегрев: поджог усиливает урон по цели."),
        ASH("Затмение","Пепел гасит вспышку и замедляет восстановление."),
        PRISM("Преломление","Часть урона отражается в соседнюю цель."),
        WHIRLPOOL("Водоворот","Стягивает и замедляет врагов рядом с целью."),
        WILDFIRE("Пожар","Поджог перекидывается на соседей."),
        GROVE("Цветение","Лечение усиливает соседних защитников."),
        SPORE("Ядовитые тернии","Яд наносит урон и ослабляет броню."),
        STORM("Грозовые корни","Цепь бьёт чаще и дальше."),
        PLASMA("Плазма","Крит поджигает цель."),
        SOLAR_FLARE("Солнечная вспышка","Взрыв расширяется и ослепляет."),
        WITHER("Поглощение","Часть добитого урона возвращается маной."),
        SHADOW_BIND("Теневая молния","Молния связывает цель с соседями.");
        private final String title,description;
        Effect(String title,String description){this.title=title;this.description=description;}
        public String title(){return title;}
        public String description(){return description;}
        public boolean form(){return ordinal()>=PURE_RESONANCE.ordinal()+1;}
    }
    /** Which contract the resolver violated for a candidate aura. */
    public enum Reason { CAP_REACHED, DUPLICATE_EFFECT, GROUP_CONFLICT, NO_RECIPE }

    public record Params(double ratio,int durationTicks,double radius,int maxTargets,double chance,double multiplier,
                         int intervalTicks,int cap,double damageBonus,double radiusBonus) {
        public Params(double ratio,int durationTicks,double radius,int maxTargets,double chance,double multiplier,int intervalTicks,int cap) {
            this(ratio,durationTicks,radius,maxTargets,chance,multiplier,intervalTicks,cap,0,0);
        }
        public Params {
            if(!Double.isFinite(ratio)||ratio<0||ratio>1||!Double.isFinite(radius)||radius<0||radius>10||
                    !Double.isFinite(chance)||chance<0||chance>1||!Double.isFinite(multiplier)||multiplier<0||multiplier>5||
                    durationTicks<0||durationTicks>1800||maxTargets<0||maxTargets>80||intervalTicks<0||intervalTicks>1800||cap<0||cap>999||
                    !Double.isFinite(damageBonus)||damageBonus<0||damageBonus>5||!Double.isFinite(radiusBonus)||radiusBonus<0||radiusBonus>5)
                throw new IllegalArgumentException("Invalid effect parameters");
        }
    }
    public record Rule(String id,DefenderType slime,DefenderType flower,String effectId,String group,Effect effect,int priority,
                       Params params,int tier,boolean legacy) {
        /** Compatibility constructor for v1 recipes. */
        public Rule(String id,DefenderType slime,DefenderType flower,Effect effect,int priority,Params params) {
            this(id,slime,flower,defaultEffectId(effect),defaultGroup(effect),effect,priority,params,0,true);
        }
        public Rule {
            if(id==null||!id.matches("[a-z][a-z0-9_]*")||slime==null||flower==null||slime.flower()||!flower.flower()||
                    effectId==null||!effectId.matches("[a-z][a-z0-9_]*")||group==null||!group.matches("[a-z][a-z0-9_]*")||
                    effect==null||params==null||priority<0||priority>1000||tier<0||tier>3)
                throw new IllegalArgumentException("Invalid recipe");
            if(!defaultEffectId(effect).equals(effectId))throw new IllegalArgumentException("Effect id mismatch for "+id);
            boolean valid=switch(effect){
                case IGNITE -> params.ratio()>0&&params.durationTicks()>0;
                case CHAIN -> params.ratio()>0&&params.radius()>0&&params.maxTargets()>0&&params.maxTargets()<=2;
                case CRITICAL -> params.chance()>0&&params.multiplier()>1;
                case EXPLOSION -> params.ratio()>0&&params.radius()>0&&params.maxTargets()>0&&params.maxTargets()<=4;
                case VAMPIRISM -> params.ratio()>0&&params.intervalTicks()>0&&params.cap()>0&&params.cap()<=3;
                case GOLD_VEIN -> params.ratio()>0&&params.cap()>0&&params.cap()<=50;
                case PURE_RESONANCE -> params.damageBonus()>0&&params.radiusBonus()>=0;
                default -> false; // form effects are not active in LK-07A.3a
            };
            if(!valid)throw new IllegalArgumentException("Missing/invalid parameters for "+id);
        }
    }
    public record Link(PreparationBoard.Unit slime,PreparationBoard.Unit flower,Rule rule) {}
    public record Rejection(long slimeId,DefenderType flower,Cell flowerCell,Reason reason) {}
    public record ActiveAuras(List<Link> links,List<Rejection> rejections) {
        public ActiveAuras {
            links=List.copyOf(links);rejections=List.copyOf(rejections);
        }
        public static final ActiveAuras NONE=new ActiveAuras(List.of(),List.of());
        public boolean has(Effect effect){return links.stream().anyMatch(l->l.rule().effect()==effect);}
        public List<Rule> rules(){return links.stream().map(Link::rule).toList();}
        public Link first(Effect effect){return links.stream().filter(l->l.rule().effect()==effect).findFirst().orElse(null);}
        public List<Reason> reasons(){return rejections.stream().map(Rejection::reason).toList();}
    }
    public record Change(PreparationBoard.Unit slime,List<Link> before,List<Link> after) {
        public Change { before=List.copyOf(before);after=List.copyOf(after); }
        /** Compatibility view: the first lost or gained link. */
        public Link primaryBefore(){return before.isEmpty()?null:before.get(0);}
        public Link primaryAfter(){return after.isEmpty()?null:after.get(0);}
    }
    public static String defaultEffectId(Effect effect){return effect.name().toLowerCase(Locale.ROOT);}
    public static String defaultGroup(Effect effect){
        return switch(effect){
            case IGNITE -> "burn";
            case CHAIN,EXPLOSION -> "secondary";
            case CRITICAL -> "crit";
            case VAMPIRISM -> "heal";
            case GOLD_VEIN -> "gold";
            case PURE_RESONANCE -> "affinity";
            default -> "form_"+defaultEffectId(effect);
        };
    }
    private final List<Rule> rules;
    private final int maxActive;
    private final Map<String,String> effectGroups;
    private final String ruleSetId;
    private final Map<DefenderType,Map<DefenderType,Rule>> byPair;

    public Synergies(List<Rule> rules) { this(rules,1,Map.of(),"legacy-v1"); }
    public Synergies(List<Rule> rules,int maxActive,Map<String,String> declaredGroups,String ruleSetId) {
        this.rules=List.copyOf(rules);
        if(rules.isEmpty())throw new IllegalArgumentException("Empty synergy catalog");
        if(maxActive<1||maxActive>2)throw new IllegalArgumentException("Invalid maxActive");
        this.maxActive=maxActive;this.ruleSetId=Objects.requireNonNull(ruleSetId);
        var knownGroups=new LinkedHashMap<String,String>();
        if(declaredGroups!=null)declaredGroups.forEach((k,v)->{if(k!=null&&v!=null)knownGroups.put(k,v);});
        for(Effect e:Effect.values())knownGroups.putIfAbsent(defaultGroup(e),defaultGroup(e));
        byPair=new EnumMap<>(DefenderType.class);
        Set<String> ids=new HashSet<>();
        for(var r:rules){
            if(!ids.add(r.id())||byPair.computeIfAbsent(r.slime(),k->new EnumMap<>(DefenderType.class)).putIfAbsent(r.flower(),r)!=null)
                throw new IllegalArgumentException("Duplicate recipe "+r.id());
            if(!knownGroups.containsKey(r.group()))
                throw new IllegalArgumentException("Unknown group "+r.group());
        }
        this.effectGroups=Map.copyOf(knownGroups);
    }
    public List<Rule> rules(){return rules;}
    public int maxActive(){return maxActive;}
    public String ruleSetId(){return ruleSetId;}
    public Set<String> groups(){return effectGroups.keySet();}
    public static boolean adjacent(Cell a,Cell b) {
        return Math.max(Math.abs(a.col()-b.col()),Math.abs(a.row()-b.row()))==1;
    }
    private static int squared(Cell a,Cell b){int x=a.col()-b.col(),y=a.row()-b.row();return x*x+y*y;}
    private static final Comparator<Link> ORDER=Comparator.<Link>comparingInt(l->l.rule().priority()).reversed()
            .thenComparingInt(l->squared(l.slime().cell(),l.flower().cell()))
            .thenComparingInt(l->l.flower().cell().row()).thenComparingInt(l->l.flower().cell().col())
            .thenComparing(l->l.rule().id());

    /** Resolve all auras. The result is keyed and ordered by slime id, independent of input order. */
    public Map<Long,ActiveAuras> resolve(List<PreparationBoard.Unit> units) {
        var ordered=new ArrayList<>(units);
        ordered.sort(Comparator.comparingLong(PreparationBoard.Unit::id));
        Map<Long,ActiveAuras> result=new TreeMap<>();
        for(var slime:ordered){
            if(slime.type().flower())continue;
            var pairs=byPair.get(slime.type().element());
            var links=new ArrayList<Link>();
            var rejections=new ArrayList<Rejection>();
            for(var flower:ordered){
                if(!flower.type().flower()||!adjacent(slime.cell(),flower.cell()))continue;
                Rule rule=pairs==null?null:pairs.get(flower.type());
                if(rule==null){rejections.add(new Rejection(slime.id(),flower.type(),flower.cell(),Reason.NO_RECIPE));continue;}
                links.add(new Link(slime,flower,rule));
            }
            if(links.isEmpty()){
                if(!rejections.isEmpty())result.put(slime.id(),new ActiveAuras(List.of(),rejections));
                continue;
            }
            links.sort(ORDER);
            var accepted=new ArrayList<Link>();var usedEffects=new HashSet<String>();var usedGroups=new HashSet<String>();
            var rejected=new ArrayList<Rejection>();
            for(var link:links){
                if(accepted.size()>=maxActive){rejected.add(new Rejection(slime.id(),link.flower().type(),link.flower().cell(),Reason.CAP_REACHED));continue;}
                if(usedEffects.contains(link.rule().effectId())){rejected.add(new Rejection(slime.id(),link.flower().type(),link.flower().cell(),Reason.DUPLICATE_EFFECT));continue;}
                String group=link.rule().group();
                if(usedGroups.contains(group)){rejected.add(new Rejection(slime.id(),link.flower().type(),link.flower().cell(),Reason.GROUP_CONFLICT));continue;}
                usedEffects.add(link.rule().effectId());usedGroups.add(group);
                accepted.add(link);
            }
            // Keep the catalog order of accepted links (already priority sorted) and expose all rejections.
            rejections.addAll(rejected);
            result.put(slime.id(),new ActiveAuras(accepted,rejections));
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
    public Map<Long,ActiveAuras> hypothetical(List<PreparationBoard.Unit> units,DefenderType type,Cell cell,long movingId) {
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
        var result=new ArrayList<Link>();
        for(var a:hypothetical(units,type,cell,movingId).values())
            for(var l:a.links())if(l.slime().id()==ghost||l.flower().id()==ghost)result.add(l);
        return List.copyOf(result);
    }
    private static boolean sameLink(Link a,Link b){
        // Link identity is slime + flower + recipe. A move that keeps adjacency does not lose the aura.
        return a.rule().id().equals(b.rule().id())&&a.slime().id()==b.slime().id()&&a.flower().id()==b.flower().id();
    }
    private static boolean sameLinks(List<Link> a,List<Link> b){
        if(a.size()!=b.size())return false;
        for(int i=0;i<a.size();i++)if(!sameLink(a.get(i),b.get(i)))return false;
        return true;
    }
    public List<Change> changes(List<PreparationBoard.Unit> units,DefenderType type,Cell cell,long movingId){
        var before=resolve(units);var after=hypothetical(units,type,cell,movingId);
        var keys=new TreeSet<Long>(before.keySet());keys.addAll(after.keySet());
        var result=new ArrayList<Change>();
        for(long id:keys){
            var oldA=before.get(id);var newA=after.get(id);
            var oldLinks=oldA==null?List.<Link>of():oldA.links();
            var newLinks=newA==null?List.<Link>of():newA.links();
            if(sameLinks(oldLinks,newLinks))continue;
            var slime=newLinks.isEmpty()?oldLinks.get(0).slime():newLinks.get(0).slime();
            result.add(new Change(slime,oldLinks,newLinks));
        }
        return List.copyOf(result);
    }
    /** Total base-damage and range multipliers granted by pure resonance auras. */
    public static double damageMultiplier(ActiveAuras auras){
        if(auras==null)return 1;
        double m=1;for(var l:auras.links())if(l.rule().effect()==Effect.PURE_RESONANCE)m*=1+l.rule().params().damageBonus();
        return m;
    }
    public static double radiusMultiplier(ActiveAuras auras){
        if(auras==null)return 1;
        double m=1;for(var l:auras.links())if(l.rule().effect()==Effect.PURE_RESONANCE)m*=1+l.rule().params().radiusBonus();
        return m;
    }
    /**
     * One-entry board cache keyed by {@code layoutRevision} and {@code boardRevision}.
     * Layout changes (place, merge, move, sell) and phase changes invalidate it; repeating
     * {@link #resolve(PreparationBoard)} while neither revision changed returns the same map.
     */
    public static final class RevisionCache {
        private final Synergies catalog;
        private long layout=Long.MIN_VALUE, boardRevision=Long.MIN_VALUE;
        private Map<Long,ActiveAuras> value=Map.of();
        public RevisionCache(Synergies catalog){this.catalog=Objects.requireNonNull(catalog);}
        public Map<Long,ActiveAuras> resolve(PreparationBoard board){
            if(board.layoutRevision()!=layout||board.boardRevision()!=boardRevision){
                value=catalog.resolve(board.snapshot().units());
                layout=board.layoutRevision();boardRevision=board.boardRevision();
            }
            return value;
        }
        public long layoutRevision(){return layout;}
        public long boardRevision(){return boardRevision;}
        public void invalidate(){layout=boardRevision=Long.MIN_VALUE;value=Map.of();}
    }
}
