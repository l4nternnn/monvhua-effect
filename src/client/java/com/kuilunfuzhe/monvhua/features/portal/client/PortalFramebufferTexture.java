package com.kuilunfuzhe.monvhua.features.portal.client;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.AbstractTexture;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.textures.FilterMode;

public final class PortalFramebufferTexture extends AbstractTexture {
    private TextureTarget framebuffer;
    private boolean linearFiltering;

    public void setFramebuffer(TextureTarget framebuffer) {
        this.framebuffer = framebuffer;
        if (framebuffer != null && framebuffer.getColorTexture() != null) {
            framebuffer.getColorTexture().setTextureFilter(
                    linearFiltering ? FilterMode.LINEAR : FilterMode.NEAREST, false
            );
        }
    }

    public void setLinearFiltering() {
        linearFiltering = true;
        if (framebuffer != null && framebuffer.getColorTexture() != null) {
            framebuffer.getColorTexture().setTextureFilter(FilterMode.LINEAR, false);
        }
    }

    @Override
    public GpuTexture getTexture() {
        if (framebuffer != null && framebuffer.getColorTexture() != null) {
            return framebuffer.getColorTexture();
        }
        return super.getTexture();
    }

    @Override
    public GpuTextureView getTextureView() {
        if (framebuffer != null && framebuffer.getColorTextureView() != null) {
            return framebuffer.getColorTextureView();
        }
        return super.getTextureView();
    }

    @Override
    public void setUseMipmaps(boolean useMipmaps) {
        if (framebuffer == null || framebuffer.getColorTexture() == null) {
            return;
        }
        framebuffer.getColorTexture().setTextureFilter(
                linearFiltering ? FilterMode.LINEAR : FilterMode.NEAREST, false
        );
    }

    @Override
    public void close() {
        framebuffer = null;
        linearFiltering = false;
    }
}
