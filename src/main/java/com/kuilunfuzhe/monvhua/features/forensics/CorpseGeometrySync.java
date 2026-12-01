package com.kuilunfuzhe.monvhua.features.forensics;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;
public final class CorpseGeometrySync {
 private record Cached(CustomData data,Matrix4f transform,float yaw,float pitch,Interaction interaction,AABB bounds) {}
 private static final Map<UUID,Cached> cache=new HashMap<>();
 public static void forget(UUID id){cache.remove(id);}
 public static void clear(){cache.clear();}
 public static void update(ItemDisplay display){
  long started=CorpsePerformance.begin();
  try{updateGeometry(display);}finally{CorpsePerformance.end(CorpsePerformance.Metric.GEOMETRY,started);}
 }
 private static void updateGeometry(ItemDisplay display){
  if(!(display.level() instanceof ServerLevel world))return;
  var id=BodyPartManager.DISPLAY_TO_INTERACTION.get(display.getUUID());
  if(id==null||!(world.getEntity(id) instanceof Interaction interaction)){forget(display.getUUID());return;}
  var data=display.getItemStack().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);
  var transform=CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix();
  var previous=cache.get(display.getUUID());
  if(previous!=null&&previous.interaction==interaction&&previous.data.equals(data)&&previous.yaw==display.getYRot()
    &&previous.pitch==display.getXRot()&&previous.transform.equals(transform)){
   CorpsePerformance.count(CorpsePerformance.Counter.GEOMETRY_CACHED);
   apply(display,interaction,previous.bounds);return;
  }
  forget(display.getUUID());
  if(!Forensics.hasBinding(display.getItemStack())||!Forensics.binding(display.getItemStack()).getStringOr("part","").equals("all")&&!CorpsePoseRecord.present(display.getItemStack()))return;
  var n=display.getItemStack().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
  // Nonstandard skeletal poses need a skeleton adapter, not an invented box.
  if(n.getStringOr("body_pose_mode","").equals("true_skeletal"))return;
  Matrix4f m=placement(display,n);
  AABB bounds = bounds(m, n);
  if (bounds == null) return;
  cache.put(display.getUUID(),new Cached(data,new Matrix4f(transform),display.getYRot(),display.getXRot(),interaction,bounds));
  CorpsePerformance.count(CorpsePerformance.Counter.GEOMETRY_REBUILT);
  // A replacement interaction needs its tracked local bounds even if its default box happens to match.
  interaction.setPos(display.position());((CorpseBounds)interaction).monvhua$bounds(bounds);
 }
 private static void apply(ItemDisplay display,Interaction interaction,AABB bounds){
  if(!interaction.position().equals(display.position()))interaction.setPos(display.position());
  var target=bounds.move(display.position());
  if(!interaction.getBoundingBox().equals(target))((CorpseBounds)interaction).monvhua$bounds(bounds);
 }

 public static Matrix4f placement(ItemDisplay display,net.minecraft.nbt.CompoundTag n) {
  return new Matrix4f().rotateY((float)Math.toRadians(-display.getYRot())).rotateX((float)Math.toRadians(display.getXRot()))
   .mul(CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix()).rotateY((float)Math.PI).translate(-.5f,-.5f,-.5f)
   .translate(.5f,0,.5f).rotateY((float)Math.PI).scale(-1,-1,1)
   .translate(n.getFloatOr("pose_model_offset_x",0),n.getFloatOr("pose_model_offset_y",0),n.getFloatOr("pose_model_offset_z",0))
   .rotateX((float)Math.toRadians(n.getFloatOr("pose_model_pitch",0))).rotateY((float)Math.toRadians(-n.getFloatOr("pose_model_yaw",0)))
   .rotateZ((float)Math.toRadians(n.getFloatOr("pose_model_roll",0))).scale(CorpsePoseRecord.read(n).isPresent()?1:Math.max(.1f,n.getFloatOr("pose_model_scale",1))*n.getFloatOr("corpse_scale",1));
 }

 /** Union of posed surfaces, in display-relative coordinates. Null rejects malformed transforms. */
 public static AABB bounds(Matrix4f placement, net.minecraft.nbt.CompoundTag data) {
  float minX=Float.POSITIVE_INFINITY,minY=minX,minZ=minX,maxX=Float.NEGATIVE_INFINITY,maxY=maxX,maxZ=maxX;
  for (var surface : WoundGeometry.surfaces(data)) {
   var b=surface.box();
   Matrix4f posed=new Matrix4f(placement).mul(CorpseSurfacePose.transform(surface,data));
   for(int i=0;i<8;i++) {
    Vector3f p=posed.transformPosition(new Vector3f((float)((i&1)==0?b.minX:b.maxX)/16,
      (float)((i&2)==0?b.minY:b.maxY)/16,(float)((i&4)==0?b.minZ:b.maxZ)/16));
    if (!p.isFinite()) return null;
    minX=Math.min(minX,p.x); minY=Math.min(minY,p.y); minZ=Math.min(minZ,p.z);
    maxX=Math.max(maxX,p.x); maxY=Math.max(maxY,p.y); maxZ=Math.max(maxZ,p.z);
   }
  }
  return new AABB(minX,minY,minZ,maxX,maxY,maxZ).inflate(.04);
 }
}
