package com.kuilunfuzhe.monvhua.features.dissolve.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public final class DissolvePixelParticle extends TextureSheetParticle {
    private float initialAlpha = 1.0F;
    private float initialScale;

    private DissolvePixelParticle(ClientLevel world, double x, double y, double z,
                                  double velocityX, double velocityY, double velocityZ,
                                  SpriteSet spriteProvider) {
        super(world, x, y, z, velocityX, velocityY, velocityZ);
        setParticleSpeed(velocityX, velocityY, velocityZ);
        pickSprite(spriteProvider);
        this.hasPhysics = false;
        this.friction = 0.94F;
        this.gravity = 0.0F;
        this.lifetime = 22;
        this.quadSize = 0.035F;
        this.initialScale = this.quadSize;
    }

    public void configure(int argb, float scale, int lifetimeTicks) {
        int alphaByte = (argb >>> 24) & 0xFF;
        int redByte = (argb >>> 16) & 0xFF;
        int greenByte = (argb >>> 8) & 0xFF;
        int blueByte = argb & 0xFF;
        this.initialAlpha = alphaByte <= 0 ? 1.0F : alphaByte / 255.0F;
        this.alpha = this.initialAlpha;
        setColor(redByte / 255.0F, greenByte / 255.0F, blueByte / 255.0F);
        this.quadSize = Math.max(0.001F, scale);
        this.initialScale = this.quadSize;
        this.lifetime = Math.max(1, lifetimeTicks);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed && this.lifetime > 0) {
            float life = Math.min(1.0F, this.age / (float) this.lifetime);
            this.alpha = this.initialAlpha * (1.0F - life);
            this.quadSize = this.initialScale * (1.0F - life * 0.35F);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Factory implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet spriteProvider;

        public Factory(SpriteSet spriteProvider) {
            this.spriteProvider = spriteProvider;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel world,
                                       double x, double y, double z,
                                       double velocityX, double velocityY, double velocityZ) {
            return new DissolvePixelParticle(world, x, y, z, velocityX, velocityY, velocityZ, spriteProvider);
        }
    }
}
