package com.kuilunfuzhe.monvhua.features.dissolve;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

public final class DissolveParticleTypes {
    public static final SimpleParticleType DISSOLVE_PIXEL = FabricParticleTypes.simple(false);

    private static boolean registered;

    private DissolveParticleTypes() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        Registry.register(
                BuiltInRegistries.PARTICLE_TYPE,
                ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "dissolve_pixel"),
                DISSOLVE_PIXEL
        );
    }
}
