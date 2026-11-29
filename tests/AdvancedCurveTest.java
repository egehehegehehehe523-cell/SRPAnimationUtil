package dev.srpau;
import java.util.*;
public final class AdvancedCurveTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] args){
        double[] d={1,-2,3};AdvancedCurve.Handles h=AdvancedCurve.Handles.defaults();
        for(AdvancedCurve.Mode m:AdvancedCurve.Mode.values()){
            if(m==AdvancedCurve.Mode.CATMULL)continue;
            List<AdvancedCurve.Basis> b=AdvancedCurve.scalar(m,h,d);
            double err=0;
            for(int i=0;i<=1000;i++){double t=i/1000D;err=Math.max(err,Math.abs(AdvancedCurve.evaluate(b,0,t)-AdvancedCurve.value(m,h,t)));}
            check(err<(m==AdvancedCurve.Mode.BOUNCE?.12:.025),m+" error "+err);
            check(Math.abs(AdvancedCurve.evaluate(b,1,1)+2)<1e-8,m+" endpoint");
        }
        List<AdvancedCurve.Basis> b=AdvancedCurve.catmull(d,new double[]{2,0,1},new double[]{-1,2,3});
        check(Math.abs(AdvancedCurve.evaluate(b,0,1)-1)<1e-8,"Catmull endpoint");
        check(Math.abs(AdvancedCurve.evaluate(b,0,.0001)/.0001-2)<.001,"Catmull initial tangent");
        check(Math.abs((1-AdvancedCurve.evaluate(b,0,.9999))/.0001+1)<.001,"Catmull final tangent");
        check(AdvancedCurve.evaluate(AdvancedCurve.scalar(AdvancedCurve.Mode.BACK,h,d),0,.7)>1,"overshoot");
        h=new AdvancedCurve.Handles(.2,-.4,.7,1.5);
        AdvancedCurve.Handles restored=AdvancedCurve.handles(AdvancedCurve.name(AdvancedCurve.Mode.BEZIER,h));
        check(restored.x1==h.x1&&restored.y2==h.y2,"handle metadata");
        double err=0;
        b=AdvancedCurve.scalar(AdvancedCurve.Mode.BEZIER,h,d);
        for(int i=0;i<=1000;i++){double t=i/1000D;err=Math.max(err,Math.abs(AdvancedCurve.evaluate(b,0,t)-AdvancedCurve.value(AdvancedCurve.Mode.BEZIER,h,t)));}
        check(err<.025,"custom bezier error "+err);
        System.out.println("Advanced curve tests passed");
    }
}
