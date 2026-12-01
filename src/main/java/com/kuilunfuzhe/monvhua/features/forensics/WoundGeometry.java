package com.kuilunfuzhe.monvhua.features.forensics;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.*;
import java.util.*;

/** Neutral Steve geometry, in model pixels; +Y down, -Z front. */
public final class WoundGeometry {
    public record Surface(String name, String part, AABB box) {}
    public static final List<Surface> SURFACES = List.of(
        s("head","head",-4,-8,-4,4,0,4),
        s("body_upper","torso",-4,0,-2,4,6,2), s("body_lower","torso",-4,6,-2,4,12,2),
        s("right_arm_upper","right_arm",-8,0,-2,-4,6,2), s("right_arm_lower","right_arm",-8,6,-2,-4,12,2),
        s("left_arm_upper","left_arm",4,0,-2,8,6,2), s("left_arm_lower","left_arm",4,6,-2,8,12,2),
        s("right_leg_upper","right_leg",-3.9,12,-2,.1,18,2), s("right_leg_lower","right_leg",-3.9,18,-2,.1,24,2),
        s("left_leg_upper","left_leg",-.1,12,-2,3.9,18,2), s("left_leg_lower","left_leg",-.1,18,-2,3.9,24,2));
    /** Actual neutral split-mesh geometry for a new rigid slim corpse. Legacy geometry is unchanged. */
    public static List<Surface> surfaces(CompoundTag data) {
        var pose=CorpsePoseRecord.read(data);
        var present=SURFACES.stream().filter(s->pose.isEmpty()||pose.get().parts().containsKey(s.part())).toList();
        if(!pose.map(p->p.armModel().equals("slim")).orElse(false))return present;
        return present.stream().map(s->{
            if(!s.part().endsWith("arm"))return s;
            AABB b=s.box(); boolean left=s.part().startsWith("left");
            return new Surface(s.name(),s.part(),new AABB(left?4:-7,b.minY+.5,-2,left?7:-4,b.maxY+.5,2));
        }).toList();
    }
    private static Surface s(String name,String part,double a,double b,double c,double d,double e,double f) { return new Surface(name,part,new AABB(a,b,c,d,e,f)); }
    public static CompoundTag hit(Vec3 from, Vec3 to) {
        Surface best=null; Vec3 point=null; double distance=Double.MAX_VALUE;
        for (Surface surface:SURFACES) {
            var p=surface.box.clip(from,to);
            if(p.isPresent() && p.get().distanceToSqr(from)<distance) { best=surface;point=p.get();distance=point.distanceToSqr(from); }
        }
        CompoundTag result=new CompoundTag(); if(best==null) return result;
        return describe(best, point);
    }
    /** The caller has intersected this surface in its own local coordinate system. */
    public static CompoundTag describe(Surface best, Vec3 point) {
        CompoundTag result = new CompoundTag();
        AABB b=best.box; double[] distances={Math.abs(point.y-b.minY),Math.abs(point.y-b.maxY),Math.abs(point.z-b.minZ),Math.abs(point.z-b.maxZ),Math.abs(point.x-b.minX),Math.abs(point.x-b.maxX)};
        int face=0; for(int i=1;i<6;i++) if(distances[i]<distances[face])face=i;
        String[] faces={"UP","DOWN","NORTH","SOUTH","WEST","EAST"};
        double u=(face>=4?(point.z-b.minZ)/(b.maxZ-b.minZ):(point.x-b.minX)/(b.maxX-b.minX));
        double v=(face<2?(point.z-b.minZ)/(b.maxZ-b.minZ):(point.y-b.minY)/(b.maxY-b.minY));
        result.putString("surface",best.name);result.putString("part",best.part);result.putString("face",faces[face]);
        result.putDouble("u",Mth.clamp(u,0,1));result.putDouble("v",Mth.clamp(v,0,1));return result;
    }
    public static Vec3 local(Vec3 world, Vec3 feet, float yaw, float scale) {
        Vec3 p=world.subtract(feet);double r=Math.toRadians(yaw), k=16.0/scale;
        return new Vec3((p.x*Math.cos(r)+p.z*Math.sin(r))*k,24-p.y*k,(p.x*Math.sin(r)-p.z*Math.cos(r))*k);
    }
}
