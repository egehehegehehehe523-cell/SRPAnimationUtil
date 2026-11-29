package dev.srpau;
import java.util.*;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
final class KeyChord {
    private final IntUnaryOperator canonical;
    private final IntPredicate modifier;
    private final Set<Integer> physical=new HashSet<>();
    private final SortedSet<Integer> peak=new TreeSet<>();
    private boolean fired;
    KeyChord(IntUnaryOperator canonical,IntPredicate modifier){this.canonical=canonical;this.modifier=modifier;}
    void clear(){physical.clear();peak.clear();fired=false;}
    SortedSet<Integer> event(int key,boolean pressed){
        if(key<=0)return null;
        if(pressed){
            if(physical.contains(key))return null;
            if(physical.isEmpty()||(fired&&physical.stream().allMatch(k->modifier.test(canonical.applyAsInt(k))))){
                peak.clear();for(int p:physical)peak.add(canonical.applyAsInt(p));fired=false;
            }
            physical.add(key);if(!fired)peak.add(canonical.applyAsInt(key));return null;
        }
        if(!physical.remove(key)||fired)return null;
        fired=true;return new TreeSet<>(peak);
    }
}
