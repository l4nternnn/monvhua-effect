package com.kuilunfuzhe.monvhua.features.dissolve.client;

import com.kuilunfuzhe.monvhua.features.dissolve.DissolveParticleTypes;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveProfile;
import com.kuilunfuzhe.monvhua.features.dissolve.client.particle.DissolvePixelParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class DissolvePixelParticleEmitter {
    private DissolvePixelParticleEmitter() {
    }

    static void tick(Minecraft client, Player player, DissolveClientController.ClientDissolveState state) {
        DissolveProfile profile = state.profile();
        if (!profile.pixelParticleEnabled()
                || profile.maxPixelParticlesPerTick() <= 0
                || client.level == null) {
            return;
        }

        double yaw = Math.toRadians(player.yBodyRot);
        Vec3 left = new Vec3(-Math.cos(yaw), 0.0D, -Math.sin(yaw));

        for (int i = 0; i < profile.maxPixelParticlesPerTick(); i++) {
            DissolveTextureController.DissolvePixelEvent event = state.textureController().pollPixelEvent();
            if (event == null) {
                return;
            }

            Vec3 pos = DissolvePixelPositionMapper.toWorldPos(player, event.point());
            double randomSpeed = profile.pixelParticleRandomSpeed();
            Vec3 random = new Vec3(
                    client.level.random.nextDouble() - 0.5D,
                    client.level.random.nextDouble() - 0.5D,
                    client.level.random.nextDouble() - 0.5D
            ).scale(randomSpeed);
            Vec3 velocity = left.scale(profile.pixelParticleLeftSpeed())
                    .add(0.0D, profile.pixelParticleUpSpeed(), 0.0D)
                    .add(random);

            Particle particle = client.particleEngine.createParticle(
                    DissolveParticleTypes.DISSOLVE_PIXEL,
                    pos.x,
                    pos.y,
                    pos.z,
                    velocity.x,
                    velocity.y,
                    velocity.z
            );
            if (particle instanceof DissolvePixelParticle pixelParticle) {
                int color = profile.pixelParticleUseSkinColor() ? event.argb() : profile.pixelParticleFixedColor();
                pixelParticle.configure(color, profile.pixelParticleScale(), profile.pixelParticleLifetimeTicks());
            }
        }
    }
}
