package dev.srpau;

import com.google.gson.Gson;
import me.ichun.mods.ichunutil.common.module.tabula.project.components.AnimationComponent;
import java.util.*;

/** Native sparse tracks; other channels, offsets, and opaque components are
 * retained. No alternate project format or GeckoLib runtime dependency. */
final class ChannelCurves {
    private static final Gson GSON=new Gson();
    private ChannelCurves(){}
    private static double[] v(AnimationComponent c,int ch,boolean off){return KeyframeRetime.values(c,ch,off);}
    private static boolean nz(double[] a){for(double d:a)if(d!=0)return true;return false;}
    private static boolean active(AnimationComponent c,int ch){return !c.hidden&&c.length>0&&(nz(v(c,ch,false))||nz(v(c,ch,true)));}
    private static AnimationComponent copy(AnimationComponent c){return GSON.fromJson(GSON.toJson(c),AnimationComponent.class);}
    private static boolean other(AnimationComponent c,int ch){
        if(c.opacityChange!=0||c.opacityOffset!=0)return true;
        for(int i=0;i<3;i++)if(i!=ch&&(nz(v(c,i,false))||nz(v(c,i,true))))return true;
        return false;
    }
    private static void keepOther(List<AnimationComponent> out,AnimationComponent c,int ch){
        if(!other(c,ch))return;
        AnimationComponent keep=copy(c);
        Arrays.fill(v(keep,ch,false),0);Arrays.fill(v(keep,ch,true),0);out.add(keep);
    }
    static boolean canReduce(List<AnimationComponent> track,int ch){
        if(track==null)return false;
        boolean any=false;
        for(AnimationComponent c:track)if(!c.hidden&&KeyframeRetime.markerTick(c,ch)>=0)return false;
        for(AnimationComponent c:track)if(active(c,ch)){
            any=true;
            // Discrete jumps and pre-existing nonlinear curves need a different fitter.
            if(c.startKey<0||(c.startKey!=0&&nz(v(c,ch,true)))||
               (nz(v(c,ch,false))&&CurveFit.Ease.identify(c.progressionCoords)!=CurveFit.Ease.LINEAR))return false;
        }
        return any;
    }
    static ArrayList<AnimationComponent> reduce(List<AnimationComponent> track,int ch,double[][] samples,double[] base,double tolerance){
        if(!canReduce(track,ch))throw new IllegalArgumentException("Not a linear sampled channel");
        ArrayList<AnimationComponent> out=new ArrayList<>();
        int end=0;
        for(AnimationComponent c:track){
            end=Math.max(end,c.startKey+c.length);
            if(active(c,ch))keepOther(out,c,ch);else out.add(c);
        }
        AnimationComponent initial=new AnimationComponent("Curve start",1,0);
        for(int k=0;k<3;k++)v(initial,ch,true)[k]=samples[0][k]-base[k];
        if(nz(v(initial,ch,true)))out.add(initial);
        for(CurveFit.Segment s:CurveFit.fit(samples,tolerance)){
            AnimationComponent c=new AnimationComponent(s.ease.label,s.end-s.start,s.start);
            for(int k=0;k<3;k++)v(c,ch,false)[k]=samples[s.end][k]-samples[s.start][k];
            if(!nz(v(c,ch,false)))continue;
            c.progressionCoords=s.ease.coords();out.add(c);
        }
        int newEnd=0;for(AnimationComponent c:out)newEnd=Math.max(newEnd,c.startKey+c.length);
        if(newEnd<end)out.add(new AnimationComponent("Duration",1,end-1));
        Collections.sort(out);
        return out;
    }
    static CurveFit.Ease incoming(List<AnimationComponent> track,int ch,int a,int b){
        CurveFit.Ease found=null;boolean any=false;
        for(AnimationComponent c:track)if(active(c,ch)&&nz(v(c,ch,false))&&c.startKey<b&&c.startKey+c.length>a){
            if(c.startKey!=a||c.startKey+c.length!=b)throw new IllegalArgumentException("Overlapping ramps; reduce first");
            CurveFit.Ease e=CurveFit.Ease.identify(c.progressionCoords);
            if(!any)found=e;else if(found!=e)found=null;
            any=true;
        }
        if(!any)throw new IllegalArgumentException("No incoming ramp");
        return found;
    }
    static ArrayList<AnimationComponent> ease(List<AnimationComponent> track,int ch,int a,int b,CurveFit.Ease ease){
        incoming(track,ch,a,b);
        ArrayList<AnimationComponent> out=new ArrayList<>();
        for(AnimationComponent c:track){
            if(!active(c,ch)||!nz(v(c,ch,false))||c.startKey!=a||c.startKey+c.length!=b){out.add(c);continue;}
            keepOther(out,c,ch);
            AnimationComponent changed=new AnimationComponent(ease.label,c.length,c.startKey);
            System.arraycopy(v(c,ch,true),0,v(changed,ch,true),0,3);
            System.arraycopy(v(c,ch,false),0,v(changed,ch,false),0,3);
            changed.progressionCoords=ease.coords();out.add(changed);
        }
        Collections.sort(out);return out;
    }

