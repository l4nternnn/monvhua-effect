package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;
import org.joml.Matrix4f;
import java.util.*;

/** Viewer-owned observation snapshots. Never serialize a forensic truth document or a corpse item. */
public final class EvidenceSnapshots {
    private EvidenceSnapshots() {}
    public static void observe(ServerPlayer viewer, ItemDisplay display, String inspectedPart) {
        if(com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator.pending(display))return;
        String id = Forensics.binding(display.getItemStack()).getStringOr("id", "");
        if (id.isEmpty()) return;
        var store = ForensicStore.get(viewer.getServer());
        CompoundTag snapshot = new CompoundTag();
        snapshot.putString("name", store.corpse(id).getStringOr("name", "未知身份"));
        snapshot.putLong("revision", viewer.level().getGameTime());
        CompoundTag source = display.getItemStack().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        CompoundTag visual=visualOnly(source);
        ListTag paint=new ListTag();
        var oldVisual=store.observations(viewer.getUUID()).getCompoundOrEmpty(id).getCompoundOrEmpty("visual");
        for(var element:oldVisual.getListOrEmpty("model_paint_faces"))
            if(element instanceof CompoundTag face&&!paintPart(face.getStringOr("surface","")).equals(inspectedPart))paint.add(face.copy());
        for(var face:com.kuilunfuzhe.monvhua.features.paint.ModelPaintData.readFaces(source,source.getStringOr("arm_model","").equals("slim"))) {
            if(!paintPart(face.surface()).equals(inspectedPart)||paint.size()>=192)continue;
            CompoundTag entry=new CompoundTag();entry.putString("surface",face.surface());entry.putInt("face",face.face().get3DDataValue());entry.putIntArray("pixels",face.pixels());paint.add(entry);
        }
        visual.put("model_paint_faces",paint);snapshot.put("visual",visual);
        var profile = display.getItemStack().get(DataComponents.PROFILE);
        if (profile != null) ResolvableProfile.CODEC.encodeStart(NbtOps.INSTANCE,profile).result().ifPresent(n -> snapshot.put("profile",n));
        Matrix4f root = new Matrix4f().rotateY((float)Math.toRadians(-display.getYRot()))
                .rotateX((float)Math.toRadians(display.getXRot()))
                .mul(CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix())
                .rotateY((float)Math.PI).translate(-.5f,-.5f,-.5f)
                .translate(.5f,0,.5f).rotateY((float)Math.PI).scale(-1,-1,1);
        ListTag matrix = new ListTag(); for (float f : root.get(new float[16])) matrix.add(FloatTag.valueOf(f));
        snapshot.put("root",matrix);
        snapshot.putBoolean("partial", !Forensics.binding(display.getItemStack()).getStringOr("part","all").equals("all")&&CorpsePoseRecord.read(source).isEmpty());
        snapshot.put("environment",EvidenceBlockSnapshot.capture((net.minecraft.server.level.ServerLevel)display.level(),display.position()));
        store.observe(viewer.getUUID(),id,withPartView(store.observations(viewer.getUUID()).getCompoundOrEmpty(id),snapshot,inspectedPart));
    }

    /** Six bounded observation views; inspecting a separated limb cannot overwrite another part's historical geometry. */
    public static CompoundTag withPartView(CompoundTag previous,CompoundTag current,String inspectedPart){
        if(!Forensics.PARTS.contains(inspectedPart))throw new IllegalArgumentException("Unknown inspected part");
        var result=current.copy();var views=previous.getCompoundOrEmpty("part_views").copy();
        if(views.isEmpty()&&!previous.isEmpty())for(String part:Forensics.PARTS)views.put(part,partView(previous,part));
        views.put(inspectedPart,partView(current,inspectedPart));result.put("part_views",views);return result;
    }
    private static CompoundTag partView(CompoundTag snapshot,String part){
        var view=snapshot.copy();view.remove("part_views");var visual=view.getCompoundOrEmpty("visual");var paint=new ListTag();
        for(var e:visual.getListOrEmpty("model_paint_faces"))if(e instanceof CompoundTag n&&paintPart(n.getStringOr("surface","")).equals(part))paint.add(n.copy());
        visual.put("model_paint_faces",paint);view.put("visual",visual);return view;
    }
    public static CompoundTag viewForPart(CompoundTag observation,String part){
        var views=observation.getCompoundOrEmpty("part_views");return views.contains(part)?views.getCompoundOrEmpty(part).copy():observation.copy();
    }
    private static String paintPart(String surface) {
        if(surface.startsWith("body_"))return "torso";
        for(String part:Forensics.PARTS)if(surface.startsWith(part))return part;
        return "unknown";
    }

