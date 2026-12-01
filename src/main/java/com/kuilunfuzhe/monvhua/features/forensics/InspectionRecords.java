package com.kuilunfuzhe.monvhua.features.forensics;

import net.minecraft.nbt.*;
import java.util.*;

public final class InspectionRecords {
    private InspectionRecords() {}
    /** Filter and cap on the server; equal-damage hits retain chronological order. */
    public static List<CompoundTag> strongest(ListTag hits, String part, int limit) {
        List<CompoundTag> matching = new ArrayList<>();
        for (Tag element : hits) if (element instanceof CompoundTag hit
                && hit.getStringOr("part", "unknown").equals(part)
                && Float.isFinite(hit.getFloatOr("amount", 0)) && hit.getFloatOr("amount", 0) > 0) matching.add(hit);
        matching.sort(Comparator.comparingDouble((CompoundTag h) -> h.getFloatOr("amount", 0)).reversed());
        return matching.stream().limit(Math.max(0, limit)).map(CompoundTag::copy).toList();
    }
}
