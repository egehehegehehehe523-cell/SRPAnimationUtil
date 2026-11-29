package dev.srpau;
import java.util.*;
public final class StudioCoreTest{
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        KeyChord c=new KeyChord(x->x==9?1:x,x->x==1);
        check(c.event(2,true)==null&&c.event(3,true)==null,"no early single-key action");
        check(c.event(3,false).equals(new TreeSet<>(Arrays.asList(2,3))),"ordinary key chord");
        check(c.event(2,false)==null,"one dispatch");
        c.event(9,true);c.event(2,true);check(c.event(2,false).equals(new TreeSet<>(Arrays.asList(1,2))),"canonical modifier");
        c.event(3,true);check(c.event(3,false).equals(new TreeSet<>(Arrays.asList(1,3))),"held modifier repeat");c.clear();
        int[][] uv=UVPacking.pack(8,8,new int[][]{{4,4},{4,4},{8,4}});check(uv!=null,"fits");
        check(UVPacking.pack(4,4,new int[][]{{8,1}})==null,"reject oversized");
        double[] m={0,-2,0,3,2,0,0,4,0,0,2,5,0,0,0,1};
        ModelTransform.TRS t=ModelTransform.decompose(m);check(Math.abs(t.rotation[2]-90)<1e-6&&t.scale[0]==2&&t.position[0]==3,"decompose");
        double[] inv=ModelTransform.inverse(m);check(Math.abs(inv[3]+2)<1e-9&&Math.abs(inv[7]-1.5)<1e-9,"inverse");
        boolean rejected=false;try{ModelTransform.decompose(new double[]{1,1,0,0,0,1,0,0,0,0,1,0,0,0,0,1});}catch(IllegalArgumentException e){rejected=true;}check(rejected,"reject shear");
    }
}
