package dev.srpau;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Editor-only layers serialized in native metadata. Tabula continues to
 * consume the ordinary flattened texture.png and can ignore the layer data. */
final class StudioLayers {
    static final String PREFIX="srpau:layers:v1:";
    static final int MAX_LAYERS=16,MAX_PIXELS=16*1024*1024,MAX_BYTES=8*1024*1024;
    static final class Layer {
        final String id;
        String name;
        boolean visible=true;
        int opacity=255;
        BufferedImage image;
        Layer(String id,String name,BufferedImage image){this.id=id;this.name=name;this.image=image;}
    }
    final int width,height;
    final ArrayList<Layer> items=new ArrayList<>();
    String activeId;
    StudioLayers(int width,int height,BufferedImage base){
        validate(width,height,1);this.width=width;this.height=height;
        Layer l=new Layer(UUID.randomUUID().toString(),"Base",StudioPaint.copy(base,width,height));items.add(l);activeId=l.id;
    }
    static void validate(int w,int h,int n){
        if(w<1||h<1||w>2048||h>2048||n<1||n>MAX_LAYERS||(long)w*h*n>MAX_PIXELS)throw new IllegalArgumentException("Layer / texture budget exceeded");
    }
    Layer find(String id){for(Layer l:items)if(l.id.equals(id))return l;return null;}
    Layer active(){Layer l=find(activeId);return l==null?items.get(items.size()-1):l;}
    Layer add(String name){
        validate(width,height,items.size()+1);
        Layer l=new Layer(UUID.randomUUID().toString(),name,new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB));
        items.add(l);activeId=l.id;return l;
    }
    BufferedImage flatten(){
        BufferedImage out=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        int[] row=new int[width],dest=new int[width];
        for(Layer l:items)if(l.visible&&l.opacity>0){
            for(int y=0;y<height;y++){
                l.image.getRGB(0,y,width,1,row,0,width);out.getRGB(0,y,width,1,dest,0,width);
                for(int x=0;x<width;x++){int a=(row[x]>>>24)*l.opacity/255;dest[x]=StudioPaint.blend(dest[x],(row[x]&0xffffff)|(a<<24));}
                out.setRGB(0,y,width,1,dest,0,width);
            }
        }
        return out;
    }
    StudioLayers resize(int w,int h,boolean scale){
        validate(w,h,items.size());StudioLayers n=new StudioLayers(w,h,null);n.items.clear();
        for(Layer l:items){
            BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
            if(scale){
                int[] row=new int[w];for(int y=0;y<h;y++){int yy=y*height/h;for(int x=0;x<w;x++)row[x]=l.image.getRGB(x*width/w,yy);image.setRGB(0,y,w,1,row,0,w);}
            }else{
                int cw=Math.min(w,width),ch=Math.min(h,height);int[] row=new int[cw];
                for(int y=0;y<ch;y++){l.image.getRGB(0,y,cw,1,row,0,cw);image.setRGB(0,y,cw,1,row,0,cw);}
            }
            Layer copy=new Layer(l.id,l.name,image);copy.visible=l.visible;copy.opacity=l.opacity;n.items.add(copy);
        }
        n.activeId=activeId;return n;
    }
    String encode() throws IOException{
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(raw)){
            out.writeInt(width);out.writeInt(height);out.writeUTF(activeId);out.writeInt(items.size());
            for(Layer l:items){
                out.writeUTF(l.id);out.writeUTF(l.name);out.writeBoolean(l.visible);out.writeInt(l.opacity);
                ByteArrayOutputStream png=new ByteArrayOutputStream();ImageIO.write(l.image,"png",png);
                if(raw.size()+png.size()>MAX_BYTES)throw new IOException("Layer data too large; flatten or reduce texture");
                out.writeInt(png.size());png.writeTo(out);
            }
        }
        return PREFIX+Base64.getEncoder().encodeToString(raw.toByteArray());
    }
    static StudioLayers decode(String s) throws IOException{
        if(!s.startsWith(PREFIX)||s.length()>PREFIX.length()+MAX_BYTES*4L/3+16)throw new IOException("Invalid layer metadata");
        byte[] data=Base64.getDecoder().decode(s.substring(PREFIX.length()));
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(data))){
            int w=in.readInt(),h=in.readInt();String active=in.readUTF();int count=in.readInt();validate(w,h,count);
            StudioLayers stack=new StudioLayers(w,h,null);stack.items.clear();Set<String> ids=new HashSet<>();
            for(int i=0;i<count;i++){
                String id=in.readUTF(),name=in.readUTF();boolean visible=in.readBoolean();int opacity=in.readInt(),size=in.readInt();
                if(!ids.add(id)||opacity<0||opacity>255||size<1||size>in.available())throw new IOException("Invalid layer");
                byte[] bytes=new byte[size];in.readFully(bytes);BufferedImage im=ImageIO.read(new ByteArrayInputStream(bytes));
                if(im==null||im.getWidth()!=w||im.getHeight()!=h)throw new IOException("Invalid layer image");
                Layer l=new Layer(id,name,StudioPaint.copy(im,w,h));l.visible=visible;l.opacity=opacity;stack.items.add(l);
            }
            if(in.available()!=0||stack.find(active)==null)throw new IOException("Invalid layer metadata");
            stack.activeId=active;return stack;
        }
    }
    static boolean equalsPixels(BufferedImage a,BufferedImage b){
        if(a==null||b==null||a.getWidth()!=b.getWidth()||a.getHeight()!=b.getHeight())return false;
        int w=a.getWidth();int[] aa=new int[w],bb=new int[w];for(int y=0;y<a.getHeight();y++){
            a.getRGB(0,y,w,1,aa,0,w);b.getRGB(0,y,w,1,bb,0,w);if(!Arrays.equals(aa,bb))return false;
        }return true;
    }
    static final class Patch {
        final int x,y,w,h;final int[] before,after;
        Patch(int x,int y,int w,int h,int[] a,int[] b){this.x=x;this.y=y;this.w=w;this.h=h;before=a;after=b;}
        static Patch between(BufferedImage a,BufferedImage b){
            int w=a.getWidth(),h=a.getHeight(),x0=w,y0=h,x1=-1,y1=-1;
            int[] aa=new int[w],bb=new int[w];for(int y=0;y<h;y++){
                a.getRGB(0,y,w,1,aa,0,w);b.getRGB(0,y,w,1,bb,0,w);
                for(int x=0;x<w;x++)if(aa[x]!=bb[x]){x0=Math.min(x0,x);y0=Math.min(y0,y);x1=Math.max(x1,x);y1=Math.max(y1,y);}
            }
            if(x1<0)return null;int ww=x1-x0+1,hh=y1-y0+1;
            return new Patch(x0,y0,ww,hh,a.getRGB(x0,y0,ww,hh,null,0,ww),b.getRGB(x0,y0,ww,hh,null,0,ww));
        }
        void apply(BufferedImage image,boolean redo){image.setRGB(x,y,w,h,redo?after:before,0,w);}
        long bytes(){return (long)w*h*8;}
    }
}
