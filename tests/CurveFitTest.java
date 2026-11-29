package dev.srpau;
import java.util.*;
public final class CurveFitTest {
    static void check(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        double[][] linear=new double[41][3];
        for(int i=0;i<=40;i++){linear[i][0]=i;linear[i][1]=-2*i;}
        List<CurveFit.Segment> a=CurveFit.fit(linear,.5);
        check(a.size()==1&&a.get(0).ease==CurveFit.Ease.LINEAR);
        double[][] smooth=new double[41][3];
        for(int i=0;i<=40;i++)smooth[i][2]=40*CurveFit.Ease.SMOOTH.value(i/40D);
        a=CurveFit.fit(smooth,.5);
        check(a.size()==1&&a.get(0).ease==CurveFit.Ease.SMOOTH);
        double[][] wave=new double[41][3];
        for(int i=0;i<=40;i++){wave[i][0]=30*Math.sin(i*Math.PI/20);wave[i][1]=15*Math.cos(i*Math.PI/20);}
        a=CurveFit.fit(wave,.5);
        check(a.size()<40&&a.get(0).start==0&&a.get(a.size()-1).end==40);
        int end=0;
        for(CurveFit.Segment s:a){
            check(s.start==end&&CurveFit.errorBound(wave,s.start,s.end,s.ease)<=.50000001);
            end=s.end;
        }
        for(CurveFit.Ease e:CurveFit.Ease.values()){
            check(e.value(0)==0&&e.value(1)==1&&CurveFit.Ease.identify(e.coords())==e);
        }
        double[][] spin={{0,0,0},{180,0,0},{360,0,0}};
        check(CurveFit.fit(spin,.5).size()==1); // do not wrap intended Euler spins
        System.out.println("Sparse curve fitting tests passed");
    }
}
