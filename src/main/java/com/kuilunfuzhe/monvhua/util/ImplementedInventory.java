package com.kuilunfuzhe.monvhua.util;

import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 一个简单的 Inventory 实现，只要求提供物品列表，其他方法自动实现。
 */
public interface ImplementedInventory extends Container {
    NonNullList<ItemStack> getItems();

    @Override
    default int getContainerSize() {
        return getItems().size();
    }

    @Override
    default boolean isEmpty() {
        return getItems().stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    default ItemStack getItem(int slot) {
        return getItems().get(slot);
    }

    /**
     * 从指定槽位移除指定数量的物品，剩余数量不足则全部移除。
     * @return 被移除的物品堆
     */
    @Override
    default ItemStack removeItem(int slot, int count) {
        ItemStack result = getItems().get(slot).split(count);
        if (getItems().get(slot).isEmpty()) {
            getItems().set(slot, ItemStack.EMPTY);
        }
        return result;
    }

    @Override
    default ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = getItems().get(slot);
        getItems().set(slot, ItemStack.EMPTY);
        return stack;
    }

    /**
     * 设置指定槽位的物品堆，若数量超过单堆上限则自动裁剪。
     */
    @Override
    default void setItem(int slot, ItemStack stack) {
        getItems().set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
    }

    @Override
    default void clearContent() {
        getItems().clear();
    }

    @Override
    default boolean stillValid(Player player) {
        return true; // 可以根据需要添加距离检查
    }

}