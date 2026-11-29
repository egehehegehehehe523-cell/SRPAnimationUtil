package dev.srpau;

import me.ichun.mods.tabula.client.gui.GuiWorkspace;
import me.ichun.mods.ichunutil.common.module.tabula.project.ProjectInfo;
import me.ichun.mods.ichunutil.client.gui.window.Window;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import java.util.*;

/** Native project dialogs remain on the same GuiWorkspace. Suspend the
 * replacement view while a native modal is open; resume the matching
 * per-project session only if its baseline has not changed. */
public final class BoneEditorEvents {
    private static BoneEditor active;
    private static GuiWorkspace owner,pending,fallback,home;
    private static boolean homeDown;
    private static final Map<String,BoneEditor> sessions=new LinkedHashMap<>();
    private static Set<Window> preexisting;
    private static boolean allowResume;
    private static Set<Window> windows(GuiWorkspace w){
        Set<Window> all=Collections.newSetFromMap(new IdentityHashMap<Window,Boolean>());
        for(List<Window> level:w.levels)all.addAll(level);return all;
    }
    private static void disposeAll(){
        for(BoneEditor e:sessions.values())e.dispose();sessions.clear();active=null;pending=null;owner=null;home=null;preexisting=null;allowResume=false;
    }
    public static void open(GuiWorkspace workspace){
        if(active!=null||workspace.remoteSession||workspace.host!=null)return;
        fallback=null;home=null;
        if(owner!=workspace){disposeAll();owner=workspace;}
        pending=null;allowResume=false;
        ProjectInfo project=workspace.getOpenProject();
        if(project==null){home=workspace;homeDown=Mouse.isButtonDown(0);return;}
        try{
            BoneEditor cached=sessions.get(project.identifier);
            if(cached!=null&&!cached.matchesBaseline(project)){cached.dispose();sessions.remove(project.identifier);cached=null;}
            active=cached==null?new BoneEditor(workspace,project):cached;
            active.resume();sessions.put(project.identifier,active);
        }catch(Exception|LinkageError e){LogManager.getLogger("SRPAnimationUtil").warn("Cannot open Studio",e);ClientHooks.message("Cannot open Studio; see latest.log.");active=null;fallback=workspace;}
    }
    static void close(){GuiWorkspace w=owner;disposeAll();fallback=w;}
    static boolean isOpen(){return active!=null||home!=null;}
    static void suspend(GuiWorkspace w,Runnable action,boolean resume){
        if(active!=null){active.dispose();active=null;}
        home=null;pending=resume?w:null;allowResume=resume;preexisting=windows(w);if(!resume)fallback=w;
        try{action.run();}
        catch(RuntimeException ex){LogManager.getLogger("SRPAnimationUtil").warn("Native dialog failed",ex);}
    }
    static void switchProject(GuiWorkspace w,int index){
        if(active!=null){active.dispose();active=null;}
        w.projectManager.changeProject(index);open(w);
    }
    private static boolean modal(GuiWorkspace w){
        for(Window x:windows(w)){String n=x.getClass().getSimpleName();if(n.startsWith("WindowImport")||n.startsWith("WindowExport")||n.startsWith("WindowSave")||n.startsWith("WindowEdit")||Arrays.asList("WindowNewProject","WindowOpenProject","WindowOverwrite","WindowSettings","WindowThemeSelect","WindowCredits","WindowPopup","WindowSetGhostModel","WindowLoadTexture").contains(n))return true;}return false;
    }
    static void nativeDock(GuiWorkspace w,int id){
        if(id==0||id==1||id==5)w.openNextNewProject=true;
        suspend(w,()->{me.ichun.mods.tabula.client.gui.window.WindowTopDock d=new me.ichun.mods.tabula.client.gui.window.WindowTopDock(w,w.width,20);for(me.ichun.mods.ichunutil.client.gui.window.element.Element e:d.elements)if(e.id==id){d.elementTriggered(e);break;}},id!=14);
    }
    private static void drawHome(GuiWorkspace w,int mx,int my){
        if(w.getOpenProject()!=null){home=null;open(w);return;}
        net.minecraft.client.gui.Gui.drawRect(0,0,w.width,w.height,0xff20232a);
        net.minecraft.client.gui.FontRenderer f=Minecraft.getMinecraft().fontRenderer;
        int x=Math.max(8,(w.width-190)/2),y=Math.max(12,(w.height-180)/2);
        f.drawString("SRP Animation Studio",x,y,0xffe3e9f3);f.drawString("Create or open a project",x,y+13,0xffa9b8ca);
        String[] names={"New project","Open project","Import Minecraft model","Append captures ("+ClientHooks.pendingCount()+")","Settings","Native Tabula","Exit"};int[] ids={0,1,5,-101,19,-102,14};
        boolean down=Mouse.isButtonDown(0),click=down&&!homeDown;homeDown=down;
        for(int i=0;i<names.length;i++){int yy=y+30+i*20;boolean hover=mx>=x&&mx<x+190&&my>=yy&&my<yy+17;net.minecraft.client.gui.Gui.drawRect(x,yy,x+190,yy+17,hover?0xff456282:0xff353c47);f.drawString(names[i],x+5,yy+5,0xffe3e9f3);if(click&&hover){if(ids[i]==-102)close();else if(ids[i]==-101)suspend(w,()->ClientHooks.appendPending(w),true);else nativeDock(w,ids[i]);return;}}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void draw(GuiScreenEvent.DrawScreenEvent.Pre e){
        if(active==null&&pending!=null&&e.getGui()==pending&&allowResume&&!pending.wantToExit&&!Mouse.isButtonDown(0)){
            Set<Window> now=windows(pending);now.removeAll(preexisting);
            if(now.isEmpty()&&!modal(pending)){GuiWorkspace w=pending;pending=null;open(w);}
        }
        if(active==null&&home==null&&pending==null&&e.getGui() instanceof GuiWorkspace){GuiWorkspace w=(GuiWorkspace)e.getGui();if(w!=fallback&&!Boolean.getBoolean("srpau.nativeWorkspace")&&w.init&&!w.wantToExit&&!w.remoteSession&&w.host==null&&!modal(w)&&!Mouse.isButtonDown(0))open(w);}
        if(home!=null&&e.getGui()==home){e.setCanceled(true);drawHome(home,e.getMouseX(),e.getMouseY());return;}
        if(active==null||e.getGui()!=active.workspace)return;
        e.setCanceled(true);
        try{active.draw(e.getMouseX(),e.getMouseY(),e.getRenderPartialTicks());}
        catch(Exception|LinkageError ex){
            LogManager.getLogger("SRPAnimationUtil").error("Studio preview failed; returning to Tabula",ex);active.recover();close();
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void mouse(GuiScreenEvent.MouseInputEvent.Pre e){
        if((active!=null&&e.getGui()==active.workspace)||e.getGui()==home)e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void keyboard(GuiScreenEvent.KeyboardInputEvent.Pre e){
        if(e.getGui()==home){e.setCanceled(true);if(Keyboard.getEventKeyState()&&Keyboard.getEventKey()==Keyboard.KEY_ESCAPE)close();return;}
        if(active==null||e.getGui()!=active.workspace)return;e.setCanceled(true);
        active.key(Keyboard.getEventCharacter(),Keyboard.getEventKey(),Keyboard.getEventKeyState());
    }
    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        if(fallback!=null&&Minecraft.getMinecraft().currentScreen!=fallback)fallback=null;
        if(owner!=null&&Minecraft.getMinecraft().currentScreen!=owner){for(BoneEditor s:sessions.values())s.recover();disposeAll();return;}
        if(active!=null)active.tick();
        if(owner!=null){
            Set<String> openIds=new HashSet<>();for(ProjectInfo p:owner.projectManager.projects)openIds.add(p.identifier);
            Iterator<Map.Entry<String,BoneEditor>> it=sessions.entrySet().iterator();
            while(it.hasNext()){Map.Entry<String,BoneEditor> entry=it.next();if(!openIds.contains(entry.getKey())){entry.getValue().dispose();it.remove();}}
        }
    }
}
