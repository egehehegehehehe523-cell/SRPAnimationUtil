package dev.srpau;

final class PaintProjection {
    static final class Hit {
        final double depth,u,v;
        Hit(double depth,double u,double v){this.depth=depth;this.u=u;this.v=v;}
    }
    /** Vertices contain screen x,y, depth and actual normalized model UV. */
    static Hit triangle(double[] a,double[] b,double[] c,double x,double y){
        double det=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1]);
        if(Math.abs(det)<1e-9)return null;
        double p=((b[1]-c[1])*(x-c[0])+(c[0]-b[0])*(y-c[1]))/det;
        double q=((c[1]-a[1])*(x-c[0])+(a[0]-c[0])*(y-c[1]))/det;
        double r=1-p-q;
        if(Math.min(p,Math.min(q,r))< -1e-6)return null;
        return new Hit(p*a[2]+q*b[2]+r*c[2],p*a[3]+q*b[3]+r*c[3],p*a[4]+q*b[4]+r*c[4]);
    }
    static Hit quad(double[][] v,double x,double y){
        Hit a=triangle(v[0],v[1],v[2],x,y),b=triangle(v[0],v[2],v[3],x,y);
        return a==null?b:b==null||a.depth>=b.depth?a:b;
    }
}
