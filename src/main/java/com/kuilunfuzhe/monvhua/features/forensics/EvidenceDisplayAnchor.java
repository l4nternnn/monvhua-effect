package com.kuilunfuzhe.monvhua.features.forensics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** Future world mounted summary UI context; no block/entity implementation yet. */
public interface EvidenceDisplayAnchor {
    UUID anchorId();
    ResourceLocation type();
    ServerLevel world();
    BlockPos blockPos();
    float yaw();
    float pitch();
    float roll();
    float scale();
}
