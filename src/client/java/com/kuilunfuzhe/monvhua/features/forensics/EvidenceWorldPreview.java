package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.features.mirror.FramebufferOverride;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalFramebufferOverride;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3d;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

/** Server-owned private world panels. One content panel is rendered per viewer; inactive anchors keep a dark background. */
public final class EvidenceWorldPreview {
    private static final int MAX_PANELS=20;
    private static final ResourceLocation BACKGROUND=ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private static final List<Anchor> anchors=new ArrayList<>();
    private static ClientLevel world;
    private static final List<EvidenceAnchorStore.Anchor> saved=new ArrayList<>();
    private static long revision=-1;

    private static Anchor active;
    private static EvidencePanelTexture texture;
    private static ByteBufferBuilder allocator;
    private static MultiBufferSource.BufferSource consumers;
    private static volatile boolean reload;
    private static float panelWidth=1.5f;
    private static int resolutionScale=1;
    private static long feedbackUntil;
    private static String feedback="";
    private static KeyMapping interactionKey;
    private static boolean useHeld;
    /** Public comparisons take the world's evidence panels to the same pair. */
    public static void showComparison(String left,String right){
        for(var anchor:List.copyOf(anchors)){anchor.ensurePanel();anchor.panel.showComparison(left,right);}
    }
    private static final class Anchor {
        final boolean board; final UUID id; final ClientLevel world; final Vec3 center; final Quaternionf rotation; final float width;
        EvidencePanel panel; EvidencePanelPlane plane; long created=System.nanoTime(), lastInteraction=0;
        Anchor(ClientLevel world,EvidenceAnchorStore.Anchor data){this.board=data.board();this.id=data.id();this.world=world;this.center=new Vec3(data.x(),data.y(),data.z());this.width=data.width();
            this.rotation=new Quaternionf().rotationYXZ((float)Math.toRadians(data.yaw()),(float)Math.toRadians(data.pitch()),(float)Math.toRadians(data.roll()));updatePlane();}
        void ensurePanel(){if(panel==null){panel=new EvidencePanel(true,()->remove(this));if(board)panel.showClueBoard();panel.resize(EvidencePanelTexture.LOGICAL_WIDTH,EvidencePanelTexture.LOGICAL_HEIGHT);}}
        void updatePlane(){plane=new EvidencePanelPlane(new Vector3d(center.x,center.y,center.z),rotation,width,width*9/16);}
        void touch(){lastInteraction=System.nanoTime();}
    }
    private static float panelHeight(){return panelWidth*9/16;}
    private static String settings(){return "面板上限 "+MAX_PANELS+"，当前维度 "+anchors.size()+"，全部维度 "+saved.size()+"；尺寸 "+panelWidth+" × "+panelHeight()+" 格，贴图 "+(EvidencePanelTexture.WIDTH*resolutionScale)+" × "+(EvidencePanelTexture.HEIGHT*resolutionScale);}

