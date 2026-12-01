package com.kuilunfuzhe.monvhua.features.dissolve.client;

import com.kuilunfuzhe.monvhua.features.dissolve.DissolveProfile;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

final class DissolveTextureController {
    private final UUID targetUuid;
    private ResourceLocation baseTextureId;
    private ResourceLocation skinTextureId;
    private ResourceLocation edgeTextureId;
    private DynamicTexture skinTexture;
    private DynamicTexture edgeTexture;
    private int imageWidth;
    private int imageHeight;
    private int[] basePixels = new int[0];
    private boolean[] emittedPixels = new boolean[0];
    private final Deque<DissolvePixelEvent> pendingPixelEvents = new ArrayDeque<>();
    private int lastUploadedElapsed = Integer.MIN_VALUE;

    DissolveTextureController(UUID targetUuid) {
        this.targetUuid = targetUuid;
    }

    boolean ensureBase(ResourceLocation textureId) {
        if (textureId == null || textureId.equals(skinTextureId) || textureId.equals(edgeTextureId)) {
            return skinTexture != null && edgeTexture != null;
        }
        if (textureId.equals(baseTextureId) && skinTexture != null && edgeTexture != null) {
            return true;
        }
        NativeImage baseImage = loadTexture(textureId);
        if (baseImage == null) {
            return false;
        }
        destroy();
        baseTextureId = textureId;
        imageWidth = baseImage.getWidth();
        imageHeight = baseImage.getHeight();
        basePixels = new int[imageWidth * imageHeight];
        emittedPixels = new boolean[basePixels.length];
        pendingPixelEvents.clear();
        NativeImage skinImage = new NativeImage(imageWidth, imageHeight, false);
        NativeImage edgeImage = new NativeImage(imageWidth, imageHeight, false);
        for (int y = 0; y < imageHeight; y++) {
            for (int x = 0; x < imageWidth; x++) {
                int argb = baseImage.getPixel(x, y);
                basePixels[y * imageWidth + x] = argb;
                skinImage.setPixel(x, y, argb);
                edgeImage.setPixel(x, y, 0);
            }
        }
        baseImage.close();
        String hash = Integer.toUnsignedString(Objects.hash(targetUuid.toString()), 16);
        skinTextureId = ResourceLocation.fromNamespaceAndPath("monvhua", "dynamic/dissolve/skin/" + hash);
        edgeTextureId = ResourceLocation.fromNamespaceAndPath("monvhua", "dynamic/dissolve/edge/" + hash);
        skinTexture = new DynamicTexture(() -> "monvhua dissolve skin " + targetUuid, skinImage);
        edgeTexture = new DynamicTexture(() -> "monvhua dissolve edge " + targetUuid, edgeImage);
        Minecraft client = Minecraft.getInstance();
        client.getTextureManager().register(skinTextureId, skinTexture);
        client.getTextureManager().register(edgeTextureId, edgeTexture);
        lastUploadedElapsed = Integer.MIN_VALUE;
        return true;
    }

    void update(int elapsedTicks, DissolveProfile profile, long seed) {
        if (skinTexture == null || edgeTexture == null || basePixels.length == 0) {
            return;
        }
        int interval = Math.max(1, profile.textureUploadIntervalTicks());
        if (lastUploadedElapsed != Integer.MIN_VALUE
                && elapsedTicks < profile.durationTicks()
                && Math.abs(elapsedTicks - lastUploadedElapsed) < interval) {
            return;
        }
        NativeImage skinImage = skinTexture.getPixels();
        NativeImage edgeImage = edgeTexture.getPixels();
        if (skinImage == null || edgeImage == null) {
            return;
        }
        int edgeAlpha = Math.max(0, Math.min(255, Math.round(profile.edgeAlpha() * 255.0F)));
        for (int y = 0; y < imageHeight; y++) {
            for (int x = 0; x < imageWidth; x++) {
                int index = y * imageWidth + x;
                int base = basePixels[index];
                int baseAlpha = (base >>> 24) & 0xFF;
                if (baseAlpha == 0) {
                    skinImage.setPixel(x, y, 0);
                    edgeImage.setPixel(x, y, 0);
                    continue;
                }
                DissolveMaskGenerator.Mask mask = DissolveMaskGenerator.mask(
                        x,
                        y,
                        imageWidth,
                        imageHeight,
                        elapsedTicks,
                        seed,
                        profile
                );
                skinImage.setPixel(x, y, mask.transparent() ? 0 : base);
                edgeImage.setPixel(x, y, mask.edge() ? ((edgeAlpha << 24) | 0x00FFFFFF) : 0);
                if (profile.pixelParticleEnabled() && mask.transparent() && !emittedPixels[index]) {
                    emittedPixels[index] = true;
                    pendingPixelEvents.addLast(new DissolvePixelEvent(mask.point(), base));
                }
            }
        }
        skinTexture.upload();
        edgeTexture.upload();
        lastUploadedElapsed = elapsedTicks;
    }

    ResourceLocation skinTextureId() {
        return skinTextureId;
    }

    ResourceLocation edgeTextureId() {
        return edgeTextureId;
    }

    DissolvePixelEvent pollPixelEvent() {
        return pendingPixelEvents.pollFirst();
    }

    void destroy() {
        Minecraft client = Minecraft.getInstance();
        if (skinTextureId != null) {
            client.getTextureManager().release(skinTextureId);
        }
        if (edgeTextureId != null) {
            client.getTextureManager().release(edgeTextureId);
        }
        skinTextureId = null;
        edgeTextureId = null;
        skinTexture = null;
        edgeTexture = null;
        baseTextureId = null;
        imageWidth = 0;
        imageHeight = 0;
        basePixels = new int[0];
        emittedPixels = new boolean[0];
        pendingPixelEvents.clear();
        lastUploadedElapsed = Integer.MIN_VALUE;
    }

    private static NativeImage loadTexture(ResourceLocation textureId) {
        Minecraft client = Minecraft.getInstance();
        try {
            AbstractTexture texture = client.getTextureManager().getTexture(textureId);
            if (texture instanceof DynamicTexture nativeTexture) {
                NativeImage image = nativeTexture.getPixels();
                if (image != null) {
                    NativeImage copy = new NativeImage(image.getWidth(), image.getHeight(), false);
                    copy.copyFrom(image);
                    return copy;
                }
            }
        } catch (Exception ignored) {
        }
        try {
            var resource = client.getResourceManager().getResource(textureId);
            if (resource.isPresent()) {
                return NativeImage.read(resource.get().open());
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    record DissolvePixelEvent(DissolveSkinMapper.BodyPoint point, int argb) {
    }
}
