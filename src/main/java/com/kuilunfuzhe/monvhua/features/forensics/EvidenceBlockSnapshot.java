package com.kuilunfuzhe.monvhua.features.forensics;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** A radius-three sphere sampled by block centers. Whole blocks remain whole at the boundary. */
public final class EvidenceBlockSnapshot {
    public static final double RADIUS = 3;
    private EvidenceBlockSnapshot() {}
    public static List<BlockPos> positions(Vec3 center) {
        List<BlockPos> result=new ArrayList<>();
        BlockPos min=BlockPos.containing(center.subtract(RADIUS,RADIUS,RADIUS));
        BlockPos max=BlockPos.containing(center.add(RADIUS,RADIUS,RADIUS));
        for(BlockPos pos:BlockPos.betweenClosed(min,max))
            if(Vec3.atCenterOf(pos).distanceToSqr(center)<=RADIUS*RADIUS+1e-9)result.add(pos.immutable());
        return List.copyOf(result);
    }
    public static CompoundTag capture(ServerLevel world,Vec3 origin) {
        CompoundTag result=new CompoundTag();ListTag blocks=new ListTag();int missing=0;
        for(BlockPos pos:positions(origin)) {
            if(!world.hasChunkAt(pos)){missing++;continue;}
            BlockState state=world.getBlockState(pos);
            if(state.isAir())continue;
            CompoundTag entry=new CompoundTag();
            entry.putDouble("x",pos.getX()-origin.x);entry.putDouble("y",pos.getY()-origin.y);entry.putDouble("z",pos.getZ()-origin.z);
            BlockState.CODEC.encodeStart(NbtOps.INSTANCE,state).result().ifPresent(n->entry.put("state",n));
            if(entry.contains("state"))blocks.add(entry);
        }
        result.putDouble("radius",RADIUS);result.putLong("revision",world.getGameTime());
        result.putInt("missing_chunks",missing);result.put("blocks",blocks);
        return result;
    }
}
