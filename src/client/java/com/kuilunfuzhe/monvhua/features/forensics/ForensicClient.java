package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.features.forensics.network.ForensicPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.EntityHitResult;
import com.kuilunfuzhe.monvhua.features.forensics.network.ForensicSharePackets;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public final class ForensicClient {
    private static int sequence;
    private static int openRequest = -1;
    private static int openTarget = -1;
    private static net.minecraft.world.phys.Vec3 inspectionEye;
    public static void initialize() {
        ClueChat.initialize();
        EvidenceWorldPreview.initialize();
        com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTraceClient.initialize();
        KeyMapping inspect = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.forensic_inspect", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.monvhua"));
        KeyMapping mode = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.forensic_mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.monvhua"));
        KeyMapping summary = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.forensic_summary", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.monvhua"));
        // Same gesture as carrying a living entity: sneak + empty hands + use entity.
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide && hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown()
                    && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()
                    && requestOpen(entity)) return InteractionResult.SUCCESS;
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (summary.consumeClick()) {
                if (client.player != null && client.screen == null && ClientPlayNetworking.canSend(ForensicPackets.SummaryRequest.ID))
                    client.setScreen(new EvidenceSummaryScreen());
            }
            while (mode.consumeClick()) if (client.player != null && client.screen == null && ClientPlayNetworking.canSend(ForensicPackets.Request.ID))
                ClientPlayNetworking.send(new ForensicPackets.Request(-1, "", true, ++sequence));
            while (inspect.consumeClick()) {
                if (client.player != null && client.screen == null && ClientPlayNetworking.canSend(ForensicPackets.Request.ID)) {
                    if (client.player.isShiftKeyDown()) {
                        ClientPlayNetworking.send(new ForensicPackets.Request(-1, "__stains", false, ++sequence)); continue;
                    }
                    if (client.hitResult instanceof EntityHitResult target && target.getEntity() instanceof net.minecraft.world.entity.player.Player) {
                        ClientPlayNetworking.send(new ForensicPackets.Request(target.getEntity().getId(), "__stains", false, ++sequence)); continue;
                    }
                }
                if (client.hitResult instanceof EntityHitResult hit && requestOpen(hit.getEntity())) continue;
                if(client.player!=null&&client.screen==null&&ClientPlayNetworking.canSend(ForensicPackets.Request.ID)){
                    openTarget=-1;openRequest=++sequence;ClientPlayNetworking.send(aimedRequest(-1,"__open",openRequest));
                }
                if (client.player != null && client.screen == null && ClientPlayNetworking.canSend(com.kuilunfuzhe.monvhua.features.forensics.network.BloodTracePackets.Inspect.ID))
                    ClientPlayNetworking.send(new com.kuilunfuzhe.monvhua.features.forensics.network.BloodTracePackets.Inspect());
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ForensicSharePackets.Notice.ID, (packet, context) -> context.client().execute(() -> {
            if(context.client().player!=null)context.client().player.displayClientMessage(Component.literal("已收录他人出示的记录"),false);
            EvidenceSessionRouter.shared(packet.corpse(),packet.part(),packet.evidenceId());
        }));
        ClientPlayNetworking.registerGlobalReceiver(ForensicPackets.SummaryResult.ID, (packet, context) -> context.client().execute(() -> EvidenceSessionRouter.receive(packet)));
        ClientPlayNetworking.registerGlobalReceiver(ForensicPackets.Result.ID, (packet, context) -> context.client().execute(() -> {
            var client = context.client();
            if (packet.part().equals("__stains")) {
                if (client.player != null) for (String line : packet.lines()) client.player.displayClientMessage(Component.literal(line), false);
                return;
            }
            if (packet.part().equals("__open")) {
                if(packet.requestId()==openRequest&&packet.target()==openTarget&&client.screen==null){
                    if(packet.lines().equals(List.of("release")))client.setScreen(new InspectionScreen(openTarget,"",true,false,false));
                    else if(packet.lines().size()==4&&packet.lines().getFirst().equals("ready"))
                        client.setScreen(new InspectionScreen(Integer.parseInt(packet.lines().get(3)),packet.lines().get(1),false,packet.lines().get(2).equals("blocked"),packet.lines().get(2).equals("pickup")));
                    else if(client.player!=null&&!packet.lines().isEmpty())client.player.displayClientMessage(Component.literal(packet.lines().getFirst()),true);
                }
                return;
            }
            if (client.screen instanceof InspectionScreen screen && screen.target == packet.target()
                    && screen.pending == packet.requestId() && screen.part.equals(packet.part())) {
                screen.lines = packet.lines().isEmpty() ? List.of("无法检查：请靠近尸体并保持视线无遮挡") : packet.lines();
                screen.waiting=false;
                if(client.player!=null)client.player.displayClientMessage(Component.literal("探查结果："+String.join("；",screen.lines)),false);
                screen.onClose();
            }
        }));
    }
    private static boolean requestOpen(Entity target) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.screen != null || !ClientPlayNetworking.canSend(ForensicPackets.Request.ID)) return false;
        boolean body = target instanceof ItemDisplay display && Forensics.hasBinding(display.getItemStack());
        if (target instanceof Interaction) {
            // Links themselves are server-only. This is only a client hint; __open is validated server-side.
            body = !client.level.getEntitiesOfClass(ItemDisplay.class, target.getBoundingBox().inflate(.6, 1.6, .6),
                    display -> Forensics.hasBinding(display.getItemStack())).isEmpty();
        }
        if (!body) return false;
        openTarget = target.getId(); openRequest = ++sequence;
        ClientPlayNetworking.send(aimedRequest(openTarget,"__open",openRequest));
        return true;
    }
    private static ForensicPackets.Request aimedRequest(int target,String part,int request){
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if(part.equals("__open"))inspectionEye=eye;
        else if(inspectionEye!=null)eye=inspectionEye;
        return new ForensicPackets.Request(target,part,false,request,eye.x,eye.y,eye.z);
    }
    private static final class InspectionScreen extends Screen {
        final int target;final String part;final boolean releaseOnly,blocked,detached;
        int pending;boolean waiting;List<String> lines=List.of();
        InspectionScreen(int target,String part,boolean releaseOnly,boolean blocked,boolean detached){super(Component.literal("遗体检查"));this.target=target;this.part=part;this.releaseOnly=releaseOnly;this.blocked=blocked;this.detached=detached;}
        private int radius(){return Math.max(32,Math.min(52,height/5));}
        private int cx(){return width/2;}
        private int cy(){return height/2;}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void renderBackground(GuiGraphics c,int x,int y,float delta){}
        private int sector(double x,double y){return InspectionWheelGeometry.sector(x-cx(),y-cy(),radius(),part.equals("torso"),releaseOnly);}
        @Override public boolean mouseClicked(double x,double y,int button){
            if(button==1){onClose();return true;}
            if(button!=0)return super.mouseClicked(x,y,button);
            int slot=sector(x,y);if(slot<0)return true;
            if(releaseOnly){
                if(ClientPlayNetworking.canSend(ForensicPackets.CarryRequest.ID))ClientPlayNetworking.send(new ForensicPackets.CarryRequest(-1,true));onClose();return true;
            }
            if(slot!=0){
                if(!detached&&((slot==1&&blocked)||part.equals("head")))return true;
                if(ClientPlayNetworking.canSend(ForensicPackets.CarryRequest.ID))ClientPlayNetworking.send(new ForensicPackets.CarryRequest(target,false,detached?"pickup":slot==2?"carry":"drag",part));
                onClose();return true;
            }
            if(!waiting){waiting=true;pending=++sequence;ClientPlayNetworking.send(aimedRequest(target,part,pending));}
            return true;
        }
        @Override public void render(GuiGraphics c,int mx,int my,float delta){
            int r=radius(),hover=sector(mx,my);
            for(int y=-r;y<=r;y++){
                int start=-r,previous=-1;
                for(int x=-r;x<=r+1;x++){
                    int slot=x>r?-1:sector(cx()+x,cy()+y);
                    if(slot!=previous){
                        if(previous>=0)c.fill(cx()+start,cy()+y,cx()+x,cy()+y+1,
                            previous==0?(hover==previous?0xDD786348:0xCC293743):(hover==previous?0xCC4D5056:0xBB30343C));
                        start=x;previous=slot;
                    }
                }
            }
            if(releaseOnly)c.drawCenteredString(font,Component.literal("放下"),cx(),cy()+r/2,0xFFFFD49B);
            else {
                c.drawCenteredString(font,Component.literal(waiting?"检查中…":"检查"+label(part)),cx(),cy()+r/2,0xFFF1E7D6);
                if(part.equals("torso")){
                    c.drawCenteredString(font,Component.literal("拖拽"),cx()-r/3,cy()-r*2/3,0xFF939BA6);
                    c.drawCenteredString(font,Component.literal("抱起"),cx()+r/3,cy()-r*2/3,0xFF939BA6);
                }else c.drawCenteredString(font,Component.literal(detached?"拾起":"拖拽"),cx(),cy()-r*3/4,0xFF939BA6);
                if(hover>0)c.drawCenteredString(font,Component.literal(detached?"空手拿在身前，保留物理效果":hover==1&&blocked?"当前持有状态禁止拖拽":part.equals("head")?"请瞄准四肢拖拽":hover==2?"承托躯干，四肢自然摆动":"拖动所选肢体；躯干自动选择最近四肢"),cx(),cy()+r+7,0xFFBDC6CF);
            }
            // No full-screen background, blur, title or footer buttons.
        }
        private String label(String value){return switch(value){case "head"->"头部";case "torso"->"躯干";case "left_arm"->"左臂";case "right_arm"->"右臂";case "left_leg"->"左腿";case "right_leg"->"右腿";default->"部位";};}
    }
}