    public static CompoundTag visualOnly(CompoundTag source) {
        CompoundTag result = new CompoundTag();
        CorpsePoseRecord.read(source).ifPresent(p->result.put(CorpsePoseRecord.KEY,p.encode()));
        for (String key : List.of("local_skin","arm_model","corpse_scale","body_pose_mode"))
            if (source.contains(key)) result.put(key,source.get(key).copy());
        for (String part : List.of("head","torso","left_arm","right_arm","left_leg","right_leg","model"))
            for (String field : List.of("pitch","yaw","roll","scale","offset_x","offset_y","offset_z"))
                for (String prefix : List.of("pose_","bend_")) {
                    String key=prefix+part+"_"+field;
                    if (source.contains(key)) {
                        float value=source.getFloatOr(key,0);
                        if(Float.isFinite(value))result.putFloat(key,field.equals("scale")?Math.max(.1f,Math.min(64,value)):Math.max(-10000,Math.min(10000,value)));
                    }
                }
        float scale=source.getFloatOr("corpse_scale",1);
        result.putFloat("corpse_scale",Float.isFinite(scale)?Math.max(.01f,Math.min(64,scale)):1);
        return result;
    }

    public static CompoundTag publicWound(CompoundTag hit) {
        CompoundTag result = new CompoundTag();
        for (String key : List.of("id","part","kinds","severity","direction","precision"))
            if (hit.contains(key)) result.putString(key,hit.getStringOr(key,""));
        if (!result.contains("severity")) {
            float amount=hit.getFloatOr("amount",0);
            result.putString("severity",amount<ForensicConfig.current.moderateThreshold?"mild":amount<ForensicConfig.current.severeThreshold?"moderate":"severe");
        }
        if (hit.getBooleanOr("death_trigger",false)) result.putBoolean("death_trigger",true);
        CompoundTag surface=hit.getCompoundOrEmpty("wound_surface");
        for(String key:List.of("surface","face")) if(surface.contains(key)) result.putString(key,surface.getStringOr(key,""));
        for(String key:List.of("u","v")) if(surface.contains(key)) result.putDouble(key,surface.getDoubleOr(key,0));
        return result;
    }

    public static CompoundTag summary(ServerPlayer viewer, String requested) {
        return summary(ForensicStore.get(viewer.getServer()),viewer.getUUID(),requested,EvidenceClock.master(viewer));
    }
    public static CompoundTag summary(ForensicStore store, UUID viewer, String requested) {
        return summary(store,viewer,requested,false);
    }
    public static CompoundTag summary(ForensicStore store, UUID viewer, String requested,boolean master) {
        CompoundTag observations=store.observations(viewer), result=new CompoundTag();
        for(String id:store.collectedCaseIds(viewer))if(!observations.contains(id)){
            CompoundTag legacy=new CompoundTag();legacy.putString("name",store.corpse(id).getStringOr("name","未知身份"));legacy.putBoolean("missing",true);observations.put(id,legacy);
        }
        var ids=new ArrayList<>(observations.keySet());
        ids.sort(Comparator.<String>comparingLong(id -> observations.getCompoundOrEmpty(id).getLongOr("revision",0)).reversed().thenComparing(id->id));
        ListTag cases=new ListTag();
        for(String id:ids.stream().limit(128).toList()) {
            CompoundTag entry=new CompoundTag();entry.putString("id",id);
            entry.putString("name",observations.getCompoundOrEmpty(id).getStringOr("name","未知身份"));cases.add(entry);
        }
        result.put("cases",cases);
        String selected=requested.isEmpty()?(ids.isEmpty()?"":ids.getFirst()):requested;
        if(!ids.contains(selected)) return result;
        result.putString("id",selected);result.put("observation",observations.getCompoundOrEmpty(selected).copy());
        ListTag wounds=new ListTag();
        for(String part:Forensics.PARTS) {
            var merged=new ArrayList<CompoundTag>();
            merged.addAll(store.collected(viewer,selected,part));
            for(var disclosed:store.disclosed(viewer,selected,part))if(merged.stream().noneMatch(h->h.getStringOr("id","").equals(disclosed.getStringOr("id",""))))merged.add(disclosed);
            for(var hit:merged.stream().limit(3).toList()) {var wound=publicWound(hit);
                if(master){String time=EvidenceClock.describe(hit.getStringOr("event_time",""),store.corpse(selected).getStringOr("death_time",""));if(!time.isEmpty())wound.putString("precise_time",time);}
                wounds.add(wound);
            }
        }
        result.put("wounds",wounds);
        return result;
    }
}
