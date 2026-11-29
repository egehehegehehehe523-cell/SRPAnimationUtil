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
    private static GuiWorkspace owner,pending;
    private static final Map<String,BoneEditor> sessions=new LinkedHashMap<>();
    private static Set<Window> preexisting;
    private static boolean allowResume;
    private static Set<Window> windows(GuiWorkspace w){
        Set<Window> all=Collections.newSetFromMap(new IdentityHashMap<Window,Boolean>());
        for(List<Window> level:w.levels)all.addAll(level);return all;
    }
    private static void disposeAll(){
        for(BoneEditor e:sessions.values())e.dispose();sessions.clear();active=null;pending=null;owner=null;preexisting=null;allowResume=false;
    }
    public static void open(GuiWorkspace workspace){
        if(active!=null||workspace.remoteSession||workspace.host!=null)return;
        if(owner!=workspace){disposeAll();owner=workspace;}
        pending=null;allowResume=false;
        ProjectInfo project=workspace.getOpenProject();
        if(project==null){ClientHooks.message("Open or create a project before opening Studio.");return;}
        try{
            BoneEditor cached=sessions.get(project.identifier);
            if(cached!=null&&!cached.matchesBaseline(project)){cached.dispose();sessions.remove(project.identifier);cached=null;}
            active=cached==null?new BoneEditor(workspace,project):cached;
            active.resume();sessions.put(project.identifier,active);
        }catch(Exception|LinkageError e){LogManager.getLogger("SRPAnimationUtil").warn("Cannot open Studio",e);ClientHooks.message("Cannot open Studio; see latest.log.");active=null;}
    }
    static void close(){disposeAll();}
    static boolean isOpen(){return active!=null;}
    static void suspend(GuiWorkspace w,Runnable action,boolean resume){
        if(active!=null){active.dispose();active=null;}
        pending=resume?w:null;allowResume=resume;preexisting=windows(w);
        try{action.run();}
        catch(RuntimeException ex){LogManager.getLogger("SRPAnimationUtil").warn("Native dialog failed",ex);}
    }
    static void switchProject(GuiWorkspace w,int index){
        if(active!=null){active.dispose();active=null;}
        w.projectManager.changeProject(index);open(w);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void draw(GuiScreenEvent.DrawScreenEvent.Pre e){
        if(active==null&&pending!=null&&e.getGui()==pending&&allowResume&&!pending.wantToExit&&!Mouse.isButtonDown(0)){
            Set<Window> now=windows(pending);now.removeAll(preexisting);
            if(now.isEmpty()&&pending.getOpenProject()!=null){GuiWorkspace w=pending;pending=null;open(w);}
        }
        if(active==null||e.getGui()!=active.workspace)return;
        e.setCanceled(true);
        try{active.draw(e.getMouseX(),e.getMouseY(),e.getRenderPartialTicks());}
        catch(Exception|LinkageError ex){
            LogManager.getLogger("SRPAnimationUtil").error("Studio preview failed; returning to Tabula",ex);close();
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void mouse(GuiScreenEvent.MouseInputEvent.Pre e){
        if(active!=null&&e.getGui()==active.workspace)e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void keyboard(GuiScreenEvent.KeyboardInputEvent.Pre e){
        if(active==null||e.getGui()!=active.workspace)return;e.setCanceled(true);
        active.key(Keyboard.getEventCharacter(),Keyboard.getEventKey(),Keyboard.getEventKeyState());
    }
    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        if(owner!=null&&Minecraft.getMinecraft().currentScreen!=owner){disposeAll();return;}
        if(active!=null)active.tick();
        if(owner!=null){
            Set<String> openIds=new HashSet<>();for(ProjectInfo p:owner.projectManager.projects)openIds.add(p.identifier);
            Iterator<Map.Entry<String,BoneEditor>> it=sessions.entrySet().iterator();
            while(it.hasNext()){Map.Entry<String,BoneEditor> entry=it.next();if(!openIds.contains(entry.getKey())){entry.getValue().dispose();it.remove();}}
        }
    }
}
