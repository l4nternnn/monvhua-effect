package com.kuilunfuzhe.monvhua.features.forensics.blood;
import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.forensics.physics.*;
import com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.*;
/** Consumes forward authoritative physical poses, never requested targets or historical replay. */
public final class BloodMotionEvidenceService {
    private record Sample(CorpsePhysicsBridge.Session session,long generation,long tick,long time,Map<String,Vec3> contacts){}
    private static final Map<UUID,Sample> LAST=new HashMap<>();
    private BloodMotionEvidenceService(){}
    public static void release(UUID id){LAST.remove(id);}
    public static void reset(){LAST.clear();}
    public static boolean moved(ItemDisplay d,CorpseHistoryController.Entry entry){
        if(!ForensicConfig.current.cleaning.dragTraces||!BloodRules.generating()||!BloodTransferService.enabled()||entry.frozen()||!entry.current()){release(d.getUUID());return false;}
        var frames=entry.session.published();if(frames.isEmpty())return false;
        var frame=frames.getLast();var state=entry.session.residentState();if(state==null)return false;
        var world=(ServerLevel)d.level();long now=BloodTraceService.now(world.getServer());
        var old=LAST.get(d.getUUID());
        if(old!=null&&old.session==entry.session&&old.generation==state.generation()&&frame.tick()<=old.tick)return false;
        if(old!=null&&now-old.time<5)return false;
        var points=contacts(world,d,frame.pose(),entry.view.origin());
        LAST.put(d.getUUID(),new Sample(entry.session,state.generation(),frame.tick(),now,points));
        if(old==null||old.session!=entry.session||old.generation!=state.generation()||now-old.time>20)return false;
        var binding=Forensics.binding(d.getItemStack());
        if(!Forensics.valid(world,d.getItemStack(),d.getUUID().toString()))return false;
        var fs=ForensicStore.get(world.getServer());var corpse=fs.corpse(binding.getStringOr("id",""));var ledger=corpse.getCompoundOrEmpty("blood");
        var transfers=BloodTransferStore.get(world.getServer());boolean generated=false;
        for(var point:points.entrySet()){
            Vec3 previous=old.contacts.get(point.getKey()),current=point.getValue();
            if(previous==null||previous.distanceTo(current)<.04||previous.distanceTo(current)>.6||Math.abs(previous.y-current.y)>.02)continue;
            String part=point.getKey(),slot=switch(part){case "torso"->"torso";case "left_arm","right_arm"->"hands";case "left_leg"->"left_sole";case "right_leg"->"right_sole";default->"";};
            String holder=corpse.getStringOr("id","")+"/"+slot;
            // Pick one source. Terminal trails never receive transferable batches.
            boolean stained=!slot.isEmpty()&&transfers.available(holder,now)>0;
            if(!stained&&(!BloodRules.active(ledger,now)||BloodRules.remaining(ledger,part)<=0))continue;
            int pieces=Math.max(1,(int)Math.ceil(previous.distanceTo(current)/.15));
            for(int i=0;i<pieces;i++){
                Vec3 a=previous.lerp(current,i/(double)pieces),b=previous.lerp(current,(i+1)/(double)pieces),mid=a.lerp(b,.5);
                var hit=BloodSurfaceProjection.cast(world,mid.add(0,.04,0),mid.add(0,-.04,0),d);
                if(hit==null||hit.getDirection()!=Direction.UP)continue;
                // Crossing a face boundary is broken, never painted through a wall or gap.
                if(!BlockPos.containing(a.add(0,-.02,0)).equals(hit.getBlockPos())||!BlockPos.containing(b.add(0,-.02,0)).equals(hit.getBlockPos()))continue;
                if(stained?transfers.available(holder,now)<=0:BloodRules.remaining(ledger,part)<=0)break;
                var shape=BloodSurfaceProjection.impact(hit,(float)Math.min(.25,a.distanceTo(b)/2+.025),0);
                Vec3 delta=b.subtract(a);double angle=Math.atan2(delta.dot(shape.down()),delta.dot(shape.right()));
                long seed=Math.round((angle+Math.PI)/(Math.PI*2)*65535)&65535L;
                var patch=new BloodPatch(shape.id(),shape.pos(),shape.face(),shape.u(),shape.v(),shape.radius(),4,seed,1);
                String source=stained?transfers.sourceSummary(holder,now):corpse.getStringOr("id","");
                if(BloodTraceStore.get(world).submit(new BloodTraceStore.Entry(patch,source,UUID.randomUUID().toString(),world.getBlockState(patch.pos()).toString(),false))){
                    if(stained)transfers.consume(holder,1,now);else{BloodRules.consume(ledger,part,1);fs.setDirty();}generated=true;
                }
            }
        }
        return generated;
    }
    private static Map<String,Vec3> contacts(ServerLevel world,ItemDisplay d,PhysicsPoseDocument pose,Vec3 origin){
        Map<String,Vec3> result=new HashMap<>();
        for(var e:pose.poses().entrySet()){
            String part=e.getKey();var p=e.getValue();
            float hx=part.equals("torso")||part.equals("head")?.25f:part.endsWith("arm")&&pose.definition().startsWith("slim")?.09375f:.125f;
            float hy=part.equals("head")?.25f:.375f,hz=part.equals("head")?.25f:.125f;
            hx*=pose.scale();hy*=pose.scale();hz*=pose.scale();
            var corners=new ArrayList<Vec3>();double low=Double.POSITIVE_INFINITY;
            for(int i=0;i<8;i++){
                var v=p.rotation().transform(new Vector3f((i&1)==0?-hx:hx,(i&2)==0?-hy:hy,(i&4)==0?-hz:hz));
                var q=origin.add(p.x()+v.x,p.y()+v.y,p.z()+v.z);corners.add(q);low=Math.min(low,q.y);
            }
            Vec3 sum=Vec3.ZERO;int count=0;for(var c:corners)if(c.y-low<.015){sum=sum.add(c);count++;}
            Vec3 point=sum.scale(1.0/count);
            if(!world.hasChunkAt(BlockPos.containing(point)))continue;
            var hit=BloodSurfaceProjection.cast(world,point.add(0,.03,0),point.add(0,-.03,0),d);
            if(hit!=null&&hit.getDirection()==Direction.UP&&Math.abs(hit.getLocation().y-point.y)<=.03)result.put(part,hit.getLocation());
        }
        return result;
    }
}
