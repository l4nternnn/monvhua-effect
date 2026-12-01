package com.kuilunfuzhe.monvhua.renderer;

import com.kuilunfuzhe.monvhua.item.ModItemGroups;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class Font_Render {
    private Font_Render() {
    }

    public static Component createMainGroupName() {
        float hue = (System.currentTimeMillis() % 36000L) / 36000.0F;
        int color = Mth.hsvToRgb(hue, 1.0F, 1.0F);
        return Component.literal(ModItemGroups.MAIN_GROUP_TITLE).withStyle(style -> style.withColor(color));
    }
}
