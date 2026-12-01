package com.kuilunfuzhe.monvhua.command;

import com.kuilunfuzhe.monvhua.features.swing.SwingEntity;
import com.kuilunfuzhe.monvhua.features.swing.SwingSpatialIndex;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

public final class SwingCommand {
    private SwingCommand() {}
    public static void register(CommandDispatcher<CommandSourceStack> d, net.minecraft.core.HolderLookup.Provider r, Commands.CommandSelection e) {
        d.register(Commands.literal("monvhua-swing")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("diagnose")
                        .then(Commands.argument("beam", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                .executes(c -> {
                                    var source = c.getSource();
                                    var pos = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "beam");
                                    var trace = new com.kuilunfuzhe.monvhua.features.swing.SwingDiagnostics();
                                    trace.log("READ_ONLY_DIAGNOSE dimension=" + source.getLevel().dimension().location());
                                    var result = com.kuilunfuzhe.monvhua.features.swing.SwingAssemblyDetector.detect(source.getLevel(), pos, trace);
                                    source.sendSuccess(() -> Component.literal("只读诊断 #" + trace.id + (result == null ? "：未匹配，查看 [SwingDiag] 日志" : "：匹配成功，未修改方块")), false);
                                    return result == null ? 0 : 1;
                                })))
                .then(Commands.literal("stats").executes(c -> {
                    SwingEntity swing = nearest(c.getSource());
                    if (swing == null) return 0;
                    c.getSource().sendSuccess(() -> Component.literal("Swing " + swing.getUUID()
                            + " blocks=" + swing.structure().blocks().size()
                            + " collisionBoxes=" + swing.cachedCollisionBoxCount()
                            + " collisionBuilds=" + swing.collisionBuilds()
                            + " bounds=" + swing.structureBounds()), false);
                    return 1;
                }))
                .then(Commands.literal("restore").executes(c -> restoreNearest(c.getSource())))
                .then(Commands.literal("remove").executes(c -> removeNearest(c.getSource()))));
    }
    private static SwingEntity nearest(CommandSourceStack source) {
        ServerLevel w = source.getLevel();
        var p = source.getPosition();
        AABB box = new AABB(p.x - 16, p.y - 16, p.z - 16, p.x + 16, p.y + 16, p.z + 16);
        java.util.List<SwingEntity> entities = SwingSpatialIndex.find(w, box);
        return entities.stream().min(java.util.Comparator.comparingDouble((SwingEntity e) -> e.structureBounds().distanceToSqr(p))).orElse(null);
    }
    private static int restoreNearest(CommandSourceStack s) { SwingEntity e=nearest(s); if(e==null){s.sendSuccess(()->Component.literal("附近没有秋千"),false);return 0;} e.ejectPassengers(); e.restoreStructure(); e.discard(); s.sendSuccess(()->Component.literal("秋千结构已恢复"),true); return 1; }
    private static int removeNearest(CommandSourceStack s) { SwingEntity e=nearest(s); if(e==null){s.sendSuccess(()->Component.literal("附近没有秋千"),false);return 0;} e.ejectPassengers(); e.discard(); s.sendSuccess(()->Component.literal("秋千实体已移除（方块不会恢复）"),true); return 1; }
}
