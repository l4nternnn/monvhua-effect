package com.kuilunfuzhe.monvhua.features.forensics.cards;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ClueItemSnapshotTest {
    @Test void nativeItemRoundtripPreservesAppearanceAndDamageWithoutHiddenPayload(){
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        var stack=new ItemStack(Items.DIAMOND_SWORD);stack.setDamageValue(120);stack.set(DataComponents.CUSTOM_NAME,Component.literal("旧剑"));
        var secret=new CompoundTag();secret.putString("owner","hidden killer");stack.set(DataComponents.CUSTOM_DATA,CustomData.of(secret));
        var encoded=(CompoundTag)ItemStack.CODEC.encodeStart(NbtOps.INSTANCE,stack).getOrThrow();
        var projected=ClueItemSnapshot.project(encoded);
        var restored=ItemStack.CODEC.parse(NbtOps.INSTANCE,projected).getOrThrow();
        assertTrue(restored.is(Items.DIAMOND_SWORD));assertEquals(120,restored.getDamageValue());assertEquals("旧剑",restored.getHoverName().getString());
        assertNull(restored.get(DataComponents.CUSTOM_DATA));assertTrue(stack.has(DataComponents.CUSTOM_DATA));
        stack.setDamageValue(0);assertEquals(120,restored.getDamageValue());assertFalse(projected.toString().contains("hidden killer"));
    }
    @Test void containerBooksAndUnknownComponentsAreNotProjectedAndSourceIsUntouched(){
        var encoded=new CompoundTag();encoded.putString("id","minecraft:chest");encoded.putInt("count",3);
        var components=new CompoundTag();components.putInt("minecraft:damage",7);
        for(String key:List.of("minecraft:container","minecraft:written_book_content","minecraft:custom_data","another_mod:secret"))components.putString(key,"hidden value");
        encoded.put("components",components);var projected=ClueItemSnapshot.project(encoded);
        assertFalse(projected.toString().contains("hidden value"));assertEquals(3,projected.getIntOr("count",0));
        assertTrue(projected.getCompoundOrEmpty("components").contains("!minecraft:container"));assertEquals(7,projected.getCompoundOrEmpty("components").getIntOr("minecraft:damage",0));
        assertTrue(encoded.toString().contains("hidden value"));
    }
    @Test void frozenItemCopiesShareOnlyAfterPermissionAndRemainFixedAfterEditingAndRestart(){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var store=new ClueCardStore();store.start("items",Map.of(a,"甲",b,"乙"));
        var raw=new CompoundTag();raw.putString("id","minecraft:stick");raw.putInt("count",4);var snapshot=ClueItemSnapshot.snapshot(raw);
        var audit=new CompoundTag();audit.putString("original_owner","hidden");
        String id=store.create(a,new ClueCardStore.Fields("物品","","","",""),snapshot,audit);raw.putInt("count",99);snapshot.getCompoundOrEmpty("item").putInt("count",80);
        assertFalse(store.readable(b,id));String copy=store.duplicate(a,id);store.edit(a,copy,0,new ClueCardStore.Fields("另一个名称","昨天","走廊","描述","判断"));store.publish(a,copy);
        assertFalse(store.readable(b,id));assertEquals("item",store.summaries(b).getFirst().kind());assertEquals(4,store.snapshot(b,copy).getCompoundOrEmpty("item").getIntOr("count",0));
        assertThrows(IllegalArgumentException.class,()->store.edit(a,copy,1,new ClueCardStore.Fields("修改","","","","")));
        var restored=ClueCardStore.CODEC.parse(NbtOps.INSTANCE,ClueCardStore.CODEC.encodeStart(NbtOps.INSTANCE,store).getOrThrow()).getOrThrow();
        assertEquals(store.snapshot(b,copy),restored.snapshot(b,copy));assertFalse(restored.snapshot(b,copy).toString().contains("hidden"));
    }
}
