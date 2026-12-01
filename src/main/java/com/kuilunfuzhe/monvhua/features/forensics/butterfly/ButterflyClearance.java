package com.kuilunfuzhe.monvhua.features.forensics.butterfly;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Conservative small-box sweeps. Every touched chunk is checked before block/collision access. */
public final class ButterflyClearance {
    public static final double RADIUS=.10;
    private ButterflyClearance(){}
    public static boolean clear(Level world,Vec3 from,Vec3 to){
        return clear(world,from,to,()->{});
    }
    public static boolean clear(Level world,Vec3 from,Vec3 to,Runnable charge){
        if(!finite(from)||!finite(to)||from.distanceToSqr(to)>1024)return false;
        int steps=Math.max(1,(int)Math.ceil(from.distanceTo(to)/.20));
        Vec3 previous=from;
        for(int i=1;i<=steps;i++){
            charge.run();
            Vec3 next=from.lerp(to,(double)i/steps);
            AABB box=new AABB(previous,next).inflate(RADIUS);
            if(box.minY<world.getMinY()||box.maxY>=world.getMaxY())return false;
            for(int x=Mth.floor(box.minX-1)>>4;x<=Mth.floor(box.maxX+1)>>4;x++)
                for(int z=Mth.floor(box.minZ-1)>>4;z<=Mth.floor(box.maxZ+1)>>4;z++)
                    if(!world.hasChunkAt(new BlockPos(x<<4,Mth.floor(box.minY),z<<4)))return false;
            if(!world.getWorldBorder().isWithinBounds(box))return false;
            // Fences/walls can extend beyond their owning block; include neighbouring shapes too.
            for(BlockPos p:BlockPos.betweenClosed(Mth.floor(box.minX)-1,Mth.floor(box.minY)-1,Mth.floor(box.minZ)-1,
                    Mth.floor(box.maxX)+1,Mth.floor(box.maxY)+1,Mth.floor(box.maxZ)+1)){
                var state=world.getBlockState(p);
                if((!state.getFluidState().isEmpty()||state.is(net.minecraft.tags.BlockTags.FIRE)
                        ||state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK))&&new AABB(p).intersects(box))return false;
                for(var obstacle:state.getCollisionShape(world,p).toAabbs())
                    if(obstacle.move(p).intersects(box))return false;
            }
            previous=next;
        }
        return true;
    }
    public static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
}
