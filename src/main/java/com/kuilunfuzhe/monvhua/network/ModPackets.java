package com.kuilunfuzhe.monvhua.network;

import net.minecraft.resources.ResourceLocation;

public class ModPackets {
    // 观看系统（新系统）
    public static final ResourceLocation CAMERA_UPDATE = ResourceLocation.fromNamespaceAndPath("monvhua", "camera_update");
    public static final ResourceLocation CAMERA_UNBIND = ResourceLocation.fromNamespaceAndPath("monvhua", "camera_unbind");

    // 千里眼（Evil Eyes）系统
    public static final ResourceLocation GLOBAL_CONFIG = ResourceLocation.fromNamespaceAndPath("monvhua", "global_config");
    public static final ResourceLocation OPEN_UI = ResourceLocation.fromNamespaceAndPath("monvhua", "open_ui");
    public static final ResourceLocation ENTITY_MARKED = ResourceLocation.fromNamespaceAndPath("monvhua", "entity_marked");
    public static final ResourceLocation TOGGLE_IMAGES = ResourceLocation.fromNamespaceAndPath("monvhua", "toggle_images");
    public static final ResourceLocation SELECT_VIEW = ResourceLocation.fromNamespaceAndPath("monvhua", "select_view");
    public static final ResourceLocation FORCE_EXIT_VIEW = ResourceLocation.fromNamespaceAndPath("monvhua", "force_exit_view");
    public static final ResourceLocation MARK_PARTICLE = ResourceLocation.fromNamespaceAndPath("monvhua", "mark_particle");
    public static final ResourceLocation PLAYER_STAGE = ResourceLocation.fromNamespaceAndPath("monvhua", "player_stage");
    public static final ResourceLocation ANCHOR_PARTICLE = ResourceLocation.fromNamespaceAndPath("monvhua", "anchor_particle");
    public static final ResourceLocation EXPLOSION_PARTICLE = ResourceLocation.fromNamespaceAndPath("monvhua", "explosion_particle");

    // 视线诱导系统
    public static final ResourceLocation SYNC_CONFIG = ResourceLocation.fromNamespaceAndPath("monvhua", "sync_config");
    public static final ResourceLocation ENERGY_SYNC = ResourceLocation.fromNamespaceAndPath("monvhua", "energy_sync");
    public static final ResourceLocation MARK_COUNT = ResourceLocation.fromNamespaceAndPath("monvhua", "mark_count");
    public static final ResourceLocation FOCUS_STATUS = ResourceLocation.fromNamespaceAndPath("monvhua", "focus_status");
    public static final ResourceLocation PARTICLE = ResourceLocation.fromNamespaceAndPath("monvhua", "particle");
    public static final ResourceLocation STRENGTH = ResourceLocation.fromNamespaceAndPath("monvhua", "strength");

    // 原相机绑定（旧系统，已废弃但保留）
    public static final ResourceLocation CAMERA_WATCH_BIND = ResourceLocation.fromNamespaceAndPath("monvhua", "camera_watch_bind");
    public static final ResourceLocation CAMERA_WATCH_UNBIND = ResourceLocation.fromNamespaceAndPath("monvhua", "camera_watch_unbind");
}