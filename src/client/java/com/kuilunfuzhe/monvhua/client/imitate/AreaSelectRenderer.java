package com.kuilunfuzhe.monvhua.client.imitate;

import com.kuilunfuzhe.monvhua.features.witchcraft.WitchStage;
import com.kuilunfuzhe.monvhua.item.config.ImitateConfig;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class AreaSelectRenderer {

    public static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.level == null) {
            return;
        }

        Vec3 centerPoint = null;

        if (AreaSelectClientManager.isMarked()) {
            centerPoint = AreaSelectClientManager.getMarkedCenter();
        } else if (AreaImitateClientManager.hasAreaImitate()) {
            centerPoint = AreaImitateClientManager.getAreaCenter();
        }

        if (centerPoint == null) {
            return;
        }

        for (int i = 0; i < 10; i++) {
            double beamY = centerPoint.y + i * 0.3;
            client.particleEngine.createParticle(ParticleTypes.END_ROD,
                centerPoint.x, beamY, centerPoint.z, 0, 0, 0);
        }
    }
}