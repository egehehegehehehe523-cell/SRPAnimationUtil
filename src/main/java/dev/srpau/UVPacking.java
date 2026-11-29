package dev.srpau;
import java.util.*;
final class UVPacking {
    static int[][] pack(int w,int h,int[][] size){
        if(w<1||h<1||w>2048||h>2048)throw new IllegalArgumentException("Atlas dimensions unsupported");
        Integer[] order=new Integer[size.length];for(int i=0;i<order.length;i++)order[i]=i;
        Arrays.sort(order,(a,b)->Integer.compare(size[b][1],size[a][1]));
        int[][] result=new int[size.length][2];int x=0,y=0,row=0;
        for(int i:order){int ww=size[i][0],hh=size[i][1];if(ww<=0||hh<=0)continue;
            if(ww>w||hh>h)return null;if(x+ww>w){x=0;y+=row;row=0;}if(y+hh>h)return null;
            result[i][0]=x;result[i][1]=y;x+=ww;row=Math.max(row,hh);}
        return result;
    }
}