    static AdvancedCurve.Mode advancedMode(List<AnimationComponent> track,int ch,int a,int b){
        incoming(track,ch,a,b);
        AdvancedCurve.Mode found=null;
        for(AnimationComponent c:track)if(active(c,ch)&&nz(v(c,ch,false))&&c.startKey==a&&c.startKey+c.length==b){
            AdvancedCurve.Mode m=AdvancedCurve.mode(c.name);
            if(m!=null){if(found!=null&&found!=m)return AdvancedCurve.Mode.LINEAR;found=m;}
        }
        if(found!=null)return found;
        CurveFit.Ease e=incoming(track,ch,a,b);
        return e==null?AdvancedCurve.Mode.LINEAR:AdvancedCurve.Mode.values()[e.ordinal()];
    }
    static AdvancedCurve.Handles handles(List<AnimationComponent> track,int ch,int a,int b){
        for(AnimationComponent c:track)if(active(c,ch)&&c.startKey==a&&c.startKey+c.length==b&&AdvancedCurve.mode(c.name)==AdvancedCurve.Mode.BEZIER)
            return AdvancedCurve.handles(c.name);
        return AdvancedCurve.Handles.defaults();
    }
    static ArrayList<AnimationComponent> advanced(List<AnimationComponent> track,int ch,int a,int b,AdvancedCurve.Mode mode,
            AdvancedCurve.Handles handles,double[] m0,double[] m1){
        incoming(track,ch,a,b);
        ArrayList<AnimationComponent> out=new ArrayList<>();
        double[] delta=new double[3],offset=new double[3];
        for(AnimationComponent c:track){
            if(!active(c,ch)||!nz(v(c,ch,false))||c.startKey!=a||c.startKey+c.length!=b){out.add(c);continue;}
            keepOther(out,c,ch);
            for(int i=0;i<3;i++){delta[i]+=v(c,ch,false)[i];offset[i]+=v(c,ch,true)[i];}
        }
        List<AdvancedCurve.Basis> basis=mode==AdvancedCurve.Mode.CATMULL?AdvancedCurve.catmull(delta,m0,m1):AdvancedCurve.scalar(mode,handles,delta);
        if(nz(offset)){
            AnimationComponent start=new AnimationComponent("Curve offset",1,a);
            System.arraycopy(offset,0,v(start,ch,true),0,3);out.add(start);
        }
        for(AdvancedCurve.Basis part:basis)if(nz(part.delta)){
            AnimationComponent c=new AnimationComponent(AdvancedCurve.name(mode,handles),b-a,a);
            System.arraycopy(part.delta,0,v(c,ch,false),0,3);
            c.progressionCoords=part.coords;out.add(c);
        }
        Collections.sort(out);return out;
    }

