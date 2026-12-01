package com.kuilunfuzhe.monvhua.mixin.forensics;
import com.kuilunfuzhe.monvhua.features.forensics.CorpseBounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(Interaction.class)
public abstract class CorpseInteractionMixin implements CorpseBounds {
    @Unique private static final EntityDataAccessor<Vector3f> MIN=SynchedEntityData.defineId(Interaction.class,EntityDataSerializers.VECTOR3);
    @Unique private static final EntityDataAccessor<Vector3f> MAX=SynchedEntityData.defineId(Interaction.class,EntityDataSerializers.VECTOR3);
    @Inject(method="defineSynchedData",at=@At("TAIL")) private void init(SynchedEntityData.Builder builder,CallbackInfo ci){builder.define(MIN,new Vector3f());builder.define(MAX,new Vector3f());}
    public void monvhua$bounds(AABB box){var self=(Interaction)(Object)this;self.getEntityData().set(MIN,new Vector3f((float)box.minX,(float)box.minY,(float)box.minZ));self.getEntityData().set(MAX,new Vector3f((float)box.maxX,(float)box.maxY,(float)box.maxZ));self.setBoundingBox(box.move(self.position()));}
    @Inject(method="makeBoundingBox(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/AABB;",at=@At("HEAD"),cancellable=true)
    private void box(Vec3 pos,CallbackInfoReturnable<AABB> cir){var self=(Interaction)(Object)this;var min=self.getEntityData().get(MIN);var max=self.getEntityData().get(MAX);if(max.y>min.y)cir.setReturnValue(new AABB(min.x,min.y,min.z,max.x,max.y,max.z).move(pos));}
    @Inject(method="onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V",at=@At("TAIL")) private void changed(EntityDataAccessor<?> key,CallbackInfo ci){if(key==MIN||key==MAX){var self=(Interaction)(Object)this;var a=self.getEntityData().get(MIN);var b=self.getEntityData().get(MAX);if(b.y>a.y)self.setBoundingBox(new AABB(a.x,a.y,a.z,b.x,b.y,b.z).move(self.position()));}}
}
