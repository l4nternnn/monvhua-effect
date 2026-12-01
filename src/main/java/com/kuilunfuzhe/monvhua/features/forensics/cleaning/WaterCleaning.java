package com.kuilunfuzhe.monvhua.features.forensics.cleaning;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/** A deliberate wash of the hit block and its one-block neighbourhood. */
public final class WaterCleaning {
    private WaterCleaning(){}
    public static void initialize(){
        UseBlockCallback.EVENT.register((player,world,hand,hit)->{
            var stack=player.getItemInHand(hand);
            boolean bucket=stack.is(Items.WATER_BUCKET);
            boolean bottle=stack.is(Items.POTION)&&stack.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY).is(Potions.WATER);
            if((!bucket&&!bottle)||player.isSpectator()||!player.isAlive())return InteractionResult.PASS;
            if(!(world instanceof ServerLevel server))return InteractionResult.PASS;
            var result=ForensicCleaningApi.washBlockRing(server,hit.getBlockPos(),bottle);
            if(result.status()!=ForensicCleaningApi.Status.APPLIED)return InteractionResult.PASS;
            // Only a successful wash consumes water; otherwise vanilla bucket/bottle use continues.
            player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(bucket?Items.BUCKET:Items.GLASS_BOTTLE)));
            player.displayClientMessage(Component.literal(bucket?"已冲洗周围血迹":"已用水瓶冲洗；新鲜血迹需要冲洗两次"),true);
            return InteractionResult.SUCCESS;
        });
    }
}
