package com.kuilunfuzhe.monvhua.features.forensics.cleaning;

import com.kuilunfuzhe.monvhua.features.forensics.blood.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WeaponCleaningTargetTest {
    @BeforeAll static void bootstrap(){SharedConstants.tryDetectVersion();Bootstrap.bootStrap();}
    @Test void capturingAndCleaningLeaveAllItemComponentsUntouched(){
        var store=new BloodTransferStore();store.add("residue","life",4,100,0);
        var stack=new ItemStack(Items.DIAMOND_SWORD);stack.setDamageValue(51);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("自定义武器"));
        var custom=new CompoundTag();custom.putString(BloodTransferService.ITEM_REF,"residue");custom.putString("other_mod_field","keep");
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(custom));
        var before=stack.copy().getComponents();
        var target=ForensicCleaningApi.weaponTarget(store,stack).orElseThrow();
        assertEquals("residue",target.residueId());
        store.clean(target.residueId(),.5,1,false);
        assertEquals(target,ForensicCleaningApi.weaponTarget(store,stack).orElseThrow());
        store.clean(target.residueId(),.5,1,true);
        assertNotEquals(target.revision(),ForensicCleaningApi.weaponTarget(store,stack).orElseThrow().revision());
        assertEquals(before,stack.getComponents());assertEquals(51,stack.getDamageValue());
        assertEquals("keep",stack.get(DataComponents.CUSTOM_DATA).copyTag().getStringOr("other_mod_field",""));
    }
    @Test void missingReferencesAndUnsupportedStacksAreNotCreatedOrAccepted(){
        var store=new BloodTransferStore();var stack=new ItemStack(Items.IRON_SWORD);
        var plain=ForensicCleaningApi.weaponTarget(store,stack).orElseThrow();
        assertEquals("",plain.residueId());assertEquals(0,plain.revision());
        assertFalse(stack.has(DataComponents.CUSTOM_DATA));
        var custom=new CompoundTag();custom.putString(BloodTransferService.ITEM_REF,"missing");
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(custom));
        assertTrue(ForensicCleaningApi.weaponTarget(store,stack).isEmpty());assertTrue(store.record("missing").isEmpty());
        stack.setCount(2);assertTrue(ForensicCleaningApi.weaponTarget(store,stack).isEmpty());
        assertTrue(ForensicCleaningApi.weaponTarget(store,new ItemStack(Items.STICK)).isEmpty());
        assertTrue(ForensicCleaningApi.weaponTarget(store,ItemStack.EMPTY).isEmpty());
    }
}
