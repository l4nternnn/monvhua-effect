package com.kuilunfuzhe.monvhua.features.forensics.blood;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class BloodTransferService {
    public static final String ITEM_REF = "monvhua:blood_residue";
    private static final Map<UUID, Step> STEPS = new HashMap<>();
    private static final Map<UUID, Long> PICKUPS = new HashMap<>();
    private record Step(Vec3 position, String dimension, double distance, boolean left, long time) {}
    private BloodTransferService() {}
    public static boolean enabled() { return BloodRules.enabled() && ForensicConfig.current.transfer.enabled; }
    public static boolean generating() { return enabled() && BloodRules.generating() && ForensicConfig.current.transfer.contactTransfer; }
    public static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(s -> BloodTraceService.safe(() -> tick(s)));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { STEPS.clear(); PICKUPS.clear(); });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> { STEPS.remove(h.player.getUUID()); PICKUPS.remove(h.player.getUUID()); });
    }
    public static String holder(ServerPlayer p, String slot) {
        return ForensicStore.get(p.getServer()).life(p.getUUID()).getStringOr("id", "") + "/" + slot;
    }
    public static String itemRef(ItemStack stack) { return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr(ITEM_REF, ""); }
    public static boolean stained(ItemStack stack) { return !itemRef(stack).isEmpty(); }
    public static String prepareWeapon(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty() || stack.getMaxStackSize() != 1 || stack.getCount() != 1) return "";
        String id = itemRef(stack);
        if (!id.isEmpty() && BloodTransferStore.get(p.getServer()).record(id).isEmpty()) return "";
        if (id.isEmpty()) id = UUID.randomUUID().toString();
        if (!BloodTransferStore.get(p.getServer()).reserve(id)) return "";
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.putString(ITEM_REF, id); stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data)); return id;
    }
    public static void deposit(MinecraftServer server, String event, String source, int amount) {
        if (!generating() || amount <= 0) return;
        long now = BloodTraceService.now(server);
        BloodTransferStore.get(server).add(event, source, amount, now + ForensicConfig.current.transfer.wetTicks, now, event);
    }
    public static void contact(ItemDisplay display, ServerPlayer player) {
        if (!generating() || player == null || !(display.level() instanceof ServerLevel world)) return;
        var b = Forensics.binding(display.getItemStack());
        if (!Forensics.valid(world, display.getItemStack(), display.getUUID().toString())) return;
        var fs = ForensicStore.get(player.getServer()); var corpse = fs.corpse(b.getStringOr("id", ""));
        var ledger = corpse.getCompoundOrEmpty("blood"); String part = b.getStringOr("part", "all");
        long now = BloodTraceService.now(player.getServer());
        if (!BloodRules.active(ledger, now)) return;
        var store = BloodTransferStore.get(player.getServer());
        for (String slot : List.of("hands", "torso")) {
            String target = holder(player, slot);
            if (BloodRules.remaining(ledger, part) <= 0 || store.visible(target) >= 8) continue;
            if (store.add(target, corpse.getStringOr("id", "mixed"), 1,
                    Math.min(now + ForensicConfig.current.transfer.wetTicks, ledger.getLongOr("pool_start", now) + ForensicConfig.current.blood.poolTicks), now)) {
                BloodRules.consume(ledger, part, 1); fs.setDirty();
            }
        }
    }
    public static List<String> inspect(ServerPlayer viewer, ServerPlayer target) {
        if (!enabled() || !viewer.isAlive() || viewer.isSpectator() || viewer.level() != target.level()
                || viewer.distanceToSqr(target) > ForensicConfig.current.inspectionDistance * ForensicConfig.current.inspectionDistance) return List.of();
        var world = (ServerLevel)viewer.level();
        if (viewer != target && world.clip(new net.minecraft.world.level.ClipContext(viewer.getEyePosition(), target.getEyePosition(),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, viewer)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) return List.of();
        List<String> lines = new ArrayList<>(); var store = BloodTransferStore.get(viewer.getServer());
        String[] slots = {"hands", "torso", "left_sole", "right_sole"}, labels = {"手部", "衣物", "左鞋底", "右鞋底"};
        for (int i = 0; i < slots.length; i++) if (store.visible(holder(target, slots[i])) > 0) lines.add("我看到" + labels[i] + "存在血液沾染；我不能仅凭此确定接触方式");
        {
            if (store.visible(itemRef(target.getMainHandItem())) > 0) lines.add("主手物品存在血液残留");
            if (store.visible(itemRef(target.getOffhandItem())) > 0) lines.add("副手物品存在血液残留");
        }
        return lines.isEmpty() ? List.of("未发现可检查的血液沾染") : lines;
    }
    private static void tick(MinecraftServer server) {
        if (!enabled()) { STEPS.clear(); return; }
        var config = ForensicConfig.current.transfer;
        if (server.getTickCount() % config.sampleTicks != 0) return;
        long now = BloodTraceService.now(server); var store = BloodTransferStore.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) { STEPS.remove(player.getUUID()); continue; }
            ServerLevel world = (ServerLevel)player.level(); Vec3 pos = player.position(); String dimension = world.dimension().location().toString();
            Step previous = STEPS.get(player.getUUID());
            if (previous == null || !previous.dimension.equals(dimension) || previous.position.distanceTo(pos) > config.discontinuityDistance) {
                STEPS.put(player.getUUID(), new Step(pos, dimension, 0, true, now)); continue;
            }
            double distance = previous.distance + previous.position.subtract(pos).horizontalDistance(); boolean left = previous.left;
            if (!player.onGround() || player.isPassenger() || !BodyHitGeometry.normalGravity(com.kuilunfuzhe.monvhua.features.gravity.GravityMagic.getSurfaceGravityDirection(player))) {
                STEPS.put(player.getUUID(), new Step(pos, dimension, 0, left, now)); continue;
            }
            if (generating()) {
                var landing = BloodSurfaceProjection.cast(world, pos.add(0, .15, 0), pos.add(0, -.25, 0), player);
                if (landing != null && landing.getDirection() == Direction.UP) {
                    BloodTraceService.validate(world, landing.getBlockPos());
                    if (now - PICKUPS.getOrDefault(player.getUUID(), now - 20) >= 20) {
                        for (var entry : BloodTraceStore.get(world).at(landing.getBlockPos()).stream().limit(8).toList()) {
                            if (entry.patch().kind() >= 3 || BloodVisibility.density(entry.patch(),landing.getLocation()) < 1 || BloodVisibility.painted(world,entry.patch(),landing.getLocation()) || entry.patch().face() != Direction.UP || !entry.patch().covers(landing.getLocation())) continue;
                            if (store.transfer(entry.event(), holder(player, left ? "left_sole" : "right_sole"), 2, config.soleCapacity, now) > 0) {
                                PICKUPS.put(player.getUUID(), now); break;
                            }
                        }
                    }
                    if (config.footprints && distance >= config.stepDistance && now - previous.time >= 5) {
                        String sole = holder(player, left ? "left_sole" : "right_sole");
                        if (store.available(sole, now) > 0) {
                            Vec3 delta = pos.subtract(previous.position);
                            double angle = Math.atan2(delta.z, delta.x);
                            long seed = ((long)Math.round((angle + Math.PI) / (2 * Math.PI) * 65535) & 65535L) | (left ? 1L << 16 : 0);
                            Vec3 foot = pos.add(-Math.sin(angle) * (left ? .12 : -.12), 0, Math.cos(angle) * (left ? .12 : -.12));
                            var footHit = BloodSurfaceProjection.cast(world, foot.add(0, .15, 0), foot.add(0, -.25, 0), player);
                            if (footHit == null || footHit.getDirection() != Direction.UP) {
                                STEPS.put(player.getUUID(), new Step(pos, dimension, 0, !left, now)); continue;
                            }
                            BloodPatch base = BloodSurfaceProjection.impact(footHit, .16f, seed);
                            BloodPatch patch = new BloodPatch(base.id(), base.pos(), base.face(), base.u(), base.v(), base.radius(), 3, seed, 1);
                            if (BloodTraceStore.get(world).submit(new BloodTraceStore.Entry(patch, store.sourceSummary(sole, now), UUID.randomUUID().toString(), world.getBlockState(patch.pos()).toString(), true))) store.consume(sole, 1, now);
                        }
                        distance = 0; left = !left;
                        STEPS.put(player.getUUID(), new Step(pos, dimension, distance, left, now)); continue;
                    }
                }
            }
            // Body contamination is synchronized as an independent front-surface layer.
            // Existing weapon residue remains inspectable; no new cleaning-tool contamination is created.
            STEPS.put(player.getUUID(), new Step(pos, dimension, Math.min(distance, 3), left, previous.time));
        }
    }
}
