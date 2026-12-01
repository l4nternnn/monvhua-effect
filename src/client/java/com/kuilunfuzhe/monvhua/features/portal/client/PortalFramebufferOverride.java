package com.kuilunfuzhe.monvhua.features.portal.client;

import com.mojang.blaze3d.pipeline.RenderTarget;

public final class PortalFramebufferOverride {
    private static final ThreadLocal<RenderTarget> OVERRIDE = new ThreadLocal<>();

    private PortalFramebufferOverride() {
    }

    public static void set(RenderTarget framebuffer) {
        OVERRIDE.set(framebuffer);
    }

    public static void clear() {
        OVERRIDE.remove();
    }

    public static RenderTarget get() {
        return OVERRIDE.get();
    }
}
