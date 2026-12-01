package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.util.ExternalTextures;
import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

@Mixin(SimpleTexture.class)
abstract class ResourceTextureMixin {
    @Inject(method = "loadContents", at = @At("HEAD"), cancellable = true)
    private void monvhua$loadExternalTexture(ResourceManager manager, CallbackInfoReturnable<TextureContents> callback) {
        ResourceLocation id = ((ReloadableTexture) (Object) this).resourceId();
        String path = id.getPath();
        if (!MonvhuaMod.MOD_ID.equals(id.getNamespace()) || !path.endsWith(".png")
                || !path.startsWith("textures/emotion/")
                || manager.getResource(id).isPresent()) {
            return;
        }
        Path root = ExternalTextures.directory();
        Path file = root.resolve(path.substring("textures/".length())).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            return;
        }
        try (InputStream stream = Files.newInputStream(file)) {
            callback.setReturnValue(new TextureContents(NativeImage.read(stream), null));
        } catch (IOException exception) {
            MonvhuaMod.LOGGER.warn("Could not load external texture {}", file, exception);
        }
    }
}
