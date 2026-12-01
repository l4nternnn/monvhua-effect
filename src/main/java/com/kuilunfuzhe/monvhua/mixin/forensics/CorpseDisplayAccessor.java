package com.kuilunfuzhe.monvhua.mixin.forensics;
import com.mojang.math.Transformation;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(Display.class)
public interface CorpseDisplayAccessor {
 @Invoker("createTransformation") static Transformation monvhua$transform(SynchedEntityData tracker){throw new AssertionError();}
}
