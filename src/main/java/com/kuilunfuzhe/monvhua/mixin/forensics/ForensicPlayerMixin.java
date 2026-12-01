package com.kuilunfuzhe.monvhua.mixin.forensics;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class ForensicPlayerMixin {
    @WrapMethod(method = "attack")
    private void monvhua$attack(Entity target, Operation<Void> original) {
        Player player = (Player) (Object) this;
        if (player.level().isClientSide) { original.call(target); return; }
        if (CorpseCarryService.isCarrying(player.getUUID())) return;
        AttackContexts.push(player);
        try {
            if (player instanceof ServerPlayer serverPlayer && PostmortemWounds.attack(serverPlayer, target)) return;
            original.call(target);
        } finally { AttackContexts.pop(); }
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean monvhua$sweep(ItemStack stack, TagKey<Item> tag, Operation<Boolean> original) {
        return original.call(stack, tag) && AttackContexts.allowsSweep((Player) (Object) this);
    }

    // PlayerEntity overrides LivingEntity.applyDamage. This call occurs AFTER armor/absorption
    // and BEFORE setHealth/onDeath, so lethal hits need no AFTER_DAMAGE fallback or duplication.
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/CombatTracker;recordDamage(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void monvhua$record(CombatTracker tracker, DamageSource source, float amount, Operation<Void> original) {
        original.call(tracker, source, amount);
        if ((Object) this instanceof ServerPlayer player) Forensics.record(player, source, amount);
    }
}
