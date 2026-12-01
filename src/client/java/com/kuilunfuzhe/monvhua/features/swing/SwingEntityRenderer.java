package com.kuilunfuzhe.monvhua.features.swing;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.phys.Vec3;

public class SwingEntityRenderer extends EntityRenderer<SwingEntity, SwingEntityRenderer.State> {
    public SwingEntityRenderer(EntityRendererProvider.Context context) { super(context); shadowRadius = .5f; }
    @Override public State createRenderState() { return new State(); }
    @Override public boolean shouldRender(SwingEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.structureBounds().inflate(.5));
    }
    @Override public void extractRenderState(SwingEntity e, State s, float tickDelta) {
        super.extractRenderState(e, s, tickDelta);
        s.angle=e.angle(tickDelta); s.z=e.zAxis(); s.structure=e.structure(); s.pivot=e.position();
        s.world = e.level();
    }
    @Override public void render(State s, PoseStack m, MultiBufferSource v, int light) {
        SwingStructureRenderer.render(s, m, v, light);
        super.render(s,m,v,light);
    }
    public static final class State extends EntityRenderState {
        float angle;
        boolean z;
        Vec3 pivot = Vec3.ZERO;
        net.minecraft.world.level.Level world;
        SwingStructure structure = new SwingStructure(java.util.List.of());
    }
}
