package dev.srpau;
import java.awt.image.BufferedImage;
import java.util.*;

final class StudioPaint {
    enum Tool { BRUSH, ERASER, FILL, PICK, LINE, RECT, SELECT }
    static BufferedImage copy(BufferedImage src,int w,int h){
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        if(src!=null){int cw=Math.min(w,src.getWidth()),ch=Math.min(h,src.getHeight());int[] row=new int[cw];for(int y=0;y<ch;y++){src.getRGB(0,y,cw,1,row,0,cw);out.setRGB(0,y,cw,1,row,0,cw);}}
        return out;
    }
    static int blend(int dst,int src){
        int a=src>>>24,da=dst>>>24,oa=a+(da*(255-a)+127)/255;
        if(oa==0)return 0;int r=oa<<24;
        for(int shift=0;shift<=16;shift+=8){int c=((src>>shift&255)*a+(dst>>shift&255)*da*(255-a)/255+oa/2)/oa;r|=Math.min(255,c)<<shift;}
        return r;
    }
    static void dot(BufferedImage img,int x,int y,int color,int size,boolean erase,boolean mirror){
        int radius=Math.max(0,size-1)/2;
        for(int yy=y-radius;yy<y-radius+size;yy++)for(int xx=x-radius;xx<x-radius+size;xx++){
            put(img,xx,yy,color,erase);if(mirror&&xx!=img.getWidth()-1-xx)put(img,img.getWidth()-1-xx,yy,color,erase);
        }
    }
    static void put(BufferedImage im,int x,int y,int color,boolean erase){
        if(x>=0&&y>=0&&x<im.getWidth()&&y<im.getHeight())im.setRGB(x,y,erase?0:blend(im.getRGB(x,y),color));
    }
    static void line(BufferedImage img,int x,int y,int xx,int yy,int color,int size,boolean erase,boolean mirror){
        int dx=Math.abs(xx-x),dy=-Math.abs(yy-y),sx=x<xx?1:-1,sy=y<yy?1:-1,e=dx+dy;
        for(;;){dot(img,x,y,color,size,erase,mirror);if(x==xx&&y==yy)break;int e2=2*e;if(e2>=dy){e+=dy;x+=sx;}if(e2<=dx){e+=dx;y+=sy;}}
    }
    static void fill(BufferedImage img,int x,int y,int color){
        int w=img.getWidth(),h=img.getHeight();if(x<0||y<0||x>=w||y>=h)return;
        int target=img.getRGB(x,y),replacement=blend(target,color);if(target==replacement)return;
        int[] q=new int[w*h];int head=0,tail=0;q[tail++]=x+y*w;img.setRGB(x,y,replacement);
        while(head<tail){int p=q[head++],px=p%w,py=p/w;
            if(px>0&&img.getRGB(px-1,py)==target){img.setRGB(px-1,py,replacement);q[tail++]=p-1;}
            if(px+1<w&&img.getRGB(px+1,py)==target){img.setRGB(px+1,py,replacement);q[tail++]=p+1;}
            if(py>0&&img.getRGB(px,py-1)==target){img.setRGB(px,py-1,replacement);q[tail++]=p-w;}
            if(py+1<h&&img.getRGB(px,py+1)==target){img.setRGB(px,py+1,replacement);q[tail++]=p+w;}
        }
    }
}
