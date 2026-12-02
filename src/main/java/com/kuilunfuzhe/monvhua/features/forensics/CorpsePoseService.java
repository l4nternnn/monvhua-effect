package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.mojang.math.Transformation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/** Validates a detached candidate before changing a live carrier's root and tracked data. */
public final class CorpsePoseService {
    private CorpsePoseService() {}
    public static void validateGeometry(ItemDisplay candidate,CompoundTag data,Vec3 origin) {
        var world=(ServerLevel)candidate.level();
        if(!CorpsePoseGeometry.clear(world,candidate,data,origin)||!CorpsePoseGeometry.supported(world,candidate,data,origin))
            throw new IllegalArgumentException("终态与当前地形碰撞或无支撑");
        if(CorpseGeometrySync.bounds(CorpseGeometrySync.placement(candidate,data),data)==null)
            throw new IllegalArgumentException("无效终态范围");
    }
    public static void commitStatic(ItemDisplay display,CompoundTag data) {
        if(CorpseGeometrySync.bounds(CorpseGeometrySync.placement(display,data),data)==null)throw new IllegalArgumentException("无效姿态范围");
        var stack=display.getItemStack().copy();stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        display.setItemStack(stack);CorpseGeometrySync.update(display);
        com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseSeparationService.recordObject(display);
    }
    public static void applyGenerated(ItemDisplay display,CorpsePoseRecord record,Vec3 origin) {
        if(record.source().equals("frozen_static"))throw new IllegalArgumentException("冻结姿态必须使用显式静态提交");
        apply(display,record,origin,false,false);
    }
    public static void applyFrozen(ItemDisplay display,CorpsePoseRecord record,Vec3 origin){
        if(!record.source().equals("frozen_static"))throw new IllegalArgumentException("不是冻结静态姿态");
        apply(display,record,origin,true,false);
    }
    /** Bounded updates of the tracked carrier during a validated resident simulation. */
    public static void trackResident(ItemDisplay display,CorpsePoseRecord record,Vec3 origin){
        if(!record.source().equals("frozen_static"))throw new IllegalArgumentException("Invalid tracking pose");
        apply(display,record,origin,true,true);
    }
    private static void apply(ItemDisplay display,CorpsePoseRecord record,Vec3 origin,boolean frozen,boolean tracking){
        var world=(ServerLevel)display.level();var link=BodyPartManager.DISPLAY_TO_INTERACTION.get(display.getUUID());
        if(link==null||!(world.getEntity(link) instanceof Interaction))throw new IllegalArgumentException("交互载体未加载");
        if(!tracking&&CorpseCarryService.isCarried(display))throw new IllegalArgumentException("载体正在搬运");
        var stack=display.getItemStack().copy();var data=CorpsePoseRecord.data(stack);
        data.putFloat("corpse_scale",record.scale());data.put(CorpsePoseRecord.KEY,record.encode());data.putLong("corpse_pose_revision",record.revision());data.putString("arm_model",record.armModel());
        var candidate=net.minecraft.world.entity.EntityType.ITEM_DISPLAY.create(world,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if(candidate==null)throw new IllegalArgumentException("无法准备姿态");
        candidate.setPos(origin);candidate.setItemStack(stack);
        if(frozen){
            if(!CorpsePoseGeometry.clear(world,candidate,data,origin))throw new IllegalArgumentException("当前冻结姿态与地形碰撞或区块未加载，保留冻结状态");
            if(CorpseGeometrySync.bounds(CorpseGeometrySync.placement(candidate,data),data)==null)throw new IllegalArgumentException("无效静态姿态范围");
        }else validateGeometry(candidate,data,origin);
        display.setTransformation(new Transformation(new org.joml.Matrix4f()));display.setYRot(0);display.setXRot(0);
        display.setItemTransform(net.minecraft.world.item.ItemDisplayContext.NONE);display.setPos(origin);
        if(tracking){
            display.setItemStack(stack);
            CorpseGeometrySync.update(display);
            return;
        }
        commitStatic(display,data);
        var store=ForensicStore.get(world.getServer());var corpse=store.corpse(Forensics.binding(stack).getStringOr("id",""));
        if(!frozen&&!corpse.contains("initial_generated_pose"))corpse.put("initial_generated_pose",record.encode());
        corpse.putLong("last_pose_revision",record.revision());corpse.putString("last_pose_operation",frozen?"frozen_static":"local_generated");store.setDirty();
    }
}
