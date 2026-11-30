package com.kuilunfuzhe.monvhua.util;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public final class ExternalTextures {
    private ExternalTextures() {
    }

    public static Path directory() {
        return FabricLoader.getInstance().getConfigDir().resolve("monvhua/textures").normalize();
    }
}
