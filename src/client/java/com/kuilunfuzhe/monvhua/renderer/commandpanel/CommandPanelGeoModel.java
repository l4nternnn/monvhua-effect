package com.kuilunfuzhe.monvhua.renderer.commandpanel;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.item.commandpanel.CommandPanelItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/** GeckoLib model for the converted Blockbench switch. */
public final class CommandPanelGeoModel extends GeoModel<CommandPanelItem> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "geckolib/models/switch.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "textures/item/switch.png");
    private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "geckolib/animations/command_panel/switch.animation.json");

    @Override
    public ResourceLocation getModelResource(GeoRenderState renderState) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(GeoRenderState renderState) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(CommandPanelItem animatable) {
        return ANIMATIONS;
    }
}
