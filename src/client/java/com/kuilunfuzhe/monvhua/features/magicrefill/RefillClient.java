package com.kuilunfuzhe.monvhua.features.magicrefill;

import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import icyllis.modernui.core.Core;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.mc.ScreenCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class RefillClient {
    // A restored Fragment can be constructed on ModernUI's thread.
    private static volatile ClientPacketListener activeConnection;

    public static void initialize() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(literal(RefillPackets.COMMAND).executes(context -> {
                    var client = context.getSource().getClient();
                    // The chat screen closes after command execution returns.
                    client.schedule(() -> client.setScreen(MuiModApi.get().createScreen(
                            new RefillScreen(), new ScreenCallback() {
                                @Override public boolean isPauseScreen() { return false; }
                                @Override public boolean hasDefaultBackground() { return false; }
                                @Override public boolean shouldBlurBackground() { return false; }
                            }, null)));
                    return 1;
                })));
        ClientPlayConnectionEvents.JOIN.register((connection, sender, client) -> activeConnection = connection);
        ClientPlayNetworking.registerGlobalReceiver(RefillPackets.State.TYPE, (packet, context) -> {
            var connection = context.player().connection;
            if (Core.getUiHandlerAsync() != null) {
                Core.postOnUiThread(() -> RefillScreen.receive(connection, packet));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> {
            if (activeConnection == connection) activeConnection = null;
            if (Core.getUiHandlerAsync() != null) {
                Core.postOnUiThread(() -> RefillScreen.disconnected(connection));
            }
        });
    }

    static ClientPacketListener currentConnection() {
        return activeConnection;
    }

    static void send(RefillScreen screen, RefillPackets.Request request) {
        var client = Minecraft.getInstance();
        client.execute(() -> {
            if (screen.connection == null || client.getConnection() != screen.connection || !SafeClientNetworking.send(request)) {
                Core.postOnUiThread(() -> screen.unavailable(request.id()));
            }
        });
    }

    private RefillClient() {}
}
