package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbarSprites;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class SideHotbarGuiMixin {
    @Redirect(method = "renderItemHotbar", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void monvhua$drawVanillaSelection(GuiGraphics graphics, RenderPipeline pipeline, ResourceLocation sprite,
                                              int x, int y, int width, int height) {
        var camera = Minecraft.getInstance().getCameraEntity();
        if (!(camera instanceof net.minecraft.world.entity.player.Player player) || SideHotbar.selected(player) < 0) {
            graphics.blitSprite(pipeline, sprite, x, y, width, height);
        }
    }

    @Inject(method = "renderItemHotbar", at = @At("TAIL"))
    private void monvhua$renderSideHotbar(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.getCameraEntity() != player || !SideHotbar.isAvailable(player)) return;

        int leftInset = 0;
        if (player.getMainArm() == HumanoidArm.RIGHT && !player.getOffhandItem().isEmpty()) {
            leftInset = 29;
        } else if (player.getMainArm() == HumanoidArm.LEFT
            && minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
            // Reserve a stable position while the attack indicator cycles in and out.
            leftInset = 22;
        }
        int x = graphics.guiWidth() / 2 - 91 - leftInset - SideHotbarSprites.WIDTH - 2;
        int y = graphics.guiHeight() - SideHotbarSprites.HEIGHT;
        SideHotbarSprites.drawBackground(graphics, x, y);
        int selected = SideHotbar.selected(player);
        if (selected >= 0) SideHotbarSprites.drawSelection(graphics, x + selected * SideHotbar.SPACING, y);
        for (int i = 0; i < SideHotbar.SIZE; i++) {
            var stack = SideHotbar.of(player).getItem(i);
            int itemX = x + 3 + i * SideHotbar.SPACING;
            graphics.renderItem(player, stack, itemX, y + 3, i);
            graphics.renderItemDecorations(minecraft.font, stack, itemX, y + 3);
        }
    }
}
