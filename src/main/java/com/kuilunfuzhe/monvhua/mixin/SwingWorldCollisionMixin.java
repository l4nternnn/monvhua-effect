package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.swing.SwingEntity;
import com.kuilunfuzhe.monvhua.features.swing.SwingSpatialIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

@Mixin(Entity.class)
public abstract class SwingWorldCollisionMixin {
    @ModifyVariable(
            method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "STORE"),
            ordinal = 0
    )
    private List<VoxelShape> monvhua$addSwingCollision(List<VoxelShape> original, Vec3 movement) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof SwingEntity || entity.isSpectator()) return original;
        AABB query = entity.getBoundingBox().expandTowards(movement).inflate(1.0e-4, entity.maxUpStep() + 1.0e-4, 1.0e-4);
        List<SwingEntity> swings = SwingSpatialIndex.find(entity.level(), query);
        if (swings.isEmpty()) return original;
        ArrayList<VoxelShape> collisions = new ArrayList<>(original);
        for (SwingEntity swing : swings) if (!swing.ignoresCollision(entity)) collisions.addAll(swing.worldCollisionShapes(query));
        return collisions;
    }
}
