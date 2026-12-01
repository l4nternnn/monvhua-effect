package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseGrabController;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseDismemberment;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseResidentManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Melee injury on an existing corpse, with tagged two-strike joint separation. */
public final class PostmortemWounds {
    public static final int MAX_WOUNDS = 64;
    private static final Map<UUID, Long> LAST_ATTACK = new HashMap<>();
    private PostmortemWounds() {}
    public static void initialize() {
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> LAST_ATTACK.remove(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> LAST_ATTACK.clear());
    }
    /** Returns true for a bound corpse, including rejected attacks: never fall through to destructive entity handling. */
    public static boolean attack(ServerPlayer player, Entity target) {
        ServerLevel world = (ServerLevel) player.level();
        Entity resolved = target;
        if (target instanceof Interaction) {
            UUID displayId = BodyPartManager.INTERACTION_TO_DISPLAY.get(target.getUUID());
            resolved = displayId == null ? null : world.getEntity(displayId);
        }
        if (!(resolved instanceof ItemDisplay display) || !Forensics.hasBinding(display.getItemStack())) return false;
        if (!ForensicConfig.current.enabled || !ForensicConfig.current.postmortemWounds || !player.isAlive() || player.isSpectator()
                || display.isRemoved() || display.level() != world || CorpseCarryService.isCarrying(player.getUUID())
                || CorpseGrabController.status(player.getUUID()) != null || CorpseCarryService.isCarried(display)
                || CorpsePhysicsCoordinator.simulating(display) || CorpsePhysicsCoordinator.pending(display)
                || !CorpseResidentManager.acceptsWounds(display)
                || !Forensics.valid(world, display.getItemStack(), display.getUUID().toString())) return true;
        CompoundTag binding = Forensics.binding(display.getItemStack());
        CompoundTag data = CorpsePoseRecord.data(display.getItemStack());
        // Separate limb renderers and arbitrary skeletal meshes do not use this body's surface adapter.
        if (!binding.getStringOr("part", "").equals("all") && CorpsePoseRecord.read(data).isEmpty() || data.getStringOr("body_pose_mode", "").equals("true_skeletal")
                || (data.contains(CorpsePoseRecord.KEY) && CorpsePoseRecord.read(data).isEmpty())) return true;
        long now = world.getServer().overworld().getGameTime();
        Long last = LAST_ATTACK.get(player.getUUID());
        if (last != null && now >= last && now - last < 10) return true;
        double reach = Math.min(6, player.entityInteractionRange());
        if (!Double.isFinite(reach) || reach <= 0) return true;
        Vec3 from = player.getEyePosition(), to = from.add(player.getViewVector(1).scale(reach));
        var wall = world.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();
        var hit = CorpsePoseGeometry.woundHit(CorpsePoseGeometry.surfaces(display, data), display.position(), from, to);
        if (hit == null || hit.position().distanceToSqr(from) > reach * reach) return true;
        // A forged target ID must not attack through another corpse/living entity on the same ray.
        double distance = from.distanceToSqr(hit.position());
        for (Entity e : world.getEntities(player, player.getBoundingBox().minmax(display.getBoundingBox()).inflate(reach),
                e -> e != target && e != display && (e instanceof net.minecraft.world.entity.LivingEntity || e instanceof Interaction))) {
            UUID linked = BodyPartManager.INTERACTION_TO_DISPLAY.get(e.getUUID());
            if (display.getUUID().equals(linked)) continue;
            var obstruction = e.getBoundingBox().clip(from, hit.position());
            if (e.getBoundingBox().contains(from) || (obstruction.isPresent() && from.distanceToSqr(obstruction.get()) < distance - .001)) return true;
        }
        float cooldown = player.getAttackStrengthScale(.5f);
        float amount = damage(player.getAttributeValue(Attributes.ATTACK_DAMAGE), cooldown);
        if (amount <= 0) return true;
        var context = AttackContexts.current(player.getUUID());
        ItemStack weapon = context == null ? player.getWeaponItem().copy() : context.weapon();
        var selection = context == null ? WeaponProfiles.select(weapon, "melee") : context.selection();
        if (weapon.isEmpty()) selection = new WeaponProfiles.Selection("unarmed", "strike",
                new WeaponProfiles.Mode("melee", List.of(new WeaponProfiles.Component("blunt", 1))));
        CompoundTag record = record(hit.wound(), selection, amount);
        record.putLong("tick", world.getGameTime()); record.putString("dimension", world.dimension().location().toString());
        EvidenceClock.stamp(record,player);
        record.putDouble("x", hit.position().x); record.putDouble("y", hit.position().y); record.putDouble("z", hit.position().z);
        record.putString("attacker", player.getUUID().toString()); record.putString("weapon", BuiltInRegistries.ITEM.getKey(weapon.getItem()).toString());
        if (context != null) record.putString("attack_id", context.id());
        String corpse = binding.getStringOr("id", "");
        var store = ForensicStore.get(player.getServer());
        var pose=CorpsePoseRecord.read(data);
        String joint=null;
        if(pose.isPresent()&&CorpseDismemberment.eligible(player,weapon,cooldown))
            joint=CorpseDismemberment.connection(CorpsePoseGeometry.surfaces(display,data),display.position(),hit,pose.get().scale(),pose.get().armModel().equals("slim"));
        boolean appended=store.appendPostmortem(corpse,record);
        if (!appended&&joint==null) return true;
        LAST_ATTACK.put(player.getUUID(), now); player.resetAttackStrengthTicker();
        if(appended){
            if(com.kuilunfuzhe.monvhua.features.forensics.blood.BloodRules.factor(selection,record.getStringOr("kinds","unknown"))>0){
                ItemStack original=context==null?player.getWeaponItem():context.original();
                if(com.kuilunfuzhe.monvhua.features.forensics.blood.WeaponBloodDeposits.contact(player,original,store.corpse(corpse),record,true)>0)
                    store.setDirty();
            }
            sync(display);
            CorpseResidentManager.woundsUpdated(display);
        }
        if(joint!=null)CorpseDismemberment.strike(player,display,joint,hit.position(),record.getStringOr("id",""));
        return true;
    }
    public static float damage(double base, float cooldown) {
        if (!Double.isFinite(base) || !Float.isFinite(cooldown) || base <= 0) return 0;
        double c = Math.clamp(cooldown, 0, 1);
        return (float) Math.min(1024, base * (.2 + c * c * .8));
    }
    public static CompoundTag record(CompoundTag surface, WeaponProfiles.Selection selection, float amount) {
        CompoundTag hit = new CompoundTag();
        hit.putString("id", UUID.randomUUID().toString()); hit.putFloat("amount", amount);
        hit.putString("source", "minecraft:player_attack"); hit.putBoolean("postmortem", true);
        hit.putString("part", surface.getStringOr("part", "unknown")); hit.putString("precision", "approximate");
        hit.putString("direction", "unknown"); hit.put("wound_surface", surface.copy());
        hit.putString("severity", amount < ForensicConfig.current.moderateThreshold ? "mild"
                : amount < ForensicConfig.current.severeThreshold ? "moderate" : "severe");
        if (selection == null) hit.putString("kinds", "unknown");
        else {
            hit.putString("profile", selection.profile()); hit.putString("mode", selection.mode());
            ListTag components = new ListTag();
            for (var c : selection.definition().components()) {
                CompoundTag n = new CompoundTag(); n.putString("kind", c.kind()); n.putDouble("weight", c.weight()); components.add(n);
            }
            hit.put("components", components);
            hit.putString("kinds", String.join("+", selection.definition().components().stream().map(WeaponProfiles.Component::kind).toList()));
        }
        return hit;
    }
    /** Deliberately excludes actor, time, and postmortem markers from synchronized item data. */
    public static ListTag visuals(CompoundTag corpse) {
        ListTag result = new ListTag();
        for (String key : List.of("hits", "postmortem_hits")) for (Tag element : corpse.getListOrEmpty(key)) {
            if (!(element instanceof CompoundTag h) || !h.contains("wound_surface")) continue;
            CompoundTag surface = h.getCompoundOrEmpty("wound_surface"), visual = new CompoundTag();
            for (String field : List.of("surface", "part", "face")) visual.putString(field, surface.getStringOr(field, ""));
            visual.putDouble("u", surface.getDoubleOr("u", .5)); visual.putDouble("v", surface.getDoubleOr("v", .5));
            visual.putString("kinds", h.getStringOr("kinds", "unknown"));
            float amount = h.getFloatOr("amount", 0);
            visual.putString("severity", h.getStringOr("severity", amount < ForensicConfig.current.moderateThreshold ? "mild"
                    : amount < ForensicConfig.current.severeThreshold ? "moderate" : "severe"));
            result.add(visual);
        }
        return result;
    }
    /** Rehydrate from the authoritative corpse after pickup, merge and chunk reload, not stale item copies. */
    public static void sync(ItemDisplay display) {
        if (!(display.level() instanceof ServerLevel world) || !Forensics.hasBinding(display.getItemStack())
                || !Forensics.valid(world, display.getItemStack(), display.getUUID().toString())) return;
        var corpse = ForensicStore.get(world.getServer()).corpse(Forensics.binding(display.getItemStack()).getStringOr("id", ""));
        if (corpse.getListOrEmpty("postmortem_hits").isEmpty()) return;
        ItemStack stack = display.getItemStack().copy(); var data = CorpsePoseRecord.data(stack);
        ListTag wounds = visuals(corpse);
        var pose=CorpsePoseRecord.read(data);
        if(pose.isPresent()){var filtered=new ListTag();for(var e:wounds)if(e instanceof CompoundTag n&&pose.get().parts().containsKey(n.getStringOr("part","")))filtered.add(n.copy());wounds=filtered;}
        if (wounds.equals(data.get("corpse_wounds"))) return;
        data.put("corpse_wounds", wounds); stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data)); display.setItemStack(stack);
    }
}
