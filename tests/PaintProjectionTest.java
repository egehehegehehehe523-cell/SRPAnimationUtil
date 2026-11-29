package dev.srpau;
public final class PaintProjectionTest{
    public static void main(String[] args){
        double[][] face={{0,0,1,1,0},{10,0,1,0,0},{10,10,1,0,1},{0,10,1,1,1}};
        PaintProjection.Hit h=PaintProjection.quad(face,2,3);
        if(h==null||Math.abs(h.u-.8)>1e-8||Math.abs(h.v-.3)>1e-8||h.depth!=1)throw new AssertionError("mirrored face UV");
        if(PaintProjection.quad(face,15,15)!=null)throw new AssertionError("outside");
    }
}
