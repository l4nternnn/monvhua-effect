package com.kuilunfuzhe.monvhua.item.imitate;

import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import com.kuilunfuzhe.monvhua.network.imitate.ImitateOpenUIPacket;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class ImitateItem extends Item {

    public static final ImitateItem IMITATE_ITEM;

    static {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", "imitate_book");
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item.Properties settings = new Item.Properties()
                .setId(key)
                .stacksTo(1);
        IMITATE_ITEM = new ImitateItem(settings);
    }

    public ImitateItem(Properties settings) {
        super(settings);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!world.isClientSide) {
            ServerPlayer player = (ServerPlayer) user;
            int witchScore = ImitateManager.getWitchScore(player);
            ServerPlayNetworking.send(player, new ImitateOpenUIPacket(witchScore));
        }
        return InteractionResult.SUCCESS;
    }

    public static void initialize() {
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("monvhua", "imitate_book"), IMITATE_ITEM);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(IMITATE_ITEM));
    }
}
