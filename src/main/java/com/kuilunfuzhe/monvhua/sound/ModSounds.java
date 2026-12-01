package com.kuilunfuzhe.monvhua.sound;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ModSounds {

    private static final Logger LOGGER = LoggerFactory.getLogger("Monvhua/ModSounds");

    public static final ResourceLocation SOUND_WAVE_ID = ResourceLocation.fromNamespaceAndPath("monvhua", "sound_wave");
    public static final ResourceLocation TINNITUS_ID = ResourceLocation.fromNamespaceAndPath("monvhua", "tinnitus");

    public static SoundEvent SOUND_WAVE;
    public static SoundEvent TINNITUS;

    public static void initialize() {
        LOGGER.info("=== 开始注册音效 ===");
        LOGGER.info("SOUND_WAVE_ID: {}", SOUND_WAVE_ID.toString());
        LOGGER.info("TINNITUS_ID: {}", TINNITUS_ID.toString());

        try {
            SOUND_WAVE = Registry.register(BuiltInRegistries.SOUND_EVENT, SOUND_WAVE_ID, SoundEvent.createVariableRangeEvent(SOUND_WAVE_ID));
            LOGGER.info("SOUND_WAVE注册成功");
        } catch (Exception e) {
            LOGGER.error("SOUND_WAVE注册失败: {}", e.getMessage());
            e.printStackTrace();
        }

        try {
            TINNITUS = Registry.register(BuiltInRegistries.SOUND_EVENT, TINNITUS_ID, SoundEvent.createVariableRangeEvent(TINNITUS_ID));
            LOGGER.info("TINNITUS注册成功");
        } catch (Exception e) {
            LOGGER.error("TINNITUS注册失败: {}", e.getMessage());
            e.printStackTrace();
        }

        LOGGER.info("=== 音效注册完成 ===");
    }
}