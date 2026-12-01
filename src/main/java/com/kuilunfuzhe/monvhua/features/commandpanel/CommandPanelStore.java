package com.kuilunfuzhe.monvhua.features.commandpanel;

import com.mojang.serialization.Codec;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class CommandPanelStore extends SavedData {
    private String json = "[]";
    public static final Codec<CommandPanelStore> CODEC = Codec.STRING.xmap(s -> { CommandPanelStore v=new CommandPanelStore(); v.json=s; return v; }, v -> v.json);
    public static final SavedDataType<CommandPanelStore> TYPE = new SavedDataType<>("monvhua_command_panels", CommandPanelStore::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    public CommandPanelStore() {}

    public static CommandPanelStore get(ServerLevel world){return world.getDataStorage().computeIfAbsent(TYPE);}


}
