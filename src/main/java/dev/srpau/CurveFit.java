package dev.srpau;

import java.util.*;

/** Sparse fit of a piecewise-linear sampled channel. Each segment shares one
 * monotone easing across XYZ, exactly as a native Tabula component does. */
final class CurveFit {
    enum Ease {
        LINEAR("Linear"), IN("Ease in"), OUT("Ease out"), SMOOTH("Ease in/out");
        final String label;
        Ease(String label){this.label=label;}
        double value(double t){
            switch(this){
                case IN:return t*t;
                case OUT:return t*(2-t);
                case SMOOTH:return t*t*(3-2*t);
                default:return t;
            }
        }
        // Tabula's polynomial interpolates these interior points plus (0,0),(1,1).
        ArrayList<double[]> coords(){
            if(this==LINEAR)return null;
            ArrayList<double[]> p=new ArrayList<>();
            if(this==SMOOTH){p.add(new double[]{.25,value(.25)});p.add(new double[]{.75,value(.75)});}
            else p.add(new double[]{.5,value(.5)});
            return p;
        }
        static Ease identify(List<double[]> coords){
            if(coords==null||coords.isEmpty())return LINEAR;
            for(Ease e:values()){
                List<double[]> p=e.coords();
                if(p==null||p.size()!=coords.size())continue;
                boolean same=true;
                for(int i=0;i<p.size();i++)same&=Arrays.equals(p.get(i),coords.get(i));
                if(same)return e;
            }
            return null;
        }
    }
    static final class Segment {
        final int start,end;
        final Ease ease;
        Segment(int start,int end,Ease ease){this.start=start;this.end=end;this.ease=ease;}
    }
    private CurveFit(){}
    static List<Segment> fit(double[][] samples,double tolerance){
        if(samples.length<2||!Double.isFinite(tolerance)||tolerance<=0)throw new IllegalArgumentException("Invalid samples/tolerance");
        for(double[] row:samples){
            if(row.length!=3)throw new IllegalArgumentException("Expected XYZ");
            for(double v:row)if(!Double.isFinite(v))throw new IllegalArgumentException("Non-finite pose");
        }
        List<Segment> result=new ArrayList<>();
        split(samples,0,samples.length-1,tolerance,result);
        return result;
    }
    private static void split(double[][] s,int a,int b,double tolerance,List<Segment> out){
        if(b==a+1){out.add(new Segment(a,b,Ease.LINEAR));return;}
        for(Ease e:Ease.values())if(errorBound(s,a,b,e)<=tolerance){
            out.add(new Segment(a,b,e));return;
        }
        int middle=(a+b)/2;
        split(s,a,middle,tolerance,out);split(s,middle,b,tolerance,out);
    }
    /** Exact for linear candidates. For cubic/quadratic candidates, check
     * quarter-ticks and add the standard linear-interpolation error bound
     * M*h^2/8, where M bounds the second derivative of the residual.
     * No original curvature exists between sample ticks. */
    static double errorBound(double[][] s,int a,int b,Ease ease){
        int span=b-a,steps=ease==Ease.LINEAR?1:4;
        double error=0;
        for(int k=0;k<3;k++){
            double d=s[b][k]-s[a][k],worst=0;
            for(int i=a;i<b;i++)for(int q=0;q<=steps;q++){
                double f=q/(double)steps;
                double original=s[i][k]+(s[i+1][k]-s[i][k])*f;
                double fitted=s[a][k]+d*ease.value((i-a+f)/span);
                worst=Math.max(worst,Math.abs(original-fitted));
            }
            double curvature=ease==Ease.LINEAR?0:ease==Ease.SMOOTH?6:2;
            double bound=curvature*Math.abs(d)/(span*(double)span*8*steps*steps);
            error=Math.max(error,worst+bound);
        }
        return error;
    }
}