    /** Replace only the selected channel, leaving unrelated transforms and
     * duration intact. Used by the explicit bake operation, not auto reduce. */
    static ArrayList<AnimationComponent> bake(List<AnimationComponent> track,int ch,double[][] samples,double[] base){
        ArrayList<AnimationComponent> out=new ArrayList<>();
        int end=0;for(AnimationComponent c:track){
            end=Math.max(end,c.startKey+c.length);
            if(!c.hidden&&KeyframeRetime.markerTick(c,ch)>=0)continue;
            if(active(c,ch))keepOther(out,c,ch);else out.add(c);
        }
        AnimationComponent start=new AnimationComponent("Baked start",1,0);
        for(int i=0;i<3;i++)v(start,ch,true)[i]=samples[0][i]-base[i];
        if(nz(v(start,ch,true)))out.add(start);
        for(int t=1;t<samples.length;t++){
            AnimationComponent c=new AnimationComponent("Baked "+t,1,t-1);
            for(int i=0;i<3;i++)v(c,ch,false)[i]=samples[t][i]-samples[t-1][i];
            if(nz(v(c,ch,false)))out.add(c);
        }
        int newEnd=0;for(AnimationComponent c:out)newEnd=Math.max(newEnd,c.startKey+c.length);
        if(newEnd<end)out.add(new AnimationComponent("Duration",1,end-1));
        Collections.sort(out);return out;
    }
    static ArrayList<AnimationComponent> deleteKey(List<AnimationComponent> track,int ch,int tick,double[] beforePose,double[] afterPose){
        NavigableSet<Integer> keys=KeyframeRetime.keys(track,ch);
        if(!keys.contains(tick))throw new IllegalArgumentException("Select a key");
        Integer prev=keys.lower(tick),next=keys.higher(tick);
        ArrayList<AnimationComponent> out=new ArrayList<>();
        int left=prev==null?tick:prev,right=next==null?tick:next;
        int end=0;double[] nextOffset=new double[3];
        for(AnimationComponent c:track){
            end=Math.max(end,c.startKey+c.length);
            if(!c.hidden&&KeyframeRetime.markerTick(c,ch)==tick)continue;
            if(!active(c,ch)){out.add(c);continue;}
            boolean ramp=nz(v(c,ch,false)),offset=nz(v(c,ch,true));
            int a=c.startKey,b=a+c.length;
            boolean overlaps=ramp&&a<right&&b>left;
            if(overlaps&&(a<left||b>right))throw new IllegalArgumentException("Overlapping curves: reduce or bake first");
            boolean removeRamp=overlaps,removeOffset=offset&&a==tick;
            if(!removeRamp&&!removeOffset){
                if(offset&&next!=null&&a==next)for(int k=0;k<3;k++)nextOffset[k]+=v(c,ch,true)[k];
                out.add(c);continue;
            }
            // Preserve every other channel and any offset at the retained start.
            AnimationComponent keep=copy(c);
            if(removeRamp)Arrays.fill(v(keep,ch,false),0);
            if(removeOffset)Arrays.fill(v(keep,ch,true),0);
            if(other(keep,ch)||nz(v(keep,ch,false))||nz(v(keep,ch,true)))out.add(keep);
        }
        if(prev!=null&&next!=null){
            AnimationComponent ramp=new AnimationComponent("Joined linear keys",next-prev,prev);
            for(int k=0;k<3;k++)v(ramp,ch,false)[k]=afterPose[k]-beforePose[k]-nextOffset[k];
            if(nz(v(ramp,ch,false)))out.add(ramp);else{out.add(KeyframeRetime.marker(ch,prev));out.add(KeyframeRetime.marker(ch,next));}
        }
        int newEnd=0;for(AnimationComponent c:out)newEnd=Math.max(newEnd,c.startKey+c.length);
        if(newEnd<end)out.add(new AnimationComponent("Duration",1,end-1));
        Collections.sort(out);return out;
    }
}
