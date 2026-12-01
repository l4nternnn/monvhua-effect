package com.kuilunfuzhe.monvhua.features.forensics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;

/** Server geometry uses the same neutral mesh boxes and rigid transforms as rendering. */
public final class CorpsePoseGeometry {
    private CorpsePoseGeometry() {}
    public record Surface(String name,String part,AABB box,Matrix4f matrix) {}
    public record Hit(String part,String surface,Vec3 position) {}
    public record WoundHit(Vec3 position, CompoundTag wound) {}
    /** UVs are computed after undoing the actual posed surface transform, never in standing-player space. */
    public static WoundHit woundHit(List<Surface> surfaces, Vec3 anchor, Vec3 from, Vec3 to) {
        WoundHit best = null; double distance = Double.POSITIVE_INFINITY;
        for (Surface s : surfaces) {
            float determinant = s.matrix().determinant();
            if (!Float.isFinite(determinant) || Math.abs(determinant) < 1e-8) continue;
            Matrix4f inverse = new Matrix4f(s.matrix()).invert();
            Vec3 a = transform(inverse, from.subtract(anchor)), b = transform(inverse, to.subtract(anchor));
            if (s.box().contains(a)) continue; // An eye inside a model is not a reliable external surface strike.
            var local = s.box().clip(a, b);
            if (local.isEmpty()) continue;
            Vec3 world = transform(s.matrix(), local.get()).add(anchor);
            double d = world.distanceToSqr(from);
            if (Double.isFinite(d) && d < distance) {
                distance = d;
                best = new WoundHit(world, WoundGeometry.describe(new WoundGeometry.Surface(s.name(), s.part(), s.box()), local.get()));
            }
        }
        return best;
    }
    public static List<Surface> surfaces(ItemDisplay display,CompoundTag data) {
        Matrix4f root=CorpseGeometrySync.placement(display,data);
        return WoundGeometry.surfaces(data).stream().map(s->new Surface(s.name(),s.part(),
                new AABB(s.box().minX/16,s.box().minY/16,s.box().minZ/16,s.box().maxX/16,s.box().maxY/16,s.box().maxZ/16),
                new Matrix4f(root).mul(CorpseSurfacePose.transform(s,data)))).toList();
    }
    public static List<Vec3> corners(Surface s) {
        List<Vec3> points=new ArrayList<>();AABB b=s.box();
        for(int i=0;i<8;i++) {
            Vector3f p=s.matrix().transformPosition(new Vector3f((float)((i&1)==0?b.minX:b.maxX),
                    (float)((i&2)==0?b.minY:b.maxY),(float)((i&4)==0?b.minZ:b.maxZ)));
            points.add(new Vec3(p.x,p.y,p.z));
        }
        return points;
    }
    public static AABB bounds(Surface s) {
        AABB b=null;for(Vec3 p:corners(s)){AABB point=new AABB(p,p);b=b==null?point:b.minmax(point);}return b;
    }
    /** AABB broad phase followed by oriented surface/terrain SAT; contact tolerance stays 0.03 blocks. */
    public static boolean clear(ServerLevel world,ItemDisplay display,CompoundTag data,Vec3 anchor) {
        for(var s:surfaces(display,data)) {
            AABB b=bounds(s).move(anchor);
            var points=corners(s).stream().map(p->p.add(anchor)).toList();
            for(int x=Mth.floor(b.minX)>>4;x<=Mth.floor(b.maxX)>>4;x++)
                for(int z=Mth.floor(b.minZ)>>4;z<=Mth.floor(b.maxZ)>>4;z++)
                    if(!world.hasChunkAt(new BlockPos(x<<4,Mth.floor(anchor.y),z<<4)))return false;
            for(var shape:world.getBlockCollisions(display,b))for(var obstacle:shape.toAabbs())
                if(OrientedBoxCollision.overlaps(points,obstacle,.03))return false;
        }
        return true;
    }
    public static boolean supported(ServerLevel world,ItemDisplay display,CompoundTag data,Vec3 anchor) {
        for(var s:surfaces(display,data)) for(Vec3 p:corners(s)) {
            p=p.add(anchor);
            var hit=world.clip(new net.minecraft.world.level.ClipContext(p.add(0,.04,0),p.add(0,-.06,0),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,display));
            if(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getDirection()==Direction.UP)return true;
        }
        return false;
    }
    /** Root-part proxy for existing pool/drip rules; this is not per-wound bleeding. */
    public static Vec3 bloodOrigin(ItemDisplay display) {
        var data=CorpsePoseRecord.data(display.getItemStack());
        if(CorpsePoseRecord.read(data).isEmpty())return display.position();
        var pose=CorpsePoseRecord.read(data).orElseThrow();var center=pose.parts().get(pose.rootPart());return display.position().add(center.x(),center.y(),center.z());
    }
    public static Hit pick(ItemDisplay display,Vec3 from,Vec3 to) {
        Hit best=null;double distance=Double.POSITIVE_INFINITY;
        for(var s:surfaces(display,CorpsePoseRecord.data(display.getItemStack()))) {
            Matrix4f inverse=new Matrix4f(s.matrix()).invert();
            Vec3 a=transform(inverse,from.subtract(display.position())),b=transform(inverse,to.subtract(display.position()));
            var hit=s.box().clip(a,b);
            if(hit.isEmpty())continue;
            Vec3 world=transform(s.matrix(),hit.get()).add(display.position());double d=world.distanceToSqr(from);
            if(d<distance){distance=d;best=new Hit(s.part(),s.name(),world);}
        }
        return best;
    }
    private static Vec3 transform(Matrix4f m,Vec3 p){var v=m.transformPosition(new Vector3f((float)p.x,(float)p.y,(float)p.z));return new Vec3(v.x,v.y,v.z);}
}
