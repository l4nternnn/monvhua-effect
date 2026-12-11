package com.kuilunfuzhe.monvhua.features.evil_eyes.server;

import com.kuilunfuzhe.monvhua.features.evil_eyes.ViewingModeBlocker;
import com.kuilunfuzhe.monvhua.features.evil_eyes.WallEyeSurface;
import com.kuilunfuzhe.monvhua.features.forensics.CorpseLoadedIndex;
import com.kuilunfuzhe.monvhua.features.paint.PaintOverlayStore;
import com.kuilunfuzhe.monvhua.features.paint.PaintSurface;
import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyeJournalPackets.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class WallEyeJournal {
    private static final int HISTORY = 6000;
    private static final Map<UUID, Journal> JOURNALS = new HashMap<>();
    private record Discovery(int kind, BlockPos position, Direction face, int time) {}
    private record PaintSeen(long revision, int time) {}
    private record Group(int start, int last, boolean announced) {}
    private static final class Journal {
        final ServerLevel level;
        final Map<UUID, Group> groups = new HashMap<>();
        final Map<UUID, Integer> corpses = new HashMap<>();
        final Map<PaintOverlayStore.FaceKey, PaintSeen> paints = new HashMap<>();
        final LinkedHashMap<UUID, Discovery> discoveries = new LinkedHashMap<>();
        int lastGroup = -HISTORY;
        int nextAction;
        Journal(ServerLevel level) { this.level = level; }
    }
    record Eye(UUID id, WallEyeSurface surface, int kind, int expiry, WallEyeSurface partner) {}

    private WallEyeJournal() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(Commands.literal("monvhua-wall-eye-journal")
                        .then(Commands.argument("eye", UuidArgument.uuid()).executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (open(player, UuidArgument.getUuid(context, "eye"))) return 1;
                            player.displayClientMessage(Component.translatable("journal.monvhua.link_unavailable"), false);
                            return 0;
                        }))));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> clear(handler.getPlayer()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOURNALS.clear());
        ServerPlayNetworking.registerGlobalReceiver(Action.ID, (packet, context) -> action(context.player(), packet));
    }

    static void clear(ServerPlayer player) { JOURNALS.remove(player.getUUID()); }

    private static Journal state(ServerPlayer player) {
        return JOURNALS.compute(player.getUUID(), (id, old) ->
                old == null || old.level != player.level() ? new Journal(player.level()) : old);
    }

    public static boolean open(ServerPlayer owner, UUID selected) {
        if (ServerPlayNetworking.canSend(owner, View.ID)
                && WallEyeManager.eligible(owner) && !ViewingModeBlocker.isViewing(owner)
                && (selected == null || state(owner).discoveries.containsKey(selected)
                && WallEyeManager.journalEyes(owner).stream().anyMatch(eye -> eye.id.equals(selected)))) {
            send(owner, true, selected);
            return true;
        }
        return false;
    }

    private static void action(ServerPlayer owner, Action packet) {
        if (!WallEyeManager.eligible(owner) || ViewingModeBlocker.isViewing(owner)) return;
        Journal journal = state(owner);
        int now = owner.getServer().getTickCount();
        if (now < journal.nextAction) return;
        journal.nextAction = now + 4;
        UUID eye = packet.eye();
        switch (packet.operation()) {
            case REFRESH -> send(owner, false, null);
            case DELETE -> {
                WallEyeManager.deleteJournalEye(owner, eye);
                journal.discoveries.remove(eye);
                send(owner, false, null);
            }
            case WATCH -> {
                if (eye != null) {
                    ServerPlayer host = owner.getServer().getPlayerList().getPlayer(eye);
                    if (host != null) CameraWatchManager.startWatchingParasite(owner, host);
                }
            }
        }
    }

    private static void send(ServerPlayer owner, boolean open, UUID selected) {
        if (!ServerPlayNetworking.canSend(owner, View.ID)) return;
        var journal = state(owner);
        int now = owner.getServer().getTickCount();
        Map<UUID, Row> rows = new HashMap<>();
        for (Eye eye : WallEyeManager.journalEyes(owner)) {
            Discovery d = journal.discoveries.get(eye.id);
            rows.put(eye.id, new Row(eye.id, eye.surface.block(), eye.kind, (eye.expiry - now + 19) / 20,
                    d == null ? 0 : 1, d == null ? null : d.position, eye.partner == null ? null : eye.partner.block(),
                    d == null ? null : d.face));
        }
        WallEyeParasites.appendJournalRows(owner, now, rows);
        var sorted = rows.values().stream().sorted(Comparator
                .<Row>comparingInt(row -> -Optional.ofNullable(journal.discoveries.get(row.eye())).map(Discovery::time).orElse(-1))
                .thenComparingInt(Row::kind)
                .thenComparingDouble(row -> owner.distanceToSqr(Vec3.atCenterOf(row.position())))
                .thenComparing(Row::eye)).limit(512).toList();
        ServerPlayNetworking.send(owner, new View(open, rows.containsKey(selected) ? selected : null, sorted));
    }

    static void scan(ServerPlayer owner, List<Eye> eyes, int radius, int now, int interval) {
        Journal journal = state(owner);
        Set<UUID> liveEyes = new HashSet<>();
        for (Eye eye : eyes) liveEyes.add(eye.id);
        journal.discoveries.keySet().retainAll(liveEyes);
        journal.corpses.values().removeIf(time -> now - time >= HISTORY);
        journal.paints.values().removeIf(seen -> now - seen.time >= HISTORY);
        journal.groups.values().removeIf(group -> now - group.last > interval);
        if (eyes.isEmpty()) return;
        var corpses = CorpseLoadedIndex.snapshot().stream()
                .filter(body -> body.level() == owner.level() && !body.isRemoved()).toList();
        Map<UUID, Boolean> visible = new HashMap<>();
        PaintOverlayStore paints = PaintOverlayStore.get(owner.level());
        Map<ChunkPos, List<PaintOverlayStore.FaceKey>> nearbyPaint = new HashMap<>();
        for (Eye eye : eyes) {
            if (journal.discoveries.containsKey(eye.id)) continue;
            Vec3 from = eye.surface.camera();
            for (var body : corpses) {
                if (journal.corpses.containsKey(body.getUUID())) continue;
                Vec3 target = body.getBoundingBox().getCenter();
                if (eyeSees(owner, eye, target, radius) && !visible.computeIfAbsent(body.getUUID(),
                        id -> ownerSees(owner, target))) {
                    journal.corpses.put(body.getUUID(), now);
                    discover(owner, journal, eye.id, new Discovery(1, BlockPos.containing(target), null, now));
                    break;
                }
            }
            if (journal.discoveries.containsKey(eye.id)) continue;
            ChunkPos chunk = new ChunkPos(eye.surface.block());
            for (var paint : nearbyPaint.computeIfAbsent(chunk,
                    key -> paints.getPaintedFacesNear(key, (radius + 15) / 16))) {
                long revision = paints.faceRevision(paint.pos(), paint.face());
                PaintSeen seen = journal.paints.get(paint);
                if (revision == 0 || seen != null && seen.revision == revision) continue;
                Vec3 normal = PaintSurface.normal(paint.face());
                Vec3 target = Vec3.atCenterOf(paint.pos()).add(normal.scale(.501));
                if (from.subtract(target).dot(normal) <= 0 || !eyeSees(owner, eye, target, radius)) continue;
                boolean ownerCanSee = owner.getEyePosition().subtract(target).dot(normal) > 0
                        && ownerSees(owner, target);
                if (ownerCanSee) continue;
                journal.paints.put(paint, new PaintSeen(revision, now));
                discover(owner, journal, eye.id, new Discovery(3, paint.pos(), paint.face(), now));
                break;
            }
            if (journal.discoveries.containsKey(eye.id)) continue;
            List<BlockPos> players = new ArrayList<>();
            for (ServerPlayer target : owner.level().getEntitiesOfClass(ServerPlayer.class,
                    new AABB(from, from).inflate(radius), p -> p != owner && WallEyeManager.targetEligible(p))) {
                Vec3 position = target.getEyePosition();
                if (!eyeSees(owner, eye, position, radius)
                        || visible.computeIfAbsent(target.getUUID(), id -> ownerSees(owner, position))) continue;
                players.add(target.blockPosition());
            }
            if (players.size() < 6) {
                journal.groups.remove(eye.id);
                continue;
            }
            Group group = journal.groups.getOrDefault(eye.id, new Group(now, now, false));
            boolean announced = group.announced;
            if (!announced && now - group.start >= 200 && now - journal.lastGroup >= 200) {
                announced = true;
                journal.lastGroup = now;
                BlockPos snapshot = players.get(owner.level().random.nextInt(players.size()));
                discover(owner, journal, eye.id, new Discovery(2, snapshot, null, now));
            }
            journal.groups.put(eye.id, new Group(group.start, now, announced));
        }
    }

    private static boolean eyeSees(ServerPlayer owner, Eye eye, Vec3 target, int radius) {
        Vec3 from = eye.surface.camera();
        Vec3 offset = target.subtract(from);
        return offset.lengthSqr() <= radius * radius && offset.dot(eye.surface.normal()) > 0
                && clearRay(owner, from, target);
    }

    private static boolean ownerSees(ServerPlayer owner, Vec3 target) {
        Vec3 from = owner.getEyePosition();
        Vec3 offset = target.subtract(from);
        return offset.lengthSqr() <= 64 * 64 && owner.getLookAngle().dot(offset.normalize()) >= 0.5
                && clearRay(owner, from, target);
    }

    private static boolean clearRay(ServerPlayer owner, Vec3 from, Vec3 target) {
        ServerLevel world = owner.level();
        // Never load chunks for a scan.
        return WallEyeManager.loadedBetween(world, from, target)
                && world.clip(new ClipContext(from, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, owner)).getType() == HitResult.Type.MISS;
    }

    private static void discover(ServerPlayer owner, Journal journal, UUID eye, Discovery discovery) {
        journal.discoveries.remove(eye);
        journal.discoveries.put(eye, discovery);
        if (journal.discoveries.size() > 64) journal.discoveries.pollFirstEntry();
        var message = Component.translatable("journal.monvhua.alert");
        var link = Component.translatable("journal.monvhua.here").withStyle(style -> style
                .withUnderlined(true).withColor(ChatFormatting.GOLD)
                .withClickEvent(new ClickEvent.RunCommand("/monvhua-wall-eye-journal " + eye)));
        message.append(Component.translatable("journal.monvhua.link", link));
        message.append(Component.translatable("journal.monvhua.sneak"));
        owner.displayClientMessage(message, false);
    }
}
