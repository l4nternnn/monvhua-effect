package com.kuilunfuzhe.monvhua.screen;

import com.kuilunfuzhe.monvhua.features.block.body.BodyPartBlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 方块部件屏幕处理器，管理3x3方块实体物品栏与玩家背包的交互。
 * 提供三个构造器分别对应服务端（真实BlockEntity）、客户端（SimpleInventory占位）和通用（任意Inventory）场景。
 */
public class BodyPartScreenHandler extends AbstractContainerMenu {
    /** 当前绑定的物品栏（服务端为BlockEntity，客户端为SimpleInventory） */
    private final Container inventory;
    public boolean views(net.minecraft.core.NonNullList<ItemStack> contents) {
        return inventory instanceof com.kuilunfuzhe.monvhua.util.ImplementedInventory source && source.getItems() == contents;
    }
    /** 自定义X轴偏移量，用于整体调整界面水平位置 */
    int diy_x = 20;
    /** 自定义Y轴偏移量，用于整体调整界面垂直位置 */
    int diy_y = 20;

    /**
     * 服务端构造器，传入方块实体的真实物品栏。
     * @param syncId 同步ID，用于客户端与服务端匹配
     * @param playerInventory 打开界面的玩家物品栏
     * @param blockEntity 方块实体，其内部3x3物品栏作为数据源
     */
    public BodyPartScreenHandler(int syncId, Inventory playerInventory, BodyPartBlockEntity blockEntity) {
        super(ModScreenHandlers.BODY_PART_SCREEN_HANDLER, syncId);
        this.inventory = blockEntity;
        addBlockEntitySlots();          // 添加 9 个槽位
        addPlayerInventorySlots(playerInventory);
    }

    /**
     * 客户端构造器，使用临时SimpleInventory占位显示（服务端会同步真实数据）。
     * @param syncId 同步ID
     * @param playerInventory 玩家物品栏
     */
    public BodyPartScreenHandler(int syncId, Inventory playerInventory) {
        super(ModScreenHandlers.BODY_PART_SCREEN_HANDLER, syncId);
        this.inventory = new SimpleContainer(9);
        addBlockEntitySlots();          // 添加 9 个槽位（用于显示）
        addPlayerInventorySlots(playerInventory);
    }

    /**
     * 通用构造器，直接传入任意Inventory（用于展示实体背包等非方块实体场景）。
     * @param syncId 同步ID
     * @param playerInventory 玩家物品栏
     * @param inventory 任意物品栏实现
     */
    public BodyPartScreenHandler(int syncId, Inventory playerInventory, Container inventory) {
        super(ModScreenHandlers.BODY_PART_SCREEN_HANDLER, syncId);
        this.inventory = inventory;
        addBlockEntitySlots();
        addPlayerInventorySlots(playerInventory);
    }

    private void addBlockEntitySlots() {
        // 3×3 网格，位置 (62,17) 开始，间隔 18
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                this.addSlot(new Slot(inventory, col + row * 3, diy_x+62 + col * 18, diy_y+17 + row * 18));
            }
        }
    }

    private void addPlayerInventorySlots(Inventory playerInventory) {
        // 玩家主背包 9×3 行，位置 (8,84) 开始
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, diy_x+ 8 + col * 18, diy_y+84 + row * 18));
            }
        }
        // 快捷栏 9 格，位置 (8,142)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, diy_x+8 + col * 18, diy_y+142));
        }
    }

    /**
     * 快速移动物品逻辑（Shift+点击），在方块实体槽位(0-8)与玩家背包(9+)之间转移物品。
     */
    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        ItemStack original = ItemStack.EMPTY;
        Slot slotObj = this.slots.get(slot);
        if (slotObj != null && slotObj.hasItem()) {
            ItemStack stack = slotObj.getItem();
            original = stack.copy();
            if (slot < 9) { // 从方块实体转移到玩家背包
                if (!this.moveItemStackTo(stack, 9, this.slots.size(), false)) {
                    return ItemStack.EMPTY;
                }
            } else { // 从玩家背包转移到方块实体
                if (!this.moveItemStackTo(stack, 0, 9, false)) {
                    return ItemStack.EMPTY;
                }
            }
            if (stack.isEmpty()) {
                slotObj.setByPlayer(ItemStack.EMPTY);
            } else {
                slotObj.setChanged();
            }
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.inventory.stillValid(player);
    }
}
