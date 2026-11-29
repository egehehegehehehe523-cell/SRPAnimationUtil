package dev.srpau;
import java.awt.image.BufferedImage;
public final class StudioLayersTest {
    public static void main(String[] args)throws Exception{
        BufferedImage base=new BufferedImage(8,8,BufferedImage.TYPE_INT_ARGB);base.setRGB(1,1,0xffff0000);
        StudioLayers s=new StudioLayers(8,8,base);StudioLayers.Layer l=s.add("Detail");l.image.setRGB(1,1,0xff0000ff);l.opacity=128;
        int v=s.flatten().getRGB(1,1);if((v&255)<127||(v>>16&255)<126)throw new AssertionError("alpha");
        StudioLayers restored=StudioLayers.decode(s.encode());if(!StudioLayers.equalsPixels(s.flatten(),restored.flatten())||restored.items.size()!=2)throw new AssertionError("roundtrip");
        l.visible=false;if(s.flatten().getRGB(1,1)!=0xffff0000)throw new AssertionError("visibility");
        StudioLayers bigger=s.resize(16,16,true);if(bigger.flatten().getRGB(2,2)!=0xffff0000)throw new AssertionError("nearest resize");
        BufferedImage a=StudioPaint.copy(base,8,8),b=StudioPaint.copy(base,8,8);b.setRGB(3,4,0xff123456);
        StudioLayers.Patch patch=StudioLayers.Patch.between(a,b);if(patch.w!=1||patch.h!=1||patch.x!=3||patch.y!=4)throw new AssertionError("patch");
        patch.apply(b,false);if(!StudioLayers.equalsPixels(a,b))throw new AssertionError("undo");
    }
}
