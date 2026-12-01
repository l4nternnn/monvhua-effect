package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.features.forensics.network.ForensicPackets;
import com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTraceService;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class Forensics {
    public static final String BINDING = "monvhua:corpse";
    private static final String LINK = "monvhua_corpse_display:";
    private static final Set<String> INVENTORY_WARNED = ConcurrentHashMap.newKeySet();
    public static final List<String> PARTS = List.of("head", "torso", "left_arm", "right_arm", "left_leg", "right_leg", "unknown");

    public static void initialize() {
        ForensicConfig.load();
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new WeaponProfiles());
        ForensicPackets.register();
        EvidenceAnchorNetwork.initialize();
        ForensicShowcaseCompat.initialize();
        PostmortemWounds.initialize();
        BloodTraceService.initialize();
        CorpseCarryService.initialize();
        CorpsePoseCommands.initialize();
        CorpseCleanupCommands.initialize();
        com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator.initialize();
        com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTransferService.initialize();
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> {
            if (!alive) ForensicStore.get(player.getServer()).newLife(player.getUUID());
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (handler.player.isAlive()) ForensicStore.get(server).ensureLivingLife(handler.player.getUUID());
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ProjectileEvidence projectile) projectile.monvhua$getEvidence();
            if (entity instanceof ItemDisplay display) { com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseSeparationService.reconcile(display);if(!display.isRemoved()){restoreInventory(display); PostmortemWounds.sync(display); CorpseLoadedIndex.track(display);} }
            if (entity instanceof Interaction) {
                for (String tag : entity.getTags()) if (tag.startsWith(LINK)) {
                    try {
                        UUID display = UUID.fromString(tag.substring(LINK.length()));
                        var existing=BodyPartManager.DISPLAY_TO_INTERACTION.get(display);
                        if(existing!=null&&!existing.equals(entity.getUUID())&&world.getEntity(existing) instanceof Interaction&&world.getEntity(display) instanceof ItemDisplay d&&CorpsePoseRecord.present(d.getItemStack())){entity.discard();return;}
                        BodyPartManager.INTERACTION_TO_DISPLAY.put(entity.getUUID(), display);
                        BodyPartManager.DISPLAY_TO_INTERACTION.put(display, entity.getUUID());
                    } catch (IllegalArgumentException ignored) { }
                }
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof ItemDisplay display) { persistInventory(display); CorpseLoadedIndex.unload(display); }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            long started = CorpsePerformance.begin();
            try {
                for (var body : CorpseLoadedIndex.snapshot()) {
                    if (body.level().getServer() != server) continue;
                    if (body.isRemoved()) { CorpseLoadedIndex.unload(body); continue; }
                    CorpseGeometrySync.update(body);
                    if (server.getTickCount() % 20 != 0) continue;
                    var id = BodyPartManager.DISPLAY_TO_INTERACTION.get(body.getUUID());
                    if (id != null && ((ServerLevel)body.level()).getEntity(id) instanceof Interaction interaction) markCleanupTags(body, interaction);
                    persistInventory(body);
                }
            } finally { CorpsePerformance.end(CorpsePerformance.Metric.MAINTENANCE, started); }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (var display : CorpseLoadedIndex.snapshot()) if (display.level().getServer() == server) persistInventory(display);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> { CorpseLoadedIndex.clear(); INVENTORY_WARNED.clear(); });
    }

    public static boolean enabled(ServerPlayer player) {
        return ForensicConfig.current.enabled && (player.getTags().contains("dead_body") || player.getTags().contains("dead_part"));
    }

    public static void record(ServerPlayer player, DamageSource source, float amount) {
        if (!enabled(player) || !(amount > 0) || !Float.isFinite(amount)) return;
        if (com.kuilunfuzhe.monvhua.features.forensics.physics.KomDyingCompat.syntheticDeath(player,source)) return;
        com.kuilunfuzhe.monvhua.features.forensics.physics.DeathMotionContext.accepted(player,source);
        if (player.getHealth() > 0) ForensicStore.get(player.getServer()).ensureLivingLife(player.getUUID());
        CompoundTag hit = new CompoundTag();
        hit.putString("id", UUID.randomUUID().toString());
        hit.putLong("tick", player.level().getGameTime());
        EvidenceClock.stamp(hit,player);
        hit.putString("dimension", player.level().dimension().location().toString());
        hit.putDouble("x", player.getX()); hit.putDouble("y", player.getY()); hit.putDouble("z", player.getZ());
        hit.putFloat("amount", amount);
        hit.putString("severity", woundSeverity(amount));
        hit.putBoolean("potentially_lethal", amount >= player.getHealth());
        hit.putString("source", source.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("unknown"));
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (attacker != null) hit.putString("attacker", attacker.getUUID().toString());
        String cause = source.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals("minecraft") ? k.location().getPath() : "unknown").orElse("unknown");
        WeaponProfiles.Selection selection = null;
        boolean melee = (cause.equals("player_attack") || cause.equals("mob_attack") || cause.equals("mob_attack_no_aggro"))
                && direct == attacker && attacker instanceof LivingEntity;
        if (melee) {
            AttackContexts.Attack context = AttackContexts.current(attacker.getUUID());
            ItemStack weapon = context != null ? context.weapon() : ((LivingEntity) attacker).getWeaponItem();
            selection = context != null ? context.selection() : WeaponProfiles.select(weapon, "melee");
            if (weapon.isEmpty()) selection = new WeaponProfiles.Selection("unarmed", "strike", new WeaponProfiles.Mode("melee", List.of(new WeaponProfiles.Component("blunt", 1))));
            hit.putString("weapon", BuiltInRegistries.ITEM.getKey(weapon.getItem()).toString());
            if (context != null) hit.putString("attack_id", context.id());
        }
        if (direct instanceof ProjectileEvidence projectile) {
            CompoundTag snapshot = projectile.monvhua$getEvidence();
            hit.put("projectile", snapshot.copy());
            selection = ProjectileEvidence.selection(snapshot);
        }
        if (selection != null) {
            hit.putString("profile", selection.profile());
            hit.putString("mode", selection.mode());
            ListTag components = new ListTag();
            for (var component : selection.definition().components()) {
                CompoundTag c = new CompoundTag(); c.putString("kind", component.kind()); c.putDouble("weight", component.weight()); components.add(c);
            }
            hit.put("components", components);
            hit.putString("kinds", String.join("+", selection.definition().components().stream().map(WeaponProfiles.Component::kind).toList()));
        } else hit.putString("kinds", fallback(cause));
        hit.putString("part", "unknown");
        hit.putString("direction", "unknown");
        hit.putString("precision", "unknown");
        // Only direct physical attacks have a meaningful attacker-relative direction.
        if (melee || direct instanceof Projectile) locate(player, attacker, direct, hit);
        BloodTraceService.hit(player, attacker, direct, melee, selection, hit);
        ForensicStore.get(player.getServer()).append(player.getUUID(), hit);
    }

    public static String fallback(String cause) {
        return switch (cause) {
            case "arrow", "trident", "sting" -> "puncture";
            case "fall", "fly_into_wall", "falling_block", "falling_anvil", "falling_stalactite", "explosion", "player_explosion", "mob_attack", "mob_attack_no_aggro" -> "blunt";
            case "in_fire", "on_fire", "lava", "hot_floor", "fireball", "unattributed_fireball" -> "burn";
            case "drown", "in_wall", "out_of_world", "starve", "magic", "indirect_magic", "wither", "freeze" -> "other";
            default -> "unknown";
        };
    }

    private static void locate(ServerPlayer victim, Entity attacker, Entity direct, CompoundTag hit) {
        Direction gravity = com.kuilunfuzhe.monvhua.features.gravity.GravityMagic.getSurfaceGravityDirection(victim);
        if (!BodyHitGeometry.normalGravity(gravity)) return;
        Vec3 relative = null;
        if (direct instanceof Projectile projectile && projectile.getDeltaMovement().lengthSqr() > 0.0001)
            relative = projectile.getDeltaMovement().reverse();
        else if (attacker != null) relative = attacker.position().subtract(victim.position());
        if (relative != null && relative.horizontalDistanceSqr() > 0.0001) {
            double yaw = Math.toRadians(victim.yBodyRot);
            double front = relative.x * -Math.sin(yaw) + relative.z * Math.cos(yaw);
            double right = relative.x * -Math.cos(yaw) + relative.z * -Math.sin(yaw);
            hit.putString("direction", Math.abs(front) >= Math.abs(right) ? (front >= 0 ? "front" : "back") : (right >= 0 ? "right" : "left"));
        }
        if (victim.getPose() != Pose.STANDING || victim.isPassenger()) return;
        Vec3 from;
        Vec3 to;
        if (direct instanceof Projectile projectile) {
            from = projectile.position(); to = from.add(projectile.getDeltaMovement());
        } else if (attacker != null) {
            from = attacker.getEyePosition(); to = from.add(attacker.getViewVector(1).scale(6));
        } else return;
        CompoundTag surface = WoundGeometry.hit(WoundGeometry.local(from, victim.position(), victim.yBodyRot, victim.getScale()),
                WoundGeometry.local(to, victim.position(), victim.yBodyRot, victim.getScale()));
        if (surface.isEmpty()) return;
        hit.putString("part", surface.getStringOr("part", "unknown"));
        hit.putString("precision", "approximate");
        hit.put("wound_surface", surface);

    }

    public static boolean beginDeath(ServerPlayer player, DamageSource source) {
        if (!enabled(player)) return false;
        ForensicStore store = ForensicStore.get(player.getServer());
        CompoundTag life = store.life(player.getUUID());
        if (life.getBooleanOr("spawn_started", false)) return false;
        ListTag hits = life.getListOrEmpty("hits");
        if (!hits.isEmpty()) {
            CompoundTag last = hits.getCompound(hits.size() - 1).orElseThrow();
            String sourceId = source.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("unknown");
            if (last.getLongOr("tick", -1) == player.level().getGameTime() && last.getStringOr("source", "").equals(sourceId)
                    && last.getBooleanOr("potentially_lethal", false)) {
                last.putBoolean("death_trigger", true);
                for (Tag entry : life.getListOrEmpty("inspection_hits"))
                    if (entry instanceof CompoundTag candidate && candidate.getStringOr("id", "").equals(last.getStringOr("id", "")))
                        candidate.putBoolean("death_trigger", true);
            }
        }
        String corpseId = store.freeze(player.getUUID(), player.getName().getString(), player.level().dimension().location().toString(),
                player.level().getGameTime(), player.getX(), player.getY(), player.getZ(), source.getMsgId());
        com.kuilunfuzhe.monvhua.features.forensics.physics.DeathMotionContext.freeze(player,source,corpseId);
        String deathTime=EvidenceClock.capture(player);if(!deathTime.isEmpty())store.corpse(corpseId).putString("death_time",deathTime);
        BloodTraceService.death(player, corpseId);
        life.putBoolean("spawn_started", true); store.setDirty();
        return true;
    }

    public static CompoundTag binding(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(BINDING);
    }
    public static boolean hasBinding(ItemStack stack) { return !binding(stack).getStringOr("id", "").isEmpty(); }
    public static void setBinding(ItemStack stack, CompoundTag binding) {
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        root.put(BINDING, binding.copy()); stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
    }
    private static String woundSeverity(float amount) {
        return amount < ForensicConfig.current.moderateThreshold ? "mild"
                : amount < ForensicConfig.current.severeThreshold ? "moderate" : "severe";
    }

    /** Keep visual evidence independent of editable paint and corpse binding changes. */
    public static void copyWoundVisuals(ItemStack from, ItemStack to) {
        CompoundTag source = from.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag target = to.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if(source.contains(CorpsePoseRecord.KEY)) {
            if(!net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monvhua","combined_body").equals(to.get(DataComponents.ITEM_MODEL)))
                throw new IllegalArgumentException("Cannot copy full rigid pose to a partial body");
            var pose=CorpsePoseRecord.read(source).orElseThrow(()->new IllegalArgumentException("Invalid rigid pose"));
            target.put(CorpsePoseRecord.KEY,pose.encode());target.putLong("corpse_pose_revision",source.getLongOr("corpse_pose_revision",pose.revision()));
        }
        for (String key : new String[]{"corpse_wounds", "corpse_scale"})
            if (source.contains(key)) target.put(key, source.get(key).copy());
        to.set(DataComponents.CUSTOM_DATA, CustomData.of(target));
    }
    public static void attachDeath(ServerPlayer player, ItemDisplay display, String part) {
        if (display == null || !enabled(player)) return;
        String id = ForensicStore.get(player.getServer()).life(player.getUUID()).getStringOr("corpse", "");
        if (id.isEmpty()) return;
        CompoundTag binding = new CompoundTag(); binding.putString("id", id); binding.putString("part", part);
        ItemStack stack = display.getItemStack().copy(); setBinding(stack, binding);
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        root.putFloat("corpse_scale", player.getScale());
        ListTag wounds = new ListTag();
        for (Tag element : ForensicStore.get(player.getServer()).corpse(id).getListOrEmpty("hits")) {
            if (!(element instanceof CompoundTag h) || !h.contains("wound_surface")) continue;
            CompoundTag visual = h.getCompoundOrEmpty("wound_surface").copy();
            visual.putString("kinds", h.getStringOr("kinds", "unknown"));
            visual.putString("severity", h.getStringOr("severity", woundSeverity(h.getFloatOr("amount", 0))));
            wounds.add(visual);
        }
        root.put("corpse_wounds", wounds);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root)); display.setItemStack(stack);
        claim(display);
        CorpseGeometrySync.update(display);
        com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator.onDeath(player,display,part);
    }
    /** Called after every display/interaction creation, also makes legacy links reloadable. */
    public static void link(ItemDisplay display, Interaction interaction) {
        CorpseLoadedIndex.track(display);
        markCleanupTags(display, interaction);
        interaction.addTag(LINK + display.getUUID());
    }
    /** Shared cleanup selectors for visual and interaction entities, never players. */
    public static void markCleanupTags(ItemDisplay display, Interaction interaction) {
        var pose=CorpsePoseRecord.read(CorpsePoseRecord.data(display.getItemStack()));
        boolean body=pose.map(p->p.parts().containsKey("torso")).orElseGet(()->
                "all".equals(binding(display.getItemStack()).getStringOr("part",""))
                ||net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monvhua","combined_body").equals(display.getItemStack().get(DataComponents.ITEM_MODEL)));
        for(Entity entity:interaction==null?List.<Entity>of(display):List.<Entity>of(display,interaction)){
            entity.addTag("monvhua_corpse");
            entity.removeTag(body?"monvhua_corpse_limb":"monvhua_corpse_body");
            entity.addTag(body?"monvhua_corpse_body":"monvhua_corpse_limb");
            entity.addTag(entity==display?"monvhua_corpse_visual":"monvhua_corpse_interaction");
        }
    }
    public static void persistInventory(ItemDisplay display) {
        long started = CorpsePerformance.begin();
        try { persistInventoryContents(display); }
        finally { CorpsePerformance.end(CorpsePerformance.Metric.INVENTORY, started); }
    }
    private static void persistInventoryContents(ItemDisplay display) {
        var inventory = BodyPartManager.BODY_PART_DISPLAY_INVENTORIES.get(display.getUUID());
        if (inventory == null || !hasBinding(display.getItemStack())) return;
        ListTag list = new ListTag();
        var ops=display.level().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ListTag previous=display.getItemStack().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getListOrEmpty("body_part_inv_items");
        if (CorpseInventoryCache.unchanged(display.getUUID(), inventory, previous)) { CorpsePerformance.count(CorpsePerformance.Counter.INVENTORY_CACHED); return; }
        CorpsePerformance.count(CorpsePerformance.Counter.INVENTORY_ENCODED);
        boolean complete = true;
        for(int i=0;i<inventory.size();i++) {
            ItemStack item=inventory.get(i);if(item.isEmpty()){list.add(new CompoundTag());continue;}
            var encoded=ItemStack.CODEC.encodeStart(ops,item).result();
            if(encoded.isPresent()&&encoded.get() instanceof CompoundTag n){list.add(n);continue;}
            complete = false;
            String key=display.getUUID()+"/"+i+"/"+item.getItem();
            if(INVENTORY_WARNED.add(key))MonvhuaMod.LOGGER.warn("Skipping invalid corpse inventory item during save: display={}, slot={}, item={}",display.getUUID(),i,item.getItem());
            list.add(i<previous.size()?previous.get(i).copy():new CompoundTag());
        }
        ItemStack visual = display.getItemStack().copy();
        CompoundTag root = visual.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (complete) CorpseInventoryCache.remember(display.getUUID(), inventory, list);
        else CorpseInventoryCache.forget(display.getUUID()); // Retry failed codecs, never cache a partial fallback as success.
        if (list.equals(root.get("body_part_inv_items"))) return;
        root.put("body_part_inv_items", list); visual.set(DataComponents.CUSTOM_DATA, CustomData.of(root)); display.setItemStack(visual);
    }
    private static void restoreInventory(ItemDisplay display) {
        if (!hasBinding(display.getItemStack())) return;
        CompoundTag root = display.getItemStack().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!root.contains("body_part_inv_items")) return;
        var inventory = NonNullList.withSize(9, ItemStack.EMPTY);
        ListTag list = root.getListOrEmpty("body_part_inv_items");
        for (int i = 0; i < Math.min(9, list.size()); i++) {
            CompoundTag value = list.getCompound(i).orElseGet(CompoundTag::new);
            if (!value.isEmpty()) inventory.set(i, ItemStack.CODEC.parse(display.level().registryAccess().createSerializationContext(NbtOps.INSTANCE), value).result().orElse(ItemStack.EMPTY));
        }
        BodyPartManager.BODY_PART_DISPLAY_INVENTORIES.put(display.getUUID(), inventory);
    }
    public static void discardPair(ServerLevel world, ItemDisplay display) {
        UUID interaction = BodyPartManager.DISPLAY_TO_INTERACTION.remove(display.getUUID());
        if (interaction != null) {
            BodyPartManager.INTERACTION_TO_DISPLAY.remove(interaction);
            Entity entity = world.getEntity(interaction); if (entity != null) entity.discard();
        }
        BodyPartManager.BODY_PART_DISPLAY_INVENTORIES.remove(display.getUUID()); display.discard();
    }
    public static boolean valid(ServerLevel world, ItemStack stack, String location) {
        CompoundTag b = binding(stack);
        if (!hasBinding(stack)) return true;
        return ForensicStore.get(world.getServer()).isCarrier(b.getStringOr("id", ""), b.getStringOr("part", "all"), b.getStringOr("token", ""), location);
    }
    public static void claim(ItemDisplay display) {
        CorpseLoadedIndex.track(display);
        markCleanupTags(display,null);
        if (!(display.level() instanceof ServerLevel world) || !hasBinding(display.getItemStack())) return;
        transition(world, display.getItemStack(), display.getUUID().toString());
        display.setItemStack(display.getItemStack().copy());
        PostmortemWounds.sync(display);
        BloodTraceService.track(display);
    }
    public static void transition(ServerLevel world, ItemStack stack, String location) {
        CompoundTag b = binding(stack);
        String token = UUID.randomUUID().toString();
        if (ForensicStore.get(world.getServer()).claimCarrier(b.getStringOr("id", ""), b.getStringOr("part", "all"), token, location)) {
            b.putString("token", token); setBinding(stack, b);
        }
    }
    public static void retire(ServerLevel world, ItemStack stack) {
        CompoundTag b = binding(stack);
        ForensicStore.get(world.getServer()).retireCarrier(b.getStringOr("id", ""), b.getStringOr("part", "all"));
    }

    public static List<String> inspect(ServerPlayer player, int entityId, String part) {
        return inspect(player,entityId,part,player.getEyePosition());
    }
    public static List<String> inspect(ServerPlayer player, int entityId, String part,Vec3 eye) {
        Vec3 rayDirection=player.getViewVector(1);
        if(part.equals("__open"))CorpseInspectionContext.clear(player.getUUID());
        if (!ForensicConfig.current.enabled || !player.isAlive() || player.isSpectator() || (!PARTS.contains(part) && !part.equals("__open"))) return List.of();
        if(part.equals("__open")&&(CorpseCarryService.isCarrying(player.getUUID())||com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseGrabController.status(player.getUUID())!=null))return List.of("release");
        ServerLevel world = (ServerLevel) player.level();
        Entity entity = world.getEntity(entityId);
        // The broad interaction box can cover empty space or overlap another body. Select the
        // nearest actual posed surface for every inspection entry point, including sneak-use.
        if(part.equals("__open")) {
            var from=eye;var to=from.add(player.getViewVector(1).scale(ForensicConfig.current.inspectionDistance));
            double nearest=Double.POSITIVE_INFINITY;ItemDisplay selected=null;
            for(var candidate:world.getEntitiesOfClass(ItemDisplay.class,new net.minecraft.world.phys.AABB(from,to).inflate(2),d->hasBinding(d.getItemStack()))) {
                var hit=CorpsePoseGeometry.pick(candidate,from,to);
                if(hit!=null&&hit.position().distanceToSqr(from)<nearest){nearest=hit.position().distanceToSqr(from);selected=candidate;}
            }
            entity=selected;
        }
        if (entity instanceof Interaction) {
            UUID id = BodyPartManager.INTERACTION_TO_DISPLAY.get(entity.getUUID());
            entity = id == null ? null : world.getEntity(id);
        }
        if (!(entity instanceof ItemDisplay display)) return List.of();
        if(!part.equals("__open")){
            var selection=CorpseInspectionContext.find(player,display,part);
            if(selection==null)return List.of("本次部位选择已失效，请重新打开检查轮盘");
            eye=selection.eye();rayDirection=selection.direction();
        }
        if(com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator.preparing(display))return List.of("姿态正在生成，请稍候再搜查");
        Vec3 target = display.position();
        if(CorpsePoseRecord.present(display.getItemStack())) {
            if(CorpsePoseRecord.read(CorpsePoseRecord.data(display.getItemStack())).isEmpty())return List.of("姿态版本不可用，请管理员检查");
            var hit=CorpsePoseGeometry.pick(display,eye,eye.add(rayDirection.scale(ForensicConfig.current.inspectionDistance)));
            if(hit==null)return List.of("请瞄准实际尸体表面");
            if(!part.equals("__open")&&!part.equals(hit.part()))return List.of("请瞄准所选身体部位再搜查");
            target=hit.position();
        }
        if (player.getEyePosition().distanceToSqr(target) > ForensicConfig.current.inspectionDistance * ForensicConfig.current.inspectionDistance) return List.of();
        if (world.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) return List.of();
        ItemStack stack = display.getItemStack();
        if (!hasBinding(stack)) return List.of("无可用伤情记录");
        if (!valid(world, stack, display.getUUID().toString())) return List.of();
        if (part.equals("__open")) {
            String aimed=binding(stack).getStringOr("part","all");
            if(aimed.equals("all")){
                var hit=CorpsePoseGeometry.pick(display,eye,eye.add(rayDirection.scale(ForensicConfig.current.inspectionDistance)));
                if(hit==null)return List.of("请瞄准实际尸体表面");aimed=hit.part();
            }
            boolean blocked=CorpsePoseRecord.read(CorpsePoseRecord.data(stack)).map(p->p.parts().size()==1&&!p.parts().containsKey("torso")).orElse(false)||player.getTags().contains("monvhua:no_corpse_drag")
                ||player.getMainHandItem().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monvhua","prevents_corpse_drag")))
                ||player.getOffhandItem().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monvhua","prevents_corpse_drag")));
            boolean detached=CorpsePoseRecord.read(CorpsePoseRecord.data(stack)).map(p->p.parts().size()==1&&!p.parts().containsKey("torso")).orElse(false);
            CorpseInspectionContext.remember(player,display,aimed,eye,rayDirection);
            return List.of("ready",aimed,detached?"pickup":blocked?"blocked":"allowed",Integer.toString(display.getId()));
        }
        CompoundTag b = binding(stack);
        if(CorpsePoseRecord.read(CorpsePoseRecord.data(stack)).map(p->!p.parts().containsKey(part)).orElse(false))return List.of("此载体不包含所选身体部位");
        if (!b.getStringOr("part", "all").equals("all") && !b.getStringOr("part", "").equals(part)) return List.of("此载体不包含所选身体部位");
        CompoundTag corpse = ForensicStore.get(player.getServer()).corpse(b.getStringOr("id", ""));
        List<String> lines = new ArrayList<>();
        for (CompoundTag h : InspectionRecords.strongest(corpse.getListOrEmpty(corpse.contains("inspection_hits") ? "inspection_hits" : "hits"), part, 3)) {
            String kinds = h.getStringOr("kinds", "unknown");
            String label = String.join("伴", Arrays.stream(kinds.split("\\+")).map(Forensics::kindLabel).toList());
            float amount = h.getFloatOr("amount", 0);
            String degree = amount < ForensicConfig.current.moderateThreshold ? "轻度" : amount < ForensicConfig.current.severeThreshold ? "中度" : "重度";
            String direction = switch (h.getStringOr("direction", "unknown")) { case "front" -> "前侧"; case "back" -> "后侧"; case "left" -> "左侧"; case "right" -> "右侧"; default -> "不明"; };
            String line = "看到" + label + "，" + degree + "；判断来向为" + direction + (h.getStringOr("precision", "unknown").equals("approximate") ? "（只能估算部位与方向）" : "（没有获得可靠的位置记录）");
            if (kinds.equals("cut") || kinds.equals("puncture")) line += "；估计深度为" + (amount < ForensicConfig.current.moderateThreshold ? "浅表" : amount < ForensicConfig.current.severeThreshold ? "较深" : "深部");
            if (h.getBooleanOr("death_trigger", false)) line += "；判断这可能是主要致命损伤";
            if(EvidenceClock.master(player)){String time=EvidenceClock.describe(h.getStringOr("event_time",""),corpse.getStringOr("death_time",""));if(!time.isEmpty())line+="；"+time;}
            lines.add((lines.isEmpty() ? "记录的最高伤害：" : "记录的伤害 " + (lines.size() + 1) + "：") + line);
        }
        List<CompoundTag> collected = InspectionRecords.strongest(corpse.getListOrEmpty(corpse.contains("inspection_hits") ? "inspection_hits" : "hits"), part, 3);
        ForensicStore.get(player.getServer()).collect(player.getUUID(), b.getStringOr("id", ""), part, collected);
        EvidenceSnapshots.observe(player, display, part);
        com.kuilunfuzhe.monvhua.features.forensics.cards.ClueCardService.onWoundsObserved(player,b.getStringOr("id", ""));
        if (lines.isEmpty()) lines.add("未在该部位记录到可定位伤情；这不代表完全没有损伤");
        if (com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTransferService.enabled()) {
            String slot = switch (part) { case "torso" -> "torso"; case "left_arm", "right_arm" -> "hands";
                case "left_leg" -> "left_sole"; case "right_leg" -> "right_sole"; default -> ""; };
            if (!slot.isEmpty() && com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTransferStore.get(player.getServer())
                    .visible(corpse.getStringOr("id", "") + "/" + slot) > 0) lines.add("看到该区域有接触形成的血液沾染；不能仅凭沾染确认身份");
        }
        return lines;
    }

    /** Read-only summary projection. Collection permissions can be tightened later without changing the UI packet. */
    public static List<String> summary(ServerPlayer player, String requestedCorpse, String part) {
        if (!ForensicConfig.current.enabled || !player.isAlive() || player.isSpectator()) return List.of();
        List<String> lines = new ArrayList<>();
        for (CompoundTag corpse : ForensicStore.get(player.getServer()).corpseSnapshots()) {
            String id = corpse.getStringOr("corpse_id", "");
            if (!requestedCorpse.isEmpty() && !requestedCorpse.equals(id)) continue;
            String name = corpse.getStringOr("name", "未知身份");
            List<CompoundTag> hits = ForensicStore.get(player.getServer()).collected(player.getUUID(), id, part);
            if (hits.isEmpty()) continue;
            lines.add("§e" + name + " §7[" + id.substring(0, Math.min(8, id.length())) + "]");
            for (CompoundTag hit : hits) {
                String kinds = hit.getStringOr("kinds", "unknown");
                lines.add("  " + kindLabel(kinds.split("\\+")[0]) + " / "
                        + hit.getFloatOr("amount", 0) + " / " + hit.getStringOr("direction", "不明")
                        + (hit.getBooleanOr("death_trigger", false) ? " / 疑似致命" : ""));
            }
        }
        return lines.isEmpty() ? List.of("还没有收集到该部位的线索") : lines;
    }
    public static String kindLabel(String kind) {
        return switch (kind) { case "cut" -> "切割伤"; case "puncture" -> "刺入伤"; case "blunt" -> "钝击伤"; case "burn" -> "烧伤"; case "other" -> "其他损伤（外伤特征不明）"; default -> "类型不明的损伤"; };
    }
}
