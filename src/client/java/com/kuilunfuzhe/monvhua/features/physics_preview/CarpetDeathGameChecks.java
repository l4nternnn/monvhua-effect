package com.kuilunfuzhe.monvhua.features.physics_preview;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.util.UUID;

/** Actual optional Carpet bytecode, without remote profile lookups or existing saves. */
final class CarpetDeathGameChecks {
    private CarpetDeathGameChecks() {}
    static void run(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            world.getServer().runOnServer(server -> {
                var killed = player(server, "KilledBot", true, true);
                int before = bodies();
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "kill KilledBot");
                require(bodies() == before + 1, "/kill Carpet bot did not create exactly one body");
                require(!ForensicStore.get(server).life(killed.getUUID()).getStringOr("corpse", "").isEmpty(), "Missing frozen death");
                killed.kill(server.overworld());
                require(bodies() == before + 1, "Repeated bot /kill duplicated body");
                var damaged = player(server, "DamageBot", true, true);
                damaged.setHealth(1);
                before = bodies();
                boolean applied = damaged.hurtServer(server.overworld(), damaged.damageSources().genericKill(), 1000);
                require(bodies() == before + 1, "Actual Carpet damage death did not create exactly one body: applied="
                        + applied + " health=" + damaged.getHealth() + " alive=" + damaged.isAlive());
                var removed = player(server, "RemovedBot", true, true);
                before = bodies();
                try { removed.getClass().getMethod("kill", Component.class).invoke(removed, Component.literal("Test removal")); }
                catch (ReflectiveOperationException e) { throw new AssertionError(e); }
                require(bodies() == before, "Administrative bot removal created a body");
                var untagged = player(server, "UntaggedBot", true, false);
                untagged.kill(server.overworld());
                require(bodies() == before, "Untagged bot created a body");
                var real = player(server, "DisconnectTest", false, true);
                real.setHealth(0);
                real.connection.onDisconnect(new DisconnectionDetails(Component.literal("Test disconnect")));
                require(bodies() == before, "Real-player disconnect created a body");
                boolean enabled = ForensicConfig.current.enabled;
                try {
                    ForensicConfig.current.enabled = false;
                    var cosmetic = player(server, "CosmeticBot", true, true);
                    cosmetic.kill(server.overworld());
                    cosmetic.kill(server.overworld());
                    require(bodies() == before + 1, "Disabled-forensics bot /kill duplicated or lost cosmetic body");
                } finally { ForensicConfig.current.enabled = enabled; }
            });
            context.waitTicks(20);
            world.getServer().runOnServer(server -> require(bodies() == 3, "Delayed disconnections changed body count"));
        }
        try {
            Files.writeString(FabricLoader.getInstance().getGameDir().resolve("carpet-death-pass.txt"),
                    "PASS: real Carpet /kill, damage death, repeated kill, administrative removal, untagged bot, real-player zero-health disconnect, disabled-forensics deduplication; delayed disconnects unchanged.\n");
        } catch (java.io.IOException e) { throw new AssertionError(e); }
    }
    private static int bodies() { return CorpseLoadedIndex.snapshot().size(); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static ServerPlayer player(MinecraftServer server, String name, boolean fake, boolean tagged) {
        try {
            var profile = new GameProfile(UUID.randomUUID(), name);
            var options = ClientInformation.createDefault();
            ServerPlayer player;
            if (fake) {
                var constructor = Class.forName("carpet.patches.EntityPlayerMPFake").getDeclaredConstructor(
                        MinecraftServer.class, ServerLevel.class, GameProfile.class, ClientInformation.class, boolean.class);
                constructor.setAccessible(true);
                player = (ServerPlayer) constructor.newInstance(server, server.overworld(), profile, options, false);
            } else player = new ServerPlayer(server, server.overworld(), profile, options);
            var connection = (Connection) Class.forName("carpet.patches.FakeClientConnection")
                    .getConstructor(PacketFlow.class).newInstance(PacketFlow.SERVERBOUND);
            server.getPlayerList().placeNewPlayer(connection, player, new CommonListenerCookie(profile, 0, options, false));
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.setClientLoaded(true); // No client exists to send the usual load-complete acknowledgement.
            player.snapTo(.5, 100, .5, 0, 0);
            if (tagged) player.addTag("dead_body");
            return player;
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
}
