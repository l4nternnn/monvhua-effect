package com.kuilunfuzhe.monvhua.features.forensics.butterfly;

import com.kuilunfuzhe.monvhua.features.forensics.blood.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import java.util.*;

/** Visual butterfly residue is not an attack, a victim identity, or a new breeding source. */
public final class ButterflyResidue {
    public static final String EVENT_PREFIX="butterfly-expiry/";
    public static final double SEARCH_RADIUS=4;
    private ButterflyResidue() {}
    public static boolean isBirthSource(BloodTraceStore.Entry entry){return !entry.event().startsWith(EVENT_PREFIX);}
    private record Candidate(BlockPos block,Direction face,Vec3 point,double distance) {}

    /** First visible face among the closest 32 loaded, paintable full-block faces within four blocks. */
    public static BlockHitResult nearest(ServerLevel world,Vec3 from){
        if(!ButterflyClearance.finite(from)||!world.hasChunkAt(BlockPos.containing(from)))return null;
        var candidates=new ArrayList<Candidate>();var center=BlockPos.containing(from);
        for(var mutable:BlockPos.betweenClosed(center.offset(-4,-4,-4),center.offset(4,4,4))){
            BlockPos block=mutable.immutable();
            if(block.getY()<world.getMinY()||block.getY()>world.getMaxY()
                    ||!world.getWorldBorder().isWithinBounds(block)||!loadedSegment(world,Vec3.atCenterOf(block),Vec3.atCenterOf(block))
                    ||!BloodSurfaceProjection.supported(world,block))continue;
            for(var face:Direction.values()){
                Vec3 point=nearestPoint(from,block,face);
                double distance=from.distanceToSqr(point);
                if(distance<=SEARCH_RADIUS*SEARCH_RADIUS&&from.subtract(point).dot(Vec3.atLowerCornerOf(face.getUnitVec3i()))>0)
                    candidates.add(new Candidate(block,face,point,distance));
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::distance));
        // Candidate distances are exact distances to full block faces, not a six-ray approximation.
        for(int i=0;i<Math.min(32,candidates.size());i++){
            var c=candidates.get(i);Vec3 end=c.point.subtract(Vec3.atLowerCornerOf(c.face.getUnitVec3i()).scale(.01));
            if(!loadedSegment(world,from,end))continue;
            var hit=world.clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.ANY,CollisionContext.empty()));
            if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(c.block)&&hit.getDirection()==c.face)return hit;
        }
        return null;
    }
    private static boolean loadedSegment(ServerLevel world,Vec3 from,Vec3 to){
        int steps=Math.max(1,(int)Math.ceil(from.distanceTo(to)/.2));
        for(int i=0;i<=steps;i++){
            var p=BlockPos.containing(from.lerp(to,(double)i/steps));
            // Raycast shape providers may consult a neighbouring block.
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(!world.hasChunkAt(p.offset(dx,0,dz)))return false;
        }
        return true;
    }
    public static Vec3 nearestPoint(Vec3 from,BlockPos block,Direction face){
        double x=Mth.clamp(from.x,block.getX()+.001,block.getX()+.999);
        double y=Mth.clamp(from.y,block.getY()+.001,block.getY()+.999);
        double z=Mth.clamp(from.z,block.getZ()+.001,block.getZ()+.999);
        return switch(face){
            case UP->new Vec3(x,block.getY()+1,z);
            case DOWN->new Vec3(x,block.getY(),z);
            case NORTH->new Vec3(x,y,block.getZ());
            case SOUTH->new Vec3(x,y,block.getZ()+1);
            case WEST->new Vec3(block.getX(),y,z);
            case EAST->new Vec3(block.getX()+1,y,z);
        };
    }
    public static boolean deposit(ServerLevel world,Vec3 from,long seed){
        if(!BloodRules.generating())return false;
        var hit=nearest(world,from);if(hit==null)return false;
        var patch=BloodSurfaceProjection.impact(hit,.075f,seed);
        // Persist a distinct event marker; never claim an original wound's blood source.
        return BloodTraceService.submit(world,new BloodTraceStore.Entry(patch,"",EVENT_PREFIX+UUID.randomUUID(),
                world.getBlockState(patch.pos()).toString(),false));
    }
}
