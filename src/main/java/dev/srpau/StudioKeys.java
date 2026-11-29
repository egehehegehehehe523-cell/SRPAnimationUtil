package dev.srpau;

import org.lwjgl.input.Keyboard;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Release-triggered exact chords. The first key of a multi-key chord does not
 * fire its single-key action while the other keys are still being pressed. */
final class StudioKeys {
    enum Action {
        MOVE("Move","G"), ROTATE("Rotate","R"), SCALE("Scale","S"), X("Axis X","X"), Y("Axis Y","Y"), Z("Axis Z","Z"),
        PLAY("Play / pause","SPACE"), KEY("Set key / apply","RETURN"), PREV("Previous tick","LEFT"), NEXT("Next tick","RIGHT"),
        NUDGE_LEFT("Move key earlier","LSHIFT+LEFT"), NUDGE_RIGHT("Move key later","LSHIFT+RIGHT"),
        UNDO("Undo","LCONTROL+Z"), REDO("Redo","LCONTROL+Y"), REDO_ALT("Redo alternative","LCONTROL+LSHIFT+Z"),
        GRAPH("Graph","F6"), HIDE("Hide / unhide","H"), SHOW_ALL("Show all","LSHIFT+H"),
        MODEL("Model mode","F1"), PAINT("Paint mode","F2"), ANIMATE("Animate mode","F3"),
        FIT("Fit viewport","F"), SAVE("Save project","LCONTROL+S"), COPY("Copy selection","LCONTROL+C"),
        CUT("Cut selection","LCONTROL+X"), PASTE("Paste selection","LCONTROL+V"),
        DELETE("Delete cube / clip","DELETE"), DUPLICATE("Duplicate cube / clip","LCONTROL+D"),
        ANIMATION_TOOLS("Animation tools","F4"), DELETE_KEY("Delete animation key","BACK"), MIRROR_KEY("Mirror pasted pose",""), BAKE("Bake channel",""),
        PROJECTS("Projects","LCONTROL+TAB"), NEW_PROJECT("New project","LCONTROL+N"), OPEN_PROJECT("Open project","LCONTROL+O"), SAVE_AS("Save as","LCONTROL+LSHIFT+S"), EXPORT("Export project",""),
        EXIT("Back / cancel","ESCAPE"), REDUCE("Reduce channel",""), REDUCE_ALL("Reduce clip",""),
        EASE("Cycle easing",""), SHORTCUTS("Shortcut settings",""), NEW_CUBE("New cube",""), NEW_BONE("New bone","");
        final String label,defaults;
        Action(String label,String defaults){this.label=label;this.defaults=defaults;}
    }
    private final File file;
    private final EnumMap<Action,SortedSet<Integer>> map=new EnumMap<>(Action.class);
    private final SortedSet<Integer> down=new TreeSet<>(),peak=new TreeSet<>();
    private boolean fired;
    private static boolean modifier(int k){return k==Keyboard.KEY_LCONTROL||k==Keyboard.KEY_LSHIFT||k==Keyboard.KEY_LMENU||k==Keyboard.KEY_LMETA||k==Keyboard.KEY_RMETA;}
    StudioKeys(File root){
        file=new File(root,"config/srpau-shortcuts.properties");reload();
    }
    void reload(){reset();
        Properties p=new Properties();
        try(InputStream in=new FileInputStream(file)){p.load(in);for(Action a:Action.values())if(p.containsKey(a.name()))map.put(a,parse(p.getProperty(a.name())));}catch(IOException ignored){}
    }
    static int canonical(int k){
        if(k==Keyboard.KEY_RCONTROL)return Keyboard.KEY_LCONTROL;
        if(k==Keyboard.KEY_RSHIFT)return Keyboard.KEY_LSHIFT;
        if(k==Keyboard.KEY_RMENU)return Keyboard.KEY_LMENU;
        return k;
    }
    static SortedSet<Integer> parse(String s){
        SortedSet<Integer> r=new TreeSet<>();
        if(s!=null&&!s.isEmpty())for(String part:s.split("\\+")){int k=Keyboard.getKeyIndex(part);if(k>0)r.add(canonical(k));}
        return r;
    }
    static String format(Collection<Integer> c){
        StringJoiner s=new StringJoiner("+");for(int k:c)s.add(Keyboard.getKeyName(k));return s.toString();
    }
    String label(Action a){String s=format(map.get(a));return s.isEmpty()?"Unbound":s;}
    String defaults(Action a){return a.defaults.isEmpty()?"Unbound":a.defaults;}
    Action conflict(Action a,Collection<Integer> chord){if(chord.isEmpty())return null;for(Action x:Action.values())if(x!=a&&map.get(x).equals(new TreeSet<>(chord)))return x;return null;}
    void assign(Action a,Collection<Integer> chord){map.put(a,new TreeSet<>(chord));save();}
    void reset(){for(Action a:Action.values())map.put(a,parse(a.defaults));}
    void save(){
        Properties p=new Properties();for(Action a:Action.values())p.setProperty(a.name(),format(map.get(a)));
        try{Files.createDirectories(file.toPath().getParent());Path tmp=Files.createTempFile(file.toPath().getParent(),"srpau-keys-",".tmp");
            try(OutputStream out=Files.newOutputStream(tmp)){p.store(out,"SRPAnimationUtil studio shortcuts");}
            try{Files.move(tmp,file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,file.toPath(),StandardCopyOption.REPLACE_EXISTING);}
        }catch(IOException ex){org.apache.logging.log4j.LogManager.getLogger("SRPAnimationUtil").warn("Could not save shortcuts",ex);}
    }
    void clear(){down.clear();peak.clear();fired=false;}
    SortedSet<Integer> event(int key,boolean pressed){
        if(key<=0)return null;key=canonical(key);
        if(pressed){if(down.isEmpty()||(fired&&down.stream().allMatch(StudioKeys::modifier))){peak.clear();peak.addAll(down);fired=false;}if(down.add(key)&&!fired)peak.add(key);return null;}
        if(!down.remove(key)||fired)return null;
        fired=true;return new TreeSet<>(peak);
    }
    Action match(Collection<Integer> chord){if(chord==null||chord.isEmpty())return null;for(Action a:Action.values())if(map.get(a).equals(chord))return a;return null;}
}
