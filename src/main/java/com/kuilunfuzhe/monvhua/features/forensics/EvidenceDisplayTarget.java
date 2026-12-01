package com.kuilunfuzhe.monvhua.features.forensics;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/** Server validated target contract for future crosshair activation. */
public interface EvidenceDisplayTarget {
    UUID anchorId();
    AABB interactionBounds();
    boolean acceptsCrosshair(ServerPlayer player);
    EvidenceOpenResult open(ServerPlayer player);

    record EvidenceOpenResult(boolean accepted, String reason) {
        public static EvidenceOpenResult openAccepted() { return new EvidenceOpenResult(true, ""); }
        public static EvidenceOpenResult rejected(String reason) { return new EvidenceOpenResult(false, reason == null ? "无法打开线索总结" : reason); }
    }
}
