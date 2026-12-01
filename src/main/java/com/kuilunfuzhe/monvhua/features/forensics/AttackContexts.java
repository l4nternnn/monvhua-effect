package com.kuilunfuzhe.monvhua.features.forensics;

import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class AttackContexts {
    public record Attack(UUID actor, String id, ItemStack weapon, WeaponProfiles.Selection selection, ItemStack original) {}
    private static final ThreadLocal<Deque<Attack>> ACTIVE = ThreadLocal.withInitial(ArrayDeque::new);
    public static void push(Player player) {
        ItemStack stack = player.getWeaponItem().copy();
        ACTIVE.get().push(new Attack(player.getUUID(), UUID.randomUUID().toString(), stack, WeaponProfiles.select(stack, "melee"), player.getWeaponItem()));
    }
    public static void pop() { var stack = ACTIVE.get(); stack.pop(); if (stack.isEmpty()) ACTIVE.remove(); }
    public static Attack current(UUID actor) {
        return ACTIVE.get().stream().filter(a -> a.actor.equals(actor)).findFirst().orElse(null);
    }
    public static boolean allowsSweep(Player player) {
        Attack attack = current(player.getUUID());
        return !ForensicConfig.current.enabled || attack == null || attack.selection == null || attack.selection.mode().equals("slash") || attack.selection.mode().equals("default");
    }
}
