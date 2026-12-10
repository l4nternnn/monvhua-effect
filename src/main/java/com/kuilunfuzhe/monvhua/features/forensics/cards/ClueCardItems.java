package com.kuilunfuzhe.monvhua.features.forensics.cards;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class ClueCardItems {
    public static final Item BLANK=create("clue_blank_card",64,0);
    public static final Item CARD=create("clue_record_card",1,1);
    public static final Item BAG=create("clue_card_bag",1,2);
    public static final Item MANAGER=create("clue_case_manager",1,3);
    private ClueCardItems(){}
    private static Item create(String name,int count,int kind){var id=ResourceLocation.fromNamespaceAndPath("monvhua",name);var key=ResourceKey.create(Registries.ITEM,id);return new CardItem(new Item.Properties().setId(key).stacksTo(count),kind);}
    public static void initialize(){
        Registry.register(BuiltInRegistries.ITEM,ResourceLocation.fromNamespaceAndPath("monvhua","clue_blank_card"),BLANK);
        Registry.register(BuiltInRegistries.ITEM,ResourceLocation.fromNamespaceAndPath("monvhua","clue_record_card"),CARD);
        Registry.register(BuiltInRegistries.ITEM,ResourceLocation.fromNamespaceAndPath("monvhua","clue_card_bag"),BAG);
        Registry.register(BuiltInRegistries.ITEM,ResourceLocation.fromNamespaceAndPath("monvhua","clue_case_manager"),MANAGER);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e->{e.accept(BLANK);e.accept(CARD);e.accept(BAG);e.accept(MANAGER);});
    }
    public static String data(ItemStack stack,String key){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getStringOr(key,"");}
    public static ItemStack blanks(String session){return blanks(session,8);}
    static ItemStack bag(String session){var s=new ItemStack(BAG);var n=new CompoundTag();n.putString("clue_session",session);s.set(DataComponents.CUSTOM_DATA,CustomData.of(n));return s;}
    public static ItemStack blanks(String session,int count){var s=new ItemStack(BLANK,count);var n=new CompoundTag();n.putString("clue_session",session);s.set(DataComponents.CUSTOM_DATA,CustomData.of(n));return s;}
    public static ItemStack card(String id){var s=new ItemStack(CARD);var n=new CompoundTag();n.putString("clue_id",id);s.set(DataComponents.CUSTOM_DATA,CustomData.of(n));return s;}
    private static final class CardItem extends Item {
        private final int kind;
        private CardItem(Properties settings,int kind){super(settings);this.kind=kind;}
        @Override public InteractionResult use(Level world,Player player,InteractionHand hand){if(player instanceof ServerPlayer server)act(server,hand);return InteractionResult.SUCCESS;}
        @Override public InteractionResult useOn(UseOnContext context){if(context.getPlayer() instanceof ServerPlayer server)act(server,context.getHand());return InteractionResult.SUCCESS;}
        private void act(ServerPlayer p,InteractionHand hand){
            if(hand!=InteractionHand.MAIN_HAND)return;
            try{
                if(kind==0){if(p.isShiftKeyDown())ClueCardService.propose(p);else p.displayClientMessage(Component.literal("对准位置潜行右键可记录；打开卡袋可整理记录"),true);}
                else if(kind==3)ClueCaseAdmin.open(p);
                else if(kind==2)ClueCardService.send(p,"","",true,false);
                else {String id=data(p.getItemInHand(hand),"clue_id");if(p.isShiftKeyDown())ClueCardService.deposit(p,id);else ClueCardService.openCard(p,id);}
            }catch(IllegalArgumentException e){p.displayClientMessage(Component.literal(e.getMessage()),false);}
        }
    }
}
