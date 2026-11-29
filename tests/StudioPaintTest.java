package dev.srpau;
import java.awt.image.BufferedImage;
public final class StudioPaintTest{
    public static void main(String[] args){
        BufferedImage im=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        StudioPaint.line(im,1,1,10,10,0xff123456,1,false,false);
        if(im.getRGB(5,5)!=0xff123456)throw new AssertionError("line");
        StudioPaint.dot(im,2,3,0xffabcdef,1,false,true);
        if(im.getRGB(13,3)!=0xffabcdef)throw new AssertionError("mirror");
        StudioPaint.fill(im,0,15,0xff112233);
        if(im.getRGB(0,15)!=0xff112233||im.getRGB(5,5)!=0xff123456)throw new AssertionError("fill");
        StudioPaint.dot(im,5,5,0,1,true,false);
        if(im.getRGB(5,5)!=0)throw new AssertionError("eraser");
        BufferedImage copy=StudioPaint.copy(im,16,16);im.setRGB(0,15,0);if(copy.getRGB(0,15)==0)throw new AssertionError("snapshot");
    }
}
