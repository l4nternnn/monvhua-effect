package com.kuilunfuzhe.monvhua.command;

import com.kuilunfuzhe.monvhua.features.block.body_skeletal.SkeletalBodyPartBlockEntity;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

public class SkeletalBodyPartCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext registryAccess,
                                Commands.CommandSelection environment) {
        dispatcher.register(Commands.literal("monvhua-skeletal-pose_骨骼姿态")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("pitch", FloatArgumentType.floatArg(-180.0F, 180.0F))
                                .then(Commands.argument("yaw", FloatArgumentType.floatArg(-180.0F, 180.0F))
                                        .then(Commands.argument("roll", FloatArgumentType.floatArg(-180.0F, 180.0F))
                                                .executes(ctx -> {
                                                    BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
                                                    float pitch = FloatArgumentType.getFloat(ctx, "pitch");
                                                    float yaw = FloatArgumentType.getFloat(ctx, "yaw");
                                                    float roll = FloatArgumentType.getFloat(ctx, "roll");
                                                    return setPose(ctx.getSource(), pos, pitch, yaw, roll);
                                                }))))));
    }

    private static int setPose(CommandSourceStack source, BlockPos pos, float pitch, float yaw, float roll) {
        BlockEntity blockEntity = source.getLevel().getBlockEntity(pos);
        if (!(blockEntity instanceof SkeletalBodyPartBlockEntity skeletal)) {
            source.sendFailure(Component.literal("Target block is not a skeletal body part"));
            return 0;
        }

        skeletal.setJointPose(pitch, yaw, roll);
        source.sendSuccess(() -> Component.literal("Set " + skeletal.getBoneId() + " pose to pitch="
                + pitch + ", yaw=" + yaw + ", roll=" + roll), true);
        return 1;
    }
}
