package com.kuilunfuzhe.monvhua.features.carryentity;

import com.kuilunfuzhe.monvhua.features.forensics.CorpseCarryService;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseTransportController;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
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
    private static volatile double carryMultiplier = .45, dragMultiplier = .30;
    private static long lastError;
    private CarryEffort() {}

    /** Register null to disconnect the external integration. Register on the server thread. */
    public static void setStaminaProvider(StaminaProvider value) { provider = value; }
    /** Runtime tuning: fractions of movement speed, both in (0, 1]. */
    public static void setSpeedMultipliers(double carry, double drag) {
        if (!validMultiplier(carry) || !validMultiplier(drag)) throw new IllegalArgumentException("Speed multipliers must be finite and in (0, 1]");
        carryMultiplier = carry; dragMultiplier = drag;
    }
    public static boolean validMultiplier(double value) { return Double.isFinite(value) && value > 0 && value <= 1; }
    public static double speedMultiplier(Mode mode) { return mode == Mode.DRAG ? dragMultiplier : carryMultiplier; }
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
        // Only corpse transport applies movement penalties; ordinary entity carrying does not.
        String corpseMode = CorpseTransportController.mode(player.getUUID());
        if (!corpseMode.isEmpty()) return corpseMode.equals("drag") ? Mode.DRAG : Mode.CARRY;
        if (CorpseCarryService.isCarrying(player.getUUID())) return Mode.CARRY;
        return null;
    }
    public static void refreshSpeed(ServerPlayer player) {
        var attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute == null) return;
        Mode mode = activeMode(player);
        var old = attribute.getModifier(SPEED);
        if (mode == null || !player.isAlive() || player.isSpectator()) { attribute.removeModifier(SPEED); return; }
        double amount = speedMultiplier(mode) - 1;
        if (old != null && old.amount() == amount) return;
        attribute.removeModifier(SPEED);
        attribute.addTransientModifier(new AttributeModifier(SPEED, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    public static void initialize() {
        // Read stamina before movement controllers, then reconcile speed after all end-tick releases.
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
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(CarryEffort::refreshSpeed));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> clearSpeed(h.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> s.getPlayerList().getPlayers().forEach(CarryEffort::clearSpeed));
    }
    private static void clearSpeed(ServerPlayer player) {
        var attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute != null) attribute.removeModifier(SPEED);
    }
}
