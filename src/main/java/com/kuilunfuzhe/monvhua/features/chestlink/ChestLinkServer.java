package com.kuilunfuzhe.monvhua.features.chestlink;

import com.kuilunfuzhe.monvhua.item.chestlink.ChestLinkItem;
import com.kuilunfuzhe.monvhua.network.chestlink.ChestLinkMappingsS2CPacket;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import java.util.ArrayList;
import java.util.List;

/** Server-owned entrance lookup and client mapping synchronization. */
public final class ChestLinkServer {
    private static final org.slf4j.Logger LOGGER = com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER;

    private ChestLinkServer() {}

    public static void initialize() {
        UseBlockCallback.EVENT.register(ChestLinkServer::handleEmptyHandEntrance);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
            ChestLinkItem.migrateLegacyMappings(handler.player);
            sync(handler.player);
        }));
    }

    private static InteractionResult handleEmptyHandEntrance(Player player, Level world, InteractionHand hand, BlockHitResult hit) {
        if (world.isClientSide() || player.isShiftKeyDown() || !(player instanceof ServerPlayer serverPlayer)
                || !(world instanceof ServerLevel serverWorld)
                || !world.getBlockState(hit.getBlockPos()).is(Blocks.CHEST)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty() || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return InteractionResult.PASS;
        ChestLinkStore.Endpoint entrance = new ChestLinkStore.Endpoint(world.dimension().location().toString(), hit.getBlockPos().immutable());
        ChestLinkStore.Mapping mapping = ChestLinkStore.get(serverPlayer.getServer()).find(entrance).orElse(null);
        if (mapping == null) return InteractionResult.PASS;
        if (!(serverWorld.getBlockEntity(hit.getBlockPos()) instanceof ChestBlockEntity)) return InteractionResult.PASS;
        LOGGER.info("[ChestLink] empty-hand entrance player={} entrance={} source={}", serverPlayer.getName().getString(), entrance.pos(), mapping.source().pos());
        return ChestLinkItem.openSource(serverPlayer, mapping.source());
    }

    public static void sync(ServerPlayer player) {
        if (player == null || player.getServer() == null || !ServerPlayNetworking.canSend(player, ChestLinkMappingsS2CPacket.ID)) return;
        for (ChestLinkMappingsS2CPacket packet : packets(ChestLinkStore.get(player.getServer()))) ServerPlayNetworking.send(player, packet);
    }

    public static void syncAll(MinecraftServer server) {
        if (server == null) return;
        List<ChestLinkMappingsS2CPacket> packets = packets(ChestLinkStore.get(server));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(player, ChestLinkMappingsS2CPacket.ID)) {
                for (ChestLinkMappingsS2CPacket packet : packets) ServerPlayNetworking.send(player, packet);
            }
        }
    }

    private static List<ChestLinkMappingsS2CPacket> packets(ChestLinkStore store) {
        ArrayList<ChestLinkMappingsS2CPacket.Entry> entries = new ArrayList<>();
        for (ChestLinkStore.Mapping mapping : store.all()) {
            entries.add(new ChestLinkMappingsS2CPacket.Entry(
                    mapping.entrance().dimension(), mapping.entrance().pos().getX(), mapping.entrance().pos().getY(), mapping.entrance().pos().getZ(),
                    mapping.source().dimension(), mapping.source().pos().getX(), mapping.source().pos().getY(), mapping.source().pos().getZ()));
        }
        if (entries.isEmpty()) return List.of(new ChestLinkMappingsS2CPacket(true, List.of()));
        ArrayList<ChestLinkMappingsS2CPacket> packets = new ArrayList<>();
        for (int start = 0; start < entries.size(); start += 128) {
            packets.add(new ChestLinkMappingsS2CPacket(start == 0, List.copyOf(entries.subList(start, Math.min(start + 128, entries.size())))));
        }
        return packets;
    }
}
