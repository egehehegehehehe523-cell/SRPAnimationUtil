package dev.srpau;

import com.google.gson.Gson;
import me.ichun.mods.ichunutil.common.module.tabula.project.ProjectInfo;
import me.ichun.mods.ichunutil.common.module.tabula.project.components.Animation;
import me.ichun.mods.ichunutil.common.module.tabula.project.components.AnimationComponent;
import me.ichun.mods.ichunutil.common.module.tabula.project.components.CubeInfo;
import me.ichun.mods.ichunutil.common.module.tabula.project.components.CubeGroup;
import me.ichun.mods.tabula.client.gui.GuiWorkspace;
import me.ichun.mods.tabula.common.Tabula;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import java.util.*;
import java.awt.image.BufferedImage;

/** Unified model, paint and animation authoring over an ordinary Tabula ProjectInfo. */
final class BoneEditor {
    final GuiWorkspace workspace;
    private final ProjectInfo project;
    private final String projectId;
    private String baselineJson;
    private long baselineTexture;
    private boolean projectsPanel;
    private int projectScroll;
    private final Minecraft mc=Minecraft.getMinecraft();
    private final FontRenderer font=mc.fontRenderer;
    private final List<Node> roots=new ArrayList<>(),bones=new ArrayList<>();
    private final List<CubeHit> hits=new ArrayList<>();
    private final Set<Node> collapsed=Collections.newSetFromMap(new IdentityHashMap<Node,Boolean>());
    private final List<Control> controls=new ArrayList<>();
    private final ModelBase mesh=new ModelBase(){};
    private net.minecraft.client.renderer.texture.DynamicTexture upgradedTexture;
    private final GuiTextField name;
    private final GuiTextField[] values=new GuiTextField[3];
    private final GuiTextField[] attachmentFields=new GuiTextField[3];
    private final PlayerAttachment playerDummy=new PlayerAttachment();
    private Node attachedBone;
    private boolean attachmentVisible=true,attachmentRotation=false,attachmentSettings=false;
    private Animation clip;
    private Node selected;
    private int frame,mode=1,axis=0,clipScroll,boneScroll;
    private boolean playing,leftDown,rightDown,dragTimeline,dirty,preview;
    private boolean autoKey=true,gizmoChanged;
    private TransformGizmo gizmo;
    private TransformGizmo.Drag gizmoDrag;
    private double[] dragOriginal;
    private boolean dragOriginalPreview;
    private int lastX,lastY;
    private float pitch=15,yaw=-35,zoom=1;
    private double cx,cy,cz,extent=32,floorY=24;
    private double timelineZoom=1,timelineStart=0;
    private int timelineEnd, timelineTop;
    private int keyTick=-1,keyChannel=-1,dragKeyTarget=-1,keyMouseStart;
    private boolean dragKey,dragKeyMoved;
    private final List<KeyMarker> keyMarkers=new ArrayList<>();
    private final EditHistory history=new EditHistory();
    private double[] proposed;
    private enum WorkMode { MODEL, PAINT, ANIMATE }
    private WorkMode workMode=WorkMode.ANIMATE;
    private final Map<String,Node> nodeCache=new HashMap<>();
    private final StudioKeys shortcuts=new StudioKeys(mc.gameDir);
    private boolean shortcutPanel,menuPanel;
    private int shortcutScroll;
    private StudioKeys.Action captureShortcut;
    private String shortcutMessage="";
    private boolean modelTools,groupPanel,metadataPanel,worldReparent=true,copyTracks=true;
    private CubeGroup selectedGroup;
    private int groupScroll,metadataScroll;
    private ArrayList<String> metadataTarget;
    private final GuiTextField metadataField=new GuiTextField(54,font,0,0,200,16);
    private final Set<String> multiSelected=new LinkedHashSet<>();
    private List<CubeInfo> clipboardContainer;
    private String clipboardParent;
    private final Map<String,Map<String,ArrayList<AnimationComponent>>> clipboardTracks=new HashMap<>();
    private boolean gridVisible=true,modelControls=true,woodBackground;
    private Map<CubeInfo,int[]> pendingUV;
    private CubeInfo clipboard;
    private String deleteConfirm="";
    private int property;
    private static final String[] PROPERTIES={"Position","Rotation","Scale","Dimensions","Offset","UV offset","Inflate","Opacity"};
    private StudioLayers layerStack;
    private boolean layerStateTouched;
    private boolean layerPanel,sizeDialog,resizeScale;
    private final GuiTextField layerNameField=new GuiTextField(52,font,0,0,110,16);
    private final GuiTextField sizeField=new GuiTextField(53,font,0,0,110,16);
    private int layerScroll;
    private int selectX0=-1,selectY0,selectX1,selectY1;
    private boolean selectDrag;
    private java.awt.image.BufferedImage pixelClipboard;
    private double atlasZoom=1;
    private int atlasPanX,atlasPanY;
    private StudioPaint.Tool paintTool=StudioPaint.Tool.BRUSH;
    private int paintColor=0xffa9c46c,brushSize=1,paintX,paintY,paintW,paintH,paintLastX,paintLastY,paintStartX,paintStartY;
    private boolean paintMirror,paintDragging,textureDirty=true;
    private java.awt.image.BufferedImage paintBefore;
    private final List<PaintFace> paintFaces=new ArrayList<>();
    private static java.lang.reflect.Field quadField;
    private Object lastPaintFace;
    private boolean skipShortcutRelease;
    private final Set<String> locked=new HashSet<>();
    private String soloId;
    private CubeInfo reparentSource;
    private boolean showCubeRows;
    private boolean textureDialog,textureSave;
    private final GuiTextField pathField=new GuiTextField(51,font,0,0,180,16);
    private boolean atlasDrag;
    private int atlasStartX,atlasStartY;
    private int[] uvStart;
    private static final class PaintFace {
        final Object id;final double[][] verts;
        PaintFace(Object id,double[][] verts){this.id=id;this.verts=verts;}
    }
    private final int[] palette={0xff000000,0xffffffff,0xff727272,0xffaa3333,0xffd99741,0xffe6db62,0xff78a85a,0xff4192b7,0xff7355a9,0xff80563f};
    private final GuiTextField colorField=new GuiTextField(50,font,0,0,84,16);
    private String status="Select a bone, then drag its coloured handles.";
    private int w,h,left,right,top=43,bottom;
    private static final int BG=0xff1c1e24,PANEL=0xff25272e,EDGE=0xff383c47,FG=0xffe4e9f0,MUTED=0xffa2acbc,ACCENT=0xff6b96f7;
    private static final class Node {
        final CubeInfo base,pose;
        final List<Node> children=new ArrayList<>();
        ModelRenderer geometry;
        boolean bone,groupHidden;
        int depth;
        Node(CubeInfo base,ModelRenderer geometry,boolean bone,int depth){
            this.base=base;this.geometry=geometry;this.bone=bone;this.depth=depth;
            pose=new CubeInfo(base.name);
        }
    }
    // Project the actual animated cuboid, not the joint's pivot. Depth is interpolated
    // on its faces, so overlapping geometry selects the frontmost owning joint.
    private static final int[][] FACES={{0,2,3,1},{4,5,7,6},{0,1,5,4},{2,6,7,3},{0,4,6,2},{1,3,7,5}};
    private static final int[][] EDGES={{0,1},{0,2},{0,4},{1,3},{1,5},{2,3},{2,6},{3,7},{4,5},{4,6},{5,7},{6,7}};
    private static final class CubeHit {
        final Node owner;
        final double[][] points;
        CubeHit(Node owner,double[][] points){this.owner=owner;this.points=points;}
        double depthAt(double x,double y){
            double best=Double.NEGATIVE_INFINITY;
            for(int[] f:FACES){
                best=Math.max(best,triangle(points[f[0]],points[f[1]],points[f[2]],x,y));
                best=Math.max(best,triangle(points[f[0]],points[f[2]],points[f[3]],x,y));
            }
            return best;
        }
        static double triangle(double[] a,double[] b,double[] c,double x,double y){
            double det=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1]);
            if(Math.abs(det)<1e-8)return Double.NEGATIVE_INFINITY;
            double u=((b[1]-c[1])*(x-c[0])+(c[0]-b[0])*(y-c[1]))/det;
            double v=((c[1]-a[1])*(x-c[0])+(a[0]-c[0])*(y-c[1]))/det;
            double t=1-u-v;
            return Math.min(u,Math.min(v,t))>=-1e-6?u*a[2]+v*b[2]+t*c[2]:Double.NEGATIVE_INFINITY;
        }
    }
    private static final class KeyMarker{
        final int tick,channel,x,y;
        KeyMarker(int tick,int channel,int x,int y){this.tick=tick;this.channel=channel;this.x=x;this.y=y;}
    }
    private static final class Control{
        final int x,y,w,h;final Runnable action;
        Control(int x,int y,int w,int h,Runnable a){this.x=x;this.y=y;this.w=w;this.h=h;action=a;}
        boolean contains(int a,int b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    BoneEditor(GuiWorkspace workspace,ProjectInfo original){
        this.workspace=workspace;projectId=original.identifier;baselineJson=original.getAsJson();baselineTexture=textureFingerprint(original.bufferedTexture);
        project=new Gson().fromJson(original.getAsJson(),ProjectInfo.class);
        project.identifier=projectId;project.bufferedTexture=original.bufferedTexture==null?null:StudioPaint.copy(original.bufferedTexture,original.bufferedTexture.getWidth(),original.bufferedTexture.getHeight());
        if(AdventurerBends.upgrade(project)){
            dirty=true;status="Updated Adventurer rig; Apply & back to save.";
        }
        mesh.textureWidth=project.textureWidth;mesh.textureHeight=project.textureHeight;
        for(CubeInfo cube:project.cubes)roots.add(node(cube,0));
        for(CubeGroup group:project.cubeGroups)addGroup(group);
        if(bones.isEmpty())workMode=WorkMode.MODEL;
        metadataField.setMaxStringLength(256);pathField.setMaxStringLength(512);layerNameField.setMaxStringLength(64);sizeField.setMaxStringLength(24);colorField.setMaxStringLength(9);colorField.setText("FFA9C46C");
        name=new GuiTextField(0,font,0,0,120,16);name.setMaxStringLength(80);
        for(int i=0;i<3;i++){values[i]=new GuiTextField(i+1,font,0,0,47,16);values[i].setMaxStringLength(18);}
        for(int i=0;i<3;i++){attachmentFields[i]=new GuiTextField(10+i,font,0,0,47,16);attachmentFields[i].setMaxStringLength(18);}
        refreshAttachmentFields();
        selected=null;
        if(!project.anims.isEmpty())choose(project.anims.get(0));else refreshFields();
        fit();
        leftDown=Mouse.isButtonDown(0);rightDown=Mouse.isButtonDown(1);
    }
    private void addGroup(CubeGroup group){addGroup(group,false);}
    private void addGroup(CubeGroup group,boolean inherited){
        boolean hidden=inherited||group.hidden;for(CubeInfo c:group.cubes){Node n=node(c,0);n.groupHidden=hidden;roots.add(n);}
        for(CubeGroup g:group.cubeGroups)addGroup(g,hidden);
    }
    private Node node(CubeInfo c,int depth){
        boolean joint=(project.metadata==null||project.metadata.stream().noneMatch(s->s.startsWith("srpau:rig:")))||(c.metadata!=null&&c.metadata.contains("srpau:bone"))||c.name.matches("^[0-9]{4,}_.*")&&!c.name.contains("#box");
        ModelRenderer geometry=null;
        if(c.dimensions[0]!=0||c.dimensions[1]!=0||c.dimensions[2]!=0){
            geometry=new ModelRenderer(mesh,c.txOffset[0],c.txOffset[1]);geometry.mirror=c.txMirror;
            geometry.addBox((float)c.offset[0],(float)c.offset[1],(float)c.offset[2],c.dimensions[0],c.dimensions[1],c.dimensions[2],(float)c.mcScale);
        }
        Node n=nodeCache.get(c.identifier);
        if(n==null||n.base!=c){n=new Node(c,geometry,joint,depth);nodeCache.put(c.identifier,n);}
        else{n.geometry=geometry;n.bone=joint;n.depth=depth;n.children.clear();n.groupHidden=false;}
        if(joint)bones.add(n);
        for(CubeInfo child:c.getChildren())n.children.add(node(child,depth+(joint?1:0)));
        return n;
    }
    private void choose(Animation a){
        finishGizmo(false);
        clearKey();clip=a;frame=0;timelineStart=0;timelineZoom=1;playing=false;preview=false;proposed=null;
        name.setText(a==null?"":a.name);refreshFields();
    }
    private void select(Node n){finishGizmo(false);clearKey();selected=n;multiSelected.clear();if(n!=null)multiSelected.add(n.base.identifier);preview=false;proposed=null;refreshFields();}
    private void pickSelection(Node n){
        if(workMode!=WorkMode.MODEL||!net.minecraft.client.gui.GuiScreen.isCtrlKeyDown()||n==null){select(n);return;}
        finishGizmo(false);clearKey();if(!multiSelected.add(n.base.identifier))multiSelected.remove(n.base.identifier);
        selected=multiSelected.contains(n.base.identifier)?n:multiSelected.isEmpty()?null:findNode(multiSelected.iterator().next());preview=false;proposed=null;refreshFields();
    }
    private int length(){return clip==null?40:Math.max(1,clip.getLength());}
    private void seek(int t){finishGizmo(false);clearKey();frame=Math.max(0,Math.min(length(),t));playing=false;preview=false;proposed=null;refreshFields();}
    private int recoveryTicks;
    void tick(){
        if(dirty&&++recoveryTicks>=1200){recoveryTicks=0;recover();}
        if(!playing||clip==null)return;
        playFraction+=playbackSpeed;
        while(playFraction>=1&&playing){playFraction-=1;if(frame>=length()){if(clip.loops)frame=0;else{playing=false;refreshFields();}}else frame++;}
        if(playing)refreshFields();
    }
    private void eval(Node n,float time){
        CubeInfo b=n.base,p=n.pose;
        System.arraycopy(b.position,0,p.position,0,3);System.arraycopy(b.rotation,0,p.rotation,0,3);
        System.arraycopy(b.scale,0,p.scale,0,3);p.opacity=b.opacity;p.hidden=b.hidden;
        if(workMode==WorkMode.ANIMATE&&clip!=null){
            List<AnimationComponent> track=clip.sets.get(b.identifier);
            if(track!=null)for(AnimationComponent c:track)if(!c.hidden&&c.length>0)c.animate(p,time);
        }
    }
    private double[] channel(Node n){return mode==0?n.pose.position:mode==1?n.pose.rotation:n.pose.scale;}
    private void refreshFields(){
        if(selected==null){for(GuiTextField v:values)v.setText("");return;}
        eval(selected,frame);
        double[] v=workMode==WorkMode.MODEL?propertyValues(selected.base):channel(selected);
        for(int i=0;i<3;i++)values[i].setText(String.format(Locale.ROOT,"%.4f",v[i]));
    }
    private void setMode(int m){finishGizmo(false);clearKey();mode=m;if(workMode==WorkMode.MODEL)property=m;preview=false;proposed=null;refreshFields();}
    private void togglePlayback(){
        finishGizmo(false);
        if(clip==null)return;
        clearKey();
        if(!playing&&frame>=length())frame=0;
        playing=!playing;playFraction=0;preview=false;proposed=null;refreshFields();
    }
    private double[] readFields(){
        double[] v=new double[3];
        for(int i=0;i<3;i++){
            v[i]=Double.parseDouble(values[i].getText());
            if(!Double.isFinite(v[i])||Math.abs(v[i])>100000||(mode==2&&v[i]<=0))throw new IllegalArgumentException("Invalid transform");
        }
        return v;
    }
    private void adjust(int i,double delta){
        if(selected==null||(workMode==WorkMode.ANIMATE&&clip==null))return;
        if(playing){playing=false;refreshFields();}
        try{proposed=readFields();}catch(RuntimeException ex){eval(selected,frame);proposed=channel(selected).clone();}
        proposed[i]+=delta;if(mode==2)proposed[i]=Math.max(.01,proposed[i]);
        preview=true;
        for(int k=0;k<3;k++)values[k].setText(String.format(Locale.ROOT,"%.4f",proposed[k]));
    }
    private String curveNotice="";
    private void reduceChannel(){
        if(selected==null||clip==null){curveNotice="Select a bone";return;}
        finishGizmo(false);
        int ch=mode,at=frame,n=length();
        String id=selected.base.identifier;
        ArrayList<AnimationComponent> before=copyTrack(clip,id);
        if(!ChannelCurves.canReduce(before,ch)){curveNotice="Linear sampled tracks only";return;}
        if(n>1200){curveNotice="Clip exceeds 60s";return;}
        int oldCount=KeyframeRetime.keys(before,ch).size();
        if(oldCount<3){curveNotice="Already sparse";return;}
        double tol=ch==0?.05:ch==1?.5:.005;
        double[][] samples=new double[n+1][];
        double[] base=ch==0?selected.base.position:ch==1?selected.base.rotation:selected.base.scale;
        for(int i=0;i<=n;i++){eval(selected,i);samples[i]=channel(selected).clone();}
        ArrayList<AnimationComponent> after=ChannelCurves.reduce(before,ch,samples,base,tol);
        int count=KeyframeRetime.keys(after,ch).size();
        if(count>=oldCount){refreshFields();curveNotice="No safe reduction";return;}
        restoreTrack(clip,selected,id,after,at,ch);
        recordTrack(clip,selected,id,before,after,at,at,ch);
        dirty=true;curveNotice=oldCount+" > "+count+" keys";
    }
    private void restoreBatch(Animation a,Map<String,ArrayList<AnimationComponent>> tracks,Node bone,int at,int ch){
        for(Map.Entry<String,ArrayList<AnimationComponent>> e:tracks.entrySet())a.sets.put(e.getKey(),new ArrayList<>(e.getValue()));
        focusClip(a);selected=bone;mode=ch;seek(at);
    }
    private void reduceClip(){
        if(clip==null){curveNotice="Select a clip";return;}
        finishGizmo(false);
        int n=length(),at=frame,ch=mode;
        if(n>1200){curveNotice="Clip exceeds 60s";return;}
        long budget=0;
        for(Node bone:bones){
            List<AnimationComponent> track=clip.sets.get(bone.base.identifier);
            for(int k=0;k<3;k++)if(ChannelCurves.canReduce(track,k)&&KeyframeRetime.keys(track,k).size()>=3){budget+=n+1;break;}
        }
        if(budget>120000){curveNotice="Sample budget exceeded";return;}
        Map<String,ArrayList<AnimationComponent>> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
        int removed=0,channels=0;
        for(Node bone:bones){
            String id=bone.base.identifier;
            ArrayList<AnimationComponent> old=copyTrack(clip,id),result=old;
            if(old==null)continue;
            boolean[] eligible=new boolean[3];boolean any=false;
            for(int k=0;k<3;k++){
                eligible[k]=ChannelCurves.canReduce(old,k)&&KeyframeRetime.keys(old,k).size()>=3;any|=eligible[k];
            }
            if(!any)continue;
            double[][][] samples=new double[3][n+1][];
            for(int i=0;i<=n;i++){
                eval(bone,i);
                if(eligible[0])samples[0][i]=bone.pose.position.clone();
                if(eligible[1])samples[1][i]=bone.pose.rotation.clone();
                if(eligible[2])samples[2][i]=bone.pose.scale.clone();
            }
            for(int k=0;k<3;k++)if(eligible[k]){
                double[] base=k==0?bone.base.position:k==1?bone.base.rotation:bone.base.scale;
                int oldCount=KeyframeRetime.keys(result,k).size();
                ArrayList<AnimationComponent> reduced=ChannelCurves.reduce(result,k,samples[k],base,k==0?.05:k==1?.5:.005);
                int count=KeyframeRetime.keys(reduced,k).size();
                if(count<oldCount){removed+=oldCount-count;channels++;result=reduced;}
            }
            if(result!=old){before.put(id,old);after.put(id,result);}
        }
        if(after.isEmpty()){refreshFields();curveNotice="No safe reduction";return;}
        Animation a=clip;Node bone=selected;
        restoreBatch(a,after,bone,at,ch);
        history.record(()->restoreBatch(a,before,bone,at,ch),()->restoreBatch(a,after,bone,at,ch));
        dirty=true;curveNotice="-"+removed+" keys / "+channels+" tracks";
    }
    private boolean graph;
    private int graphHandle=-1;
    private AdvancedCurve.Handles pendingHandles;
    private int graphX,graphY,graphW,graphH;
    private int graphEnd(){return keyTick>=0?keyTick:frame;}
    private double[] poseAt(int tick,int ch){
        eval(selected,tick);
        return (ch==0?selected.pose.position:ch==1?selected.pose.rotation:selected.pose.scale).clone();
    }
    private void applyEase(AdvancedCurve.Mode choice,AdvancedCurve.Handles handles){
        if(selected==null||clip==null)return;
        int ch=mode,b=graphEnd();NavigableSet<Integer> keys=channelKeys(ch);Integer a=keys.lower(b);
        if(a==null||!keys.contains(b)){curveNotice="Select an end key";return;}
        String id=selected.base.identifier;ArrayList<AnimationComponent> before=copyTrack(clip,id);
        try{
            double[] m0=new double[3],m1=new double[3];
            if(choice==AdvancedCurve.Mode.CATMULL){m0=tangent(a,b,ch,false);m1=tangent(a,b,ch,true);}
            ArrayList<AnimationComponent> after=ChannelCurves.advanced(before,ch,a,b,choice,handles,m0,m1);
            // Negative scale is not supported by the authoring controls.
            if(ch==2){
                clip.sets.put(id,after);
                try{for(int i=0;i<=128;i++){
                    eval(selected,(float)(a+(b-a)*i/128D));
                    for(double v:selected.pose.scale)if(v<=0||!Double.isFinite(v))throw new IllegalArgumentException("Curve crosses zero scale");
                }}finally{clip.sets.put(id,before);}
            }
            restoreTrack(clip,selected,id,after,b,ch);
            recordTrack(clip,selected,id,before,after,b,b,ch);
            keyChannel=ch;keyTick=b;dirty=true;curveNotice=choice.name();
        }catch(IllegalArgumentException ex){curveNotice=ex.getMessage();refreshFields();}
    }
    private void cycleEase(){
        if(selected==null||clip==null){curveNotice="Select a bone";return;}
        finishGizmo(false);
        int ch=mode,b=graphEnd();NavigableSet<Integer> keys=channelKeys(ch);Integer a=keys.lower(b);
        if(a==null||!keys.contains(b)){curveNotice="Select an end key";return;}
        try{
            List<AnimationComponent> track=clip.sets.get(selected.base.identifier);
            AdvancedCurve.Mode old=ChannelCurves.advancedMode(track,ch,a,b);
            AdvancedCurve.Mode[] all=AdvancedCurve.Mode.values();
            applyEase(all[(old.ordinal()+1)%all.length],AdvancedCurve.Handles.defaults());
        }catch(IllegalArgumentException ex){curveNotice=ex.getMessage();}
    }
    private int gx(double t){return graphX+(int)Math.round(t*graphW);}
    private int gy(double v){return graphY+(int)Math.round((2-v)*graphH/3);}
    private void graphLine(int x,int y,int xx,int yy,int color){
        int n=Math.max(1,Math.max(Math.abs(xx-x),Math.abs(yy-y)));
        for(int i=0;i<=n;i++){int a=x+(xx-x)*i/n,b=y+(yy-y)*i/n;Gui.drawRect(a,b,a+1,b+1,color);}
    }
    private void drawGraph(){
        text("CURVE | "+modeName()+" "+"XYZ".substring(axis,axis+1),left+8,top+6,FG,right-left-16);
        if(selected==null||clip==null)return;
        int b=graphEnd();NavigableSet<Integer> keys=channelKeys(mode);Integer a=keys.lower(b);
        if(a==null||!keys.contains(b)){text("Select the ending diamond of a segment.",left+8,top+22,MUTED,right-left-16);return;}
        graphX=left+28;graphY=top+32;graphW=right-left-52;graphH=bottom-top-56;
        if(graphW<32||graphH<24)return;
        List<AnimationComponent> track=clip.sets.get(selected.base.identifier);
        AdvancedCurve.Mode type;
        AdvancedCurve.Handles handles;
        try{type=ChannelCurves.advancedMode(track,mode,a,b);handles=ChannelCurves.handles(track,mode,a,b);}
        catch(IllegalArgumentException ex){text(ex.getMessage(),left+8,top+22,MUTED,right-left-16);return;}
        if(pendingHandles!=null){handles=pendingHandles;type=AdvancedCurve.Mode.BEZIER;}
        text(type.name()+" | tick "+a+" - "+b,left+8,top+18,MUTED,right-left-16);
        for(int i=0;i<=4;i++)graphLine(gx(i/4D),graphY,gx(i/4D),graphY+graphH,EDGE);
        for(int i=-1;i<=2;i++)graphLine(graphX,gy(i),graphX+graphW,gy(i),EDGE);
        text("0",left+8,gy(0)-4,MUTED,18);text("1",left+8,gy(1)-4,MUTED,18);
        double start=poseAt(a,mode)[axis],end=poseAt(b,mode)[axis],delta=end-start;
        // Flat endpoint segments can still contain a spline excursion.
        double denom=Math.abs(delta)<1e-9?1:delta;
        int py=gy(0);
        for(int i=1;i<=96;i++){
            double t=i/96D,v;
            if(pendingHandles!=null)v=AdvancedCurve.value(type,handles,t);
            else{
                eval(selected,(float)(a+(b-a)*t));v=((mode==0?selected.pose.position:mode==1?selected.pose.rotation:selected.pose.scale)[axis]-start)/denom;
            }
            int y=gy(Math.max(-1,Math.min(2,v)));
            graphLine(gx((i-1)/96D),py,gx(t),y,ACCENT);py=y;
        }
        if(type==AdvancedCurve.Mode.BEZIER){
            graphLine(gx(0),gy(0),gx(handles.x1),gy(handles.y1),MUTED);
            graphLine(gx(1),gy(1),gx(handles.x2),gy(handles.y2),MUTED);
            for(int i=0;i<2;i++){
                final int handle=i;int x=gx(i==0?handles.x1:handles.x2),y=gy(i==0?handles.y1:handles.y2);
                Gui.drawRect(x-4,y-4,x+5,y+5,0xffffc46a);
                final AdvancedCurve.Handles original=handles;
                controls.add(new Control(x-7,y-7,15,15,()->{graphHandle=handle;pendingHandles=original;}));
            }
        }
        text("Bezier control handles",left+8,bottom-12,MUTED,right-left-16);
    }
    private void dragGraph(int mx,int my){
        if(pendingHandles==null||graphHandle<0||graphW<=0||graphH<=0)return;
        double x=(mx-graphX)/(double)graphW,y=2-3*(my-graphY)/(double)graphH;
        AdvancedCurve.Handles h=pendingHandles;
        if(graphHandle==0)pendingHandles=new AdvancedCurve.Handles(Math.min(x,h.x2),y,h.x2,h.y2);
        else pendingHandles=new AdvancedCurve.Handles(h.x1,h.y1,Math.max(x,h.x1),y);
    }
    private void endGraph(boolean apply){
        if(graphHandle<0)return;
        AdvancedCurve.Handles h=pendingHandles;graphHandle=-1;pendingHandles=null;
        if(apply&&h!=null)applyEase(AdvancedCurve.Mode.BEZIER,h);
    }
    private boolean animationTools,dopeSheet,onionSkin;
    private double playbackSpeed=1,playFraction;
    private int snapTicks=1,dopeScroll;
    private double[] copiedKey;
    private int copiedChannel=-1;
    private double[] tangent(int a,int b,int ch,boolean end){
        NavigableSet<Integer> keys=channelKeys(ch);Integer prev=keys.lower(a),next=keys.higher(b);
        double[] av=poseAt(a,ch),bv=poseAt(b,ch),pv=prev==null?av:poseAt(prev,ch),nv=next==null?bv:poseAt(next,ch);
        int duration=length();
        if(clip.loops&&keys.first()==0&&keys.last()==duration&&duration>0){
            double[] first=poseAt(0,ch),last=poseAt(duration,ch);boolean seamless=true;
            for(int k=0;k<3;k++)seamless&=Math.abs(first[k]-last[k])<1e-6;
            if(seamless&&prev==null){Integer q=keys.lower(duration);if(q!=null&&q>0){pv=poseAt(q,ch);prev=q-duration;}}
            if(seamless&&next==null){Integer q=keys.higher(0);if(q!=null&&q<duration){nv=poseAt(q,ch);next=q+duration;}}
        }
        double[] v=new double[3];
        for(int k=0;k<3;k++)v[k]=end?(next==null?bv[k]-av[k]:(nv[k]-av[k])*(b-a)/(double)(next-a)):(prev==null?bv[k]-av[k]:(bv[k]-pv[k])*(b-a)/(double)(b-prev));
        return v;
    }
    private void refreshCatmull(String id,int ch){
        if(selected==null||clip==null)return;
        List<AnimationComponent> track=clip.sets.get(id);if(track==null)return;
        NavigableSet<Integer> times=KeyframeRetime.keys(track,ch);
        Integer a=null;
        for(int b:times){
            if(a!=null){
                try{
                    if(ChannelCurves.advancedMode(track,ch,a,b)==AdvancedCurve.Mode.CATMULL){
                        ArrayList<AnimationComponent> out=ChannelCurves.advanced(track,ch,a,b,AdvancedCurve.Mode.CATMULL,AdvancedCurve.Handles.defaults(),tangent(a,b,ch,false),tangent(a,b,ch,true));
                        clip.sets.put(id,out);track=out;
                    }
                }catch(IllegalArgumentException ignored){/* Preserve unsupported overlapping native ramps. */}
            }
            a=b;
        }
    }
    private void copyKey(){
        if(selected==null||clip==null)return;copiedChannel=mode;copiedKey=poseAt(graphEnd(),mode);status="Copied "+modeName()+" pose";
    }
    private void pasteKey(boolean mirror){
        if(selected==null||clip==null||copiedKey==null)return;
        setMode(copiedChannel);proposed=copiedKey.clone();
        if(mirror){if(mode==0)proposed[0]*=-1;else if(mode==1){proposed[1]*=-1;proposed[2]*=-1;}}
        preview=true;keyframe();
    }
    private void deleteKey(){
        if(selected==null||clip==null)return;int ch=mode,b=graphEnd();NavigableSet<Integer> keys=channelKeys(ch);
        if(!keys.contains(b)){status="Select a key";return;}
        String id=selected.base.identifier;ArrayList<AnimationComponent> before=copyTrack(clip,id);
        Integer prev=keys.lower(b),next=keys.higher(b);
        double[] a=prev==null?null:poseAt(prev,ch),z=next==null?null:poseAt(next,ch);
        try{
            ArrayList<AnimationComponent> after=ChannelCurves.deleteKey(before,ch,b,a,z);
            clip.sets.put(id,after);
            if(prev==null&&next!=null){
                // Retain the next pose exactly after removing the old first ramp.
                double[] now=poseAt(next,ch);
                AnimationComponent offset=new AnimationComponent("Retained first pose",1,0);
                double[] dest=KeyframeRetime.values(offset,ch,true);
                for(int k=0;k<3;k++)dest[k]=z[k]-now[k];
                if(KeyframeRetime.nonzero(dest))after.add(offset);after.add(KeyframeRetime.marker(ch,next));
            }
            Collections.sort(after);refreshCatmull(id,ch);
            recordTrack(clip,selected,id,before,copyTrack(clip,id),b,b,ch);seek(b);dirty=true;status="Key deleted";
        }catch(IllegalArgumentException ex){status=ex.getMessage();}
    }
    private void bakeChannel(){
        if(selected==null||clip==null)return;int n=length(),ch=mode,at=frame;if(n>1200)return;
        String id=selected.base.identifier;ArrayList<AnimationComponent> before=copyTrack(clip,id);if(before==null)return;
        double[][] samples=new double[n+1][];for(int i=0;i<=n;i++)samples[i]=poseAt(i,ch);
        double[] base=ch==0?selected.base.position:ch==1?selected.base.rotation:selected.base.scale;
        ArrayList<AnimationComponent> after=ChannelCurves.bake(before,ch,samples,base);
        restoreTrack(clip,selected,id,after,at,ch);recordTrack(clip,selected,id,before,after,at,at,ch);dirty=true;status="Baked channel at 20 ticks/sec";
    }
    private void bakeClip(){
        if(clip==null)return;int n=length();if(n>1200||(long)(n+1)*bones.size()>120000){status="Bake sample budget exceeded";return;}
        Map<String,ArrayList<AnimationComponent>> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
        for(Node bone:bones){
            String id=bone.base.identifier;ArrayList<AnimationComponent> old=copyTrack(clip,id);if(old==null)continue;
            double[][][] s=new double[3][n+1][];
            for(int t=0;t<=n;t++){eval(bone,t);s[0][t]=bone.pose.position.clone();s[1][t]=bone.pose.rotation.clone();s[2][t]=bone.pose.scale.clone();}
            ArrayList<AnimationComponent> result=old;
            for(int ch=0;ch<3;ch++)if(!KeyframeRetime.keys(result,ch).isEmpty())result=ChannelCurves.bake(result,ch,s[ch],ch==0?bone.base.position:ch==1?bone.base.rotation:bone.base.scale);
            if(result!=old){before.put(id,old);after.put(id,result);}
        }
        if(after.isEmpty())return;Animation a=clip;Node bone=selected;int at=frame,ch=mode;
        restoreBatch(a,after,bone,at,ch);history.record(()->restoreBatch(a,before,bone,at,ch),()->restoreBatch(a,after,bone,at,ch));dirty=true;status="Baked clip at 20 ticks/sec";
    }
    private void trimTrailing(){
        if(clip==null||frame<=0)return;int target=frame;
        for(List<AnimationComponent> t:clip.sets.values())for(AnimationComponent c:t)if(c.startKey+c.length>target){
            if(c.hidden||KeyframeRetime.nonzero(c.posChange)||KeyframeRetime.nonzero(c.rotChange)||KeyframeRetime.nonzero(c.scaleChange)||
                KeyframeRetime.nonzero(c.posOffset)||KeyframeRetime.nonzero(c.rotOffset)||KeyframeRetime.nonzero(c.scaleOffset)||c.opacityChange!=0||c.opacityOffset!=0||
                c.name==null||!(c.name.equals("Duration")||c.name.equals("End"))){status="Cannot trim through authored keys";return;}
        }
        Animation a=clip;Map<String,ArrayList<AnimationComponent>> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
        for(Map.Entry<String,ArrayList<AnimationComponent>> e:a.sets.entrySet()){
            ArrayList<AnimationComponent> old=new ArrayList<>(e.getValue()),n=new ArrayList<>(old);
            n.removeIf(c->c.startKey+c.length>target);if(n.size()!=old.size()){before.put(e.getKey(),old);after.put(e.getKey(),n);}
        }
        if(roots.isEmpty())return;String id=roots.get(0).base.identifier;
        if(!before.containsKey(id)){ArrayList<AnimationComponent> original=copyTrack(a,id);before.put(id,original==null?new ArrayList<>():original);after.put(id,new ArrayList<>(before.get(id)));}
        after.get(id).add(new AnimationComponent("Duration",1,target-1));
        Node bone=selected;int ch=mode;restoreBatch(a,after,bone,target,ch);history.record(()->restoreBatch(a,before,bone,target,ch),()->restoreBatch(a,after,bone,target,ch));dirty=true;
    }
    private void drawAnimationTools(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("ANIMATION TOOLS",10,10,ACCENT,w-20);button(w-65,4,60,17,"Done",false,()->animationTools=false);
        String[] labels={"Duplicate clip","Delete clip","Copy pose","Paste pose","Mirror paste","Delete key","Bake channel","Bake clip","Trim empty end","Dope sheet","Onion skin","Speed "+playbackSpeed+"x","Snap "+snapTicks+"t"};
        Runnable[] actions={this::duplicate,this::deleteCurrent,this::copyKey,()->pasteKey(false),()->pasteKey(true),this::deleteKey,this::bakeChannel,this::bakeClip,this::trimTrailing,()->dopeSheet=!dopeSheet,()->onionSkin=!onionSkin,()->playbackSpeed=playbackSpeed==.25?.5:playbackSpeed==.5?1:playbackSpeed==1?2:playbackSpeed==2?4:.25,()->snapTicks=snapTicks==1?2:snapTicks==2?5:snapTicks==5?10:1};
        int columns=Math.max(2,w/105),cw=(w-12)/columns;
        for(int i=0;i<labels.length;i++)button(6+(i%columns)*cw,30+(i/columns)*20,cw-4,17,labels[i],i==9?dopeSheet:i==10&&onionSkin,actions[i]);
        int y=35+((labels.length+columns-1)/columns)*20;text("EASING",10,y,ACCENT,w-20);
        AdvancedCurve.Mode[] modes=AdvancedCurve.Mode.values();
        for(int i=0;i<modes.length;i++){AdvancedCurve.Mode e=modes[i];button(6+(i%columns)*cw,y+14+(i/columns)*20,cw-4,17,e.name(),false,()->{applyEase(e,AdvancedCurve.Handles.defaults());animationTools=false;});}
        text(status,8,h-12,MUTED,w-16);boolean l=Mouse.isButtonDown(0);if(l&&!leftDown)for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}leftDown=l;
    }
    private void openAnimationTools(){if(workMode!=WorkMode.ANIMATE)return;finishGizmo(false);playing=false;animationTools=true;}
    private void drawDopeSheet(){
        Gui.drawRect(left,bottom,right,h,0xff202229);panelTitle("DOPE SHEET",left,bottom,right-left);
        button(left+80,bottom+1,45,15,"Tracks",false,()->dopeSheet=false);
        int tx=timelineX(),topRow=bottom+20,rows=Math.max(1,(h-topRow-13)/14);
        dopeScroll=Math.max(0,Math.min(dopeScroll,Math.max(0,bones.size()-rows)));timelineTop=topRow;timelineEnd=h-13;
        for(int i=dopeScroll;i<bones.size()&&i<dopeScroll+rows;i++){
            Node bone=bones.get(i);int y=topRow+(i-dopeScroll)*14;
            if(bone==selected)Gui.drawRect(left,y,right,y+13,0xff303a4d);
            text(boneName(bone),left+4,y+3,FG,tx-left-8);controls.add(new Control(left,y,tx-left,13,()->select(bone)));
            if(clip==null)continue;Set<Integer> times=new TreeSet<>();List<AnimationComponent> t=clip.sets.get(bone.base.identifier);
            for(int ch=0;ch<3;ch++)times.addAll(KeyframeRetime.keys(t,ch));
            for(int tick:times){int x=timeX(tick);if(x<tx+3||x>=right-3)continue;diamond(x,y+6,0xffa8b6d4);
                controls.add(new Control(x-4,y,9,13,()->{select(bone);seek(tick);dopeSheet=false;}));}
        }
        int x=timeX(frame);if(x>=tx&&x<right)Gui.drawRect(x,topRow,x+1,h-13,ACCENT);
    }
    private void keyframe(){
        if(workMode==WorkMode.MODEL){applyProperty();return;}
        if(workMode!=WorkMode.ANIMATE)return;
        if(selected==null||locked.contains(selected.base.identifier)||clip==null){status="Create or select a clip first.";return;}
        try{
            double[] desired=preview&&proposed!=null?proposed.clone():readFields();
            eval(selected,frame);double[] current=channel(selected),delta=new double[3];
            boolean changed=false;
            for(int i=0;i<3;i++){delta[i]=desired[i]-current[i];changed|=Math.abs(delta[i])>1e-7;}
            if(!changed){
                String id=selected.base.identifier;ArrayList<AnimationComponent> before=copyTrack(clip,id);
                if(KeyframeRetime.keys(before,mode).contains(frame)){status="Key already exists";return;}
                ArrayList<AnimationComponent> track=clip.sets.computeIfAbsent(id,k->new ArrayList<>());track.add(KeyframeRetime.marker(mode,frame));Collections.sort(track);
                recordTrack(clip,selected,id,before,copyTrack(clip,id),frame,frame,mode);dirty=true;keyTick=frame;keyChannel=mode;status="Pose key added";return;
            }
            String id=selected.base.identifier;
            ArrayList<AnimationComponent> before=copyTrack(clip,id);
            ArrayList<AnimationComponent> track=clip.sets.computeIfAbsent(id,k->new ArrayList<>());
            int prev=0,next=Integer.MAX_VALUE;
            // Offset-only components are instantaneous keys, not one-tick
            // ramps. Also isolate the active channel from other transforms.
            for(int t:KeyframeRetime.keys(track,mode)){
                if(t<frame)prev=Math.max(prev,t);if(t>frame)next=Math.min(next,t);
            }
            // Tabula components accumulate their changes. Add a local correction ramp in/out,
            // leaving the preexisting native curve and all unaffected components intact.
            AnimationComponent in=new AnimationComponent("Key "+frame+" "+modeName(),Math.max(1,frame-prev),frame==0?0:prev);
            double[] dest=component(in,frame==0);
            for(int i=0;i<3;i++)dest[i]=delta[i];
            track.add(in);
            if(next!=Integer.MAX_VALUE){
                AnimationComponent out=new AnimationComponent("Return "+frame+" "+modeName(),next-frame,frame);
                double[] reverse=component(out,false);
                for(int i=0;i<3;i++)reverse[i]=-delta[i];track.add(out);
            }
            Collections.sort(track);refreshCatmull(id,mode);recordTrack(clip,selected,id,before,copyTrack(clip,id),frame,frame,mode);
            dirty=true;preview=false;proposed=null;refreshFields();
            keyTick=frame;keyChannel=mode;
            status="Keyed "+selected.base.name+" at tick "+frame+".";
        }catch(RuntimeException ex){status="Enter finite transform values (scale > 0).";}
    }
    private double[] component(AnimationComponent c,boolean offset){
        if(mode==0)return offset?c.posOffset:c.posChange;
        if(mode==1)return offset?c.rotOffset:c.rotChange;
        return offset?c.scaleOffset:c.scaleChange;
    }
    private String modeName(){return mode==0?"Position":mode==1?"Rotation":"Scale";}
    private void duration(Animation a,int t){
        if(roots.isEmpty())return;
        a.sets.computeIfAbsent(roots.get(0).base.identifier,k->new ArrayList<>()).add(new AnimationComponent("Duration",1,Math.max(0,t-1)));
    }
    private void newClip(){
        String label=name.getText().trim();
        if(label.isEmpty()||clip!=null&&label.equals(clip.name))label="New animation";
        String base=label;int i=2;
        while(hasName(label))label=base+" "+i++;
        Animation old=clip;int oldFrame=frame;
        Animation a=new Animation(label);duration(a,40);project.anims.add(a);dirty=true;choose(a);
        history.record(()->{project.anims.remove(a);choose(old);seek(oldFrame);},()->{project.anims.add(a);choose(a);});
        status="New native Tabula clip. Select a bone and set keys.";
    }
    private boolean hasName(String name){for(Animation a:project.anims)if(a.name.equals(name))return true;return false;}
    private void rename(){
        if(clip==null)return;
        Animation a=clip;String old=a.name,next=name.getText().trim();
        if(next.isEmpty()||old.equals(next))return;
        a.name=next;dirty=true;
        history.record(()->{a.name=old;focusClip(a);name.setText(old);},()->{a.name=next;focusClip(a);name.setText(next);});
    }
    private void toggleLoop(){
        if(clip==null)return;
        Animation a=clip;boolean old=a.loops;
        a.loops=!old;dirty=true;
        history.record(()->{a.loops=old;focusClip(a);},()->{a.loops=!old;focusClip(a);});
    }
    private void extendClip(){
        if(clip==null||length()>=1200)return;
        if(roots.isEmpty())return;
        Animation a=clip;String id=roots.get(0).base.identifier;
        ArrayList<AnimationComponent> before=copyTrack(a,id);
        int at=frame;duration(a,Math.min(1200,length()+20));dirty=true;
        recordTrack(a,selected,id,before,copyTrack(a,id),at,at,mode);
    }
    private void clearKey(){keyTick=-1;keyChannel=-1;dragKey=false;dragKeyMoved=false;dragKeyTarget=-1;}
    private static ArrayList<AnimationComponent> copyTrack(Animation a,String id){
        List<AnimationComponent> track=a.sets.get(id);
        return track==null?null:new ArrayList<>(track);
    }
    private void focusClip(Animation a){
        if(clip!=a)choose(a);
        playing=false;preview=false;proposed=null;clearKey();
        frame=Math.min(frame,length());refreshFields();
    }
    private void restoreTrack(Animation a,Node bone,String id,ArrayList<AnimationComponent> data,int at,int ch){
        if(data==null)a.sets.remove(id);else a.sets.put(id,new ArrayList<>(data));
        focusClip(a);selected=bone;mode=ch;seek(at);
    }
    private void recordTrack(Animation a,Node bone,String id,ArrayList<AnimationComponent> before,
                             ArrayList<AnimationComponent> after,int from,int to,int ch){
        history.record(()->restoreTrack(a,bone,id,before,from,ch),()->restoreTrack(a,bone,id,after,to,ch));
    }
    private void historyStep(boolean redo){
        if(gizmoDrag!=null)finishGizmo(false);
        clearKey();playing=false;preview=false;proposed=null;
        name.setFocused(false);for(GuiTextField v:values)v.setFocused(false);
        for(GuiTextField v:attachmentFields)v.setFocused(false);
        boolean ok=redo?history.redo():history.undo();
        if(ok){dirty=true;refreshFields();status=redo?"Redid animation edit.":"Undid animation edit.";}
        else{refreshFields();status=redo?"Nothing to redo.":"Nothing to undo.";}
    }
    private NavigableSet<Integer> channelKeys(int ch){
        return clip==null||selected==null?new TreeSet<>():KeyframeRetime.keys(clip.sets.get(selected.base.identifier),ch);
    }
    private boolean beginKeyDrag(int x,int y){
        KeyMarker best=null;double distance=Double.POSITIVE_INFINITY;
        for(KeyMarker k:keyMarkers){
            double d=Math.hypot(x-k.x,y-k.y);
            if(d<=6&&d<distance){distance=d;best=k;}
        }
        if(best==null)return false;
        setMode(best.channel);seek(best.tick);
        keyTick=best.tick;keyChannel=best.channel;dragKeyTarget=keyTick;
        keyMouseStart=x;dragKey=true;dragKeyMoved=false;
        status="Key selected.";
        return true;
    }
    private void updateKeyDrag(int x){
        if(Math.abs(x-keyMouseStart)>=2)dragKeyMoved=true;
        if(dragKeyMoved)dragKeyTarget=KeyframeTiming.destination(channelKeys(keyChannel),keyTick,timeAt(x),length());
    }
    private void finishKeyDrag(){
        if(!dragKey)return;
        int dest=dragKeyTarget;boolean moved=dragKeyMoved;
        dragKey=false;dragKeyMoved=false;dragKeyTarget=-1;
        if(moved)moveKey(dest);
    }
    private void moveKey(int requested){
        if(clip==null||selected==null||keyTick<0||keyChannel<0)return;
        int source=keyTick,ch=keyChannel,oldLength=length();
        int dest=KeyframeTiming.destination(channelKeys(ch),source,requested,oldLength);
        if(dest==source)return;
        String id=selected.base.identifier;
        ArrayList<AnimationComponent> before=copyTrack(clip,id);
        if(before==null)return;
        ArrayList<AnimationComponent> after=KeyframeRetime.move(before,ch,source,dest);
        clip.sets.put(id,after);
        if(length()<oldLength)after.add(new AnimationComponent("Duration",1,oldLength-1));
        Collections.sort(after);refreshCatmull(id,ch);
        recordTrack(clip,selected,id,before,copyTrack(clip,id),source,dest,ch);
        dirty=true;mode=ch;seek(dest);
        keyTick=dest;keyChannel=ch;
        status="Moved "+modeName()+" key "+source+" to "+dest+".";
    }
    void recover(){
        if(!dirty)return;
        try{
            ProjectInfo copy=new Gson().fromJson(project.getAsJson(),ProjectInfo.class);copy.bufferedTexture=project.bufferedTexture;
            if(copy.metadata!=null&&layerStateTouched){String data=layerStack==null?null:layerStack.encode();copy.metadata.removeIf(s->s.startsWith(StudioLayers.PREFIX));if(data!=null)copy.metadata.add(data);}
            java.nio.file.Path dir=new java.io.File(mc.gameDir,"config/srpau-recovery").toPath();java.nio.file.Files.createDirectories(dir);
            java.nio.file.Path target=dir.resolve(java.util.UUID.nameUUIDFromBytes(projectId.getBytes(java.nio.charset.StandardCharsets.UTF_8))+".tbl"),tmp=java.nio.file.Files.createTempFile(dir,"recovery-",".tmp");
            try{try(java.util.zip.ZipOutputStream out=new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(tmp))){out.putNextEntry(new java.util.zip.ZipEntry("model.json"));out.write(copy.getAsJson().getBytes(java.nio.charset.StandardCharsets.UTF_8));out.closeEntry();if(copy.bufferedTexture!=null){out.putNextEntry(new java.util.zip.ZipEntry("texture.png"));javax.imageio.ImageIO.write(copy.bufferedTexture,"PNG",out);out.closeEntry();}}
                try{java.nio.file.Files.move(tmp,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);}catch(java.nio.file.AtomicMoveNotSupportedException ex){java.nio.file.Files.move(tmp,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}}
            finally{java.nio.file.Files.deleteIfExists(tmp);}
        }catch(Exception ex){org.apache.logging.log4j.LogManager.getLogger("SRPAnimationUtil").warn("Studio recovery snapshot failed",ex);}
    }
    void dispose(){if(upgradedTexture!=null){upgradedTexture.deleteGlTexture();upgradedTexture=null;}}
    private void apply(){finishPaint();if(commitProject())BoneEditorEvents.close();}
    private void button(int x,int y,int width,int height,String text,boolean on,Runnable action){
        Gui.drawRect(x,y,x+width,y+height,on?0xff365879:EDGE);
        Gui.drawRect(x+1,y+1,x+width-1,y+height-1,on?0xff34577a:0xff353c47);
        font.drawString(font.trimStringToWidth(text,width-4),x+3,y+(height-8)/2,FG);
        controls.add(new Control(x,y,width,height,action));
    }
    private void text(String s,int x,int y,int color,int max){font.drawString(font.trimStringToWidth(s,Math.max(0,max)),x,y,color);}
    private String boneName(Node n){return n==null?"No bone selected":n.base.name.replaceFirst("^[0-9]{4,}_","");}
    private void visibleBones(Node n,List<Node> result){
        if(workMode!=WorkMode.ANIMATE||n.bone||showCubeRows)result.add(n);
        if(!collapsed.contains(n))for(Node c:n.children)visibleBones(c,result);
    }
    private boolean hasBoneChildren(Node n){
        for(Node c:n.children)if(workMode!=WorkMode.ANIMATE||showCubeRows||c.bone||hasBoneChildren(c))return true;
        return false;
    }
    private void checker(){
        Gui.drawRect(left,top,right,bottom,woodBackground?0xff3c3026:0xff191b20);
        int cell=10;
        for(int y=top;y<bottom;y+=cell)for(int x=left;x<right;x+=cell)
            if(((x-left)/cell+(y-top)/cell)%2==0)Gui.drawRect(x,y,Math.min(right,x+cell),Math.min(bottom,y+cell),0xff1e2026);
    }
    private double[] attachmentChannel(){return attachmentRotation?playerDummy.rotation:playerDummy.position;}
    private void refreshAttachmentFields(){
        double[] v=attachmentChannel();
        for(int i=0;i<3;i++)attachmentFields[i].setText(String.format(Locale.ROOT,"%.3f",v[i]));
    }
    private void attachPlayer(){
        if(selected==null){status="Select a bone to attach the player.";return;}
        attachedBone=selected;attachmentVisible=true;attachmentSettings=h>=400;playerDummy.reset();refreshAttachmentFields();
        status="Player attached to "+boneName(attachedBone)+" (preview only).";
    }
    private void detachPlayer(){
        attachedBone=null;for(GuiTextField f:attachmentFields)f.setFocused(false);
        status="Player preview detached.";
    }
    private void readAttachment(){
        double[] next=new double[3];
        for(int i=0;i<3;i++){
            next[i]=Double.parseDouble(attachmentFields[i].getText());
            if(!Double.isFinite(next[i])||Math.abs(next[i])>100000)throw new IllegalArgumentException("Invalid offset");
        }
        System.arraycopy(next,0,attachmentChannel(),0,3);
    }
    private void adjustAttachment(int axis,int direction){
        double[] v=attachmentChannel();
        v[axis]+=direction*(attachmentRotation?5D:.5D);refreshAttachmentFields();
    }
    private int attachmentPanel(){
        int width=w-right;
        panelTitle("PLAYER ATTACHMENT",right,80,width);
        button(right+5,101,Math.max(45,width-10),16,attachedBone==null?"Attach player":"Attach to selection",false,this::attachPlayer);
        if(attachedBone==null)return 123;
        text("On: "+boneName(attachedBone),right+5,121,FG,width-10);
        button(right+5,134,48,16,attachmentVisible?"Hide":"Show",attachmentVisible,()->attachmentVisible=!attachmentVisible);
        button(right+56,134,49,16,"Detach",false,this::detachPlayer);
        button(right+5,153,Math.max(45,width-10),16,attachmentSettings?"Collapse settings":"Adjust attachment",attachmentSettings,()->{attachmentSettings=!attachmentSettings;for(GuiTextField f:attachmentFields)f.setFocused(false);});
        if(!attachmentSettings)return 173;
        button(right+5,172,48,16,"Offset",!attachmentRotation,()->{attachmentRotation=false;refreshAttachmentFields();});
        button(right+56,172,49,16,"Rotate",attachmentRotation,()->{attachmentRotation=true;refreshAttachmentFields();});
        for(int i=0;i<3;i++){
            final int k=i;int y=192+i*18;
            text("XYZ".substring(i,i+1),right+5,y+4,MUTED,12);
            attachmentFields[i].x=right+18;attachmentFields[i].y=y;attachmentFields[i].drawTextBox();
            button(right+68,y,16,16,"-",false,()->adjustAttachment(k,-1));
            button(right+87,y,16,16,"+",false,()->adjustAttachment(k,1));
        }
        button(right+5,248,20,16,"-",false,()->playerDummy.size=Math.max(.1,playerDummy.size-.1));
        text(String.format(Locale.ROOT,"%.1fx",playerDummy.size),right+29,252,FG,42);
        button(right+65,248,20,16,"+",false,()->playerDummy.size=Math.min(10,playerDummy.size+.1));
        button(right+5,267,48,16,"Reset",false,()->{playerDummy.reset();refreshAttachmentFields();});
        button(right+56,267,49,16,"Copy",false,()->{
            net.minecraft.client.gui.GuiScreen.setClipboardString(
                "bone="+attachedBone.base.name+"; id="+attachedBone.base.identifier+
                "; offset="+Arrays.toString(playerDummy.position)+"; rotation="+Arrays.toString(playerDummy.rotation)+"; scale="+playerDummy.size);
            status="Attachment parameters copied (model pixels / degrees).";
        });
        return 289;
    }
    private void switchWork(WorkMode m){
        finishGizmo(false);finishPaint();playing=false;preview=false;proposed=null;graph=false;workMode=m;clearKey();
        name.setFocused(false);colorField.setFocused(false);for(GuiTextField f:values)f.setFocused(false);for(GuiTextField f:attachmentFields)f.setFocused(false);
        if(m==WorkMode.ANIMATE&&selected!=null&&!selected.bone)selected=null;
        multiSelected.clear();if(selected!=null)multiSelected.add(selected.base.identifier);
        if(m==WorkMode.MODEL){property=mode;if(selected!=null)name.setText(selected.base.name);}
        else if(clip!=null)name.setText(clip.name);
        refreshFields();
    }
    private void rebuild(){
        String id=selected==null?null:selected.base.identifier;
        roots.clear();bones.clear();mesh.boxList.clear();
        mesh.textureWidth=project.textureWidth;mesh.textureHeight=project.textureHeight;
        for(CubeInfo c:project.cubes)roots.add(node(c,0));for(CubeGroup g:project.cubeGroups)addGroup(g);
        selected=id==null?null:findNode(id);if(selected!=null&&!project.getAllCubes().contains(selected.base))selected=null;
        Set<String> present=new HashSet<>();for(CubeInfo c:project.getAllCubes())present.add(c.identifier);multiSelected.retainAll(present);
        if(attachedBone!=null&&!project.getAllCubes().contains(attachedBone.base))attachedBone=null;
        project.cubeCount=project.getAllCubes().size();refreshFields();
    }
    private Node findNode(String id){return nodeCache.get(id);}
    private List<CubeInfo> container(CubeInfo c){
        if(project.cubes.contains(c))return project.cubes;
        for(CubeInfo parent:project.getAllCubes())if(parent.getChildren().contains(c))return parent.getChildren();
        return groupContainer(project.cubeGroups,c);
    }
    private List<CubeInfo> groupContainer(List<CubeGroup> gs,CubeInfo c){
        for(CubeGroup g:gs){if(g.cubes.contains(c))return g.cubes;List<CubeInfo> r=groupContainer(g.cubeGroups,c);if(r!=null)return r;}return null;
    }
    private void visibility(Node n){
        if(n==null)return;CubeInfo c=n.base;boolean old=c.hidden;
        c.hidden=!old;dirty=true;history.record(()->c.hidden=old,()->c.hidden=!old);
    }
    private void showAll(){
        List<CubeInfo> hidden=new ArrayList<>();for(CubeInfo c:project.getAllCubes())if(c.hidden){hidden.add(c);c.hidden=false;}
        List<CubeGroup> groups=new ArrayList<>();for(CubeGroup g:allGroups())if(g.hidden){groups.add(g);g.hidden=false;}
        if(hidden.isEmpty()&&groups.isEmpty())return;dirty=true;rebuild();history.record(()->{hidden.forEach(c->c.hidden=true);groups.forEach(g->g.hidden=true);rebuild();},()->{hidden.forEach(c->c.hidden=false);groups.forEach(g->g.hidden=false);rebuild();});
    }
    private double[] propertyValues(CubeInfo c){
        switch(property){
            case 0:return c.position.clone();case 1:return c.rotation.clone();case 2:return c.scale.clone();
            case 3:return new double[]{c.dimensions[0],c.dimensions[1],c.dimensions[2]};
            case 4:return c.offset.clone();case 5:return new double[]{c.txOffset[0],c.txOffset[1],0};
            case 6:return new double[]{c.mcScale,0,0};default:return new double[]{c.opacity,0,0};
        }
    }
    private void writeProperty(CubeInfo c,int prop,double[] v){
        switch(prop){
            case 0:c.position=v.clone();break;case 1:c.rotation=v.clone();break;case 2:c.scale=v.clone();break;
            case 3:for(int i=0;i<3;i++)c.dimensions[i]=(int)Math.round(v[i]);break;case 4:c.offset=v.clone();break;
            case 5:for(int i=0;i<2;i++)c.txOffset[i]=(int)Math.round(v[i]);break;case 6:c.mcScale=v[0];break;case 7:c.opacity=v[0];break;
        }
        rebuild();
    }
    private void applyProperty(){
        if(selected==null||locked.contains(selected.base.identifier))return;CubeInfo c=selected.base;int prop=property;
        try{
            double[] old=propertyValues(c),v=preview&&proposed!=null&&prop<=2?proposed.clone():new double[3];
            if(!preview||proposed==null||prop>2)for(int i=0;i<3;i++)v[i]=Double.parseDouble(values[i].getText());
            for(double d:v)if(!Double.isFinite(d)||Math.abs(d)>100000)throw new IllegalArgumentException();
            if(prop==2)for(double d:v)if(d<=0)throw new IllegalArgumentException();
            if(prop==3)for(double d:v)if(d<0||d>2048)throw new IllegalArgumentException();
            if(prop==5&&(v[0]<0||v[1]<0))throw new IllegalArgumentException();
            if(prop==7&&(v[0]<0||v[0]>100))throw new IllegalArgumentException();
            preview=false;proposed=null;
            if(Arrays.equals(old,v))return;
            if(prop<=2&&multiSelected.size()>1){
                Map<CubeInfo,double[]> prev=new LinkedHashMap<>(),next=new LinkedHashMap<>();
                for(CubeInfo q:project.getAllCubes())if(multiSelected.contains(q.identifier)&&!locked.contains(q.identifier)&&Objects.equals(q.parentIdentifier,c.parentIdentifier)){
                    double[] a=propertyValues(q),b=a.clone();for(int k=0;k<3;k++)b[k]=prop==2?a[k]*v[k]/old[k]:a[k]+v[k]-old[k];prev.put(q,a);next.put(q,b);
                }
                Runnable undo=()->prev.forEach((q,a)->writeProperty(q,prop,a)),redo=()->next.forEach((q,a)->writeProperty(q,prop,a));redo.run();history.record(undo,redo);
            }else{writeProperty(c,prop,v);history.record(()->writeProperty(c,prop,old),()->writeProperty(c,prop,v));}dirty=true;
        }catch(RuntimeException ex){status="Invalid property value";}
    }
    private void renameCube(){
        if(selected==null||locked.contains(selected.base.identifier))return;CubeInfo c=selected.base;String old=c.name,v=name.getText().trim();
        if(v.isEmpty()||v.equals(old))return;c.name=v;history.record(()->c.name=old,()->c.name=v);dirty=true;
    }
    private void mirrorUV(){
        if(selected==null)return;CubeInfo c=selected.base;boolean old=c.txMirror;c.txMirror=!old;rebuild();
        history.record(()->{c.txMirror=old;rebuild();},()->{c.txMirror=!old;rebuild();});dirty=true;
    }
    private void addCube(boolean bone){
        CubeInfo c=new CubeInfo(bone?"Bone":"Cube");
        if(bone){c.dimensions=new int[3];c.metadata.add("srpau:bone");}else c.dimensions=new int[]{4,4,4};
        CubeInfo parent=selected==null?null:selected.base;
        List<CubeInfo> list=parent==null?project.cubes:parent.getChildren();c.parentIdentifier=parent==null?null:parent.identifier;
        list.add(c);rebuild();select(findNode(c.identifier));name.setText(c.name);dirty=true;
        history.record(()->{list.remove(c);rebuild();},()->{list.add(c);rebuild();});
    }
    private void collectIds(CubeInfo c,Set<String> ids){ids.add(c.identifier);for(CubeInfo child:c.getChildren())collectIds(child,ids);}
    private void deleteCube(){
        if(selected==null||locked.contains(selected.base.identifier))return;CubeInfo c=selected.base;
        if(!c.identifier.equals(deleteConfirm)){deleteConfirm=c.identifier;status="Delete again to remove cube, children and tracks.";return;}
        deleteConfirm="";List<CubeInfo> list=container(c);if(list==null)return;int at=list.indexOf(c);Set<String> ids=new HashSet<>();collectIds(c,ids);
        Map<Animation,Map<String,ArrayList<AnimationComponent>>> tracks=new IdentityHashMap<>();
        for(Animation a:project.anims){Map<String,ArrayList<AnimationComponent>> removed=new HashMap<>();for(String id:ids){ArrayList<AnimationComponent> t=a.sets.remove(id);if(t!=null)removed.put(id,t);}tracks.put(a,removed);}
        list.remove(c);rebuild();dirty=true;
        history.record(()->{list.add(Math.min(at,list.size()),c);tracks.forEach((a,m)->a.sets.putAll(m));rebuild();},
            ()->{list.remove(c);tracks.forEach((a,m)->m.keySet().forEach(a.sets::remove));rebuild();});
    }
    private void copyCube(){if(selected!=null){CubeInfo c=selected.base;clipboard=new Gson().fromJson(new Gson().toJson(c),CubeInfo.class);clipboardContainer=container(c);clipboardParent=c.parentIdentifier;clipboardTracks.clear();Set<String> ids=new HashSet<>();collectIds(c,ids);
        for(Animation a:project.anims)for(String id:ids){ArrayList<AnimationComponent> t=a.sets.get(id);if(t!=null)clipboardTracks.computeIfAbsent(id,k->new HashMap<>()).put(a.identifier,new ArrayList<>(t));}status="Copied cube hierarchy";}}
    private void renew(CubeInfo c,String parent,Map<String,String> remap){
        String old=c.identifier;c.identifier=new CubeInfo("id").identifier;remap.put(old,c.identifier);c.parentIdentifier=parent;
        for(CubeInfo child:c.getChildren())renew(child,c.identifier,remap);
    }
    private void pasteCube(boolean child,boolean children){pasteCube(child,children,false);}
    private void pasteCube(boolean child,boolean children,boolean inPlace){
        if(clipboard==null)return;CubeInfo c=new Gson().fromJson(new Gson().toJson(clipboard),CubeInfo.class);
        if(!children)c.getChildren().clear();CubeInfo par=child&&selected!=null?selected.base:null;
        List<CubeInfo> list=par==null?project.cubes:par.getChildren();String parent=par==null?null:par.identifier;
        if(inPlace){Object obj=clipboardParent==null?null:project.getObjectByIdent(clipboardParent);if(obj instanceof CubeInfo){par=(CubeInfo)obj;list=par.getChildren();parent=par.identifier;}
            else if(clipboardContainer!=null&&clipboardParent==null){for(CubeGroup g:allGroups())if(g.cubes==clipboardContainer){list=g.cubes;break;}}}
        final List<CubeInfo> destination=list;Map<String,String> remap=new HashMap<>();renew(c,parent,remap);
        Map<Animation,Map<String,ArrayList<AnimationComponent>>> added=new IdentityHashMap<>();
        if(copyTracks)for(Animation a:project.anims)for(Map.Entry<String,String> e:remap.entrySet()){
            Map<String,ArrayList<AnimationComponent>> tracks=clipboardTracks.get(e.getKey());if(tracks==null||!tracks.containsKey(a.identifier))continue;
            ArrayList<AnimationComponent> t=new ArrayList<>();for(AnimationComponent old:tracks.get(a.identifier)){
                AnimationComponent n=new Gson().fromJson(new Gson().toJson(old),AnimationComponent.class);n.identifier=new AnimationComponent("id",1,0).identifier;t.add(n);}
            added.computeIfAbsent(a,k->new HashMap<>()).put(e.getValue(),t);
        }
        Runnable undo=()->{destination.remove(c);added.forEach((a,m)->m.keySet().forEach(a.sets::remove));rebuild();};
        Runnable redo=()->{destination.add(c);added.forEach((a,m)->a.sets.putAll(m));rebuild();};
        redo.run();select(findNode(c.identifier));dirty=true;history.record(undo,redo);
    }
    private void cutCube(){if(selected==null||locked.contains(selected.base.identifier))return;copyCube();deleteConfirm=selected.base.identifier;deleteCube();}
    private void duplicate(){if(workMode==WorkMode.ANIMATE){if(clip==null)return;Animation a=new Gson().fromJson(new Gson().toJson(clip),Animation.class);a.identifier=new Animation("id").identifier;
        String base=a.name+" copy";a.name=base;for(int i=2;hasName(a.name);i++)a.name=base+" "+i;Animation prev=clip;project.anims.add(a);choose(a);dirty=true;
        history.record(()->{project.anims.remove(a);choose(prev);},()->{project.anims.add(a);choose(a);});}
        else{copyCube();pasteCube(false,true,true);}}
    private void deleteCurrent(){if(workMode!=WorkMode.ANIMATE){deleteCube();return;}if(clip==null)return;
        Animation a=clip;if(!a.identifier.equals(deleteConfirm)){deleteConfirm=a.identifier;status="Delete again to remove clip.";return;}deleteConfirm="";
        int i=project.anims.indexOf(a);project.anims.remove(a);choose(project.anims.isEmpty()?null:project.anims.get(Math.min(i,project.anims.size()-1)));dirty=true;
        history.record(()->{project.anims.add(Math.min(i,project.anims.size()),a);choose(a);},()->{project.anims.remove(a);choose(project.anims.isEmpty()?null:project.anims.get(0));});
    }
    private int studioTexture(){
        if(project.bufferedTexture==null){if(upgradedTexture!=null){upgradedTexture.deleteGlTexture();upgradedTexture=null;}return -1;}
        if(upgradedTexture==null) {upgradedTexture=new net.minecraft.client.renderer.texture.DynamicTexture(project.bufferedTexture);textureDirty=false;}
        else if(textureDirty){int[] data=upgradedTexture.getTextureData();java.awt.image.BufferedImage im=project.bufferedTexture;
            if(data.length!=im.getWidth()*im.getHeight()){upgradedTexture.deleteGlTexture();upgradedTexture=new net.minecraft.client.renderer.texture.DynamicTexture(im);}
            else{im.getRGB(0,0,im.getWidth(),im.getHeight(),data,0,im.getWidth());upgradedTexture.updateDynamicTexture();}
            textureDirty=false;
        }
        return upgradedTexture.getGlTextureId();
    }
    private boolean paintImage(){
        if(project.textureWidth<1||project.textureHeight<1||project.textureWidth>2048||project.textureHeight>2048){status="Texture dimensions unsupported";return false;}
        if(layerStack==null){
            try{layerStack=loadLayers();}catch(RuntimeException ex){status=ex.getMessage();return false;}
        }
        return true;
    }
    private void drawPaint(){
        panelTitle("TEXTURE",left,bottom,right-left);
        java.awt.image.BufferedImage im=project.bufferedTexture;if(im==null){text("Click canvas to create texture",left+8,bottom+24,MUTED,right-left-16);}
        int iw=im==null?project.textureWidth:im.getWidth(),ih=im==null?project.textureHeight:im.getHeight();if(iw<1||ih<1)return;
        double scale=Math.min((right-left-12)/(double)iw,(h-bottom-25)/(double)ih)*atlasZoom;if(scale<=0)return;
        paintW=Math.max(1,(int)(iw*scale));paintH=Math.max(1,(int)(ih*scale));paintX=left+(right-left-paintW)/2+atlasPanX;paintY=bottom+19+(h-bottom-25-paintH)/2+atlasPanY;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);GL11.glScissor((int)(left*mc.displayWidth/(double)w),0,(int)((right-left)*mc.displayWidth/(double)w),(int)((h-bottom-17)*mc.displayHeight/(double)h));
        try{
        for(int y=0;y<paintH;y+=6)for(int x=0;x<paintW;x+=6)Gui.drawRect(paintX+x,paintY+y,paintX+Math.min(paintW,x+6),paintY+Math.min(paintH,y+6),((x/6+y/6)&1)==0?0xff43434a:0xff282830);
        int tex=studioTexture();
        if(tex!=-1){GlStateManager.enableTexture2D();GlStateManager.enableBlend();GlStateManager.color(1,1,1,1);GlStateManager.bindTexture(tex);
            Gui.drawModalRectWithCustomSizedTexture(paintX,paintY,0,0,paintW,paintH,paintW,paintH);}
        if(selected!=null){CubeInfo c=selected.base;int u=c.txOffset[0],v=c.txOffset[1],ww=2*(c.dimensions[0]+c.dimensions[2]),hh=c.dimensions[1]+c.dimensions[2];
            int x=paintX+(int)(u*scale),y=paintY+(int)(v*scale),xx=paintX+(int)((u+ww)*scale),yy=paintY+(int)((v+hh)*scale);
            if(x>=paintX&&y>=paintY&&xx<=paintX+paintW&&yy<=paintY+paintH){Gui.drawRect(x,y,xx,y+1,ACCENT);Gui.drawRect(x,yy-1,xx,yy,ACCENT);Gui.drawRect(x,y,x+1,yy,ACCENT);Gui.drawRect(xx-1,y,xx,yy,ACCENT);}}
        if(pendingUV!=null){for(Map.Entry<CubeInfo,int[]> e:pendingUV.entrySet()){CubeInfo c=e.getKey();int[] uv=e.getValue();int x=paintX+(int)(uv[0]*scale),y=paintY+(int)(uv[1]*scale),xx=paintX+(int)((uv[0]+2*(c.dimensions[0]+c.dimensions[2]))*scale),yy=paintY+(int)((uv[1]+c.dimensions[1]+c.dimensions[2])*scale);Gui.drawRect(x,y,xx,yy,0x5593d28b);}}
        if(workMode==WorkMode.PAINT&&selectX0>=0){int x=paintX+(int)(Math.min(selectX0,selectX1)*scale),y=paintY+(int)(Math.min(selectY0,selectY1)*scale),xx=paintX+(int)((Math.max(selectX0,selectX1)+1)*scale),yy=paintY+(int)((Math.max(selectY0,selectY1)+1)*scale);Gui.drawRect(x,y,xx,yy,0x5574aaff);}
        }finally{GL11.glDisable(GL11.GL_SCISSOR_TEST);}
    }
    private int[] atlasPixel(int x,int y){
        if(x<left||x>=right||y<bottom+17||y>=h||x<paintX||y<paintY||x>=paintX+paintW||y>=paintY+paintH||paintW<=0||paintH<=0)return null;
        int w=project.bufferedTexture==null?project.textureWidth:project.bufferedTexture.getWidth(),h=project.bufferedTexture==null?project.textureHeight:project.bufferedTexture.getHeight();
        return new int[]{(x-paintX)*w/paintW,(y-paintY)*h/paintH};
    }
    private void beginPaint(int[] uv){
        if(uv==null||!paintImage())return;java.awt.image.BufferedImage im=layerStack.active().image;int x=uv[0],y=uv[1];
        if(x<0||y<0||x>=im.getWidth()||y>=im.getHeight())return;
        if(paintTool==StudioPaint.Tool.SELECT){selectDrag=true;selectX0=selectX1=x;selectY0=selectY1=y;return;}
        if(paintTool==StudioPaint.Tool.PICK){paintColor=project.bufferedTexture==null?im.getRGB(x,y):project.bufferedTexture.getRGB(x,y);colorField.setText(String.format(Locale.ROOT,"%08X",paintColor));return;}
        if(!layerStack.active().visible){status="Selected layer is hidden";return;}
        paintBefore=StudioPaint.copy(im,im.getWidth(),im.getHeight());paintDragging=true;paintStartX=paintLastX=x;paintStartY=paintLastY=y;
        if(paintTool==StudioPaint.Tool.FILL){StudioPaint.fill(im,x,y,paintColor);composite();finishPaint();}
        else{StudioPaint.dot(im,x,y,paintColor,brushSize,paintTool==StudioPaint.Tool.ERASER,paintMirror);composite();}
    }
    private void paintTo(int[] uv){
        if(!paintDragging||uv==null||layerStack==null)return;
        if(uv[0]==paintLastX&&uv[1]==paintLastY&&paintTool!=StudioPaint.Tool.LINE&&paintTool!=StudioPaint.Tool.RECT)return;java.awt.image.BufferedImage im=layerStack.active().image;int x=uv[0],y=uv[1];
        if(paintTool==StudioPaint.Tool.LINE||paintTool==StudioPaint.Tool.RECT){
            im=StudioPaint.copy(paintBefore,paintBefore.getWidth(),paintBefore.getHeight());layerStack.active().image=im;
            if(paintTool==StudioPaint.Tool.LINE)StudioPaint.line(im,paintStartX,paintStartY,x,y,paintColor,brushSize,false,paintMirror);
            else{StudioPaint.line(im,paintStartX,paintStartY,x,paintStartY,paintColor,brushSize,false,paintMirror);
                StudioPaint.line(im,x,paintStartY,x,y,paintColor,brushSize,false,paintMirror);StudioPaint.line(im,x,y,paintStartX,y,paintColor,brushSize,false,paintMirror);StudioPaint.line(im,paintStartX,y,paintStartX,paintStartY,paintColor,brushSize,false,paintMirror);}
        }else if(x!=paintLastX||y!=paintLastY)StudioPaint.line(im,paintLastX,paintLastY,x,y,paintColor,brushSize,paintTool==StudioPaint.Tool.ERASER,paintMirror);
        paintLastX=x;paintLastY=y;composite();
    }
    private StudioLayers loadLayers(){
        if(project.metadata!=null)for(String s:project.metadata)if(s.startsWith(StudioLayers.PREFIX)){
            try{StudioLayers l=StudioLayers.decode(s);if(l.width==project.textureWidth&&l.height==project.textureHeight&&StudioLayers.equalsPixels(l.flatten(),project.bufferedTexture))return l;
                status="Native texture changed; using flattened image";}
            catch(Exception ex){status="Could not restore layers; using flattened image";}
            break;
        }
        return new StudioLayers(project.textureWidth,project.textureHeight,project.bufferedTexture);
    }
    private void composite(){
        if(layerStack!=null)project.bufferedTexture=layerStack.flatten();textureDirty=true;layerStateTouched=true;
    }
    private void swapLayers(StudioLayers l,java.awt.image.BufferedImage flat){
        layerStack=l;project.bufferedTexture=l==null?flat:l.flatten();textureDirty=true;layerStateTouched=true;
    }
    private void finishPaint(){
        if(!paintDragging)return;paintDragging=false;lastPaintFace=null;
        StudioLayers stack=layerStack;StudioLayers.Layer layer=stack.active();
        StudioLayers.Patch patch=StudioLayers.Patch.between(paintBefore,layer.image);paintBefore=null;
        if(patch==null)return;
        history.record(()->{patch.apply(layer.image,false);if(layerStack==stack)composite();},()->{patch.apply(layer.image,true);if(layerStack==stack)composite();},patch.bytes());dirty=true;
    }
    private void clearTexture(){
        java.awt.image.BufferedImage old=project.bufferedTexture;if(old==null)return;
        if(!deleteConfirm.equals("texture")){deleteConfirm="texture";status="Clear again to remove texture";return;}deleteConfirm="";
        StudioLayers prev=layerStack;swapLayers(null,null);
        history.record(()->swapLayers(prev,old),()->swapLayers(null,null),(long)old.getWidth()*old.getHeight()*4);dirty=true;
    }
    private void setTexture(java.awt.image.BufferedImage im){
        layerStack=null;project.bufferedTexture=im==null?null:StudioPaint.copy(im,im.getWidth(),im.getHeight());textureDirty=true;
    }
    private void openLayers(){finishPaint();if(!paintImage())return;layerPanel=true;layerNameField.setText(layerStack.active().name);}
    private void layerEdit(Runnable apply,Runnable undo,long bytes){
        apply.run();composite();history.record(()->{undo.run();composite();},()->{apply.run();composite();},bytes);dirty=true;
    }
    private void addLayer(){
        try{StudioLayers s=layerStack;String old=s.activeId;StudioLayers.Layer l=s.add("Layer "+(s.items.size()+1));
            composite();history.record(()->{s.items.remove(l);s.activeId=old;composite();},()->{s.items.add(l);s.activeId=l.id;composite();},(long)s.width*s.height*4);dirty=true;}
        catch(RuntimeException ex){status=ex.getMessage();}
    }
    private void deleteLayer(){
        StudioLayers s=layerStack;StudioLayers.Layer l=s.active();if(s.items.size()<=1){status="Keep at least one layer";return;}int index=s.items.indexOf(l);
        if(!deleteConfirm.equals(l.id)){deleteConfirm=l.id;status="Delete again to remove layer";return;}deleteConfirm="";
        String next=s.items.get(index==0?1:index-1).id;
        layerEdit(()->{s.items.remove(l);s.activeId=next;},()->{s.items.add(index,l);s.activeId=l.id;},(long)s.width*s.height*4);
    }
    private void layerMove(int dir){
        StudioLayers s=layerStack;StudioLayers.Layer l=s.active();int from=s.items.indexOf(l),to=from+dir;if(to<0||to>=s.items.size())return;
        layerEdit(()->{s.items.remove(l);s.items.add(to,l);},()->{s.items.remove(l);s.items.add(from,l);},0);
    }
    private void flattenLayers(){
        StudioLayers old=layerStack;if(old==null||old.items.size()<2)return;
        StudioLayers next=new StudioLayers(old.width,old.height,old.flatten());
        swapLayers(next,null);history.record(()->swapLayers(old,null),()->swapLayers(next,null),(long)old.width*old.height*old.items.size()*4);dirty=true;
    }
    private void drawLayers(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("TEXTURE LAYERS (top first)",10,10,ACCENT,w-20);
        button(w-65,4,60,17,"Done",false,()->{layerPanel=false;layerNameField.setFocused(false);});
        button(8,28,50,16,"Add",false,this::addLayer);button(61,28,50,16,"Delete",false,this::deleteLayer);
        button(114,28,38,16,"Up",false,()->layerMove(1));button(155,28,42,16,"Down",false,()->layerMove(-1));
        button(200,28,52,16,"Flatten",false,this::flattenLayers);
        StudioLayers.Layer active=layerStack.active();
        layerNameField.x=8;layerNameField.y=48;layerNameField.drawTextBox();
        button(122,48,50,16,"Rename",false,()->{StudioLayers.Layer l=layerStack.active();String old=l.name,n=layerNameField.getText().trim();if(!n.isEmpty())layerEdit(()->l.name=n,()->l.name=old,0);});
        button(176,48,70,16,"Opacity "+(active.opacity*100/255)+"%",false,()->{int old=active.opacity,n=old==255?192:old==0?255:Math.max(0,old-64);layerEdit(()->active.opacity=n,()->active.opacity=old,0);});
        int rows=Math.max(1,(h-99)/20);layerScroll=Math.max(0,Math.min(layerScroll,Math.max(0,layerStack.items.size()-rows)));
        for(int i=layerScroll;i<layerStack.items.size()&&i<layerScroll+rows;i++){
            StudioLayers.Layer l=layerStack.items.get(layerStack.items.size()-1-i);int y=72+(i-layerScroll)*20;
            button(8,y,44,17,l.visible?"Hide":"Show",l.visible,()->{boolean old=l.visible;layerEdit(()->l.visible=!old,()->l.visible=old,0);});
            button(56,y,w-64,17,l.name+" | "+(l.opacity*100/255)+"%",l==active,()->{layerStack.activeId=l.id;layerNameField.setText(l.name);});
        }
        text(status,8,h-12,MUTED,w-16);
        int wheel=Mouse.getDWheel();if(wheel!=0)layerScroll-=Integer.signum(wheel)*2;
        boolean l=Mouse.isButtonDown(0);if(l&&!leftDown){layerNameField.mouseClicked(mx,my,0);for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}}leftDown=l;
    }
    private void openSize(){finishPaint();if(!paintImage())return;sizeDialog=true;sizeField.setText(project.textureWidth+"x"+project.textureHeight);sizeField.setFocused(true);}
    private void drawSize(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("RESIZE TEXTURE",10,10,ACCENT,w-20);text("Existing UV offsets stay unchanged.",10,30,MUTED,w-20);
        sizeField.x=10;sizeField.y=49;sizeField.drawTextBox();
        button(10,73,90,18,resizeScale?"Nearest scale":"Crop / pad",resizeScale,()->resizeScale=!resizeScale);
        button(105,73,60,18,"Resize",false,this::resizeTexture);button(170,73,60,18,"Cancel",false,()->{sizeDialog=false;sizeField.setFocused(false);});
        text(status,10,100,FG,w-20);boolean l=Mouse.isButtonDown(0);if(l&&!leftDown){sizeField.mouseClicked(mx,my,0);for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}}leftDown=l;
    }
    private void resizeTexture(){
        try{
            String[] dim=sizeField.getText().toLowerCase(Locale.ROOT).split("x");if(dim.length!=2)throw new IllegalArgumentException("Enter width x height");
            int w=Integer.parseInt(dim[0].trim()),h=Integer.parseInt(dim[1].trim());
            StudioLayers old=layerStack,next=old.resize(w,h,resizeScale);
            Runnable a=()->{project.textureWidth=next.width;project.textureHeight=next.height;swapLayers(next,null);rebuild();};
            Runnable b=()->{project.textureWidth=old.width;project.textureHeight=old.height;swapLayers(old,null);rebuild();};
            a.run();history.record(b,a,(long)old.width*old.height*old.items.size()*4+(long)w*h*next.items.size()*4);dirty=true;sizeDialog=false;sizeField.setFocused(false);
        }catch(RuntimeException ex){status=ex.getMessage();}
    }
    private void copyPixels(){
        if(selectX0<0||!paintImage())return;int x=Math.min(selectX0,selectX1),y=Math.min(selectY0,selectY1),ww=Math.abs(selectX0-selectX1)+1,hh=Math.abs(selectY0-selectY1)+1;
        BufferedImage im=layerStack.active().image;if(x+ww>im.getWidth()||y+hh>im.getHeight())return;
        pixelClipboard=new BufferedImage(ww,hh,BufferedImage.TYPE_INT_ARGB);pixelClipboard.setRGB(0,0,ww,hh,im.getRGB(x,y,ww,hh,null,0,ww),0,ww);status="Copied texture selection";
    }
    private void pastePixels(boolean clear){
        if(!paintImage()||selectX0<0||(!clear&&pixelClipboard==null))return;
        StudioLayers.Layer l=layerStack.active();BufferedImage im=l.image;
        int x=Math.min(selectX0,selectX1),y=Math.min(selectY0,selectY1);
        if(x>=im.getWidth()||y>=im.getHeight())return;
        int ww=Math.min(im.getWidth()-x,clear?Math.abs(selectX0-selectX1)+1:pixelClipboard.getWidth());
        int hh=Math.min(im.getHeight()-y,clear?Math.abs(selectY0-selectY1)+1:pixelClipboard.getHeight());
        BufferedImage before=StudioPaint.copy(im,im.getWidth(),im.getHeight());
        int[] row=new int[ww];for(int yy=0;yy<hh;yy++){if(!clear)pixelClipboard.getRGB(0,yy,ww,1,row,0,ww);im.setRGB(x,y+yy,ww,1,row,0,ww);}
        StudioLayers.Patch patch=StudioLayers.Patch.between(before,im);if(patch==null)return;
        composite();history.record(()->{patch.apply(l.image,false);composite();},()->{patch.apply(l.image,true);composite();},patch.bytes());dirty=true;
    }
    private boolean isSoloVisible(Node n){
        Node solo=findNode(soloId);return solo==null||descendant(solo,n);
    }
    private Mat worldMatrix(CubeInfo c){
        List<CubeInfo> chain=new ArrayList<>();Set<String> visited=new HashSet<>();
        while(c!=null){if(!visited.add(c.identifier))throw new IllegalArgumentException("Cyclic hierarchy");chain.add(c);
            Object p=c.parentIdentifier==null?null:project.getObjectByIdent(c.parentIdentifier);c=p instanceof CubeInfo?(CubeInfo)p:null;}
        Mat m=Mat.identity();for(int i=chain.size()-1;i>=0;i--)m=m.mul(Mat.local(chain.get(i)));return m;
    }
    private static ModelTransform.TRS trs(CubeInfo c){return new ModelTransform.TRS(c.position.clone(),c.rotation.clone(),c.scale.clone());}
    private static void setTrs(CubeInfo c,ModelTransform.TRS t){c.position=t.position.clone();c.rotation=t.rotation.clone();c.scale=t.scale.clone();}
    private void reparentTo(CubeInfo target){reparentTo(target,null);}
    private void reparentTo(CubeInfo target,CubeGroup group){
        CubeInfo c=reparentSource;reparentSource=null;if(c==null||c==target||locked.contains(c.identifier))return;
        Set<String> ids=new HashSet<>();collectIds(c,ids);if(target!=null&&ids.contains(target.identifier)){status="Cannot parent to descendant";return;}
        List<CubeInfo> old=container(c),next=group!=null?group.cubes:target==null?project.cubes:target.getChildren();if(old==null||old==next)return;
        int index=old.indexOf(c);String oldParent=c.parentIdentifier,newParent=target==null?null:target.identifier;
        ModelTransform.TRS prev=trs(c),after;
        try{Mat parent=target==null?Mat.identity():worldMatrix(target);after=worldReparent?ModelTransform.decompose(new Mat(ModelTransform.inverse(parent.m)).mul(worldMatrix(c)).m):prev;}
        catch(IllegalArgumentException ex){status=ex.getMessage();return;}
        Runnable undo=()->{next.remove(c);old.add(Math.min(index,old.size()),c);c.parentIdentifier=oldParent;setTrs(c,prev);rebuild();};
        Runnable redo=()->{old.remove(c);next.add(c);c.parentIdentifier=newParent;setTrs(c,after);rebuild();};
        redo.run();history.record(undo,redo);dirty=true;status=worldReparent?"World bind pose retained; animation remains local":"Local transform retained";
    }
    private void finishAtlas(){
        if(!atlasDrag)return;atlasDrag=false;if(selected==null||uvStart==null)return;
        CubeInfo c=selected.base;int[] old=uvStart.clone(),next=c.txOffset.clone();uvStart=null;
        if(Arrays.equals(old,next))return;dirty=true;
        history.record(()->{c.txOffset=old.clone();rebuild();},()->{c.txOffset=next.clone();rebuild();});
    }
    private void collectPaintFaces(ModelBox box,Mat transform){
        try{
            if(quadField==null)for(java.lang.reflect.Field f:ModelBox.class.getDeclaredFields())if(f.getType()==net.minecraft.client.model.TexturedQuad[].class){f.setAccessible(true);quadField=f;break;}
            if(quadField==null)return;
            net.minecraft.client.model.TexturedQuad[] faces=(net.minecraft.client.model.TexturedQuad[])quadField.get(box);
            for(net.minecraft.client.model.TexturedQuad face:faces){
                double[][] verts=new double[4][5];
                for(int i=0;i<4;i++){
                    net.minecraft.client.model.PositionTextureVertex v=face.vertexPositions[i];
                    double[] s=transform.point(v.vector3D.x,v.vector3D.y,v.vector3D.z);
                    verts[i]=new double[]{s[0],s[1],s[2],v.texturePositionX,v.texturePositionY};
                }
                paintFaces.add(new PaintFace(face,verts));
            }
        }catch(ReflectiveOperationException|RuntimeException ex){quadField=null;}
    }
    private int[] facePixel(int x,int y){
        PaintProjection.Hit best=null;PaintFace face=null;
        for(PaintFace f:paintFaces){PaintProjection.Hit hit=PaintProjection.quad(f.verts,x,y);if(hit!=null&&(best==null||hit.depth>best.depth)){best=hit;face=f;}}
        if(best==null)return null;
        int w=project.bufferedTexture==null?project.textureWidth:project.bufferedTexture.getWidth(),h=project.bufferedTexture==null?project.textureHeight:project.bufferedTexture.getHeight();
        int[] uv={(int)Math.floor(best.u*w),(int)Math.floor(best.v*h)};
        if(uv[0]<0||uv[1]<0||uv[0]>=w||uv[1]>=h)return null;
        if(paintDragging&&lastPaintFace!=null&&lastPaintFace!=face.id&&(paintTool==StudioPaint.Tool.BRUSH||paintTool==StudioPaint.Tool.ERASER)){
            paintLastX=uv[0];paintLastY=uv[1];if(layerStack!=null){StudioPaint.dot(layerStack.active().image,uv[0],uv[1],paintColor,brushSize,paintTool==StudioPaint.Tool.ERASER,paintMirror);composite();}
        }
        lastPaintFace=face.id;return uv;
    }
    private void openTextureDialog(boolean save){
        finishPaint();textureDialog=true;textureSave=save;pathField.setText("");pathField.setFocused(true);
    }
    private void drawTextureDialog(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text(textureSave?"EXPORT TEXTURE PNG":"IMPORT TEXTURE PNG",10,10,ACCENT,w-20);
        text("Enter an absolute or Minecraft-relative PNG path.",10,32,MUTED,w-20);
        pathField.x=10;pathField.y=49;pathField.drawTextBox();
        button(10,73,70,18,textureSave?"Export":"Import",false,this::textureFile);
        button(86,73,70,18,"Cancel",false,()->{textureDialog=false;pathField.setFocused(false);});
        text(status,10,100,FG,w-20);
        boolean l=Mouse.isButtonDown(0);if(l&&!leftDown){pathField.mouseClicked(mx,my,0);for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}}leftDown=l;
    }
    private void textureFile(){
        try{
            java.io.File f=new java.io.File(pathField.getText().trim());if(!f.isAbsolute())f=new java.io.File(mc.gameDir,pathField.getText().trim());
            if(!f.getName().toLowerCase(Locale.ROOT).endsWith(".png"))throw new IllegalArgumentException("PNG path required");
            if(textureSave){if(project.bufferedTexture==null)throw new IllegalArgumentException("No texture");
                if(f.exists()&&!deleteConfirm.equals(f.getAbsolutePath())){deleteConfirm=f.getAbsolutePath();status="Export again to overwrite";return;}
                if(!javax.imageio.ImageIO.write(project.bufferedTexture,"png",f))throw new IllegalArgumentException("PNG writer unavailable");
            }else{
                java.awt.image.BufferedImage im=javax.imageio.ImageIO.read(f);if(im==null||im.getWidth()>2048||im.getHeight()>2048)throw new IllegalArgumentException("Invalid or oversized PNG");
                if(im.getWidth()!=project.textureWidth||im.getHeight()!=project.textureHeight)throw new IllegalArgumentException("PNG size must match project dimensions");
                java.awt.image.BufferedImage old=project.bufferedTexture;StudioLayers oldStack=layerStack;StudioLayers next=new StudioLayers(im.getWidth(),im.getHeight(),im);swapLayers(next,null);
                history.record(()->swapLayers(oldStack,old),()->swapLayers(next,null),(long)im.getWidth()*im.getHeight()*8);dirty=true;
            }
            textureDialog=false;pathField.setFocused(false);deleteConfirm="";status=textureSave?"Texture exported":"Texture loaded";
        }catch(Exception ex){status=ex.getMessage()==null?"Texture operation failed":ex.getMessage();}
    }
    private List<CubeGroup> allGroups(){List<CubeGroup> result=new ArrayList<>();collectGroups(project.cubeGroups,result);return result;}
    private void collectGroups(List<CubeGroup> roots,List<CubeGroup> result){for(CubeGroup g:roots){result.add(g);collectGroups(g.cubeGroups,result);}}
    private List<CubeGroup> groupList(CubeGroup g,List<CubeGroup> list){if(list.contains(g))return list;for(CubeGroup q:list){List<CubeGroup> found=groupList(g,q.cubeGroups);if(found!=null)return found;}return null;}
    private void openGroups(){finishGizmo(false);groupPanel=true;modelTools=false;}
    private void newGroup(){
        CubeGroup g=new CubeGroup("Group "+(allGroups().size()+1));List<CubeGroup> list=selectedGroup==null?project.cubeGroups:selectedGroup.cubeGroups;
        list.add(g);selectedGroup=g;history.record(()->{list.remove(g);selectedGroup=null;rebuild();},()->{list.add(g);selectedGroup=g;rebuild();});dirty=true;
    }
    private void ungroup(){
        CubeGroup g=selectedGroup;if(g==null)return;List<CubeGroup> list=groupList(g,project.cubeGroups);if(list==null)return;
        List<CubeInfo> cubes=project.cubes;for(CubeGroup q:allGroups())if(q.cubeGroups==list){cubes=q.cubes;break;}
        final List<CubeInfo> destination=cubes;int at=list.indexOf(g);List<CubeInfo> moved=new ArrayList<>(g.cubes);List<CubeGroup> groups=new ArrayList<>(g.cubeGroups);
        Runnable redo=()->{list.remove(g);destination.addAll(moved);list.addAll(groups);selectedGroup=null;rebuild();};
        Runnable undo=()->{destination.removeAll(moved);list.removeAll(groups);list.add(Math.min(at,list.size()),g);selectedGroup=g;rebuild();};
        redo.run();history.record(undo,redo);dirty=true;
    }
    private void drawGroups(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("MODEL GROUPS",10,10,ACCENT,w-20);button(w-65,4,60,17,"Done",false,()->groupPanel=false);
        button(8,28,65,16,"New group",false,this::newGroup);button(77,28,60,16,"Ungroup",false,this::ungroup);
        button(141,28,78,16,"Move cube here",false,()->{if(selected!=null&&selectedGroup!=null){reparentSource=selected.base;reparentTo(null,selectedGroup);}});
        button(224,28,60,16,"Metadata",false,()->{if(selectedGroup!=null){groupPanel=false;openMetadata(selectedGroup.metadata);}});
        metadataField.x=8;metadataField.y=49;metadataField.drawTextBox();
        button(214,49,65,16,"Rename",false,()->{if(selectedGroup==null)return;CubeGroup g=selectedGroup;String old=g.name,n=metadataField.getText().trim();if(!n.isEmpty()){g.name=n;history.record(()->g.name=old,()->g.name=n);dirty=true;}});
        List<CubeGroup> all=allGroups();int rows=Math.max(1,(h-85)/19);groupScroll=Math.max(0,Math.min(groupScroll,Math.max(0,all.size()-rows)));
        for(int i=groupScroll;i<all.size()&&i<groupScroll+rows;i++){CubeGroup g=all.get(i);int y=70+(i-groupScroll)*19;
            button(8,y,48,16,g.hidden?"Unhide":"Hide",g.hidden,()->{boolean old=g.hidden;g.hidden=!old;rebuild();history.record(()->{g.hidden=old;rebuild();},()->{g.hidden=!old;rebuild();});dirty=true;});
            button(59,y,w-67,16,g.name+" ("+g.cubes.size()+" cubes)",g==selectedGroup,()->{selectedGroup=g;metadataField.setText(g.name);});
        }
        int wheel=Mouse.getDWheel();if(wheel!=0)groupScroll-=Integer.signum(wheel)*3;
        boolean l=Mouse.isButtonDown(0);if(l&&!leftDown){metadataField.mouseClicked(mx,my,0);for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}}leftDown=l;
    }
    private void openMetadata(ArrayList<String> target){if(target==null)return;metadataTarget=target;metadataPanel=true;metadataField.setText("");modelTools=false;}
    private void drawMetadata(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("METADATA",10,10,ACCENT,w-20);button(w-65,4,60,17,"Done",false,()->{metadataPanel=false;metadataField.setFocused(false);});
        metadataField.x=8;metadataField.y=27;metadataField.drawTextBox();
        button(214,27,55,16,"Add",false,()->{String n=metadataField.getText().trim();if(n.isEmpty()||n.startsWith("srpau:"))return;ArrayList<String> t=metadataTarget;t.add(n);int pos=t.size()-1;history.record(()->t.remove(pos),()->t.add(pos,n));dirty=true;});
        List<String> visible=new ArrayList<>();for(String s:metadataTarget)if(!s.startsWith("srpau:"))visible.add(s);
        int rows=Math.max(1,(h-60)/18);metadataScroll=Math.max(0,Math.min(metadataScroll,Math.max(0,visible.size()-rows)));
        for(int i=metadataScroll;i<visible.size()&&i<metadataScroll+rows;i++){String s=visible.get(i);int y=49+(i-metadataScroll)*18;text(s,8,y+4,FG,w-70);
            button(w-57,y,49,16,"Remove",false,()->{ArrayList<String> t=metadataTarget;int pos=t.indexOf(s);if(pos<0)return;t.remove(pos);history.record(()->t.add(pos,s),()->t.remove(pos));dirty=true;});}
        int wheel=Mouse.getDWheel();if(wheel!=0)metadataScroll-=Integer.signum(wheel)*3;
        boolean l=Mouse.isButtonDown(0);if(l&&!leftDown){metadataField.mouseClicked(mx,my,0);for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}}leftDown=l;
    }
    private void mirrorGeometry(){
        if(workMode!=WorkMode.MODEL||selected==null)return;Set<String> ids=new HashSet<>();collectIds(selected.base,ids);List<CubeInfo> affected=new ArrayList<>();
        for(CubeInfo c:project.getAllCubes())if(ids.contains(c.identifier)){if(locked.contains(c.identifier)){status="Unlock hierarchy first";return;}affected.add(c);}
        Runnable flip=()->{for(CubeInfo c:affected){c.position[0]*=-1;c.rotation[1]*=-1;c.rotation[2]*=-1;c.offset[0]=-c.offset[0]-c.dimensions[0];c.txMirror=!c.txMirror;}rebuild();};
        flip.run();history.record(flip,flip);dirty=true;status="Mirrored rest geometry; animation tracks retained";
    }
    private void reorderCube(int dir){
        if(selected==null)return;CubeInfo c=selected.base;List<CubeInfo> list=container(c);if(list==null)return;int from=list.indexOf(c),to=from+dir;if(to<0||to>=list.size())return;
        Runnable flip=()->{Collections.swap(list,from,to);rebuild();};flip.run();history.record(flip,flip);dirty=true;
    }
    private void previewUV(){
        List<CubeInfo> cubes=project.getAllCubes();int[][] size=new int[cubes.size()][2];for(int i=0;i<cubes.size();i++){
            CubeInfo c=cubes.get(i);size[i]=new int[]{2*(c.dimensions[0]+c.dimensions[2]),c.dimensions[1]+c.dimensions[2]};}
        int[][] uv;
        try{uv=UVPacking.pack(project.textureWidth,project.textureHeight,size);}catch(IllegalArgumentException ex){status=ex.getMessage();return;}
        if(uv==null){status="UV islands do not fit; enlarge atlas";return;}
        pendingUV=new LinkedHashMap<>();for(int i=0;i<cubes.size();i++)if(size[i][0]>0&&size[i][1]>0)pendingUV.put(cubes.get(i),uv[i]);modelTools=false;switchWork(WorkMode.MODEL);
        status="UV preview: confirm to change offsets; pixels unchanged";
    }
    private void confirmUV(){
        if(pendingUV==null)return;Map<CubeInfo,int[]> after=pendingUV,before=new LinkedHashMap<>();pendingUV=null;
        for(CubeInfo c:after.keySet())before.put(c,c.txOffset.clone());
        Runnable redo=()->{after.forEach((c,v)->c.txOffset=v.clone());rebuild();};Runnable undo=()->{before.forEach((c,v)->c.txOffset=v.clone());rebuild();};
        redo.run();history.record(undo,redo);dirty=true;
    }
    private void openModelTools(){if(workMode!=WorkMode.MODEL)switchWork(WorkMode.MODEL);finishGizmo(false);modelTools=true;}
    private void drawModelExtras(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("MODEL TOOLS",10,10,ACCENT,w-20);button(w-65,4,60,17,"Done",false,()->modelTools=false);
        String[] names={"Groups","Cube metadata","Project metadata","World reparent: "+worldReparent,"Copy tracks: "+copyTracks,"Paste in place","Paste no children","Cut cube","Duplicate","Mirror geometry","Move earlier","Move later","Auto UV preview","Grid","Controls","Front view","Side view","Top view","Isometric","Wood background"};
        Runnable[] actions={this::openGroups,()->{if(selected!=null)openMetadata(selected.base.metadata);},()->openMetadata(project.metadata),()->worldReparent=!worldReparent,()->copyTracks=!copyTracks,()->pasteCube(false,true,true),()->pasteCube(true,false),this::cutCube,this::duplicate,this::mirrorGeometry,()->reorderCube(-1),()->reorderCube(1),this::previewUV,()->gridVisible=!gridVisible,()->modelControls=!modelControls,()->{yaw=0;pitch=0;},()->{yaw=90;pitch=0;},()->{yaw=0;pitch=89;},()->{yaw=-35;pitch=15;},()->woodBackground=!woodBackground};
        int columns=Math.max(2,w/106),cw=(w-12)/columns;
        for(int i=0;i<names.length;i++)button(6+(i%columns)*cw,30+(i/columns)*20,cw-4,17,names[i],false,actions[i]);
        text(status,8,h-12,MUTED,w-16);boolean l=Mouse.isButtonDown(0);if(l&&!leftDown)for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}leftDown=l;
    }
    private void drawModelTools(){
        panelTitle("MODEL",0,23,left);
        button(5,43,51,16,"+ Cube",false,()->addCube(false));button(59,43,51,16,"+ Bone",false,()->addCube(true));
        button(5,62,51,16,"Copy",false,this::copyCube);button(59,62,51,16,"Paste",false,()->pasteCube(true,true));
        button(5,81,51,16,"Delete",false,this::deleteCube);button(59,81,51,16,"Mirror UV",false,this::mirrorUV);
        panelTitle("PROPERTIES",0,102,left);name.x=5;name.y=123;name.drawTextBox();
        button(5,143,51,16,"Rename",false,this::renameCube);button(59,143,51,16,"Tools",false,this::openModelTools);
        button(5,165,left-10,16,PROPERTIES[property],false,()->{property=(property+1)%PROPERTIES.length;if(property<3)mode=property;preview=false;refreshFields();});
        for(int i=0;i<3;i++){int y=187+i*21;values[i].x=24;values[i].y=y;values[i].drawTextBox();text("XYZ".substring(i,i+1),6,y+4,MUTED,15);}
        button(5,253,80,16,"Apply value",false,this::applyProperty);
        if(h>305){button(5,274,103,16,reparentSource==null?"Reparent":"Choose parent",reparentSource!=null,()->{reparentSource=selected==null?null:selected.base;});button(5,293,103,16,"To root",false,()->{if(selected!=null){reparentSource=selected.base;reparentTo(null);}});}
    }
    private void drawPaintTools(){
        panelTitle("PAINT",0,23,left);int i=0;
        for(StudioPaint.Tool tool:StudioPaint.Tool.values()){int y=43+(i/2)*19,x=5+(i%2)*53;i++;button(x,y,51,16,tool.name(),paintTool==tool,()->paintTool=tool);}
        colorField.x=5;colorField.y=124;colorField.drawTextBox();Gui.drawRect(92,124,109,140,paintColor);
        for(int k=0;k<palette.length;k++){final int col=palette[k];int x=5+(k%5)*21,y=143+(k/5)*19;Gui.drawRect(x,y,x+17,y+16,col);controls.add(new Control(x,y,17,16,()->{paintColor=col;colorField.setText(String.format(Locale.ROOT,"%08X",col));}));}
        button(5,182,51,16,"Size "+brushSize,false,()->brushSize=brushSize%8+1);
        button(59,182,51,16,"Mirror",paintMirror,()->paintMirror=!paintMirror);
        button(5,202,103,16,"Clear",false,this::clearTexture);
        button(5,221,51,16,"Load PNG",false,()->openTextureDialog(false));button(59,221,51,16,"Save PNG",false,()->openTextureDialog(true));
        button(5,240,51,16,"Layers",false,this::openLayers);button(59,240,51,16,"Resize",false,this::openSize);
        button(5,259,51,16,"Alpha",false,()->{int a=paintColor>>>24;a=a==255?192:a==0?255:Math.max(0,a-64);paintColor=(paintColor&0xffffff)|(a<<24);colorField.setText(String.format(Locale.ROOT,"%08X",paintColor));});
        button(59,259,51,16,"Fit UV",false,()->{atlasZoom=1;atlasPanX=atlasPanY=0;});
    }
    private void drawShortcuts(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("CHANGE KEYBINDS",10,9,ACCENT,w-20);
        button(w-66,4,60,17,"Done",false,()->{shortcutPanel=false;captureShortcut=null;shortcuts.clear();});
        button(8,27,70,16,"Reset all",false,()->{shortcuts.reset();shortcuts.save();captureShortcut=null;});
        text(captureShortcut==null?shortcutMessage:"Hold combination, then release a key",84,31,MUTED,w-90);
        int rows=Math.max(1,(h-66)/18);StudioKeys.Action[] actions=StudioKeys.Action.values();
        shortcutScroll=Math.max(0,Math.min(actions.length-rows,shortcutScroll));
        for(int i=shortcutScroll;i<actions.length&&i<shortcutScroll+rows;i++){StudioKeys.Action a=actions[i];int y=49+(i-shortcutScroll)*18;
            int col=Math.max(90,w/3);text(a.label,9,y+4,FG,col-10);text("Default: "+shortcuts.defaults(a),col,y+4,MUTED,Math.max(40,w/4));
            int x=Math.max(col+60,w/2+30),bw=Math.max(30,w-x-52);
            button(x,y,bw,16,captureShortcut==a?"Press keys...":shortcuts.label(a),captureShortcut==a,()->{captureShortcut=a;shortcutMessage="";shortcuts.clear();});
            button(w-48,y,42,16,"Clear",false,()->{shortcuts.assign(a,Collections.emptySet());captureShortcut=null;});
        }
        int wheel=Mouse.getDWheel();if(wheel!=0)shortcutScroll-=Integer.signum(wheel)*3;
        boolean l=Mouse.isButtonDown(0);if(l&&!leftDown)for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}
        leftDown=l;
    }
    private void openShortcuts(){finishGizmo(false);finishPaint();playing=false;shortcutPanel=true;captureShortcut=null;shortcuts.clear();name.setFocused(false);colorField.setFocused(false);for(GuiTextField f:values)f.setFocused(false);}
    private void appendCapture(){finishPaint();if(!commitProject())return;menuPanel=false;BoneEditorEvents.suspend(workspace,()->ClientHooks.appendPending(workspace),true);}
    private void nativeAction(int id){
        finishPaint();if(!commitProject())return;menuPanel=false;projectsPanel=false;
        if(id==0||id==1||id==5)workspace.openNextNewProject=true;
        BoneEditorEvents.suspend(workspace,()->{
            me.ichun.mods.tabula.client.gui.window.WindowTopDock dock=new me.ichun.mods.tabula.client.gui.window.WindowTopDock(workspace,workspace.width,20);
            for(me.ichun.mods.ichunutil.client.gui.window.element.Element e:dock.elements)if(e.id==id){dock.elementTriggered(e);break;}
        },id!=14);
    }
    private static long textureFingerprint(java.awt.image.BufferedImage im){
        if(im==null)return 0;java.util.zip.CRC32 crc=new java.util.zip.CRC32();
        int[] row=new int[im.getWidth()];for(int y=0;y<im.getHeight();y++){im.getRGB(0,y,im.getWidth(),1,row,0,im.getWidth());for(int v:row){crc.update(v);crc.update(v>>>8);crc.update(v>>>16);crc.update(v>>>24);}}
        return crc.getValue()^((long)im.getWidth()<<48)^((long)im.getHeight()<<32);
    }
    boolean matchesBaseline(ProjectInfo current){
        return current!=null&&projectId.equals(current.identifier)&&baselineJson.equals(current.getAsJson())&&baselineTexture==textureFingerprint(current.bufferedTexture);
    }
    void resume(){leftDown=Mouse.isButtonDown(0);rightDown=Mouse.isButtonDown(1);shortcuts.reload();shortcuts.clear();menuPanel=false;projectsPanel=false;playing=false;}
    private boolean commitProject(){
        if(!dirty)return true;ProjectInfo current=workspace.getOpenProject();
        if(!matchesBaseline(current)){status="Original project changed; reload to avoid overwriting";return false;}
        try{
            if(project.metadata!=null&&layerStateTouched){String layerData=layerStack==null?null:layerStack.encode();project.metadata.removeIf(s->s.startsWith(StudioLayers.PREFIX));if(layerData!=null)project.metadata.add(layerData);}
        }catch(java.io.IOException ex){status=ex.getMessage();return false;}
        Tabula.proxy.tickHandlerClient.mainframe.overrideProject(projectId,project.getAsJson(),project.bufferedTexture);
        ProjectInfo updated=workspace.getOpenProject();if(updated!=null&&projectId.equals(updated.identifier)){baselineJson=updated.getAsJson();baselineTexture=textureFingerprint(updated.bufferedTexture);}
        else{baselineJson=project.getAsJson();baselineTexture=textureFingerprint(project.bufferedTexture);}
        dirty=false;return true;
    }
    private void openProjects(){finishGizmo(false);finishPaint();playing=false;projectsPanel=true;menuPanel=false;}
    private void drawProjects(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("PROJECTS",10,10,ACCENT,w-20);
        button(w-65,4,60,17,"Back",false,()->projectsPanel=false);
        button(8,27,52,16,"New",false,()->nativeAction(0));button(63,27,52,16,"Open",false,()->nativeAction(1));button(118,27,75,16,"Import MC",false,()->nativeAction(5));
        List<ProjectInfo> all=workspace.projectManager.projects;int rows=Math.max(1,(h-65)/20);
        projectScroll=Math.max(0,Math.min(projectScroll,Math.max(0,all.size()-rows)));
        for(int i=projectScroll;i<all.size()&&i<projectScroll+rows;i++){
            ProjectInfo nativeProject=all.get(i);int row=49+(i-projectScroll)*20;final int index=i;
            boolean current=projectId.equals(nativeProject.identifier);
            button(8,row,Math.max(30,w-113),18,(current&&dirty?"* ":"")+nativeProject.modelName,current,()->{if(current){projectsPanel=false;return;}if(commitProject())BoneEditorEvents.switchProject(workspace,index);});
            button(w-100,row,42,18,"Save",false,()->{if(!commitProject())return;if(!current)workspace.projectManager.changeProject(index);BoneEditorEvents.suspend(workspace,()->workspace.save(false),true);});
            button(w-54,row,46,18,"Close",false,()->{if(!commitProject())return;BoneEditorEvents.suspend(workspace,()->{for(ProjectInfo q:new ArrayList<>(workspace.projectManager.projects))if(q.identifier.equals(nativeProject.identifier)){workspace.closeProject(q);break;}},true);});
        }
        int wheel=Mouse.getDWheel();if(wheel!=0)projectScroll-=Integer.signum(wheel)*3;
        boolean l=Mouse.isButtonDown(0);if(l&&!leftDown)for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}leftDown=l;
    }

    private void drawMenu(int mx,int my){
        Gui.drawRect(0,0,w,h,BG);text("PROJECT / TABULA ACTIONS",10,9,ACCENT,w-20);button(w-65,4,60,17,"Back",false,()->menuPanel=false);
        String[] names={"Projects","New","Open","Save","Save as","Project properties","Import project","Import Minecraft","Append captures","Export","Ghost model","Auto UV layout","Theme","Settings","Credits","Working directory","Exit"};
        int[] ids={-100,0,1,2,3,9,4,5,-101,6,23,22,18,19,8,-2,14};
        int columns=Math.max(2,w/105),cw=(w-12)/columns;
        for(int i=0;i<names.length;i++){final int id=ids[i];button(6+(i%columns)*cw,28+(i/columns)*21,cw-4,18,names[i],false,()->{if(id==-100)openProjects();else if(id==-101)appendCapture();else if(id==22){menuPanel=false;previewUV();}else nativeAction(id);});}
        boolean l=Mouse.isButtonDown(0);if(l&&!leftDown)for(Control c:controls)if(c.contains(mx,my)){c.action.run();break;}leftDown=l;
    }
    private void panelTitle(String title,int x,int y,int width){
        Gui.drawRect(x,y,x+width,y+17,0xff292c34);text(title,x+6,y+5,MUTED,width-12);
    }
    void draw(int mx,int my,float partial){
        w=workspace.width;h=workspace.height;
        left=Math.min(200,Math.max(116,w*23/100));right=w-Math.min(175,Math.max(110,w/5));
        bottom=Math.max(top+85,h-Math.max(110,h*34/100));
        controls.clear();hits.clear();paintFaces.clear();keyMarkers.clear();gizmo=null;
        if(projectsPanel){drawProjects(mx,my);return;}
        if(modelTools){drawModelExtras(mx,my);return;}
        if(groupPanel){drawGroups(mx,my);return;}
        if(metadataPanel){drawMetadata(mx,my);return;}
        if(animationTools){drawAnimationTools(mx,my);return;}
        if(layerPanel){drawLayers(mx,my);return;}
        if(sizeDialog){drawSize(mx,my);return;}
        if(textureDialog){drawTextureDialog(mx,my);return;}
        if(shortcutPanel){drawShortcuts(mx,my);return;}
        if(menuPanel){drawMenu(mx,my);return;}
        Gui.drawRect(0,0,w,h,BG);
        Gui.drawRect(0,0,w,22,PANEL);
        Gui.drawRect(0,23,left,h,PANEL);Gui.drawRect(right,23,w,h,PANEL);
        Gui.drawRect(left,23,right,top,0xff262932);
        button(3,3,42,16,"File",false,()->menuPanel=true);
        button(48,3,49,16,"Binds",false,this::openShortcuts);
        if(w>=425)button(200,3,58,16,"Projects",false,this::openProjects);
        button(w-144,3,72,16,"Apply & back",false,this::apply);
        button(w-68,3,64,16,"Cancel",false,()->{if(!dirty||status.equals("Cancel again to discard all changes."))BoneEditorEvents.close();else status="Cancel again to discard all changes.";});
        if(w>=380){
            button(112,3,39,16,"Undo",history.canUndo(),()->historyStep(false));
            button(154,3,39,16,"Redo",history.canRedo(),()->historyStep(true));
            text(dirty?"Unsaved edits":"Studio",w>=425?263:200,7,MUTED,Math.max(0,w-(w>=425?410:350)));
        }else text(dirty?"Unsaved edits":"Native Tabula project",115,7,MUTED,Math.max(0,w-265));
        if(workMode==WorkMode.MODEL)drawModelTools();else if(workMode==WorkMode.PAINT)drawPaintTools();else{
        panelTitle("ANIMATIONS",0,23,left);
        button(5,43,24,16,"+",false,this::newClip);
        button(32,43,45,16,"Rename",false,this::rename);
        button(80,43,32,16,"Loop",clip!=null&&clip.loops,this::toggleLoop);
        int keyPanel=Math.max(102,Math.min(h-172,h*48/100));
        int rows=Math.max(1,(keyPanel-64)/16);
        clipScroll=Math.max(0,Math.min(clipScroll,Math.max(0,project.anims.size()-rows)));
        for(int i=clipScroll;i<project.anims.size()&&i<clipScroll+rows;i++){
            Animation a=project.anims.get(i);int y=63+(i-clipScroll)*16;
            if(a==clip)Gui.drawRect(0,y,left,y+15,0xff414955);
            text((a==clip?"> ":"  ")+a.name,6,y+4,FG,left-12);
            controls.add(new Control(0,y,left,15,()->choose(a)));
        }
        panelTitle("KEYFRAME",0,keyPanel,left);
        name.x=5;name.y=keyPanel+21;name.drawTextBox();
        text(boneName(selected),6,keyPanel+43,FG,left-12);
        text(modeName()+"  |  Tick "+frame,6,keyPanel+56,MUTED,left-12);
        for(int i=0;i<3;i++){
            final int k=i;int y=keyPanel+70+i*21;
            button(5,y,16,16,"XYZ".substring(i,i+1),axis==i,()->axis=k);
            values[i].x=24;values[i].y=y;values[i].drawTextBox();
            button(75,y,16,16,"-",false,()->adjust(k,-step()));
            button(94,y,16,16,"+",false,()->adjust(k,step()));
        }
        button(5,keyPanel+135,68,17,"Set key",preview,this::keyframe);
        button(5,keyPanel+155,80,16,"Auto key",autoKey,()->autoKey=!autoKey);
        if(keyPanel+191<h)button(5,keyPanel+174,103,16,"Clip tools",false,this::openAnimationTools);
        }
        panelTitle("OUTLINER",right,23,w-right);
        text(boneName(selected),right+6,46,FG,w-right-12);
        button(right+5,58,49,16,selected!=null&&selected.base.hidden?"Unhide":"Hide",false,()->visibility(selected));button(right+57,58,48,16,"Show all",false,this::showAll);
        int outlinerTop=workMode==WorkMode.ANIMATE?Math.max(80,attachmentPanel()):80;
        button(right+5,outlinerTop,49,16,"Solo",soloId!=null,()->{if(selected!=null)soloId=selected.base.identifier.equals(soloId)?null:selected.base.identifier;});
        button(right+57,outlinerTop,48,16,workMode==WorkMode.ANIMATE?"Cubes":"Lock",workMode==WorkMode.ANIMATE?showCubeRows:selected!=null&&locked.contains(selected.base.identifier),()->{if(workMode==WorkMode.ANIMATE)showCubeRows=!showCubeRows;else if(selected!=null&&!locked.add(selected.base.identifier))locked.remove(selected.base.identifier);});outlinerTop+=19;
        panelTitle("OUTLINER",right,outlinerTop,w-right);
        List<Node> visible=new ArrayList<>();
        for(Node root:roots)visibleBones(root,visible);
        int boneRows=Math.max(0,(h-outlinerTop-22)/14);
        boneScroll=Math.max(0,Math.min(boneScroll,Math.max(0,visible.size()-boneRows)));
        for(int i=boneScroll;i<visible.size()&&i<boneScroll+boneRows;i++){
            Node n=visible.get(i);int y=outlinerTop+22+(i-boneScroll)*14,x=right+5+Math.min(6,n.depth)*6;
            if(n==selected||workMode==WorkMode.MODEL&&multiSelected.contains(n.base.identifier))Gui.drawRect(right,y,w,y+13,0xff414955);
            if(hasBoneChildren(n)){
                text(collapsed.contains(n)?">":"v",x,y+3,MUTED,8);
                controls.add(new Control(x,y,10,13,()->{if(!collapsed.add(n))collapsed.remove(n);}));
            }
            Gui.drawRect(x+11,y+4,x+19,y+10,n.base.hidden||n.groupHidden?0xff555555:0xff88b6db);
            controls.add(new Control(x+10,y,11,13,()->visibility(n)));
            text(boneName(n),x+22,y+3,n.base.hidden||n.groupHidden?MUTED:n==selected?ACCENT:FG,w-x-24);
            controls.add(new Control(x+21,y,Math.max(0,w-x-21),13,()->{if(reparentSource!=null&&workMode==WorkMode.MODEL){reparentTo(n.base);return;}if(workMode==WorkMode.ANIMATE&&!n.bone)return;pickSelection(n);if(workMode==WorkMode.MODEL&&selected!=null)name.setText(selected.base.name);}));
        }
        checker();
        if(graph&&workMode==WorkMode.ANIMATE)drawGraph();else renderModel(partial,mx,my);
        int slot=Math.max(22,(right-left-5)/6);
        button(left+2,25,slot,15,"Model",workMode==WorkMode.MODEL,()->switchWork(WorkMode.MODEL));
        button(left+2+slot,25,slot,15,"Paint",workMode==WorkMode.PAINT,()->switchWork(WorkMode.PAINT));
        button(left+2+slot*2,25,slot,15,"Animate",workMode==WorkMode.ANIMATE,()->switchWork(WorkMode.ANIMATE));
        button(left+2+slot*3,25,slot,15,modeName(),false,()->setMode((mode+1)%3));
        button(left+2+slot*4,25,slot,15,"Fit",false,this::fit);
        if(workMode==WorkMode.ANIMATE)button(left+2+slot*5,25,slot,15,graph?"View":"Graph",graph,()->{endGraph(false);graph=!graph;});
        if(workMode==WorkMode.ANIMATE){if(dopeSheet)drawDopeSheet();else drawTimeline();}else drawPaint();
        if(pendingUV!=null){button(left+75,bottom+1,55,15,"Confirm",false,this::confirmUV);button(left+132,bottom+1,50,15,"Cancel",false,()->pendingUV=null);}
        text(status,5,h-11,MUTED,left-10);
        input(mx,my,timelineTop,timelineX(),timelineWidth());
    }
    private int timelineX(){return left+Math.min(100,Math.max(65,(right-left)/4));}
    private int timelineWidth(){return Math.max(1,right-timelineX()-5);}
    private double visibleTicks(){return Math.max(4,Math.max(40,length())/timelineZoom);}
    private double maxTimelineStart(){return Math.max(0,length()-visibleTicks());}
    private void clampTimeline(){timelineStart=Math.max(0,Math.min(maxTimelineStart(),timelineStart));}
    private int timeX(double t){return timelineX()+(int)Math.round((t-timelineStart)*timelineWidth()/visibleTicks());}
    private int timeAt(int x){int tick=(int)Math.round(timelineStart+(x-timelineX())*visibleTicks()/timelineWidth());return snapTicks==1?tick:(int)Math.round(tick/(double)snapTicks)*snapTicks;}
    private static boolean changed(double[] a){for(double v:a)if(Math.abs(v)>1e-7)return true;return false;}
    private static boolean hasChannel(AnimationComponent c,int channel){
        return channel==0?changed(c.posChange)||changed(c.posOffset):channel==1?changed(c.rotChange)||changed(c.rotOffset):changed(c.scaleChange)||changed(c.scaleOffset);
    }
    private void diamond(int x,int y,int color){
        Gui.drawRect(x,y-3,x+1,y+4,color);Gui.drawRect(x-1,y-2,x+2,y+3,color);Gui.drawRect(x-2,y-1,x+3,y+2,color);Gui.drawRect(x-3,y,x+4,y+1,color);
    }
    private void drawTimeline(){
        Gui.drawRect(left,bottom,right,h,0xff202229);
        panelTitle("TIMELINE",left,bottom,right-left);
        if(right-left>=195){
            button(left+70,bottom+1,49,15,"Reduce",false,()->{if(net.minecraft.client.gui.GuiScreen.isShiftKeyDown())reduceClip();else reduceChannel();});
            button(left+122,bottom+1,39,15,"Ease",false,this::cycleEase);
            if(right-left>=245){button(left+164,bottom+1,29,15,"All",false,this::reduceClip);text(curveNotice,left+198,bottom+5,MUTED,right-left-202);}
            else text(curveNotice,left+166,bottom+5,MUTED,right-left-170);
        }
        int y=bottom+19,mid=(left+right)/2;
        button(mid-44,y,24,15,"|<",false,()->seek(0));
        button(mid-17,y,34,15,playing?"Pause":">",playing,this::togglePlayback);
        button(mid+20,y,24,15,">|",false,()->seek(length()));
        button(left+4,y,40,15,"+20t",false,this::extendClip);
        text(String.format(Locale.ROOT,"%.2fs / %.2fs",frame/20D,length()/20D),Math.max(left+46,right-91),y+4,FG,88);
        timelineTop=bottom+39;
        timelineEnd=h-15;
        int tx=timelineX(),tw=timelineWidth(),ty=timelineTop;
        clampTimeline();
        Gui.drawRect(left,ty,tx-1,timelineEnd,PANEL);
        Gui.drawRect(tx,ty,right,timelineEnd,0xff191b20);
        text("Time (s)",left+5,ty+4,MUTED,tx-left-8);
        int ruler=ty+20;
        int rowHeight=Math.max(9,Math.min(20,(timelineEnd-ruler-14)/3));
        String[] channels={"Position","Rotation","Scale"};
        text(boneName(selected),left+5,ruler+2,FG,tx-left-8);
        for(int i=0;i<3;i++){
            final int ch=i;int row=ruler+13+i*rowHeight;
            if(mode==i)Gui.drawRect(left,row,tx-1,row+rowHeight,0xff363c49);
            text(channels[i],left+12,row+3,mode==i?ACCENT:MUTED,tx-left-15);
            controls.add(new Control(left,row,tx-left,rowHeight,()->setMode(ch)));
            Gui.drawRect(tx,row,right,row+1,0xff2d3039);
        }
        double ticks=visibleTicks(),target=ticks/Math.max(2,tw/45);
        int major=1;for(int candidate:new int[]{1,2,5,10,20,40,100,200,400,800}){major=candidate;if(candidate>=target)break;}
        int first=(int)Math.floor(timelineStart/major)*major;
        for(int t=first;t<=timelineStart+ticks;t+=major){
            int px=timeX(t);if(px<tx||px>=right)continue;
            Gui.drawRect(px,ty,px+1,timelineEnd,0xff30333c);
            text(String.format(Locale.ROOT,"%s",java.math.BigDecimal.valueOf(t/20D).stripTrailingZeros().toPlainString()),px+2,ty+3,MUTED,right-px-2);
            if(major>=5)for(int minor=1;minor<5;minor++){
                int sx=timeX(t+major*minor/5D);if(sx>=tx&&sx<right)Gui.drawRect(sx,ty+14,sx+1,ty+19,EDGE);
            }
        }
        if(clip!=null&&selected!=null){
            List<AnimationComponent> track=clip.sets.get(selected.base.identifier);
            if(track!=null)for(int ch=0;ch<3;ch++){
                int ky=ruler+13+ch*rowHeight+rowHeight/2;
                Set<Integer> keys=KeyframeRetime.keys(track,ch);
                Integer previous=null;
                for(int t:keys){
                    int px=timeX(t);
                    if(previous!=null){int a=Math.max(tx,timeX(previous)),b=Math.min(right-1,px);if(b>a)Gui.drawRect(a,ky,b,ky+1,0xff526179);}
                    if(px>=tx&&px<right){
                        int displayX=Math.max(tx+3,Math.min(right-4,px));
                        boolean chosen=ch==keyChannel&&t==keyTick;
                        diamond(displayX,ky,chosen?0xffffc46a:t==frame?0xfff0cd87:0xffa8b6d4);
                        keyMarkers.add(new KeyMarker(t,ch,displayX,ky));
                        if(chosen&&dragKey&&dragKeyTarget>=0&&dragKeyTarget!=t){
                            int ghost=Math.max(tx+3,Math.min(right-4,timeX(dragKeyTarget)));
                            diamond(ghost,ky,ACCENT);
                        }
                    }
                    previous=t;
                }
            }
        }
        int pos=timeX(frame);if(pos>=tx&&pos<right){Gui.drawRect(pos,ty,pos+1,timelineEnd,ACCENT);Gui.drawRect(pos-3,ty,pos+4,ty+4,ACCENT);}
        text(dragKey&&dragKeyTarget>=0?"Move key to tick "+dragKeyTarget:"",left+5,h-11,MUTED,right-left-10);
    }
    private double step(){return mode==0?.5:mode==1?5:.05;}
    private boolean viewport(int x,int y){return x>=left&&x<right&&y>=top&&y<bottom;}
    private void input(int mx,int my,int ty,int tx,int tw){
        boolean l=Mouse.isButtonDown(0),r=Mouse.isButtonDown(1);
        int wheel=Mouse.getDWheel();
        if(wheel!=0&&gizmoDrag==null&&!dragKey){
            if(workMode!=WorkMode.ANIMATE&&mx>=left&&mx<right&&my>=bottom)atlasZoom=Math.max(.5,Math.min(16,atlasZoom*Math.pow(1.2,wheel/120D)));
            else if(viewport(mx,my))zoom=(float)Math.max(.15,Math.min(8,zoom*Math.pow(1.12,wheel/120D)));
            else if(workMode==WorkMode.ANIMATE&&dopeSheet&&mx>=left&&mx<right&&my>=timelineTop){dopeScroll-=Integer.signum(wheel)*3;}
            else if(mx>=timelineX()&&mx<right&&my>=timelineTop){
                double anchor=timelineStart+(mx-timelineX())*visibleTicks()/timelineWidth();
                if(net.minecraft.client.gui.GuiScreen.isShiftKeyDown())timelineStart-=Integer.signum(wheel)*visibleTicks()*.15;
                else{timelineZoom=Math.max(1,Math.min(16,timelineZoom*Math.pow(1.25,wheel/120D)));timelineStart=anchor-(mx-timelineX())*visibleTicks()/timelineWidth();}
                clampTimeline();
            }
            else if(mx<left)clipScroll-=Integer.signum(wheel)*3;
            else if(mx>=right)boneScroll-=Integer.signum(wheel)*3;
        }
        if(workMode!=WorkMode.ANIMATE&&r&&rightDown&&mx>=left&&mx<right&&my>=bottom){atlasPanX+=mx-lastX;atlasPanY+=my-lastY;}
        if(gizmoDrag==null&&!dragKey&&r&&rightDown&&viewport(mx,my)){yaw+=(mx-lastX)*.6F;pitch=Math.max(-89,Math.min(89,pitch+(my-lastY)*.6F));}
        if(l&&!leftDown){
            boolean field=false;
            if(workMode==WorkMode.PAINT)field=colorField.mouseClicked(mx,my,0);
            else{field=name.mouseClicked(mx,my,0);for(GuiTextField v:values)field|=v.mouseClicked(mx,my,0);}
            for(GuiTextField f:attachmentFields){if(attachedBone!=null&&attachmentSettings)field|=f.mouseClicked(mx,my,0);else f.setFocused(false);}
            if(!field){
                boolean clicked=false;
                for(Control c:controls)if(c.contains(mx,my)){c.action.run();clicked=true;break;}
                if(!clicked&&workMode==WorkMode.PAINT){int[] uv=atlasPixel(mx,my);if(uv==null&&viewport(mx,my)&&paintTool!=StudioPaint.Tool.SELECT)uv=facePixel(mx,my);if(uv!=null){beginPaint(uv);clicked=true;}}
                if(!clicked&&workMode==WorkMode.MODEL&&selected!=null&&atlasPixel(mx,my)!=null&&!locked.contains(selected.base.identifier)){atlasDrag=true;int[] uv=atlasPixel(mx,my);atlasStartX=uv[0];atlasStartY=uv[1];uvStart=selected.base.txOffset.clone();clicked=true;}
                if(!clicked&&workMode==WorkMode.ANIMATE&&mx>=tx&&mx<right&&my>=ty&&my<timelineEnd){if(!beginKeyDrag(mx,my)){dragTimeline=true;seek(timeAt(mx));}}
                else if(!clicked&&!graph&&viewport(mx,my)&&!beginGizmo(mx,my)){
                    Node best=null;double depth=Double.NEGATIVE_INFINITY;
                    for(CubeHit hit:hits){double z=hit.depthAt(mx,my);if(z>depth){depth=z;best=hit.owner;}}
                    if(best!=selected||workMode==WorkMode.MODEL&&net.minecraft.client.gui.GuiScreen.isCtrlKeyDown()){pickSelection(best);if(workMode==WorkMode.MODEL&&selected!=null)name.setText(selected.base.name);}
                }
            }
        }else if(l&&leftDown){
            if(atlasDrag){int[] uv=atlasPixel(mx,my);if(uv!=null&&selected!=null){selected.base.txOffset[0]=Math.max(0,uvStart[0]+uv[0]-atlasStartX);selected.base.txOffset[1]=Math.max(0,uvStart[1]+uv[1]-atlasStartY);rebuild();}}
            else if(selectDrag){int[] uv=atlasPixel(mx,my);if(uv!=null){selectX1=uv[0];selectY1=uv[1];}}
            else if(paintDragging){int[] uv=atlasPixel(mx,my);if(uv==null&&viewport(mx,my))uv=facePixel(mx,my);if(uv!=null)paintTo(uv);}
            else if(graphHandle>=0)dragGraph(mx,my);
            else if(dragKey)updateKeyDrag(mx);
            else if(dragTimeline)seek(timeAt(mx));
            if(gizmoDrag!=null)updateGizmo(mx,my);
        }
        if(!l){selectDrag=false;finishAtlas();finishPaint();if(graphHandle>=0)endGraph(true);if(dragKey&&leftDown){updateKeyDrag(mx);finishKeyDrag();}dragTimeline=false;finishGizmo(true);}
        leftDown=l;rightDown=r;lastX=mx;lastY=my;
    }
    void key(char c,int k,boolean pressed){
        SortedSet<Integer> chord=shortcuts.event(k,pressed);
        if(textureDialog){if(pressed)pathField.textboxKeyTyped(c,k);return;}
        if(layerPanel){if(pressed)layerNameField.textboxKeyTyped(c,k);return;}
        if(sizeDialog){if(pressed)sizeField.textboxKeyTyped(c,k);return;}
        if(shortcutPanel){
            if(captureShortcut!=null&&chord!=null){StudioKeys.Action conflict=shortcuts.conflict(captureShortcut,chord);
                if(conflict!=null)shortcutMessage="Already assigned: "+conflict.label;
                else{shortcuts.assign(captureShortcut,chord);shortcutMessage="Saved "+captureShortcut.label;captureShortcut=null;}}
            return;
        }
        if(groupPanel||metadataPanel){if(pressed)metadataField.textboxKeyTyped(c,k);return;}
        if(menuPanel||projectsPanel||animationTools||modelTools)return;
        if(pressed){
            skipShortcutRelease=name.isFocused()||colorField.isFocused();for(GuiTextField f:values)skipShortcutRelease|=f.isFocused();for(GuiTextField f:attachmentFields)skipShortcutRelease|=f.isFocused();
            if(workMode==WorkMode.PAINT&&colorField.isFocused()){if(k==Keyboard.KEY_RETURN){try{paintColor=(int)Long.parseLong(colorField.getText().replace("#",""),16);}catch(RuntimeException ignored){}colorField.setFocused(false);}else colorField.textboxKeyTyped(c,k);return;}
            if(attachedBone!=null&&attachmentSettings&&workMode==WorkMode.ANIMATE)for(GuiTextField f:attachmentFields)if(f.isFocused()){
                if(k==Keyboard.KEY_RETURN){try{readAttachment();}catch(RuntimeException ignored){}refreshAttachmentFields();f.setFocused(false);}else if(f.textboxKeyTyped(c,k))try{readAttachment();}catch(RuntimeException ignored){}return;}
            if(name.isFocused()){if(k==Keyboard.KEY_RETURN){if(workMode==WorkMode.MODEL)renameCube();else rename();name.setFocused(false);}else name.textboxKeyTyped(c,k);return;}
            for(GuiTextField v:values)if(v.isFocused()){if(k==Keyboard.KEY_RETURN){keyframe();v.setFocused(false);}else{v.textboxKeyTyped(c,k);if(workMode==WorkMode.ANIMATE)try{proposed=readFields();preview=true;playing=false;}catch(RuntimeException ignored){}}return;}
            return;
        }
        if(skipShortcutRelease){if(chord!=null)skipShortcutRelease=false;return;}
        if(name.isFocused()||colorField.isFocused())return;for(GuiTextField v:values)if(v.isFocused())return;
        for(GuiTextField v:attachmentFields)if(v.isFocused())return;
        StudioKeys.Action a=shortcuts.match(chord);if(a==null)return;
        if(a==StudioKeys.Action.EXIT){if(graphHandle>=0)endGraph(false);else if(graph)graph=false;else if(gizmoDrag!=null)finishGizmo(false);else if(!dirty)BoneEditorEvents.close();else status="Apply or cancel to close.";return;}
        if(gizmoDrag!=null||dragKey||graphHandle>=0)return;
        switch(a){
            case MOVE:setMode(0);break;case ROTATE:setMode(1);break;case SCALE:setMode(2);break;case X:axis=0;break;case Y:axis=1;break;case Z:axis=2;break;
            case PLAY:if(workMode==WorkMode.ANIMATE)togglePlayback();break;case KEY:keyframe();break;
            case PREV:seek(frame-1);break;case NEXT:seek(frame+1);break;case NUDGE_LEFT:moveKey(keyTick-1);break;case NUDGE_RIGHT:moveKey(keyTick+1);break;
            case UNDO:historyStep(false);break;case REDO:case REDO_ALT:historyStep(true);break;case GRAPH:if(workMode==WorkMode.ANIMATE)graph=!graph;break;
            case HIDE:visibility(selected);break;case SHOW_ALL:showAll();break;case MODEL:switchWork(WorkMode.MODEL);break;case PAINT:switchWork(WorkMode.PAINT);break;case ANIMATE:switchWork(WorkMode.ANIMATE);break;
            case FIT:fit();break;case SAVE:nativeAction(2);break;case COPY:if(workMode==WorkMode.PAINT)copyPixels();else if(workMode==WorkMode.ANIMATE)copyKey();else copyCube();break;case CUT:if(workMode==WorkMode.PAINT){copyPixels();pastePixels(true);}else if(workMode==WorkMode.ANIMATE){copyKey();deleteKey();}else cutCube();break;case PASTE:if(workMode==WorkMode.PAINT)pastePixels(false);else if(workMode==WorkMode.ANIMATE)pasteKey(false);else pasteCube(true,true);break;
            case DELETE:if(workMode==WorkMode.PAINT)pastePixels(true);else if(workMode==WorkMode.ANIMATE&&keyTick>=0)deleteKey();else deleteCurrent();break;case DUPLICATE:duplicate();break;case REDUCE:reduceChannel();break;case REDUCE_ALL:reduceClip();break;case EASE:cycleEase();break;
            case SHORTCUTS:openShortcuts();break;case NEW_CUBE:addCube(false);break;case NEW_BONE:addCube(true);break;
            case MODEL_TOOLS:openModelTools();break;case PASTE_IN_PLACE:pasteCube(false,true,true);break;case PASTE_WITHOUT_CHILDREN:pasteCube(true,false);break;case MODEL_GROUPS:openGroups();break;case MIRROR_GEOMETRY:mirrorGeometry();break;case AUTO_UV:previewUV();break;
            case ANIMATION_TOOLS:openAnimationTools();break;case DELETE_KEY:deleteKey();break;case MIRROR_KEY:pasteKey(true);break;case BAKE:bakeChannel();break;
            case PROJECTS:openProjects();break;case NEW_PROJECT:nativeAction(0);break;case OPEN_PROJECT:nativeAction(1);break;case SAVE_AS:nativeAction(3);break;case EXPORT:nativeAction(6);break;case APPEND_CAPTURE:appendCapture();break;
        }
    }
    private void fit(){
        double[] bounds={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
        for(Node n:roots)bounds(n,projectScale(),bounds);
        if(!Double.isFinite(bounds[0])){bounds=new double[]{-8,0,-8,8,24,8};}
        cx=(bounds[0]+bounds[3])/2;cy=(bounds[1]+bounds[4])/2;cz=(bounds[2]+bounds[5])/2;
        extent=Math.max(16,Math.max(bounds[3]-bounds[0],Math.max(bounds[4]-bounds[1],bounds[5]-bounds[2])));
        floorY=bounds[4]+.08;
        zoom=1;
    }
    private void bounds(Node n,Mat parent,double[] b){
        Mat m=parent.mul(Mat.local(n.base));
        if(n.geometry!=null)for(int mask=0;mask<8;mask++){
            double[] p=m.point(n.base.offset[0]+((mask&1)!=0?n.base.dimensions[0]:0),
                n.base.offset[1]+((mask&2)!=0?n.base.dimensions[1]:0),n.base.offset[2]+((mask&4)!=0?n.base.dimensions[2]:0));
            for(int i=0;i<3;i++){b[i]=Math.min(b[i],p[i]);b[i+3]=Math.max(b[i+3],p[i]);}
        }
        for(Node c:n.children)bounds(c,m,b);
    }
    private Mat projectScale(){
        return Mat.scale(1D/validScale(project.scale[0]),1D/validScale(project.scale[1]),1D/validScale(project.scale[2]));
    }
    private static double validScale(double s){return Double.isFinite(s)&&Math.abs(s)>1e-6?s:1;}
    private void renderModel(float partial,int mx,int my){
        if(right<=left||bottom<=top)return;
        float time=(float)Math.min(length(),frame+(playing&&frame<length()?playFraction+Math.max(0,Math.min(1,partial))*playbackSpeed:0));
        double size=Math.min(right-left,bottom-top)*.72/extent*zoom;
        double vx=(left+right)/2D,vy=(top+bottom)/2D;
        Mat view=Mat.translate(vx,vy,0).mul(Mat.scale(size,size,size)).mul(Mat.rx(pitch)).mul(Mat.ry(yaw)).mul(Mat.translate(-cx,-cy,-cz)).mul(projectScale());
        int texture=studioTexture();
        boolean textured=texture!=-1;
        int sx=(int)(left*mc.displayWidth/(double)w),sy=(int)((h-bottom)*mc.displayHeight/(double)h);
        int sw=(int)((right-left)*mc.displayWidth/(double)w),sh=(int)((bottom-top)*mc.displayHeight/(double)h);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);GL11.glScissor(sx,sy,sw,sh);
        try{
        GlStateManager.pushMatrix();
        try{
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);GlStateManager.enableDepth();GlStateManager.depthMask(true);
            GlStateManager.disableLighting();GlStateManager.disableCull();GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA,GL11.GL_ONE,GL11.GL_ZERO);
            if(textured){GlStateManager.enableTexture2D();GlStateManager.bindTexture(texture);}else GlStateManager.disableTexture2D();
            GlStateManager.translate(vx,vy,200);GlStateManager.scale(size,size,size);
            GlStateManager.rotate(pitch,1,0,0);GlStateManager.rotate(yaw,0,1,0);GlStateManager.translate(-cx,-cy,-cz);
            if(gridVisible)drawFloor();
            if(textured){GlStateManager.enableTexture2D();GlStateManager.bindTexture(texture);}else GlStateManager.disableTexture2D();
            GlStateManager.enableAlpha();GlStateManager.alphaFunc(GL11.GL_GREATER,.1F);
            GlStateManager.scale(1D/validScale(project.scale[0]),1D/validScale(project.scale[1]),1D/validScale(project.scale[2]));
            if(workMode==WorkMode.ANIMATE&&onionSkin&&clip!=null){
                ghostPass=true;GlStateManager.depthMask(false);GlStateManager.disableTexture2D();
                try{for(int t:new int[]{Math.max(0,frame-2),Math.min(length(),frame+2)})if(t!=frame)for(Node n:roots)renderNode(n,view,null,t,false);}
                finally{ghostPass=false;GlStateManager.depthMask(true);if(textured){GlStateManager.enableTexture2D();GlStateManager.bindTexture(texture);}}
            }
            for(Node n:roots)renderNode(n,view,null,time,textured);
        }finally{
            GlStateManager.popMatrix();GlStateManager.disableDepth();GlStateManager.enableTexture2D();
            GlStateManager.enableCull();GlStateManager.color(1,1,1,1);
        }
            drawOutline();
            drawGizmo(mx,my);
            drawAxes();
        }finally{GL11.glDisable(GL11.GL_SCISSOR_TEST);}
    }
    // Stable world-space floor at the rest model's feet, independent of animation.
    private void drawFloor(){
        GlStateManager.disableTexture2D();
        double unit=Math.max(1,Math.pow(2,Math.floor(Math.log(Math.max(1,extent/24))/Math.log(2))));
        int radius=32;double x0=Math.floor(cx/unit)*unit,z0=Math.floor(cz/unit)*unit;
        GL11.glLineWidth(1F);
        GL11.glBegin(GL11.GL_LINES);
        for(int i=-radius;i<=radius;i++){
            boolean major=i%8==0;
            GL11.glColor4f(major?.30F:.21F,major?.32F:.23F,major?.36F:.26F,1F);
            double x=x0+i*unit,z=z0+i*unit;
            GL11.glVertex3d(x,floorY,z0-radius*unit);GL11.glVertex3d(x,floorY,z0+radius*unit);
            GL11.glVertex3d(x0-radius*unit,floorY,z);GL11.glVertex3d(x0+radius*unit,floorY,z);
        }
        GL11.glEnd();
        GL11.glColor4f(1,1,1,1);GlStateManager.color(1,1,1,1);
    }
    private void drawOutline(){
        if(selected==null)return;
        // Draw at the actual projected depth, so hidden edges do not show through other cubes.
        GlStateManager.enableDepth();GlStateManager.depthMask(false);GlStateManager.disableTexture2D();
        GL11.glLineWidth(1.8F);
        GlStateManager.color(.55F,.76F,1F,1F);
        try{
            boolean own=false;for(CubeHit hit:hits)if(hit.owner==selected){own=true;break;}
            GL11.glBegin(GL11.GL_LINES);
            for(CubeHit hit:hits){
                if(!(workMode==WorkMode.MODEL&&multiSelected.contains(hit.owner.base.identifier))&&hit.owner!=selected&&(own||!descendant(selected,hit.owner)))continue;
                for(int[] edge:EDGES)for(int idx:edge){
                    double[] v=hit.points[idx];GL11.glVertex3d(v[0],v[1],v[2]+200.15);
                }
            }
            GL11.glEnd();
        }finally{
            GL11.glLineWidth(1F);GlStateManager.depthMask(true);GlStateManager.disableDepth();
            GlStateManager.enableTexture2D();GlStateManager.color(1,1,1,1);
        }
    }
    private boolean descendant(Node root,Node target){
        if(root==target)return true;for(Node child:root.children)if(descendant(child,target))return true;return false;
    }
    private static double[] axisVector(Mat m,int axis){
        double[] origin=m.point(0,0,0);
        return TransformGizmo.sub(m.point(axis==0?1:0,axis==1?1:0,axis==2?1:0),origin);
    }
    private void makeGizmo(Mat parent,CubeInfo p){
        Mat pivot=parent.mul(Mat.translate(p.position[0],p.position[1],p.position[2]));
        Mat z=pivot.mul(Mat.rz(p.rotation[2]));
        Mat y=z.mul(Mat.ry(p.rotation[1]));
        Mat x=y.mul(Mat.rx(p.rotation[0]));
        gizmo=new TransformGizmo(mode,pivot.point(0,0,0));
        for(int a=0;a<3;a++){
            if(mode==TransformGizmo.ROTATE){
                // Actual Euler derivative axes for T * Rz * Ry * Rx * S:
                // X follows Z and Y, Y follows Z, Z is in parent space.
                Mat basis=a==0?y:a==1?z:pivot;
                gizmo.ring(a,axisVector(basis,(a+1)%3),axisVector(basis,(a+2)%3));
            }else{
                gizmo.axis(a,axisVector(mode==TransformGizmo.MOVE?pivot:x,a));
            }
        }
    }
    private static final int[] GIZMO_COLORS={0xffe34d50,0xff85df53,0xff5b83ff};
    private void drawGizmo(int mx,int my){
        if(gizmo==null)return;
        TransformGizmo.Pick hover=viewport(mx,my)?visibleGizmo(mx,my):null;
        GlStateManager.enableDepth();GlStateManager.depthMask(false);GlStateManager.disableTexture2D();
        boolean culled=GL11.glIsEnabled(GL11.GL_CULL_FACE);GlStateManager.disableCull();
        try{
            for(TransformGizmo.Handle handle:gizmo.handles){
                int a=handle.axis;
                boolean active=gizmoDrag!=null&&gizmoDrag.axis==a;
                boolean hovered=gizmoDrag==null&&hover!=null&&hover.handle.axis==a;
                int c=active||hovered?0xffffdf75:GIZMO_COLORS[a];
                GlStateManager.color(((c>>16)&255)/255F,((c>>8)&255)/255F,(c&255)/255F,1F);
                drawGizmoStroke(handle.points,active||hovered?5.5:3.5);
                if(mode!=TransformGizmo.ROTATE){
                    double[] o=handle.points[0],e=handle.points[1];
                    double dx=e[0]-o[0],dy=e[1]-o[1],n=Math.hypot(dx,dy);
                    dx/=n;dy/=n;
                    if(mode==TransformGizmo.MOVE){
                        GL11.glBegin(GL11.GL_TRIANGLES);
                        GL11.glVertex3d(e[0]+dx*7,e[1]+dy*7,e[2]+200);
                        GL11.glVertex3d(e[0]-dx*7-dy*5,e[1]-dy*7+dx*5,e[2]+200);
                        GL11.glVertex3d(e[0]-dx*7+dy*5,e[1]-dy*7-dx*5,e[2]+200);
                        GL11.glEnd();
                    }else{
                        GL11.glBegin(GL11.GL_QUADS);
                        GL11.glVertex3d(e[0]-4,e[1]-4,e[2]+200);GL11.glVertex3d(e[0]+4,e[1]-4,e[2]+200);
                        GL11.glVertex3d(e[0]+4,e[1]+4,e[2]+200);GL11.glVertex3d(e[0]-4,e[1]+4,e[2]+200);
                        GL11.glEnd();
                    }
                }
            }
            GlStateManager.color(.9F,.92F,.96F,1F);
            GL11.glPointSize(4F);GL11.glBegin(GL11.GL_POINTS);
            GL11.glVertex3d(gizmo.origin[0],gizmo.origin[1],gizmo.origin[2]+200);GL11.glEnd();GL11.glPointSize(1F);
        }finally{
            GL11.glLineWidth(1F);GlStateManager.depthMask(true);GlStateManager.disableDepth();GlStateManager.enableTexture2D();GlStateManager.color(1,1,1,1);
            if(culled)GlStateManager.enableCull();
        }
    }
    private void drawGizmoStroke(double[][] points,double width){
        // GL line widths are often clamped to one physical pixel; filled
        // triangles give a reliable GUI-pixel thickness at every GUI scale.
        boolean culled=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.disableCull();
        try{
            GL11.glBegin(GL11.GL_TRIANGLES);
            for(int i=0;i<points.length-1;i++){
                double[] a=points[i],b=points[i+1];
                double dx=b[0]-a[0],dy=b[1]-a[1],n=Math.hypot(dx,dy);
                if(n<1e-8)continue;
                double ox=-dy/n*width*.5,oy=dx/n*width*.5;
                GL11.glVertex3d(a[0]+ox,a[1]+oy,a[2]+200);
                GL11.glVertex3d(a[0]-ox,a[1]-oy,a[2]+200);
                GL11.glVertex3d(b[0]+ox,b[1]+oy,b[2]+200);
                GL11.glVertex3d(b[0]+ox,b[1]+oy,b[2]+200);
                GL11.glVertex3d(a[0]-ox,a[1]-oy,a[2]+200);
                GL11.glVertex3d(b[0]-ox,b[1]-oy,b[2]+200);
            }
            GL11.glEnd();
        }finally{if(culled)GlStateManager.enableCull();}
    }
    private TransformGizmo.Pick visibleGizmo(int x,int y){
        TransformGizmo.Pick p=gizmo.pick(x,y);
        if(p==null)return null;
        for(CubeHit cube:hits)if(cube.depthAt(x,y)>p.depth+.15)return null;
        return p;
    }
    private boolean beginGizmo(int mx,int my){
        if(gizmo==null||selected==null||locked.contains(selected.base.identifier)||workMode==WorkMode.PAINT||(workMode==WorkMode.ANIMATE&&clip==null)||(workMode==WorkMode.MODEL&&property>2))return false;
        TransformGizmo.Pick pick=visibleGizmo(mx,my);
        if(pick==null)return false;
        if(playing){playing=false;refreshFields();}
        dragOriginalPreview=preview;
        eval(selected,frame);
        dragOriginal=(preview&&proposed!=null?proposed:channel(selected)).clone();
        proposed=dragOriginal.clone();
        gizmoDrag=new TransformGizmo.Drag(gizmo,pick,mx,my);
        axis=pick.handle.axis;gizmoChanged=false;preview=true;
        return true;
    }
    private void updateGizmo(int mx,int my){
        if(gizmoDrag==null)return;
        double delta=gizmoDrag.delta(mx,my);
        if(!Double.isFinite(delta)||Math.abs(delta)<1e-8)return;
        int a=gizmoDrag.axis;
        double next=proposed[a]+delta;
        proposed[a]=Math.max(mode==TransformGizmo.SCALE?.01:-100000,Math.min(100000,next));
        gizmoChanged=true;
        for(int i=0;i<3;i++)values[i].setText(String.format(Locale.ROOT,"%.4f",proposed[i]));
    }
    private void finishGizmo(boolean commit){
        if(gizmoDrag==null)return;
        gizmoDrag=null;
        if(!commit){
            preview=dragOriginalPreview;proposed=preview?dragOriginal.clone():null;
            if(preview)for(int i=0;i<3;i++)values[i].setText(String.format(Locale.ROOT,"%.4f",proposed[i]));
            else refreshFields();
        }else if(gizmoChanged&&(workMode==WorkMode.MODEL||autoKey))keyframe();
        else if(!gizmoChanged){preview=dragOriginalPreview;proposed=preview?dragOriginal.clone():null;}
        gizmoChanged=false;dragOriginal=null;
    }
    private void drawAxes(){
        int x=right-28,y=bottom-30;
        Mat m=Mat.rx(pitch).mul(Mat.ry(yaw));
        int[] colors={0xffdf6969,0xff8cc477,0xff7298ee};
        for(int a=0;a<3;a++){
            double[] p=m.point(a==0?15:0,a==1?-15:0,a==2?15:0);
            GlStateManager.disableTexture2D();GL11.glLineWidth(2F);
            int c=colors[a];GlStateManager.color(((c>>16)&255)/255F,((c>>8)&255)/255F,(c&255)/255F,1F);
            GL11.glBegin(GL11.GL_LINES);GL11.glVertex2d(x,y);GL11.glVertex2d(x+p[0],y+p[1]);GL11.glEnd();
            GL11.glLineWidth(1F);GlStateManager.enableTexture2D();GlStateManager.color(1,1,1,1);
            text("XYZ".substring(a,a+1),(int)(x+p[0])-2,(int)(y+p[1])-3,c,10);
        }
    }
    private boolean ghostPass;
    private void renderNode(Node n,Mat parent,Node owner,float time,boolean textured){
        if(n.groupHidden)return;
        eval(n,time);
        if(!ghostPass&&n==selected&&preview&&proposed!=null)System.arraycopy(proposed,0,channel(n),0,3);
        CubeInfo p=n.pose;
        Mat local=parent.mul(Mat.local(p));
        if(modelControls&&!ghostPass&&n==selected&&!p.hidden&&!locked.contains(n.base.identifier)&&workMode!=WorkMode.PAINT&&(workMode!=WorkMode.MODEL||property<=2))makeGizmo(parent,p);
        if(n.bone||workMode!=WorkMode.ANIMATE)owner=n;
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(p.position[0],p.position[1],p.position[2]);
            GlStateManager.rotate((float)p.rotation[2],0,0,1);GlStateManager.rotate((float)p.rotation[1],0,1,0);GlStateManager.rotate((float)p.rotation[0],1,0,0);
            GlStateManager.scale(p.scale[0],p.scale[1],p.scale[2]);
            boolean inSolo=soloId==null||isSoloVisible(n);
            if(!p.hidden&&inSolo&&n.geometry!=null&&p.opacity>0){
                if(ghostPass)GlStateManager.color(.36F,.68F,.97F,.22F);else GlStateManager.color(textured?1F:.75F,textured?1F:.80F,textured?1F:.86F,(float)Math.max(0,Math.min(1,p.opacity/100)));
                for(ModelBox b:n.geometry.cubeList){b.render(Tessellator.getInstance().getBuffer(),1F);if(!ghostPass&&workMode==WorkMode.PAINT)collectPaintFaces(b,local);}
                if(!ghostPass&&owner!=null){
                    double[][] corners=new double[8][];
                    double inflate=n.base.mcScale;
                    for(int mask=0;mask<8;mask++)corners[mask]=local.point(
                        n.base.offset[0]+((mask&1)!=0?n.base.dimensions[0]+inflate:-inflate),
                        n.base.offset[1]+((mask&2)!=0?n.base.dimensions[1]+inflate:-inflate),
                        n.base.offset[2]+((mask&4)!=0?n.base.dimensions[2]+inflate:-inflate));
                    hits.add(new CubeHit(owner,corners));
                }
            }
            if(!ghostPass&&!p.hidden&&textured&&project.metadata.contains(AdventurerBends.MARK))drawElbowSeam(n,time);
            if(!ghostPass&&workMode==WorkMode.ANIMATE&&!p.hidden&&n==attachedBone&&attachmentVisible)playerDummy.render(textured);
            if(!p.hidden)for(Node c:n.children)renderNode(c,local,owner,time,textured);
        }finally{GlStateManager.popMatrix();}
    }
    private void drawElbowSeam(Node n,float time){
        String name=AdventurerBends.field(n.base);
        if(!name.equals("arm")&&!name.equals("arm_1"))return;
        Node upper=null,lower=null;
        for(Node child:n.children){
            if(child.geometry!=null&&Arrays.equals(child.base.dimensions,new int[]{4,6,4}))upper=child;
            if(AdventurerBends.field(child.base).endsWith("Elbow"))lower=child;
        }
        if(upper==null||lower==null||upper.base.hidden)return;
        eval(lower,time);
        if(lower==selected&&preview&&proposed!=null)System.arraycopy(proposed,0,channel(lower),0,3);
        if(lower.pose.hidden)return;
        Mat transform=Mat.local(lower.pose);
        double[] h=lower.base.position;
        CubeInfo box=upper.base;
        GlStateManager.color(1,1,1,1);
        double lowerInflation=0;
        for(Node child:lower.children)if(child.geometry!=null&&Arrays.equals(child.base.dimensions,new int[]{4,6,4})){lowerInflation=child.base.mcScale;break;}
        JointSeam.draw(box.offset[0],box.offset[1]+6,box.offset[2],4,4,box.mcScale,box.mcScale,lowerInflation,lowerInflation,box.txOffset[0],box.txOffset[1]+4,
            project.textureWidth,project.textureHeight,box.txMirror,1F,
            point->transform.point(point[0]-h[0],point[1]-h[1],point[2]-h[2]));
    }
    /** Same T * Rz * Ry * Rx * S local transform as viewport; only for picking and bounds. */
    private static final class Mat{
        final double[] m;
        Mat(double... a){m=a;}
        static Mat identity(){return scale(1,1,1);}
        static Mat translate(double x,double y,double z){return new Mat(1,0,0,x,0,1,0,y,0,0,1,z,0,0,0,1);}
        static Mat scale(double x,double y,double z){return new Mat(x,0,0,0,0,y,0,0,0,0,z,0,0,0,0,1);}
        static Mat rx(double d){double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r);return new Mat(1,0,0,0,0,c,-s,0,0,s,c,0,0,0,0,1);}
        static Mat ry(double d){double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r);return new Mat(c,0,s,0,0,1,0,0,-s,0,c,0,0,0,0,1);}
        static Mat rz(double d){double r=Math.toRadians(d),c=Math.cos(r),s=Math.sin(r);return new Mat(c,-s,0,0,s,c,0,0,0,0,1,0,0,0,0,1);}
        static Mat local(CubeInfo p){return translate(p.position[0],p.position[1],p.position[2]).mul(rz(p.rotation[2])).mul(ry(p.rotation[1])).mul(rx(p.rotation[0])).mul(scale(p.scale[0],p.scale[1],p.scale[2]));}
        Mat mul(Mat b){double[] a=new double[16];for(int r=0;r<4;r++)for(int c=0;c<4;c++)for(int k=0;k<4;k++)a[r*4+c]+=m[r*4+k]*b.m[k*4+c];return new Mat(a);}
        double[] point(double x,double y,double z){return new double[]{m[0]*x+m[1]*y+m[2]*z+m[3],m[4]*x+m[5]*y+m[6]*z+m[7],m[8]*x+m[9]*y+m[10]*z+m[11]};}
    }
}
