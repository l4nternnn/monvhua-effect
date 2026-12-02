package com.kuilunfuzhe.monvhua.features.carryentity;

import com.kuilunfuzhe.monvhua.features.forensics.CorpseCarryService;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseTransportController;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.OptionalDouble;

/** Server-thread integration API. This class reads stamina; the external system owns consumption. */
public final class CarryEffort {
    public enum Mode { CARRY, DRAG }
    @FunctionalInterface public interface StaminaProvider {
        OptionalDouble remaining(ServerPlayer carrier, Mode mode);
    }
    private static final ResourceLocation SPEED = ResourceLocation.fromNamespaceAndPath("monvhua", "carry_effort_speed");
    private static volatile StaminaProvider provider;
    private static long lastError;
    private CarryEffort() {}

    /** Register null to disconnect the external integration. Register on the server thread. */
    public static void setStaminaProvider(StaminaProvider value) { provider = value; }
    /** @deprecated Transport uses full movement speed. This method only validates legacy arguments. */
    @Deprecated
    public static void setSpeedMultipliers(double carry, double drag) {
        if (!validMultiplier(carry) || !validMultiplier(drag)) throw new IllegalArgumentException("Speed multipliers must be finite and in (0, 1]");
    }
    public static boolean validMultiplier(double value) { return Double.isFinite(value) && value > 0 && value <= 1; }
    public static double speedMultiplier(Mode mode) { return 1.0; }
    public static boolean hasRemaining(OptionalDouble value) {
        return value != null && value.isPresent() && Double.isFinite(value.getAsDouble()) && value.getAsDouble() > 0;
    }
    public static boolean canMoveCorpse(ServerPlayer player, Mode mode) {
        StaminaProvider current = provider;
        if (current == null) return true;
        try { return hasRemaining(current.remaining(player, mode)); }
        catch (RuntimeException error) {
            long now = System.nanoTime();
            if (now - lastError > 5_000_000_000L) {
                lastError = now;
                org.slf4j.LoggerFactory.getLogger("monvhua-carry").error("External stamina unavailable; releasing corpse", error);
            }
            return false;
        }
    }
    public static Mode activeMode(ServerPlayer player) {
        String corpseMode = CorpseTransportController.mode(player.getUUID());
        if (!corpseMode.isEmpty()) return corpseMode.equals("drag") ? Mode.DRAG : Mode.CARRY;
        if (CorpseCarryService.isCarrying(player.getUUID())) return Mode.CARRY;
        return null;
    }
    public static void initialize() {
        // Read stamina before movement controllers and clear any leftover transport penalty.
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) {
                if (CorpseCarryService.isCarrying(player.getUUID())) {
                    Mode mode = activeMode(player);
                    if (!canMoveCorpse(player, mode)) {
                        CorpseCarryService.handle(player, -1, true);
                        player.displayClientMessage(net.minecraft.network.chat.Component.literal("体力不足或不可用，已松开遗体"), true);
                    }
                }
                refreshSpeed(player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> refreshSpeed(h.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> s.getPlayerList().getPlayers().forEach(CarryEffort::refreshSpeed));
    }
    public static void refreshSpeed(ServerPlayer player) {
        var attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute != null) attribute.removeModifier(SPEED);
    }
}
