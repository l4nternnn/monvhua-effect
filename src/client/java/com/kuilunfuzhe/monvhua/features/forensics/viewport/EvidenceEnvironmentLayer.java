package com.kuilunfuzhe.monvhua.features.forensics.viewport;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;

/** Future read-only block snapshot, in the same scene coordinates as the recorded corpse root. */
public interface EvidenceEnvironmentLayer {
    long revision();
    AABB bounds();
    default boolean occludes(net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to) { return false; }
    void render(PoseStack matrices, MultiBufferSource.BufferSource consumers);
}
