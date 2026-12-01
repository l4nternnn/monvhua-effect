package com.kuilunfuzhe.monvhua.item.chestlink;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.kuilunfuzhe.monvhua.network.chestlink.ChestLinkStateS2CPacket;
import com.kuilunfuzhe.monvhua.features.chestlink.ChestLinkStore;
import com.kuilunfuzhe.monvhua.features.chestlink.ChestLinkServer;

/** Server-authoritative chest binding and remote chest access. */
public final class ChestLinkItem extends Item {
    private static final org.slf4j.Logger LOGGER = com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER;
    private static final java.util.Map<java.util.UUID, Long> LAST_INTERACTION = new java.util.HashMap<>();
    static final String DIMENSION = "monvhua_link_dimension";
    static final String X = "monvhua_link_x";
    static final String Y = "monvhua_link_y";
    static final String Z = "monvhua_link_z";
    static final String MAPPED_TARGET_DIMENSION = "monvhua_mapped_target_dimension";
    static final String MAPPED_TARGET_X = "monvhua_mapped_target_x";
    static final String MAPPED_TARGET_Y = "monvhua_mapped_target_y";
    static final String MAPPED_TARGET_Z = "monvhua_mapped_target_z";
    static final String MAPPED_SOURCE_DIMENSION = "monvhua_mapped_source_dimension";
    static final String MAPPED_SOURCE_X = "monvhua_mapped_source_x";
    static final String MAPPED_SOURCE_Y = "monvhua_mapped_source_y";
    static final String MAPPED_SOURCE_Z = "monvhua_mapped_source_z";
    static final String HIGHLIGHT = "monvhua_highlight";

    public ChestLinkItem(Properties settings) { super(settings); }

