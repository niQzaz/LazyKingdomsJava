package com.niqzaz.lazykingdoms.content;

import java.util.*;

/** Base six first. Specialist pages are independent of the number of elements. */
public final class RosterPages {
    private RosterPages(){}
    public static final int SIZE=6;
    private static final List<DefenderType> BASE=Arrays.stream(DefenderType.values())
            .filter(t->!t.flower()&&!t.specialist()).toList();
    private static final List<DefenderType> SPECIAL=Arrays.stream(DefenderType.values())
            .filter(DefenderType::specialist).toList();
    public static int count(){return 1+(SPECIAL.size()+SIZE-1)/SIZE;}
    public static int index(DefenderType type){return type.specialist()?1+SPECIAL.indexOf(type)/SIZE:0;}
    public static List<DefenderType> slimes(int page){
        if(page==0)return BASE;
        return slice(SPECIAL,page-1);
    }
    static <T> List<T> slice(List<T> items,int page){
        if(page<0||page>(items.size()-1)/SIZE||items.isEmpty())throw new IllegalArgumentException("Missing page");
        int start=page*SIZE;
        return items.subList(start,Math.min(start+SIZE,items.size()));
    }
    public static String next(int page){
        int n=(page+1)%count();
        return (n==0?"Базовые":"Особые")+"  "+(n+1)+"/"+count();
    }
}
