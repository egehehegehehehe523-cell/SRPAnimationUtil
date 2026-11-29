package dev.srpau;

import java.util.ArrayDeque;
import java.util.Deque;

/** Bounded session-local command history. Store changed tracks only, not
 * entire models/textures or native sampled animation libraries. */
final class EditHistory {
    private static final int LIMIT=64;
    private static final long BYTE_LIMIT=64L*1024*1024;
    private long bytes;
    private static final class Entry {
        final Runnable undo,redo;final long weight;
        Entry(Runnable undo,Runnable redo,long weight){this.undo=undo;this.redo=redo;this.weight=weight;}
    }
    private final Deque<Entry> past=new ArrayDeque<>(),future=new ArrayDeque<>();
    boolean canUndo(){return !past.isEmpty();}
    boolean canRedo(){return !future.isEmpty();}
    void record(Runnable undo,Runnable redo){
        record(undo,redo,0);
    }
    void record(Runnable undo,Runnable redo,long weight){
        for(Entry e:future)bytes-=e.weight;future.clear();
        past.addLast(new Entry(undo,redo,Math.max(0,weight)));bytes+=Math.max(0,weight);
        while(past.size()>LIMIT||(bytes>BYTE_LIMIT&&past.size()>1))bytes-=past.removeFirst().weight;
    }
    boolean undo(){
        if(!canUndo())return false;
        Entry e=past.removeLast();e.undo.run();future.addLast(e);return true;
    }
    boolean redo(){
        if(!canRedo())return false;
        Entry e=future.removeLast();e.redo.run();past.addLast(e);return true;
    }
}
