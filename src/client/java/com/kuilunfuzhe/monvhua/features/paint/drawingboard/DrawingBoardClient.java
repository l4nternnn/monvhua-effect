package com.kuilunfuzhe.monvhua.features.paint.drawingboard;

import com.kuilunfuzhe.monvhua.entity.ModBlockEntities;
import com.kuilunfuzhe.monvhua.features.paint.drawingboard.client.DrawingBoardBlockEntityRenderer;
import com.kuilunfuzhe.monvhua.features.paint.drawingboard.client.DrawingBoardScreen;
import com.kuilunfuzhe.monvhua.network.drawingboard.DrawingBoardPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class DrawingBoardClient {
    private DrawingBoardClient() {
    }

    public static void initialize() {
        BlockEntityRenderers.register(
                ModBlockEntities.DRAWING_BOARD_BLOCK_ENTITY,
                DrawingBoardBlockEntityRenderer::new
        );
        ClientPlayNetworking.registerGlobalReceiver(DrawingBoardPackets.SyncS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    if (context.client().level != null
                            && context.client().level.getBlockEntity(packet.pos()) instanceof DrawingBoardBlockEntity board) {
                        board.setPixels(packet.width(), packet.height(), packet.pixels());
                    }
                    DrawingBoardScreen.receiveSync(packet.pos(), packet.width(), packet.height(), packet.pixels());
                }));
        ClientPlayNetworking.registerGlobalReceiver(DrawingBoardPackets.PatchS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    if (context.client().level != null
                            && context.client().level.getBlockEntity(packet.pos()) instanceof DrawingBoardBlockEntity board
                            && board.getCanvasWidth() == packet.width()
                            && board.getCanvasHeight() == packet.height()) {
                        board.applyPatch(packet.indices(), packet.colors());
                    }
                    DrawingBoardScreen.receivePatch(packet.pos(), packet.width(), packet.height(), packet.indices(), packet.colors());
                }));
        ClientPlayNetworking.registerGlobalReceiver(DrawingBoardPackets.OpenS2C.ID, (packet, context) ->
                context.client().execute(() -> Minecraft.getInstance().setScreen(new DrawingBoardScreen(packet.pos()))));
    }
}
