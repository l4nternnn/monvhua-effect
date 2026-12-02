package com.kuilunfuzhe.monvhua.features.physics_preview;

import com.kuilunfuzhe.monvhua.features.forensics.physics.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import java.util.UUID;
import java.util.function.Consumer;

/** Captures physical input only while the dedicated grabber is held. */
public final class CorpseGrabClient {
    private static KeyMapping freeze,range,toStatic;
    private static boolean staticDown;
    private static boolean left,right,partial=true,pending;
    private static final java.util.concurrent.atomic.AtomicBoolean inputPending=new java.util.concurrent.atomic.AtomicBoolean();
    private static double scroll,dx,dy;
    private static UUID lastPlayer;private static net.minecraft.server.MinecraftServer lastServer;
    public static void initialize(){
        freeze=KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.grab_freeze",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_F,"category.monvhua"));
        range=KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.grab_range",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_V,"category.monvhua"));
        toStatic=KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.grab_static",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_H,"category.monvhua"));
        HudRenderCallback.EVENT.register((draw,tick)->{
            if(!holding())return;var c=Minecraft.getInstance();var s=RemoteCorpsePhysics.status(c.player.getUUID());
            String text=s==null?"物理抓取器 · "+(partial?"局部（躯干整体）":"整体")+" · 右键抓取": "抓取 "+partName(s.part())+" · "+(s.local()?"局部":"整体")+" · "+String.format(java.util.Locale.ROOT,"%.2f 格",s.distance())+(s.frozen()?" · 已冻结":"");
            if(s==null){var hit=RemoteCorpsePhysics.pick(c.player);
                if(hit!=null&&RemoteCorpsePhysics.pinned(hit.id()))text+=" · 空中姿态已固定，直接右键肢体调姿 / 双击 H 转静态";
            }
            draw.drawString(c.font,text,12,12,0xff70e7ff);
            draw.drawString(c.font,"滚轮调距 · 按住左键旋转 · "+freeze.getTranslatedKeyMessage().getString()+" 固定并松开 / 空闲时解除固定"+" · "+range.getTranslatedKeyMessage().getString()+" 切换范围 · 双击 "+toStatic.getTranslatedKeyMessage().getString()+" 转静态",12,26,0xffffffff);
        });
        WorldRenderEvents.AFTER_ENTITIES.register(CorpseGrabClient::render);
    }
    public static boolean holding(){var c=Minecraft.getInstance();return c.player!=null&&c.player.getMainHandItem().is(CorpseGrabController.ITEM);}
    public static boolean inputAllowed(){var c=Minecraft.getInstance();return holding()&&c.screen==null&&c.isWindowActive()&&!c.isPaused();}
    public static boolean button(int button,int action){
        if(!inputAllowed())return false;
        if(button==GLFW.GLFW_MOUSE_BUTTON_LEFT){left=action!=GLFW.GLFW_RELEASE;return true;}
        if(button==GLFW.GLFW_MOUSE_BUTTON_RIGHT){
            if(action==GLFW.GLFW_PRESS&&!right){right=true;boolean mode=partial;request("toggle",mode,p->CorpseGrabController.toggle(p,mode));}
            if(action==GLFW.GLFW_RELEASE)right=false;return true;
        }return false;
    }
    public static boolean scroll(double amount){var c=Minecraft.getInstance();if(!inputAllowed()||RemoteCorpsePhysics.status(c.player.getUUID())==null)return false;scroll=Math.clamp(scroll+amount,-8,8);return true;}
    public static boolean look(double x,double y){
        var c=Minecraft.getInstance();if(!inputAllowed()||!left||RemoteCorpsePhysics.status(c.player.getUUID())==null)return false;
        dx=Math.clamp(dx+x,-500,500);dy=Math.clamp(dy+y,-500,500);return true;
    }
    public static boolean key(int key,int scan,int action){
        if(!inputAllowed())return false;
        if(toStatic.matches(key,scan)){
            if(action==GLFW.GLFW_RELEASE)staticDown=false;
            else if(action==GLFW.GLFW_PRESS&&!staticDown){staticDown=true;request("static",partial,CorpseGrabController::staticPress);}
            return true;
        }
        boolean f=freeze.matches(key,scan),r=range.matches(key,scan);if(!f&&!r)return false;
        if(action==GLFW.GLFW_PRESS){
            if(f){
                boolean mode=partial;
                request("freeze",mode,p->CorpseGrabController.freeze(p,mode));
            }else{
                var player=Minecraft.getInstance().player;
                if(RemoteCorpsePhysics.status(player.getUUID())==null)partial=!partial;
                else request("range",partial,CorpseGrabController::range);
            }
        }
        return true;
    }
    private static void request(String action,boolean partial,Consumer<net.minecraft.server.level.ServerPlayer> operation){
        var c=Minecraft.getInstance();var server=c.getSingleplayerServer();if(c.player==null)return;if(server==null){RemoteCorpsePhysics.action(action,partial,0,Vec3.ZERO,false);return;}if(pending)return;pending=true;var id=c.player.getUUID();
        server.execute(()->{String error=null;try{var p=server.getPlayerList().getPlayer(id);if(p!=null)operation.accept(p);}catch(RuntimeException ex){error=ex.getMessage();}var result=error;c.execute(()->{pending=false;if(result!=null&&c.getSingleplayerServer()==server)message(result);});});
    }
    public static void tick(Minecraft c){
        if(!inputAllowed()){
            left=false;right=false;staticDown=false;scroll=dx=dy=0;
            if(lastServer==null&&lastPlayer!=null)RemoteCorpsePhysics.action("release",partial,0,Vec3.ZERO,false);
            if(lastServer!=null&&lastPlayer!=null){var id=lastPlayer;lastServer.execute(()->CorpseGrabController.release(id));}lastPlayer=null;lastServer=null;return;
        }
        var server=c.getSingleplayerServer();lastServer=server;lastPlayer=c.player.getUUID();
        if(c.level.tickRateManager().isFrozen()){scroll=dx=dy=0;return;}
        var s=RemoteCorpsePhysics.status(lastPlayer);if(s==null){scroll=dx=dy=0;return;}
        // Entity look deltas already include Minecraft sensitivity. Convert to radians per 50 ms tick.
        double yaw=Math.toRadians(c.player.getYRot());var rightAxis=new Vec3(-Math.cos(yaw),0,-Math.sin(yaw));
        var up=rightAxis.cross(c.player.getViewVector(1)).normalize();
        var angular=up.scale(-dx*.002618/0.05).add(rightAxis.scale(-dy*.002618/0.05));
        if(angular.length()>2)angular=angular.normalize().scale(2);
        if(server==null){RemoteCorpsePhysics.action("input",partial,scroll,angular,left);scroll=dx=dy=0;return;}
        if(!inputPending.compareAndSet(false,true))return;
        var a=angular;double wheel=scroll;boolean rotating=left;var id=lastPlayer;scroll=dx=dy=0;
        server.execute(()->{try{var p=server.getPlayerList().getPlayer(id);if(p!=null)CorpseGrabController.input(p,wheel,a,rotating);}catch(RuntimeException ignored){CorpseGrabController.release(id);}finally{inputPending.set(false);}});
    }
    private static String partName(String id){return switch(id){case "head"->"头部";case "torso"->"躯干";case "left_arm"->"左臂";case "right_arm"->"右臂";case "left_leg"->"左腿";case "right_leg"->"右腿";default->id;};}
    private static void message(String text){var p=Minecraft.getInstance().player;if(p!=null)p.displayClientMessage(Component.literal(text),false);}
    private static void render(WorldRenderContext context){
        if(!holding()||context.matrixStack()==null||context.consumers()==null)return;
        var c=Minecraft.getInstance();var s=RemoteCorpsePhysics.status(c.player.getUUID());
        var hit=s==null?RemoteCorpsePhysics.pick(c.player):null;
        var id=s==null?(hit==null?null:hit.id()):s.id();if(id==null)return;
        String part=s==null?hit.part():s.part();
        var view=RemoteCorpsePhysics.overlayViews().stream().filter(v->v.display().equals(id)).findFirst().orElse(null);
        var frames=view==null?java.util.List.<PhysicsPoseDocument>of():view.session().frames();
        var pose=frames.isEmpty()?null:frames.getLast().poses().get(part);
        var matrices=context.matrixStack();var camera=context.camera().getPosition();var vertices=context.consumers().getBuffer(RenderType.lines());
        if(pose!=null){matrices.pushPose();try{
            var origin=view.origin().subtract(camera);matrices.translate(origin.x+pose.x(),origin.y+pose.y(),origin.z+pose.z());matrices.mulPose(pose.rotation());
            var size=StandardBodyPhysicsAdapter.size(part,view.slim()).mul(.5f*frames.getLast().scale()).add(.006f,.006f,.006f);
            ShapeRenderer.renderLineBox(matrices,vertices,-size.x,-size.y,-size.z,size.x,size.y,size.z,0,1,1,1);
        }finally{matrices.popPose();}}
        if(s!=null){
            for(var point:java.util.List.of(s.actual(),s.target())){var p=point.subtract(camera);ShapeRenderer.renderLineBox(matrices,vertices,p.x-.025,p.y-.025,p.z-.025,p.x+.025,p.y+.025,p.z+.025,1,.7f,0,1);}
            var a=s.actual().subtract(camera);var b=s.target().subtract(camera);var n=b.subtract(a).normalize();
            if(n.lengthSqr()>0){var m=matrices.last();vertices.addVertex(m,(float)a.x,(float)a.y,(float)a.z).setColor(255,180,0,255).setNormal(m,(float)n.x,(float)n.y,(float)n.z);vertices.addVertex(m,(float)b.x,(float)b.y,(float)b.z).setColor(255,180,0,255).setNormal(m,(float)n.x,(float)n.y,(float)n.z);}
        }
    }
}
