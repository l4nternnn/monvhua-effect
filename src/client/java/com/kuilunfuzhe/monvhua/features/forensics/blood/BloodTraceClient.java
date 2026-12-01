package com.kuilunfuzhe.monvhua.features.forensics.blood;

import com.kuilunfuzhe.monvhua.features.paint.PaintSurface;
import com.kuilunfuzhe.monvhua.features.paint.PaintRenderLayers;
import com.kuilunfuzhe.monvhua.features.forensics.network.BloodTracePackets;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.*;

public final class BloodTraceClient {
    private record Mesh(BloodPatch patch, List<float[]> spans) {}
    private static final Map<String, Mesh> CACHE = new LinkedHashMap<>();
    private static long generation = -1;
    private static String dimension = "";
    private BloodTraceClient() {}
    public static void initialize() {
        BodyStainClient.initialize();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null) { CACHE.clear(); dimension = ""; }
            else if (!dimension.isEmpty() && !dimension.equals(client.level.dimension().location().toString())) { CACHE.clear(); dimension = ""; }
        });
        ClientPlayNetworking.registerGlobalReceiver(BloodTracePackets.Sync.ID, (packet, context) -> context.client().execute(() -> {
            var client = context.client();
            if (client.level == null || !packet.dimension().equals(client.level.dimension().location().toString()) || packet.generation() < generation) return;
            if (packet.generation() > generation) {
                if (!packet.clear()) return;
                CACHE.clear(); generation = packet.generation(); dimension = packet.dimension();
            } else if (packet.clear()) CACHE.clear();
            for (String id : packet.removals()) CACHE.remove(id);
            for (var patch : packet.patches()) {
                var old = CACHE.get(patch.id());
                if (old != null && old.patch.equals(patch)) continue;
                if (old == null && CACHE.size() >= 65536) continue;
                CACHE.put(patch.id(), mesh(patch));
            }
        }));
        WorldRenderEvents.AFTER_ENTITIES.register(BloodTraceClient::render);
    }
    private static void reset() { CACHE.clear(); generation = -1; dimension = ""; }
    private static Mesh mesh(BloodPatch p) {
        List<float[]> spans = new ArrayList<>();
        for (int y=0;y<64;y++) {
            int start=-1, previousAlpha=0;
            for(int x=0;x<=64;x++) {
                double u=(x+.5)/64,v=(y+.5)/64;
                int alpha=x<64&&p.covers(u,v)?p.density(u,v):0;
                if(alpha!=previousAlpha){
                    if(start>=0)spans.add(new float[]{start/64f,y/64f,x/64f,(y+1)/64f,previousAlpha});
                    start=alpha>0?x:-1;previousAlpha=alpha;
                }
            }
        }
        return new Mesh(p, List.copyOf(spans));
    }
    private static void render(WorldRenderContext context) {
        var client = Minecraft.getInstance();
        if (client.level == null || !dimension.equals(client.level.dimension().location().toString()) || context.consumers() == null || context.matrixStack() == null) return;
        Vec3 camera = context.camera().getPosition();
        Matrix4f matrix = context.matrixStack().last().pose();
        VertexConsumer vertices = context.consumers().getBuffer(PaintRenderLayers.paintOverlay());
        List<Mesh> visible = CACHE.values().stream().filter(m -> client.level.hasChunkAt(m.patch.pos()) && m.patch.pos().distToCenterSqr(camera) <= 80 * 80
                && (context.frustum() == null || context.frustum().isVisible(new AABB(m.patch.pos()).inflate(.01))))
                .sorted(Comparator.comparingDouble(m -> m.patch.pos().distToCenterSqr(camera))).toList();
        int budget = 120000;
        for (Mesh mesh : visible) {
            var p = mesh.patch;
            Vec3 origin = PaintSurface.point(p.pos(), p.face(), 0, 0, 1, .006).subtract(camera);
            Vec3 right = p.right(), down = p.down(), normal = PaintSurface.normal(p.face());
            int light = LevelRenderer.getLightColor(client.level, p.pos().relative(p.face()));
            for (float[] s : mesh.spans) {
                if ((budget -= 4) < 0) return;
                vertex(vertices, matrix, origin.add(right.scale(s[0])).add(down.scale(s[1])), normal, light, p, (int)s[4]);
                vertex(vertices, matrix, origin.add(right.scale(s[2])).add(down.scale(s[1])), normal, light, p, (int)s[4]);
                vertex(vertices, matrix, origin.add(right.scale(s[2])).add(down.scale(s[3])), normal, light, p, (int)s[4]);
                vertex(vertices, matrix, origin.add(right.scale(s[0])).add(down.scale(s[3])), normal, light, p, (int)s[4]);
            }
        }
    }
    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 point, Vec3 normal, int light, BloodPatch p, int alpha) {
        int red = 95 + (int) (p.seed() & 15);
        out.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z).setColor(red, 5, 12, alpha)
                .setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal((float) normal.x, (float) normal.y, (float) normal.z);
    }
}
