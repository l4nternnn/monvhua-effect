package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Slot.class)
public interface SideHotbarSlotAccessor {
    @Mutable @Accessor("x")
    void monvhua$setX(int x);

    @Mutable @Accessor("y")
    void monvhua$setY(int y);
}
