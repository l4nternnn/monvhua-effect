package com.kuilunfuzhe.monvhua.features.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public record PortalLinkData(BlockPos targetPos, Direction targetFacing, Vec3 targetCenter) {
    public PortalLinkData(BlockPos targetPos, Direction targetFacing) {
        this(targetPos, targetFacing, Vec3.atCenterOf(targetPos));
    }
}
