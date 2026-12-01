package com.kuilunfuzhe.monvhua.features.forensics.physics;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.physics_preview.StandardBodyPhysicsAdapter;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class CorpseHistoryPicking {
    public static boolean reachable(Player player,CorpseHistoryController.Entry entry){
        Vec3 target;
        if(entry.view!=null){
            var pose=entry.pose();if(pose==null){var frames=entry.session.frames();if(frames.isEmpty())return false;pose=frames.getLast();}
            var torso=pose.poses().get(pose.rootPart());target=entry.view.origin().add(torso.x(),torso.y(),torso.z());
        }else target=entry.targetPoint();
        var from=player.getEyePosition();if(from.distanceTo(target)>player.entityInteractionRange())return false;
        return player.level().clip(new ClipContext(from,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).getType()==HitResult.Type.MISS;
    }
    public static double hit(Player player,CorpseHistoryController.Entry entry){
        var from=player.getEyePosition();var to=from.add(player.getViewVector(1).scale(player.entityInteractionRange()));
        var block=player.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
        if(block.getType()!=HitResult.Type.MISS)to=block.getLocation();
        double best=Double.POSITIVE_INFINITY;
        if(entry.view!=null){
            if(!entry.view.dimension().equals(player.level().dimension().location().toString()))return -1;
            var pose=entry.pose();
            if(pose==null){var frames=entry.session.frames();if(frames.isEmpty())return -1;pose=frames.getLast();}
            var origin=entry.view.origin();
            for(var part:pose.poses().entrySet()){
                var p=part.getValue();var inverse=p.rotation().conjugate();
                var a=from.subtract(origin).subtract(p.x(),p.y(),p.z());var b=to.subtract(origin).subtract(p.x(),p.y(),p.z());
                var x=inverse.transform(new Vector3f((float)a.x,(float)a.y,(float)a.z));var y=inverse.transform(new Vector3f((float)b.x,(float)b.y,(float)b.z));
                var size=StandardBodyPhysicsAdapter.size(part.getKey(),entry.view.slim()).mul(.5f*pose.scale());
                var box=new AABB(-size.x,-size.y,-size.z,size.x,size.y,size.z);
                var localA=new Vec3(x.x,x.y,x.z);var localB=new Vec3(y.x,y.y,y.z);
                var hit=box.clip(localA,localB);
                if(box.contains(localA))best=0;
                else if(hit.isPresent())best=Math.min(best,localA.distanceTo(hit.get()));
            }
        }else{
            ItemDisplay display=null;
            // Only used on the authority thread for old corpses.
            if(player.level() instanceof net.minecraft.server.level.ServerLevel world&&world.getEntity(entry.id) instanceof ItemDisplay d)display=d;
            if(display!=null){var hit=CorpsePoseGeometry.pick(display,from,to);if(hit!=null)best=from.distanceTo(hit.position());}
        }
        return Double.isFinite(best)?best:-1;
    }
}
