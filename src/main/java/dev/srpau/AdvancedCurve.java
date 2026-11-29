package dev.srpau;

import java.util.*;
import java.util.function.DoubleUnaryOperator;

/** Native progression factors clamp to [0,1]. Represent an arbitrary eased
 * delta as K*g(t)+(1-K)*t, where g is a bounded polynomial, instead of
 * silently clamping overshoot. Catmull-Rom uses three signed power ramps. */
final class AdvancedCurve {
    enum Mode { LINEAR, IN, OUT, SMOOTH, CATMULL, BEZIER, BACK, ELASTIC, BOUNCE }
    static final class Handles {
        final double x1,y1,x2,y2;
        Handles(double x1,double y1,double x2,double y2){
            this.x1=Math.max(.05,Math.min(.95,x1));this.x2=Math.max(this.x1,Math.min(.95,x2));
            this.y1=Math.max(-1,Math.min(2,y1));this.y2=Math.max(-1,Math.min(2,y2));
        }
        static Handles defaults(){return new Handles(1D/3,0,2D/3,1);}
        String suffix(){return "|"+x1+"|"+y1+"|"+x2+"|"+y2;}
    }
    static final class Basis {
        final double[] delta;final ArrayList<double[]> coords;
        Basis(double[] delta,ArrayList<double[]> coords){this.delta=delta;this.coords=coords;}
    }
    static final String PREFIX="SRPAU curve|";
    static String name(Mode m,Handles h){return PREFIX+m.name()+(m==Mode.BEZIER?h.suffix():"");}
    static Mode mode(String name){
        if(name==null||!name.startsWith(PREFIX))return null;
        try{return Mode.valueOf(name.substring(PREFIX.length()).split("\\|")[0]);}catch(RuntimeException ex){return null;}
    }
    static Handles handles(String name){
        if(mode(name)!=Mode.BEZIER)return Handles.defaults();
        try{String[] a=name.substring(PREFIX.length()).split("\\|");return new Handles(Double.parseDouble(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3]),Double.parseDouble(a[4]));}
        catch(RuntimeException ex){return Handles.defaults();}
    }
    static double cubic(double t,double a,double b){double u=1-t;return 3*u*u*t*a+3*u*t*t*b+t*t*t;}
    static double value(Mode m,Handles h,double t){
        if(t<=0)return 0;if(t>=1)return 1;
        switch(m){
            case IN:return t*t;
            case OUT:return t*(2-t);
            case SMOOTH:return t*t*(3-2*t);
            case BEZIER:
                double lo=0,hi=1;
                for(int i=0;i<35;i++){double mid=(lo+hi)/2;if(cubic(mid,h.x1,h.x2)<t)lo=mid;else hi=mid;}
                return cubic((lo+hi)/2,h.y1,h.y2);
            case BACK:double u=t-1;return 1+2.70158*u*u*u+1.70158*u*u;
            case ELASTIC: // Damped oscillation, endpoint normalized; 1.5 visible cycles.
                double end=Math.exp(-5)*Math.cos(3*Math.PI);
                return (1-Math.exp(-5*t)*Math.cos(3*Math.PI*t))/(1-end);
            case BOUNCE: // Conventional piecewise quadratic ease-out bounce.
                if(t<1/2.75)return 7.5625*t*t;
                if(t<2/2.75){t-=1.5/2.75;return 7.5625*t*t+.75;}
                if(t<2.5/2.75){t-=2.25/2.75;return 7.5625*t*t+.9375;}
                t-=2.625/2.75;return 7.5625*t*t+.984375;
            default:return t;
        }
    }
    static ArrayList<double[]> power(int p){
        ArrayList<double[]> c=new ArrayList<>();
        for(int i=1;i<p;i++){double x=i/(double)p;c.add(new double[]{x,Math.pow(x,p)});}
        return c.isEmpty()?null:c;
    }
    static List<Basis> catmull(double[] delta,double[] m0,double[] m1){
        double[] b=new double[3],c=new double[3];
        for(int i=0;i<3;i++){b[i]=3*delta[i]-2*m0[i]-m1[i];c[i]=-2*delta[i]+m0[i]+m1[i];}
        return Arrays.asList(new Basis(m0.clone(),null),new Basis(b,power(2)),new Basis(c,power(3)));
    }
    static double[] mul(double[] d,double f){double[] r=d.clone();for(int i=0;i<3;i++)r[i]*=f;return r;}
    /** Low-degree Chebyshev-node interpolation. Bounces are approximated
     * rather than represented as sharp mathematical impact corners. */
    static List<Basis> scalar(Mode mode,Handles h,double[] d){
        if(mode.ordinal()<=Mode.SMOOTH.ordinal())return Collections.singletonList(new Basis(d.clone(),CurveFit.Ease.values()[mode.ordinal()].coords()));
        DoubleUnaryOperator f=t->value(mode,h,t);
        int degree=mode==Mode.BACK?3:mode==Mode.BEZIER&&Math.abs(h.x1-1D/3)<1e-8&&Math.abs(h.x2-2D/3)<1e-8?3:mode==Mode.BOUNCE?24:16;
        double k=1;
        for(int i=1;i<2048;i++){
            double t=i/2048D,y=f.applyAsDouble(t);
            k=Math.max(k,Math.max((t-y)/t,(y-t)/(1-t)));
        }
        k=2*k+2; // leave ample room for interpolation error
        ArrayList<double[]> points=new ArrayList<>();
        for(int i=1;i<degree;i++){
            double t=(1-Math.cos(Math.PI*i/degree))/2;
            points.add(new double[]{t,t+(f.applyAsDouble(t)-t)/k});
        }
        return Arrays.asList(new Basis(mul(d,k),points),new Basis(mul(d,1-k),null));
    }
    /** Evaluate exactly the same interpolating polynomial before clamping.
     * Barycentric interpolation keeps the test/reference evaluator stable. */
    static double factor(ArrayList<double[]> points,double t){
        if(t<=0)return 0;if(t>=1)return 1;if(points==null)return t;
        int n=points.size()+2;
        double[] x=new double[n],y=new double[n];x[n-1]=y[n-1]=1;
        for(int i=1;i<n-1;i++){x[i]=points.get(i-1)[0];y[i]=points.get(i-1)[1];}
        double num=0,den=0;
        for(int i=0;i<n;i++){
            if(Math.abs(t-x[i])<1e-14)return y[i];
            double w=1;for(int j=0;j<n;j++)if(j!=i)w/=x[i]-x[j];
            double a=w/(t-x[i]);num+=a*y[i];den+=a;
        }
        return Math.max(0,Math.min(1,num/den));
    }
    static double evaluate(List<Basis> basis,int axis,double t){
        double r=0;for(Basis b:basis)r+=b.delta[axis]*factor(b.coords,t);return r;
    }
}
