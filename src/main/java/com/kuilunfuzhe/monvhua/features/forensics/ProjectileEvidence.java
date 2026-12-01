package com.kuilunfuzhe.monvhua.features.forensics;

import net.minecraft.nbt.*;
import java.util.*;

public interface ProjectileEvidence {
    CompoundTag monvhua$getEvidence();
    default net.minecraft.world.phys.Vec3 monvhua$impactVelocity() {
        return ((net.minecraft.world.entity.projectile.Projectile) this).getDeltaMovement();
    }
    static WeaponProfiles.Selection selection(CompoundTag data) {
        if (!data.contains("profile")) return null;
        List<WeaponProfiles.Component> components = new ArrayList<>();
        for (Tag element : data.getListOrEmpty("components")) if (element instanceof CompoundTag c)
            components.add(new WeaponProfiles.Component(c.getStringOr("kind", "unknown"), c.getDoubleOr("weight", 1)));
        var defaults = new WeaponProfiles.Mode("projectile", List.copyOf(components));
        return new WeaponProfiles.Selection(data.getStringOr("profile", ""), data.getStringOr("mode", ""),
                new WeaponProfiles.Mode("projectile", List.copyOf(components),
                        data.getBooleanOr("external_bleeding", defaults.externalBleeding()),
                        data.getDoubleOr("bleeding_factor", defaults.bleedingFactor())));
    }
}