    public static void initialize(){
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(EvidenceAnchorNetwork.Snapshot.ID,(packet,context)->context.client().execute(()->{
            long next=packet.data().getLongOr("revision",0);if(next<revision)return;revision=next;saved.clear();
            for(var element:packet.data().getListOrEmpty("anchors"))if(element instanceof net.minecraft.nbt.CompoundTag n&&saved.size()<MAX_PANELS)try{saved.add(EvidenceAnchorStore.Anchor.read(n));}catch(IllegalArgumentException ignored){}
            reconcile();
        }));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{saved.clear();revision=-1;clearAll();world=null;});
        interactionKey=KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.evidence_world_interact",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_UNKNOWN,"category.monvhua"));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->dispatcher.register(literal("monvhua-evidence-preview")
            .then(literal("place").executes(ctx->placeInFront()))
            .then(literal("place_board").executes(ctx->edit("place_board","",0,0,0,0,0,0,panelWidth)))
            .then(literal("place_at").then(argument("x",DoubleArgumentType.doubleArg()).then(argument("y",DoubleArgumentType.doubleArg()).then(argument("z",DoubleArgumentType.doubleArg()).then(argument("yaw",FloatArgumentType.floatArg(-360,360)).then(argument("pitch",FloatArgumentType.floatArg(-360,360)).then(argument("roll",FloatArgumentType.floatArg(-360,360)).executes(ctx->placeAt(
                DoubleArgumentType.getDouble(ctx,"x"),DoubleArgumentType.getDouble(ctx,"y"),DoubleArgumentType.getDouble(ctx,"z"),FloatArgumentType.getFloat(ctx,"yaw"),FloatArgumentType.getFloat(ctx,"pitch"),FloatArgumentType.getFloat(ctx,"roll"))))))))))
            .then(literal("rotate").then(argument("yaw",FloatArgumentType.floatArg(-360,360))
                .then(argument("pitch",FloatArgumentType.floatArg(-360,360))
                .then(argument("roll",FloatArgumentType.floatArg(-360,360)).executes(ctx->{
                    var a=active;if(a==null)return 0;
                    return edit("rotate",a.id.toString(),0,0,0,FloatArgumentType.getFloat(ctx,"yaw"),FloatArgumentType.getFloat(ctx,"pitch"),FloatArgumentType.getFloat(ctx,"roll"),a.width);
                })))))
            .then(literal("clear_all").executes(ctx->edit("clear","",0,0,0,0,0,0,0)))
            .then(literal("remove").executes(ctx->{removeActive();return 1;}))
            .then(literal("size").then(argument("width",FloatArgumentType.floatArg(.5f,8)).executes(ctx->{float value=FloatArgumentType.getFloat(ctx,"width");if(!Float.isFinite(value))return 0;panelWidth=value;return edit("size","",0,0,0,0,0,0,value);})))
            .then(literal("resolution").then(argument("scale",IntegerArgumentType.integer(1,4)).executes(ctx->{resolutionScale=IntegerArgumentType.getInteger(ctx,"scale");releaseGraphics();ctx.getSource().sendFeedback(Component.literal(settings()));return 1;})))
            .then(literal("status").executes(ctx->{ctx.getSource().sendFeedback(Component.literal(settings()));return 1;}))));
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            if(!client.options.keyUse.isDown())useHeld=false;
            if(client.level!=world){clearAll();world=client.level;reconcile();}
            if(client.player==null||client.screen!=null)return;
            if(anchors.isEmpty()&&!saved.isEmpty())reconcile();
            active=chooseActive(client);
            while(interactionKey.consumeClick())interactAimed();
            if(client.level==null)EvidenceSessionRouter.clear();
        });
        HudRenderCallback.EVENT.register((draw,tick)->{
            var client=Minecraft.getInstance();if(client.screen!=null||client.options.hideGui)return;var aimed=aimed();if(aimed==null)return;var hit=hit(aimed);
            String label=aimed!=active||aimed.panel==null?"激活此面板":aimed.panel.worldHoverLabel(hit.u()*EvidencePanelTexture.LOGICAL_WIDTH,hit.v()*EvidencePanelTexture.LOGICAL_HEIGHT);
            String hint=System.nanoTime()<feedbackUntil?feedback:client.player.isShiftKeyDown()?"潜行 + 右键：调整面板位置和旋转":label.isEmpty()?"已瞄准面板 · 请对准按钮、轮盘或卡片":"右键（"+client.options.keyUse.getTranslatedKeyMessage().getString()+"）："+label+" · 潜行右键编辑位置";
            int cx=draw.guiWidth()/2,y=draw.guiHeight()/2+18,half=client.font.width(hint)/2;draw.fill(cx-half-5,y-3,cx+half+5,y+12,0xC0101820);draw.drawCenteredString(client.font,hint,cx,y,label.isEmpty()?0xFFCBD5DF:0xFFFFD65A);
        });
        WorldRenderEvents.AFTER_ENTITIES.register(EvidenceWorldPreview::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client->clearAll());
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener(){public ResourceLocation getFabricId(){return ResourceLocation.fromNamespaceAndPath("monvhua","evidence_world_preview");}public void onResourceManagerReload(ResourceManager manager){reload=true;}});
    }
    /** Consume the whole press so holding use cannot confirm a publication or use an item behind the UI. */
    public static boolean usePanel(){
        var client=Minecraft.getInstance();
        if(client.player==null||client.screen!=null)return false;
        if(useHeld)return true;
        if(!interactAimed())return false;
        useHeld=true;return true;
    }
    private static boolean interactAimed(){
        var aimed=aimed();if(aimed==null)return false;
        if(Minecraft.getInstance().player.isShiftKeyDown()){
            var data=saved.stream().filter(a->a.id().equals(aimed.id)).findFirst().orElse(null);
            if(data!=null)Minecraft.getInstance().setScreen(new AnchorEditor(data));return true;
        }
        if(aimed!=active||aimed.panel==null){active=aimed;active.touch();active.ensurePanel();feedback="已激活面板";feedbackUntil=System.nanoTime()+900_000_000L;return true;}
        var hit=hit(active);if(hit==null)return false;
        active.touch();double x=hit.u()*EvidencePanelTexture.LOGICAL_WIDTH,y=hit.v()*EvidencePanelTexture.LOGICAL_HEIGHT;
        String label=active.panel.worldHoverLabel(x,y);boolean handled=active.panel.worldClick(x,y);
        feedback=handled?"已点击："+label:"此处没有可操作控件，请对准按钮、轮盘或卡片";feedbackUntil=System.nanoTime()+900_000_000L;return true;
    }
    private static int edit(String action,String id,double x,double y,double z,float yaw,float pitch,float roll,float width){
        if(!net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(EvidenceAnchorNetwork.Edit.ID))return 0;
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new EvidenceAnchorNetwork.Edit(action,id,x,y,z,yaw,pitch,roll,width));return 1;
    }
    private static final class AnchorEditor extends net.minecraft.client.gui.screens.Screen {
        private final EvidenceAnchorStore.Anchor data;
        private final net.minecraft.client.gui.components.EditBox[] fields=new net.minecraft.client.gui.components.EditBox[6];
        private String error="";
        AnchorEditor(EvidenceAnchorStore.Anchor data){super(Component.literal("世界面板位置与旋转"));this.data=data;}
        @Override public boolean isPauseScreen(){return false;}
        @Override protected void init(){
            double[] values={data.x(),data.y(),data.z(),data.yaw(),data.pitch(),data.roll()};
            for(int i=0;i<6;i++){fields[i]=new net.minecraft.client.gui.components.EditBox(font,width/2-50,height/2-84+i*23,135,18,Component.empty());fields[i].setMaxLength(32);fields[i].setValue(Double.toString(values[i]));addRenderableWidget(fields[i]);}
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("应用"),b->{try{
                double[] v=new double[6];for(int i=0;i<6;i++){v[i]=Double.parseDouble(fields[i].getValue());if(!Double.isFinite(v[i]))throw new NumberFormatException();}
                for(int i=3;i<6;i++)if(Math.abs(v[i])>360)throw new NumberFormatException();
                edit("transform",data.id().toString(),v[0],v[1],v[2],(float)v[3],(float)v[4],(float)v[5],data.width());onClose();
            }catch(NumberFormatException e){error="请填写有效坐标；角度范围 -360 至 360";}}).bounds(width/2-90,height/2+64,85,20).build());
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("取消"),b->onClose()).bounds(width/2+5,height/2+64,85,20).build());
        }
        @Override public void render(net.minecraft.client.gui.GuiGraphics c,int mx,int my,float delta){
            c.fill(width/2-115,height/2-112,width/2+115,height/2+112,0xEE202830);
            c.drawCenteredString(font,title,width/2,height/2-103,0xFFFFFFFF);
            String[] labels={"X","Y","Z","Yaw","Pitch","Roll"};for(int i=0;i<6;i++)c.drawString(font,labels[i],width/2-100,height/2-79+i*23,0xFFFFFFFF,false);
            c.drawCenteredString(font,error,width/2,height/2+92,0xFFFFB080);super.render(c,mx,my,delta);
        }
    }
    private static int placeInFront(){return edit("place","",0,0,0,0,0,0,panelWidth);}
    private static int placeAt(double x,double y,double z,float yaw,float pitch,float roll){return edit("place_at","",x,y,z,yaw,pitch,roll,panelWidth);}
    private static void reconcile(){
        var c=Minecraft.getInstance();if(c.level==null||c.player==null)return;
        var dim=c.level.dimension().location().toString();var keep=new HashSet<UUID>();
        for(var data:saved){if(!data.owner().equals(c.player.getUUID())||!data.dimension().equals(dim))continue;keep.add(data.id());
            var old=anchors.stream().filter(a->a.id.equals(data.id())).findFirst().orElse(null);
            var next=new Anchor(c.level,data);
            if(old!=null&&old.center.equals(next.center)&&old.rotation.equals(next.rotation)&&old.width==next.width&&old.board==next.board)continue;
            if(old!=null){next.panel=old.panel;next.created=old.created;next.lastInteraction=old.lastInteraction;anchors.remove(old);if(active==old)active=next;}
            anchors.add(next);
        }
        for(var a:List.copyOf(anchors))if(!keep.contains(a.id)){anchors.remove(a);if(a.panel!=null)a.panel.dispose();if(active==a)active=null;}
    }
    private static Anchor chooseActive(Minecraft c){if(c.player==null||anchors.isEmpty())return null;var eye=c.player.getEyePosition();Anchor recent=anchors.stream().filter(a->a.world==c.level&&eye.distanceToSqr(a.center)<=32*32).max(Comparator.comparingLong(a->a.lastInteraction)).orElse(null);if(recent!=null&&System.nanoTime()-recent.lastInteraction<3_000_000_000L)return recent;return anchors.stream().filter(a->a.world==c.level&&eye.distanceToSqr(a.center)<=32*32).min(Comparator.comparingDouble(a->eye.distanceToSqr(a.center))).orElse(null);}
    private static Anchor aimed(){return anchors.stream().filter(a->animation(a)>=1).filter(a->hit(a)!=null).min(Comparator.comparingDouble(a->hit(a).distance())).orElse(null);}
    private static EvidencePanelPlane.Hit hit(Anchor a){var c=Minecraft.getInstance();if(a==null||c.player==null||c.level!=a.world||!c.player.isAlive()||c.screen!=null)return null;var eye=c.player.getEyePosition();var dir=c.player.getViewVector(1);var h=a.plane.intersect(new Vector3d(eye.x,eye.y,eye.z),new Vector3d(dir.x,dir.y,dir.z),5);if(h==null)return null;var end=eye.add(dir.scale(h.distance()));var block=c.level.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,c.player));return block.getType()!=HitResult.Type.MISS&&eye.distanceToSqr(block.getLocation())+1e-6<eye.distanceToSqr(end)?null:h;}
    private static void render(WorldRenderContext context){
        var c=Minecraft.getInstance();if(anchors.isEmpty()||c.level==null||FramebufferOverride.getOverride()!=null||PortalFramebufferOverride.get()!=null)return;active=chooseActive(c);var camera=context.camera().getPosition();if(reload){releaseGraphics();reload=false;}
        if(allocator==null){allocator=new ByteBufferBuilder(4096);consumers=MultiBufferSource.immediate(allocator);}
        if(active!=null&&camera.distanceToSqr(active.center)<=32*32&&camera.subtract(active.center).dot(new Vec3(new Quaternionf(active.rotation).transform(new Vector3f(0,0,1)).x,new Quaternionf(active.rotation).transform(new Vector3f(0,0,1)).y,new Quaternionf(active.rotation).transform(new Vector3f(0,0,1)).z))>0){active.ensurePanel();if(texture==null)texture=new EvidencePanelTexture(resolutionScale);var h=hit(active);int mx=h==null?-1:(int)(h.u()*EvidencePanelTexture.LOGICAL_WIDTH),my=h==null?-1:(int)(h.v()*EvidencePanelTexture.LOGICAL_HEIGHT);texture.render(active.panel,mx,my,0);drawQuad(context,active,true,animation(active));}
        for(var a:anchors)if(a!=active&&a.world==c.level&&camera.distanceToSqr(a.center)<=32*32)drawQuad(context,a,false,animation(a));
    }
    private static float animation(Anchor a){return Math.min(1f,(System.nanoTime()-a.created)/600_000_000f);}
    private static void drawQuad(WorldRenderContext context,Anchor a,boolean content,float progress){var camera=context.camera().getPosition();var m=context.matrixStack();m.pushPose();try{m.translate(a.center.x-camera.x,a.center.y-camera.y,a.center.z-camera.z);m.mulPose(a.rotation);float horizontal=Math.min(1,progress/.35f),vertical=progress<.35f?0:Math.min(1,(progress-.35f)/.65f);float w=a.width*horizontal,h=Math.max(.008f,a.width*9/16*vertical);content=content&&progress>=1;var vc=consumers.getBuffer(RenderType.entityCutoutNoCull(content?EvidencePanelTexture.ID:BACKGROUND));vertex(vc,m.last(),-w/2,h/2,0,1,content);vertex(vc,m.last(),-w/2,-h/2,0,0,content);vertex(vc,m.last(),w/2,-h/2,1,0,content);vertex(vc,m.last(),w/2,h/2,1,1,content);consumers.endBatch();}finally{m.popPose();}}
    private static void vertex(VertexConsumer out,com.mojang.blaze3d.vertex.PoseStack.Pose matrix,float x,float y,float u,float v,boolean content){out.addVertex(matrix,x,y,0).setColor(content?255:18,content?255:24,content?255:30,255).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(matrix,0,0,1);}
    private static void remove(Anchor a){edit("remove",a.id.toString(),0,0,0,0,0,0,0);}
    private static void removeActive(){var target=aimed();if(target==null)target=active;if(target!=null)remove(target);}
    private static void clearAll(){useHeld=false;for(var a:anchors)if(a.panel!=null)a.panel.dispose();anchors.clear();active=null;releaseGraphics();}
    private static void releaseGraphics(){if(texture!=null){texture.close();texture=null;}if(allocator!=null){allocator.close();allocator=null;consumers=null;}}
}
