package com.kuilunfuzhe.monvhua.features.possession;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class PossessionFeature {
    public static final ResourceLocation ITEM_ID = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_wand");
    public static final PossessionItem POSSESSION_ITEM;

    private static boolean initialized = false;

    static {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ITEM_ID);
        POSSESSION_ITEM = new PossessionItem(new Item.Properties()
                .setId(key)
                .stacksTo(1));
    }

    private PossessionFeature() {
    }

    public static void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;

        Registry.register(BuiltInRegistries.ITEM, ITEM_ID, POSSESSION_ITEM);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(POSSESSION_ITEM));

        PossessionPackets.registerC2S();
        PossessionPackets.registerS2C();

        ServerPlayNetworking.registerGlobalReceiver(PossessionPackets.StopC2S.ID, (packet, context) ->
                context.server().execute(() -> PossessionManager.stopByController(context.player(), context.server())));
        ServerPlayNetworking.registerGlobalReceiver(PossessionPackets.InputC2S.ID, (packet, context) ->
                context.server().execute(() -> PossessionManager.applyInput(
                        context.player(), packet.sequence(), packet.input(), packet.yaw(), packet.pitch())));
        ServerPlayNetworking.registerGlobalReceiver(PossessionPackets.SelectSlotC2S.ID, (packet, context) ->
                context.server().execute(() -> PossessionManager.selectTargetSlot(context.player(), packet.slot())));
        ServerPlayNetworking.registerGlobalReceiver(PossessionPackets.ActionC2S.ID, (packet, context) ->
                context.server().execute(() -> PossessionManager.handleAction(context.player(), packet.action())));

        ServerTickEvents.END_SERVER_TICK.register(PossessionManager::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                PossessionManager.cleanupForDisconnect(handler.player, server));
    }
}
