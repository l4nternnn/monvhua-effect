package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTraceService;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.features.carryentity.CarryManager;
import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Server-authoritative entity carrying for evidence corpses. The evidence item is never rebuilt. */
public final class CorpseCarryService {
    private static final Map<UUID, Session> BY_CARRIER = new HashMap<>();
    private static final Map<UUID, UUID> BY_DISPLAY = new HashMap<>();
    private static final Map<UUID, ItemDisplay> PENDING = new HashMap<>();
    private static final double FORWARD = 1.05;
    private static final double HEIGHT = 0.85;
    private static final double MAX_STEP = 0.65;
    private CorpseCarryService() {}

    private record Session(UUID carrier, UUID display, UUID interaction, String corpse, String part,
                           Vec3 lastSafe, String dimension, long poseRevision) {}

    public static void initialize() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ItemDisplay display && Forensics.hasBinding(display.getItemStack()) && !isCarried(display)) {
                var b = Forensics.binding(display.getItemStack());
                if (ForensicStore.get(world.getServer()).corpse(b.getStringOr("id", "")).contains("carry_recovery_" + b.getStringOr("part", "all"))) PENDING.put(display.getUUID(), display);
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            PENDING.remove(entity.getUUID());
            UUID carrier = BY_DISPLAY.get(entity.getUUID());
            Session s = carrier == null ? null : BY_CARRIER.get(carrier);
            if (s != null) {
                saveRecovery(world.getServer(), s);
                BY_DISPLAY.remove(s.display); BY_CARRIER.remove(carrier);
                if (entity instanceof ItemDisplay d) BloodTraceService.endCarry(d, null);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(CorpseCarryService::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Session s = BY_CARRIER.get(handler.player.getUUID());
            if (s != null) release(server, s, s.lastSafe, true);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Session s : List.copyOf(BY_CARRIER.values())) release(server, s, s.lastSafe, true);
        });
        AttackEntityCallback.EVENT.register((p, w, h, e, hit) -> isCarrying(p.getUUID()) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> { BY_CARRIER.clear(); BY_DISPLAY.clear(); PENDING.clear(); });
    }

    public static boolean isCarrying(UUID player) { return BY_CARRIER.containsKey(player)||com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseTransportController.carrying(player); }

    public static boolean isCarried(ItemDisplay display) {
        return display != null && (BY_DISPLAY.containsKey(display.getUUID()) || PENDING.containsKey(display.getUUID()) || com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseTransportController.held(display.getUUID()));
    }

    public static String handle(ServerPlayer player, int targetId, boolean release) {
        if(com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseTransportController.carrying(player.getUUID())){if(release){com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseTransportController.release(player.getUUID());return "已松开遗体";}return "请先放下遗体";}
        Session current = BY_CARRIER.get(player.getUUID());
        if (release) {
            if (current == null) return "你当前没有抱起遗体";
            release(player.getServer(), current, current.lastSafe, false);
            return PENDING.containsKey(current.display) ? "落点受阻，遗体等待安全恢复" : "已放下遗体";
        }
        if (current != null) {
            return "请使用放下遗体按钮或按键释放当前遗体";
        }
        if (!ForensicConfig.current.transfer.enabled || !ForensicConfig.current.transfer.carryEnabled) return "遗体搬运已停用";
        if (!com.kuilunfuzhe.monvhua.features.carryentity.CarryEffort.canMoveCorpse(player,
                com.kuilunfuzhe.monvhua.features.carryentity.CarryEffort.Mode.CARRY)) return "体力不足或不可用，无法抱起遗体";
        if (CarryManager.CARRIED_ENTITIES.containsKey(player) || CarryManager.CARRIED_BY.containsKey(player)
                || player.isPassenger() || !BodyHitGeometry.normalGravity(GravityMagic.getSurfaceGravityDirection(player))) return "当前状态不能搬运遗体";
        Entity target = player.level().getEntity(targetId);
        if (target instanceof Interaction interaction) {
            UUID displayId = BodyPartManager.INTERACTION_TO_DISPLAY.get(interaction.getUUID());
            target = displayId == null ? null : player.level().getEntity(displayId);
        }
        if (!(target instanceof ItemDisplay display) || !Forensics.hasBinding(display.getItemStack())) return "这不是可搬运的遗体";
        if (!(display.level() instanceof ServerLevel world) || !Forensics.valid(world, display.getItemStack(), display.getUUID().toString())) return "遗体载体已失效";
        if (com.kuilunfuzhe.monvhua.features.binding.PlayerBindingFeature.isCorpseBound(display.getUUID())) return "请先解开尸体拴绳";
        UUID linked = BodyPartManager.DISPLAY_TO_INTERACTION.get(display.getUUID());
        if (linked == null || !(world.getEntity(linked) instanceof Interaction)) return "遗体交互载体尚未加载，请稍后重试";
        if(com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator.pending(display))return "姿态正在生成，请稍候再搬运";
        if (isCarried(display) || BY_CARRIER.values().stream().anyMatch(s -> s.display.equals(display.getUUID()))) return "遗体正在被搬运";
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return "需要空出双手";
        if (player.distanceToSqr(display) > ForensicConfig.current.inspectionDistance * ForensicConfig.current.inspectionDistance) return "离遗体太远";
        if (world.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), display.position(),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType()
                != net.minecraft.world.phys.HitResult.Type.MISS) return "遗体被遮挡";
        // The ground anchor can be inside the visual body's floor clearance. Validate the raised destination instead.
        if (!safeTarget(world, player, display, desired(player))) return "当前位置没有足够空间搬起遗体";
        for (ServerPlayer viewer : world.players())
            if (viewer.containerMenu instanceof com.kuilunfuzhe.monvhua.screen.BodyPartScreenHandler screen
                    && screen.views(BodyPartManager.BODY_PART_DISPLAY_INVENTORIES.get(display.getUUID()))) viewer.closeContainer();
        var binding = Forensics.binding(display.getItemStack());
        Session session = new Session(player.getUUID(), display.getUUID(),
                BodyPartManager.DISPLAY_TO_INTERACTION.get(display.getUUID()), binding.getStringOr("id", ""),
                binding.getStringOr("part", "all"), display.position(), world.dimension().location().toString(), CorpsePoseRecord.data(display.getItemStack()).getLongOr("corpse_pose_revision",0));
        BY_CARRIER.put(player.getUUID(), session); BY_DISPLAY.put(display.getUUID(), player.getUUID());
        saveRecovery(player.getServer(), session);
        if(com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseResidentManager.contains(display.getUUID()))com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseResidentManager.remove(display.getUUID());
        BloodTraceService.beginCarry(display, player);
        move(world, player, display, session);
        return "已抱起遗体，移动时可能留下滴血";
    }

    /** Administrative deletion must not enqueue the removed body for carry recovery. */
    public static void forgetForCleanup(ItemDisplay display) {
        var id=display.getUUID();var carrier=BY_DISPLAY.remove(id);
        var session=carrier==null?null:BY_CARRIER.remove(carrier);
        PENDING.remove(id);
        BloodTraceService.endCarry(display,session==null?null:display.level().getServer().getPlayerList().getPlayer(session.carrier));
        if(Forensics.hasBinding(display.getItemStack())){
            var store=ForensicStore.get(display.level().getServer());var binding=Forensics.binding(display.getItemStack());
            store.corpse(binding.getStringOr("id","")).remove("carry_recovery_"+binding.getStringOr("part","all"));store.setDirty();
        }
    }
    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 == 0) for (ItemDisplay display : List.copyOf(PENDING.values())) {
            if (display.isRemoved()) { PENDING.remove(display.getUUID()); continue; }
            recover((ServerLevel)display.level(), display);
        }
        for (Session session : List.copyOf(BY_CARRIER.values())) {
            ServerPlayer player = server.getPlayerList().getPlayer(session.carrier);
            if (player == null || !(player.level() instanceof ServerLevel world)
                    || !world.dimension().location().toString().equals(session.dimension)
                    || !player.isAlive() || player.isSpectator() || player.isPassenger()
                    || !ForensicConfig.current.enabled || !ForensicConfig.current.transfer.enabled || !ForensicConfig.current.transfer.carryEnabled
                    || !BodyHitGeometry.normalGravity(GravityMagic.getSurfaceGravityDirection(player))) {
                release(server, session, session.lastSafe, true); continue;
            }
            Entity entity = world.getEntity(session.display);
            if (!(entity instanceof ItemDisplay display) || display.isRemoved()) { release(server, session, session.lastSafe, true); continue; }
            if (!Forensics.valid(world, display.getItemStack(), display.getUUID().toString()) || player.distanceToSqr(display) > 25) {
                release(server, session, session.lastSafe, true); continue;
            }
            if (player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
                move(world, player, display, session);
            } else release(server, session, session.lastSafe, false);
        }
    }

    private static void move(ServerLevel world, ServerPlayer player, ItemDisplay display, Session session) {
        Vec3 desired = desired(player);
        Vec3 previous = display.position();
        Vec3 delta = desired.subtract(previous);
        if (delta.lengthSqr() > MAX_STEP * MAX_STEP) desired = previous.add(delta.normalize().scale(MAX_STEP));
        if (!safeTarget(world, player, display, desired)) return;
        // Substeps prevent a narrow obstacle being skipped between two clear endpoints.
        for (double t = .2; t < 1; t += .2) if (!safeTarget(world, player, display, previous.lerp(desired, t))) return;
        UUID interactionId = session.interaction;
        if (interactionId != null && world.getEntity(interactionId) instanceof Interaction interaction)
            interaction.setPos(desired.add(interaction.position().subtract(previous)));
        display.setPos(desired);
        BloodTraceService.moved(display, previous, desired, player);
        var landing = com.kuilunfuzhe.monvhua.features.forensics.blood.BloodSurfaceProjection.cast(world, desired, desired.add(0, -3, 0), display);
        if (landing != null && landing.getDirection() == net.minecraft.core.Direction.UP) {
            Vec3 ground = landing.getLocation().add(0, .05, 0);
            if(CorpsePoseRecord.present(display.getItemStack())) {
                var data=CorpsePoseRecord.data(display.getItemStack());
                double bottom=CorpsePoseGeometry.surfaces(display,data).stream().mapToDouble(s->CorpsePoseGeometry.bounds(s).minY).min().orElse(0);
                ground=landing.getLocation().add(0,.01-bottom,0);
                if(!CorpsePoseGeometry.supported(world,display,data,ground))return;
            }
            if (safeTarget(world, player, display, ground)) {
                Session next = new Session(session.carrier, session.display, session.interaction, session.corpse, session.part, ground, session.dimension, session.poseRevision);
                BY_CARRIER.put(player.getUUID(), next); saveRecovery(world.getServer(), next);
            }
        }
    }

    private static Vec3 desired(ServerPlayer player) {
        double yaw = Math.toRadians(player.getYRot());
        return player.position().add(-Math.sin(yaw) * FORWARD, HEIGHT, Math.cos(yaw) * FORWARD);
    }

    private static boolean safeTarget(ServerLevel world, ServerPlayer carrier, ItemDisplay display, Vec3 pos) {
        if(CorpsePoseRecord.present(display.getItemStack())) {
            var data=CorpsePoseRecord.data(display.getItemStack());
            return CorpsePoseRecord.read(data).isPresent()&&CorpsePoseGeometry.clear(world,display,data,pos);
        }
        AABB box = new AABB(pos.x - .75, pos.y + .01, pos.z - .75, pos.x + .75, pos.y + .55, pos.z + .75);
        return world.hasChunkAt(net.minecraft.core.BlockPos.containing(pos))
                && !world.getBlockCollisions(carrier, box).iterator().hasNext();
    }

    private static boolean supported(ItemDisplay display,Vec3 pos) {
        return !CorpsePoseRecord.present(display.getItemStack()) || CorpsePoseGeometry.supported((ServerLevel)display.level(),display,CorpsePoseRecord.data(display.getItemStack()),pos);
    }

    private static void release(MinecraftServer server, Session session, Vec3 preferred, boolean recovery) {
        ServerPlayer player = server.getPlayerList().getPlayer(session.carrier);
        ServerLevel world = server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse(session.dimension)));
        Entity entity = world == null ? null : world.getEntity(session.display);
        if (entity instanceof ItemDisplay display) {
            Vec3 pos = preferred;
            if (CorpsePoseRecord.data(display.getItemStack()).getLongOr("corpse_pose_revision",0)!=session.poseRevision
                    || !safeTarget(world, player, display, pos) || !supported(display,pos)) {
                saveRecovery(server, session); PENDING.put(display.getUUID(), display);
                BY_CARRIER.remove(session.carrier); BY_DISPLAY.remove(session.display);
                BloodTraceService.endCarry(display, player);
                if (player != null) player.displayClientMessage(net.minecraft.network.chat.Component.literal("安全落点受阻，遗体保留原位并等待恢复"), true);
                return;
            }
            if (session.interaction != null && world.getEntity(session.interaction) instanceof Interaction interaction)
                interaction.setPos(pos.add(interaction.position().subtract(display.position())));
            display.setPos(pos);
            BloodTraceService.endCarry(display, player);
            ForensicStore.get(server).corpse(session.corpse).remove("carry_recovery_" + session.part);
            ForensicStore.get(server).setDirty();
        }
        BY_CARRIER.remove(session.carrier); BY_DISPLAY.remove(session.display);
        if (player != null && !recovery) player.displayClientMessage(net.minecraft.network.chat.Component.literal("遗体已释放"), true);
    }

    private static void saveRecovery(MinecraftServer server, Session s) {
        CompoundTag n = new CompoundTag(); n.putString("display", s.display.toString()); n.putString("dimension", s.dimension);
        n.putLong("pose_revision",s.poseRevision);
        n.putDouble("x", s.lastSafe.x); n.putDouble("y", s.lastSafe.y); n.putDouble("z", s.lastSafe.z);
        ForensicStore.get(server).corpse(s.corpse).put("carry_recovery_" + s.part, n); ForensicStore.get(server).setDirty();
    }
    private static void recover(ServerLevel world, ItemDisplay display) {
        if (!Forensics.valid(world, display.getItemStack(), display.getUUID().toString())) { PENDING.remove(display.getUUID()); return; }
        var b = Forensics.binding(display.getItemStack()); var fs = ForensicStore.get(world.getServer());
        var corpse = fs.corpse(b.getStringOr("id", "")); String key = "carry_recovery_" + b.getStringOr("part", "all");
        var n = corpse.getCompoundOrEmpty(key);
        if (!n.getStringOr("display", "").equals(display.getUUID().toString())) { PENDING.remove(display.getUUID()); return; }
        if(n.getLongOr("pose_revision",0)!=CorpsePoseRecord.data(display.getItemStack()).getLongOr("corpse_pose_revision",0))return;
        Vec3 pos = new Vec3(n.getDoubleOr("x", display.getX()), n.getDoubleOr("y", display.getY()), n.getDoubleOr("z", display.getZ()));
        if (!safeTarget(world, null, display, pos) || !supported(display,pos)) return;
        UUID interactionId = BodyPartManager.DISPLAY_TO_INTERACTION.get(display.getUUID());
        if (interactionId == null || !(world.getEntity(interactionId) instanceof Interaction interaction)) return;
        interaction.setPos(pos.add(interaction.position().subtract(display.position())));
        display.setPos(pos); corpse.remove(key); fs.setDirty(); PENDING.remove(display.getUUID()); BloodTraceService.track(display);
    }

}
