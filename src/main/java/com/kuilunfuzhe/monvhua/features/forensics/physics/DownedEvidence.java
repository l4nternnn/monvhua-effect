package com.kuilunfuzhe.monvhua.features.forensics.physics;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Server-only downing context. Actual death keeps its own time/cause; rescue does not erase injuries. */
public final class DownedEvidence {
    private DownedEvidence() {}
    public static void begin(CompoundTag life,long tick) {
        var evidence=new CompoundTag();evidence.putString("session",UUID.randomUUID().toString());evidence.putLong("tick",tick);
        var hits=life.getListOrEmpty("hits");
        if(!hits.isEmpty()) {
            var hit=hits.getCompound(hits.size()-1).orElse(new CompoundTag());
            if(hit.getBooleanOr("potentially_lethal",false)&&hit.getLongOr("tick",-1)==tick)evidence.put("hit",hit.copy());
        }
        life.put(KomDyingCompat.EVIDENCE,evidence);
    }
    public static boolean synthetic(CompoundTag life,String damageType) {
        return damageType.equals("minecraft:generic_kill")&&life.contains(KomDyingCompat.EVIDENCE);
    }
    public static void rescued(CompoundTag life){life.remove(KomDyingCompat.EVIDENCE);}
}
