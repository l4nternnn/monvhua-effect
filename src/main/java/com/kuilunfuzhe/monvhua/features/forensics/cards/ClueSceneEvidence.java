package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.forensics.blood.*;
import com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Public appearance only: never serializes the corpse ledger or source/event identities. */
public final class ClueSceneEvidence {
    private ClueSceneEvidence(){}
    private static boolean visible(ServerPlayer p,Vec3 eye,Vec3 point){
        var hit=p.level().clip(new ClipContext(eye,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS||hit.getLocation().distanceToSqr(point)<.0025;
    }
    public static void capture(ServerPlayer p,Vec3 center,Vec3 eye,CompoundTag scene){
        var world=(ServerLevel)p.level();var blood=new ListTag();var bodies=new ListTag();
        var base=BlockPos.containing(center);var seen=new java.util.HashSet<String>();
        for(var pos:BlockPos.betweenClosed(base.offset(-2,-2,-2),base.offset(2,2,2))) {
            if(!world.hasChunkAt(pos))continue;
            for(var entry:BloodTraceStore.get(world).at(pos)){
                var patch=entry.patch();if(blood.size()>=128||!seen.add(patch.id())||patch.center().distanceToSqr(center)>2.25||patch.mass()<=0)continue;
                var point=patch.center().add(patch.face().getStepX()*.01,patch.face().getStepY()*.01,patch.face().getStepZ()*.01);
                if(!visible(p,eye,point)||eye.subtract(point).dot(new Vec3(patch.face().getStepX(),patch.face().getStepY(),patch.face().getStepZ()))<=0)continue;
                var n=patch.write();n.remove("id");n.remove("revision");
                n.putDouble("x",pos.getX()-center.x);n.putDouble("y",pos.getY()-center.y);n.putDouble("z",pos.getZ()-center.z);n.remove("pos");blood.add(n);
            }
        }
        for(var display:world.getEntitiesOfClass(ItemDisplay.class,new AABB(center,center).inflate(3),d->Forensics.hasBinding(d.getItemStack()))){
            if(bodies.size()>=8)break;
            var surfaces=CorpsePoseGeometry.surfaces(display,CorpsePoseRecord.data(display.getItemStack()));
            boolean inView=surfaces.stream().anyMatch(s->{var point=CorpsePoseGeometry.bounds(s).move(display.position()).getCenter();return point.distanceToSqr(center)<=2.25&&visible(p,eye,point);});
            if(!inView)continue;
            var source=CorpsePoseRecord.data(display.getItemStack());var observation=new CompoundTag();
            var visual=EvidenceSnapshots.visualOnly(source);
            var id=Forensics.binding(display.getItemStack()).getStringOr("id","");
            var life=ForensicStore.get(p.getServer()).corpse(id).getStringOr("id","");
            var stains=new CompoundTag();var transfer=BloodTransferStore.get(p.getServer());
            stains.putInt("hands",BloodTransferService.enabled()?transfer.visible(life+"/hands"):0);
            stains.putInt("torso",BloodTransferService.enabled()?transfer.visible(life+"/torso"):0);
            visual.put("recorded_stains",stains);observation.put("visual",visual);
            var profile=display.getItemStack().get(DataComponents.PROFILE);
            if(profile!=null)ResolvableProfile.CODEC.encodeStart(NbtOps.INSTANCE,profile).result().ifPresent(n->observation.put("profile",n));
            var root=new Matrix4f().translation((float)(display.getX()-center.x),(float)(display.getY()-center.y),(float)(display.getZ()-center.z))
                .rotateY((float)Math.toRadians(-display.getYRot())).rotateX((float)Math.toRadians(display.getXRot()))
                .mul(CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix())
                .rotateY((float)Math.PI).translate(-.5f,-.5f,-.5f).translate(.5f,0,.5f).rotateY((float)Math.PI).scale(-1,-1,1);
            var matrix=new ListTag();for(float value:root.get(new float[16]))matrix.add(FloatTag.valueOf(value));observation.put("root",matrix);
            var body=new CompoundTag();body.put("observation",observation);body.put("wounds",source.getListOrEmpty("corpse_wounds").copy());bodies.add(body);
        }
        scene.put("blood",blood);scene.put("bodies",bodies);scene.putBoolean("has_entities",!bodies.isEmpty());
    }
}
