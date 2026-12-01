package com.kuilunfuzhe.monvhua.features.injured_and_bleeding;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.item.config.InjuredBleedingConfig;
import com.kuilunfuzhe.monvhua.network.injured_and_bleeding.InjuredBleedingPackets;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class InjuredBleedingFeature {
    private static final double SYNC_DISTANCE_SQUARED = 96.0D * 96.0D;
    private static final double LANDING_RADIUS = 0.6D;
    private static final Map<UUID, Long> LAST_BLEEDING_TRIGGER_TICKS = new HashMap<>();

    private InjuredBleedingFeature() {
    }

    public static void initialize() {
        ServerPlayNetworking.registerGlobalReceiver(InjuredBleedingPackets.RequestConfigC2S.ID, (packet, context) ->
                context.server().execute(() -> syncConfigTo(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(InjuredBleedingPackets.UpdateConfigC2S.ID, (packet, context) ->
                context.server().execute(() -> updateConfig(context.player(), packet.json())));
    }

    public static void handleDamage(LivingEntity entity, float amount) {
        if (amount > 0.0F && entity.level() instanceof ServerLevel world && entity.getMaxHealth() > 0.0F) {
            InjuredBleedingConfig config = InjuredBleedingConfig.getInstance();
            if (!matchesConfiguredSelector(world, entity, config) || !canTriggerBleeding(world, entity, config)) {
                return;
            }
            spawnBloodEffect(world, entity, amount);
        }
    }

    private static boolean matchesConfiguredSelector(ServerLevel world, LivingEntity entity, InjuredBleedingConfig config) {
        String selectorText = InjuredBleedingConfig.normalizeEntitySelector(config.entitySelector);
        if (selectorText == null || selectorText.isBlank()) {
            return true;
        }
        try {
            EntitySelector selector = new EntitySelectorParser(new StringReader(selectorText), true).parse();
            CommandSourceStack source = world.getServer().createCommandSourceStack()
                    .withLevel(world)
                    .withPosition(entity.position())
                    .withPermission(4);
            return selector.findEntities(source).contains(entity);
        } catch (CommandSyntaxException e) {
            MonvhuaMod.LOGGER.warn("[Monvhua] Ignoring invalid injured bleeding entity selector: {}", selectorText, e);
            return false;
        }
    }

    private static boolean canTriggerBleeding(ServerLevel world, LivingEntity entity, InjuredBleedingConfig config) {
        int intervalTicks = Math.max(0, (int) Math.round(config.triggerIntervalSeconds * 20.0D));
        if (intervalTicks <= 0) {
            return true;
        }
        long now = world.getGameTime();
        Long lastTriggerTick = LAST_BLEEDING_TRIGGER_TICKS.get(entity.getUUID());
        if (lastTriggerTick != null && now - lastTriggerTick < intervalTicks) {
            return false;
        }
        LAST_BLEEDING_TRIGGER_TICKS.put(entity.getUUID(), now);
        return true;
    }

    private static void spawnBloodEffect(ServerLevel world, LivingEntity entity, float amount) {
        float damagePercent = amount / entity.getMaxHealth();
        Scale scale = Scale.fromDamagePercent(damagePercent);
        Random random = new Random(world.getGameTime() * 31L + entity.getId() * 131L + Float.floatToIntBits(amount));
        Vec3 origin = entity.position();
        Vec3 emitter = attackPartPos(entity, random);
        Vec3 emitterOffset = emitter.subtract(origin);
        InjuredBleedingConfig config = InjuredBleedingConfig.getInstance();
        int rampUpTicks = Math.max(0, (int) Math.round(config.sprayRampUpSeconds * 20.0D));
        int decayTicks = Math.max(1, (int) Math.round(config.sprayDecaySeconds * 20.0D));
        int sprayTicks = Math.max(1, rampUpTicks + decayTicks);
        int fadeTicks = Math.max(1, (int) Math.round(config.bloodSpotFadeSeconds * 20.0D));
        int dropCount = Math.clamp((int) Math.round(config.particlesPerSecond * effectiveFullSpeedSeconds(rampUpTicks, decayTicks)), 1, InjuredBleedingPackets.MAX_DROPS);

        List<InjuredBleedingPackets.BloodDropData> drops = new ArrayList<>(dropCount);
        for (int i = 0; i < dropCount; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(random.nextDouble()) * LANDING_RADIUS;
            int flightTicks = randomRangeInt(random, 4, 18);
            drops.add(new InjuredBleedingPackets.BloodDropData(
                    (float) angle,
                    (float) radius,
                    random.nextFloat() * 360.0F,
                    randomSprayDelay(random, i, dropCount, rampUpTicks, decayTicks, sprayTicks),
                    flightTicks,
                    random.nextInt()
            ));
        }

        InjuredBleedingPackets.BloodEffectS2C packet = new InjuredBleedingPackets.BloodEffectS2C(
                entity.getId(),
                origin.x,
                entity.getY(),
                origin.z,
                emitterOffset.x,
                emitterOffset.y,
                emitterOffset.z,
                scale.networkId(),
                fadeTicks,
                config.bloodSpotButterflyChancePercent,
                config.bloodButterflyLifetimeSeconds,
                drops
        );
        for (ServerPlayer player : world.players()) {
            if (player.distanceToSqr(entity) <= SYNC_DISTANCE_SQUARED) {
                ServerPlayNetworking.send(player, packet);
            }
        }
    }

    private static int randomSprayDelay(Random random, int index, int dropCount, int rampUpTicks, int decayTicks, int sprayTicks) {
        if (sprayTicks <= 1 || dropCount <= 1) return 0;
        double sample = (index + random.nextDouble()) / dropCount;
        return Math.clamp((int) Math.round(delayAtEmissionFraction(sample, rampUpTicks, decayTicks)), 0, sprayTicks - 1);
    }

    private static double effectiveFullSpeedSeconds(int rampUpTicks, int decayTicks) {
        return (rampUpTicks + decayTicks) / 40.0D;
    }

    private static double delayAtEmissionFraction(double fraction, int rampUpTicks, int decayTicks) {
        double rampArea = rampUpTicks * 0.5D;
        double decayArea = decayTicks * 0.5D;
        double totalArea = Math.max(0.0001D, rampArea + decayArea);
        double targetArea = Math.clamp(fraction, 0.0D, 1.0D) * totalArea;
        if (rampUpTicks > 0 && targetArea <= rampArea) {
            return Math.sqrt(2.0D * targetArea * rampUpTicks);
        }
        double decayTarget = targetArea - rampArea;
        double normalizedArea = Math.clamp(decayTarget / Math.max(0.0001D, decayArea), 0.0D, 1.0D);
        return rampUpTicks + decayTicks * (1.0D - Math.sqrt(1.0D - normalizedArea));
    }

    private static Vec3 attackPartPos(LivingEntity entity, Random random) {
        double height = entity.getBbHeight();
        BodyPart part = BodyPart.random(random);
        double yRatio = switch (part) {
            case HEAD -> 0.88D;
            case CHEST -> 0.58D;
            case LEGS -> 0.32D;
            case FEET -> 0.08D;
        };
        double sideAngle = random.nextDouble() * Math.PI * 2.0D;
        double sideRadius = Math.min(0.25D, Math.max(0.08D, entity.getBbWidth() * 0.35D));
        return new Vec3(
                entity.getX() + Math.cos(sideAngle) * sideRadius,
                entity.getY() + height * yRatio,
                entity.getZ() + Math.sin(sideAngle) * sideRadius
        );
    }

    private static int randomRangeInt(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    private enum BodyPart {
        HEAD,
        CHEST,
        LEGS,
        FEET;

        private static BodyPart random(Random random) {
            BodyPart[] values = values();
            return values[random.nextInt(values.length)];
        }
    }

    public static void syncConfigTo(ServerPlayer player) {
        ServerPlayNetworking.send(player, new InjuredBleedingPackets.ConfigS2C(InjuredBleedingConfig.getInstance().toJson()));
    }

    private static void updateConfig(ServerPlayer player, String json) {
        if (!player.hasPermissions(2) && !player.isCreative()) {
            player.displayClientMessage(Component.literal("\u00a7cNo permission to update injured bleeding config"), true);
            return;
        }
        InjuredBleedingConfig config = InjuredBleedingConfig.fromJson(json);
        if (!isValidEntitySelector(config.entitySelector)) {
            player.displayClientMessage(Component.literal("\u00a7cInvalid injured bleeding entity selector"), true);
            syncConfigTo(player);
            return;
        }
        InjuredBleedingConfig.setInstance(config);
        InjuredBleedingPackets.ConfigS2C sync = new InjuredBleedingPackets.ConfigS2C(config.toJson());
        for (ServerPlayer target : player.getServer().getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(target, sync);
        }
        player.displayClientMessage(Component.literal("\u00a7aInjured bleeding config updated"), true);
    }

    private static boolean isValidEntitySelector(String selectorText) {
        selectorText = InjuredBleedingConfig.normalizeEntitySelector(selectorText);
        if (selectorText == null || selectorText.isBlank()) {
            return true;
        }
        try {
            new EntitySelectorParser(new StringReader(selectorText), true).parse();
            return true;
        } catch (CommandSyntaxException e) {
            return false;
        }
    }

    private record Scale(int networkId) {
        private static Scale fromDamagePercent(float damagePercent) {
            if (damagePercent < 0.05F) {
                return new Scale(0);
            }
            if (damagePercent < 0.15F) {
                return new Scale(1);
            }
            if (damagePercent < 0.30F) {
                return new Scale(2);
            }
            return new Scale(3);
        }
    }
}