    public static void registerInteraction() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_INTERACTION.remove(handler.player.getUUID()));
    }

    @Override
    public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        return onUseBlock(context.getPlayer(), context.getLevel(), context.getHand(),
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), false));
    }

    @Override
    public InteractionResult use(Level world, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!world.isClientSide() && player.isShiftKeyDown()) {
            CompoundTag data = getData(stack);
            if (hasPending(data) || hasMapping(data)) {
                clearAllData(stack);
                player.displayClientMessage(Component.translatable("item.monvhua.chest_link.cleared"), true);
                LOGGER.info("[ChestLink] cleared pending and mapped bindings player={}", player.getName().getString());
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (!world.isClientSide() && !player.isShiftKeyDown()) {
            toggleHighlight(stack);
            player.displayClientMessage(Component.translatable(isHighlightEnabled(stack)
                    ? "item.monvhua.chest_link.highlight_on"
                    : "item.monvhua.chest_link.highlight_off"), true);
            LOGGER.info("[ChestLink] highlight toggled player={} enabled={}", player.getName().getString(), isHighlightEnabled(stack));
            return InteractionResult.SUCCESS;
        }
        return player.isShiftKeyDown() ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    private static InteractionResult onUseBlock(Player player, Level world, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof ChestLinkItem)) return InteractionResult.PASS;
        LOGGER.info("[ChestLink] use player={} side={} hand={} sneaking={} target={} itemData={}",
                player.getName().getString(), world.isClientSide() ? "client" : "server", hand, player.isShiftKeyDown(), hit.getBlockPos(), getData(stack));
        // Reserve sneaking chest clicks for binding. Ordinary chest clicks are consumed without opening vanilla UI.
        if (!world.getBlockState(hit.getBlockPos()).is(net.minecraft.world.level.block.Blocks.CHEST)) return InteractionResult.PASS;
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer) || !(world instanceof ServerLevel serverWorld)) return InteractionResult.FAIL;
        if (!player.isShiftKeyDown()) {
            LOGGER.info("[ChestLink] chest click ignored player={} pos={} reason=not_sneaking", serverPlayer.getName().getString(), hit.getBlockPos());
            return InteractionResult.SUCCESS;
        }
        long now = serverWorld.getGameTime();
        Long previous = LAST_INTERACTION.put(serverPlayer.getUUID(), now);
        if (previous != null && now - previous < 3L) return InteractionResult.SUCCESS;
        BlockPos clicked = hit.getBlockPos().immutable();
        if (!(serverWorld.getBlockEntity(clicked) instanceof ChestBlockEntity)) return InteractionResult.FAIL;
        CompoundTag data = getData(stack);
        ChestLinkStore store = ChestLinkStore.get(serverPlayer.getServer());
        if (migrateLegacyMapping(serverPlayer, stack, data, store)) ChestLinkServer.syncAll(serverPlayer.getServer());
        if (data.getInt(X).isEmpty()) {
            if (hasMapping(data)) {
                LOGGER.info("[ChestLink] replacing permanent mapping with new pending source player={} oldTarget={}",
                        serverPlayer.getName().getString(), mappingTargetPos(data));
                removeMapping(data);
            }
            data.putString(DIMENSION, world.dimension().location().toString());
            data.putInt(X, clicked.getX()); data.putInt(Y, clicked.getY()); data.putInt(Z, clicked.getZ());
            setData(stack, data);
            LOGGER.info("[ChestLink] bound source player={} dimension={} pos={}", serverPlayer.getName().getString(), dimensionName(world), clicked);
            serverPlayer.displayClientMessage(Component.translatable("item.monvhua.chest_link.first_bound"), true);
            return InteractionResult.SUCCESS;
        }
        String dimension = data.getString(DIMENSION).orElse("");
        BlockPos sourcePos = new BlockPos(data.getInt(X).orElse(Integer.MIN_VALUE), data.getInt(Y).orElse(Integer.MIN_VALUE), data.getInt(Z).orElse(Integer.MIN_VALUE));
        LOGGER.info("[ChestLink] resolving source player={} sourceDimension={} sourcePos={} secondTarget={} currentDimension={}",
                serverPlayer.getName().getString(), dimension, sourcePos, clicked, dimensionName(world));
        if (!dimension.equals(world.dimension().location().toString())) {
            serverPlayer.displayClientMessage(Component.translatable("item.monvhua.chest_link.dimension_mismatch"), true);
            return InteractionResult.SUCCESS;
        }
        // Force-load only the explicitly bound source chunk; do not load chunks during nearby chest highlighting.
        serverWorld.getChunk(sourcePos.getX() >> 4, sourcePos.getZ() >> 4);
        if (!(serverWorld.getBlockEntity(sourcePos) instanceof ChestBlockEntity source) || !source.hasLevel()) {
            LOGGER.warn("[ChestLink] source missing or invalid player={} sourcePos={} blockState={}", serverPlayer.getName().getString(), sourcePos, serverWorld.getBlockState(sourcePos));
            serverPlayer.displayClientMessage(Component.translatable("item.monvhua.chest_link.source_missing"), true);
            return InteractionResult.SUCCESS;
        }
        data.remove(DIMENSION); data.remove(X); data.remove(Y); data.remove(Z);
        removeMapping(data);
        setData(stack, data);
        store.put(new ChestLinkStore.Endpoint(dimensionName(world), clicked), new ChestLinkStore.Endpoint(dimension, sourcePos));
        ChestLinkServer.syncAll(serverPlayer.getServer());
        LOGGER.info("[ChestLink] saved permanent mapping player={} target={} source={}", serverPlayer.getName().getString(), clicked, sourcePos);
        return openRemoteChest(serverPlayer, serverWorld, source, sourcePos, dimension);
    }

    public static InteractionResult openSource(ServerPlayer player, ChestLinkStore.Endpoint source) {
        if (player == null || source == null || player.getServer() == null) return InteractionResult.FAIL;
        net.minecraft.resources.ResourceKey<Level> key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse(source.dimension()));
        ServerLevel world = player.getServer().getLevel(key);
        if (world == null) {
            player.displayClientMessage(Component.translatable("item.monvhua.chest_link.source_missing"), true);
            return InteractionResult.SUCCESS;
        }
        world.getChunk(source.pos().getX() >> 4, source.pos().getZ() >> 4);
        if (!(world.getBlockEntity(source.pos()) instanceof ChestBlockEntity chest) || !chest.hasLevel()) {
            LOGGER.warn("[ChestLink] empty-hand mapped source missing player={} dimension={} source={}", player.getName().getString(), source.dimension(), source.pos());
            player.displayClientMessage(Component.translatable("item.monvhua.chest_link.source_missing"), true);
            return InteractionResult.SUCCESS;
        }
        return openRemoteChest(player, world, chest, source.pos(), source.dimension());
    }

    private static InteractionResult openRemoteChest(ServerPlayer player, ServerLevel world, ChestBlockEntity source, BlockPos sourcePos, String dimension) {
        net.minecraft.world.level.ChunkPos sourceChunk = new net.minecraft.world.level.ChunkPos(sourcePos);
        world.getChunkSource().addTicketWithRadius(TicketType.PORTAL, sourceChunk, 2);
        if (ServerPlayNetworking.canSend(player, ChestLinkStateS2CPacket.ID)) ServerPlayNetworking.send(player, new ChestLinkStateS2CPacket(true, dimension, sourcePos.getX(), sourcePos.getY(), sourcePos.getZ()));
        Container remoteInventory = new RemoteChestInventory(source);
        MenuProvider factory = new MenuProvider() {
            @Override public Component getDisplayName() { return Component.translatable("container.chest"); }
            @Override public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player openingPlayer) {
                int rows = Math.max(1, Math.min(6, remoteInventory.getContainerSize() / 9));
                MenuType<?> type = switch (rows) { case 1 -> MenuType.GENERIC_9x1; case 2 -> MenuType.GENERIC_9x2; case 4 -> MenuType.GENERIC_9x4; case 5 -> MenuType.GENERIC_9x5; case 6 -> MenuType.GENERIC_9x6; default -> MenuType.GENERIC_9x3; };
                return new net.minecraft.world.inventory.ChestMenu(type, syncId, inventory, remoteInventory, rows) {
                    @Override public void removed(Player closingPlayer) {
                        super.removed(closingPlayer); world.getChunkSource().removeTicketWithRadius(TicketType.PORTAL, sourceChunk, 2);
                        if (closingPlayer instanceof ServerPlayer closing && ServerPlayNetworking.canSend(closing, ChestLinkStateS2CPacket.ID)) ServerPlayNetworking.send(closing, new ChestLinkStateS2CPacket(false, dimension, sourcePos.getX(), sourcePos.getY(), sourcePos.getZ()));
                    }
                };
            }
        };
        LOGGER.info("[ChestLink] opening persistent mapped source player={} sourcePos={} sourceSize={}", player.getName().getString(), sourcePos, remoteInventory.getContainerSize());
        player.openMenu(factory);
        return InteractionResult.SUCCESS;
    }

    private static String dimensionName(Level world) { return world.dimension().location().toString(); }

    private static CompoundTag getData(ItemStack stack) {
        CustomData c = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag data = c == null ? new CompoundTag() : c.copyTag();
        return data;
    }
    private static void setData(ItemStack stack, CompoundTag nbt) { stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt)); }
    private static void clearAllData(ItemStack stack) {
        CompoundTag nbt = getData(stack);
        nbt.remove(DIMENSION); nbt.remove(X); nbt.remove(Y); nbt.remove(Z);
        removeMapping(nbt);
        setData(stack, nbt);
    }
    private static void removeMapping(CompoundTag nbt) {
        nbt.remove(MAPPED_TARGET_DIMENSION); nbt.remove(MAPPED_TARGET_X); nbt.remove(MAPPED_TARGET_Y); nbt.remove(MAPPED_TARGET_Z);
        nbt.remove(MAPPED_SOURCE_DIMENSION); nbt.remove(MAPPED_SOURCE_X); nbt.remove(MAPPED_SOURCE_Y); nbt.remove(MAPPED_SOURCE_Z);
    }
    public static void migrateLegacyMappings(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        ChestLinkStore store = ChestLinkStore.get(player.getServer());
        boolean changed = false;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!(stack.getItem() instanceof ChestLinkItem)) continue;
            changed |= migrateLegacyMapping(player, stack, getData(stack), store);
        }
        if (changed) ChestLinkServer.syncAll(player.getServer());
    }

    private static boolean migrateLegacyMapping(ServerPlayer player, ItemStack stack, CompoundTag data, ChestLinkStore store) {
        if (!hasMapping(data)) return false;
        ChestLinkStore.Endpoint entrance = new ChestLinkStore.Endpoint(
                data.getString(MAPPED_TARGET_DIMENSION).orElse(""), mappingTargetPos(data));
        ChestLinkStore.Endpoint source = new ChestLinkStore.Endpoint(
                data.getString(MAPPED_SOURCE_DIMENSION).orElse(""), mappedSourcePos(data));
        store.put(entrance, source);
        removeMapping(data);
        setData(stack, data);
        LOGGER.info("[ChestLink] migrated legacy item mapping player={} entrance={} source={}", player.getName().getString(), entrance, source);
        return true;
    }
    private static boolean hasPending(CompoundTag data) { return data.getInt(X).isPresent() && data.getInt(Y).isPresent() && data.getInt(Z).isPresent() && data.getString(DIMENSION).isPresent(); }
    private static boolean hasMapping(CompoundTag data) { return data.getInt(MAPPED_TARGET_X).isPresent() && data.getInt(MAPPED_TARGET_Y).isPresent() && data.getInt(MAPPED_TARGET_Z).isPresent() && data.getInt(MAPPED_SOURCE_X).isPresent() && data.getInt(MAPPED_SOURCE_Y).isPresent() && data.getInt(MAPPED_SOURCE_Z).isPresent() && data.getString(MAPPED_TARGET_DIMENSION).isPresent() && data.getString(MAPPED_SOURCE_DIMENSION).isPresent(); }
    private static BlockPos mappedSourcePos(CompoundTag data) {
        return new BlockPos(data.getInt(MAPPED_SOURCE_X).orElse(Integer.MIN_VALUE), data.getInt(MAPPED_SOURCE_Y).orElse(Integer.MIN_VALUE), data.getInt(MAPPED_SOURCE_Z).orElse(Integer.MIN_VALUE));
    }
    private static BlockPos mappingTargetPos(CompoundTag data) {
        return new BlockPos(data.getInt(MAPPED_TARGET_X).orElse(Integer.MIN_VALUE), data.getInt(MAPPED_TARGET_Y).orElse(Integer.MIN_VALUE), data.getInt(MAPPED_TARGET_Z).orElse(Integer.MIN_VALUE));
    }
    public static boolean isHighlightEnabled(ItemStack stack) { return getData(stack).getBoolean(HIGHLIGHT).orElse(false); }
    private static void toggleHighlight(ItemStack stack) {
        CompoundTag nbt = getData(stack);
        nbt.putBoolean(HIGHLIGHT, !nbt.getBoolean(HIGHLIGHT).orElse(false));
        setData(stack, nbt);
    }

    /** Keeps the real chest inventory but removes the vanilla distance check, since this is a remote view. */
    private record RemoteChestInventory(ChestBlockEntity chest) implements Container {
        @Override public int getContainerSize() { return chest.getContainerSize(); }
        @Override public boolean isEmpty() { return chest.isEmpty(); }
        @Override public ItemStack getItem(int slot) { return chest.getItem(slot); }
        @Override public ItemStack removeItem(int slot, int amount) { return chest.removeItem(slot, amount); }
        @Override public ItemStack removeItemNoUpdate(int slot) { return chest.removeItemNoUpdate(slot); }
        @Override public void setItem(int slot, ItemStack stack) { chest.setItem(slot, stack); }
        @Override public void setChanged() { chest.setChanged(); }
        @Override public boolean stillValid(Player player) { return true; }
        @Override public void clearContent() { chest.clearContent(); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return chest.canPlaceItem(slot, stack); }
        @Override public void startOpen(Player player) { }
        @Override public void stopOpen(Player player) { }
    }
}
