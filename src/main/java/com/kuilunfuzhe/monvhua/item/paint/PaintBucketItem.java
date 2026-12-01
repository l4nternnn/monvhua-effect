package com.kuilunfuzhe.monvhua.item.paint;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.block.Block;

public class PaintBucketItem extends BlockItem {
    public static final int DEFAULT_COLOR = 0xFFFFFF;

    public PaintBucketItem(Block block, Properties settings) {
        super(block, settings);
    }

    public static int getColor(ItemStack stack) {
        CustomModelData data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        Integer color = data == null ? null : data.getColor(0);
        return color == null ? DEFAULT_COLOR : color & 0xFFFFFF;
    }

    public static boolean isFilled(ItemStack stack) {
        CustomModelData data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        return data != null && data.getColor(0) != null;
    }

    public static void setColor(ItemStack stack, int color) {
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(
                List.of(),
                List.of(),
                List.of(),
                List.of(color & 0xFFFFFF)
        ));
    }
}
