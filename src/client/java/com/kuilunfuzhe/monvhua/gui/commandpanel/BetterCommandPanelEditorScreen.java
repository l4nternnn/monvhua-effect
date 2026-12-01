package com.kuilunfuzhe.monvhua.gui.commandpanel;

import bettercommandblockui.main.ui.screen.AbstractBetterCommandBlockScreen;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.phys.Vec3;

final class BetterCommandPanelEditorScreen extends AbstractBetterCommandBlockScreen {
    private final Screen parent;
    private final Consumer<String> saved;

    BetterCommandPanelEditorScreen(Screen parent, String command, Consumer<String> saved) {
        this.parent = parent;
        this.saved = saved;
        this.commandExecutor = new LocalCommandExecutor(command);
    }

    @Override
    protected void syncSettingsToServer(BaseCommandBlock executor) {
        String command = consoleCommandTextField.getValue();
        executor.setCommand(command);
        saved.accept(command);
    }

    @Override
    protected void commitAndClose() {
        commit();
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class LocalCommandExecutor extends BaseCommandBlock {
        LocalCommandExecutor(String command) {
            setCommand(command == null ? "" : command);
            setTrackOutput(false);
        }

        @Override public ServerLevel getLevel() { return null; }
        @Override public void onUpdated() {}
        @Override public Vec3 getPosition() { return Vec3.ZERO; }
        @Override public CommandSourceStack createCommandSourceStack() { return null; }
        @Override public boolean isValid() { return true; }
    }
}
