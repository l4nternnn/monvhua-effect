package com.kuilunfuzhe.monvhua.features.forensics.blood;
import com.kuilunfuzhe.monvhua.features.forensics.network.BodyStainPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.kuilunfuzhe.monvhua.features.paint.PaintRenderLayers;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import java.util.*;
public final class BodyStainClient {
    private static final Map<String,BodyStainPackets.Sync> LEVELS=new HashMap<>();
    private static final Map<PlayerRenderState,UUID> PLAYERS=new WeakHashMap<>();
    public static void capture(PlayerRenderState state,UUID player){PLAYERS.put(state,player);}
    public static int level(String key,boolean torso){var p=LEVELS.get(key);return p==null?0:torso?p.torso():p.hands();}
    public static void initialize(){
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{LEVELS.clear();PLAYERS.clear();});
        ClientPlayNetworking.registerGlobalReceiver(BodyStainPackets.Sync.ID,(p,c)->c.client().execute(()->{if(p.hands()==0&&p.torso()==0)LEVELS.remove(p.key());else if(LEVELS.size()<4096||LEVELS.containsKey(p.key()))LEVELS.put(p.key(),p);}));
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type,renderer,helper,context)->{if(renderer instanceof PlayerRenderer player)helper.register(new Layer(player));});
    }
    private static final class Layer extends RenderLayer<PlayerRenderState,PlayerModel> {
        Layer(PlayerRenderer r){super(r);}
        public void render(PoseStack matrices,MultiBufferSource consumers,int light,PlayerRenderState state,float yaw,float pitch){
            if(state.isInvisible)return;
            var id=PLAYERS.get(state);if(id==null)return;String key="p/"+id;
            var model=getParentModel();
            draw(model.body,matrices,consumers,light,level(key,true),-4,4,1,11);
            draw(model.leftArm,matrices,consumers,light,level(key,false),-1,2,5,10);
            draw(model.rightArm,matrices,consumers,light,level(key,false),-2,1,5,10);
        }
    }
    /** Vanilla local front is negative Z. Applies the animated model part transform. */
    private static void draw(ModelPart part,PoseStack m,MultiBufferSource consumers,int light,int amount,int x0,int x1,int y0,int y1){
        if(amount<=0||!part.visible)return;m.pushPose();part.translateAndRotate(m);
        var vertices=consumers.getBuffer(PaintRenderLayers.paintOverlay());
        for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++){
            if(Math.floorMod(x*31+y*17,11)>Math.min(9,amount+2))continue;
            float z=-2.55f/16, a=x/16f,b=y/16f,c=(x+1)/16f,d=(y+1)/16f;
            vertex(vertices,m,a,b,z,light,amount);vertex(vertices,m,a,d,z,light,amount);vertex(vertices,m,c,d,z,light,amount);vertex(vertices,m,c,b,z,light,amount);
        }m.popPose();
    }
    private static void vertex(VertexConsumer v,PoseStack m,float x,float y,float z,int light,int amount){v.addVertex(m.last().pose(),x,y,z).setColor(110,8,16,Math.min(235,80+amount*12)).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0,0,-1);}
}
