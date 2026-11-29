package dev.srpau;
final class ModelTransform {
    static final class TRS {
        final double[] position,rotation,scale;
        TRS(double[] p,double[] r,double[] s){position=p;rotation=r;scale=s;}
    }
    static double[] inverse(double[] m){
        double a=m[0],b=m[1],c=m[2],d=m[4],e=m[5],f=m[6],g=m[8],h=m[9],i=m[10];
        double det=a*(e*i-f*h)-b*(d*i-f*g)+c*(d*h-e*g);
        if(Math.abs(det)<1e-12||!Double.isFinite(det))throw new IllegalArgumentException("Singular parent transform");
        double[] r={(e*i-f*h)/det,(c*h-b*i)/det,(b*f-c*e)/det,0,(f*g-d*i)/det,(a*i-c*g)/det,(c*d-a*f)/det,0,(d*h-e*g)/det,(b*g-a*h)/det,(a*e-b*d)/det,0,0,0,0,1};
        for(int row=0;row<3;row++)r[row*4+3]=-(r[row*4]*m[3]+r[row*4+1]*m[7]+r[row*4+2]*m[11]);
        return r;
    }
    static TRS decompose(double[] m){
        double[] s=new double[3];double[][] r=new double[3][3];
        for(int j=0;j<3;j++){
            s[j]=Math.sqrt(m[j]*m[j]+m[4+j]*m[4+j]+m[8+j]*m[8+j]);
            if(!Double.isFinite(s[j])||s[j]<1e-8)throw new IllegalArgumentException("Invalid scale");
            for(int i=0;i<3;i++)r[i][j]=m[4*i+j]/s[j];
        }
        for(int i=0;i<3;i++)for(int j=i+1;j<3;j++){
            double dot=0;for(int k=0;k<3;k++)dot+=r[k][i]*r[k][j];
            if(Math.abs(dot)>1e-6)throw new IllegalArgumentException("World reparent would require shear");
        }
        double det=r[0][0]*(r[1][1]*r[2][2]-r[1][2]*r[2][1])-r[0][1]*(r[1][0]*r[2][2]-r[1][2]*r[2][0])+r[0][2]*(r[1][0]*r[2][1]-r[1][1]*r[2][0]);
        if(det<0)throw new IllegalArgumentException("World reparent would require reflection");
        double y=Math.asin(Math.max(-1,Math.min(1,-r[2][0]))),x,z;
        if(Math.abs(Math.cos(y))>1e-7){x=Math.atan2(r[2][1],r[2][2]);z=Math.atan2(r[1][0],r[0][0]);}
        else{x=0;z=Math.atan2(-r[0][1],r[1][1]);}
        return new TRS(new double[]{m[3],m[7],m[11]},new double[]{Math.toDegrees(x),Math.toDegrees(y),Math.toDegrees(z)},s);
    }
}
