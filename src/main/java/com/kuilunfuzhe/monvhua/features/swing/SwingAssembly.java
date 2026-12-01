package com.kuilunfuzhe.monvhua.features.swing;

import com.kuilunfuzhe.monvhua.item.swing.SwingAssemblyItems;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Entry point for assembly. Keeping the item gate here prevents alternate callers bypassing it. */
public final class SwingAssembly {
    private SwingAssembly() {}

    public static void initialize() {
        com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.info("[SwingDiag] diagnostics-v1 registered; main-hand assembly callback enabled");
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (canAssemble(player.getMainHandItem()) || canAssemble(player.getOffhandItem())) {
                com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.info("[SwingDiag] CLICK side={} player={} dimension={} hand={} main={} off={} pos={} face={} sneaking={} spectator={}",
                        world.isClientSide() ? "CLIENT" : "SERVER", player.getName().getString(), world.dimension().location(), hand,
                        player.getMainHandItem(), player.getOffhandItem(), hit.getBlockPos().toShortString(), hit.getDirection(), player.isShiftKeyDown(), player.isSpectator());
            }
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !canAssemble(player.getMainHandItem())) return InteractionResult.PASS;
            if (!(world instanceof ServerLevel server)) return InteractionResult.PASS;
            SwingDiagnostics trace = new SwingDiagnostics();
            BlockPos pivot = hit.getBlockPos().immutable();
            trace.log("ASSEMBLY_BEGIN player=" + player.getName().getString() + " dimension=" + world.dimension().location() + " " + SwingDiagnostics.describe(server, pivot));
            if (!server.getEntitiesOfClass(SwingEntity.class, new AABB(pivot).inflate(4), e -> true).isEmpty()) {
                for (SwingEntity existing : server.getEntitiesOfClass(SwingEntity.class, new AABB(pivot).inflate(4), e -> true))
                    trace.log("BLOCKED_EXISTING uuid=" + existing.getUUID() + " pos=" + existing.position() + " box=" + existing.getBoundingBox() + " blocks=" + existing.structure().blocks().size());
                player.displayClientMessage(net.minecraft.network.chat.Component.literal("附近已有秋千，诊断 #" + trace.id), false);
                return InteractionResult.FAIL;
            }
            try {
                SwingEntity entity = assemble(server, player, pivot, false, hit.getDirection(), trace);
                if (entity == null) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal("未匹配到秋千，诊断 #" + trace.id + "；详见日志 [SwingDiag]"), false);
                    return InteractionResult.FAIL;
                }
                player.displayClientMessage(net.minecraft.network.chat.Component.literal("秋千结构已组装"), true);
                return InteractionResult.SUCCESS;
            } catch (IllegalArgumentException ex) {
                com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER.error("[SwingDiag #" + trace.id + "] ASSEMBLY_EXCEPTION", ex);
                player.displayClientMessage(net.minecraft.network.chat.Component.literal("无法组装秋千：" + ex.getMessage() + "，诊断 #" + trace.id), false);
                return InteractionResult.FAIL;
            }
        });
    }

    public static boolean canAssemble(ItemStack stack) {
        return !stack.isEmpty() && stack.is(SwingAssemblyItems.ASSEMBLE_STICK);
    }

    public static SwingEntity assemble(ServerLevel world, Player player, BlockPos pivot, boolean zAxis) {
        return assemble(world, player, pivot, zAxis, Direction.NORTH, new SwingDiagnostics());
    }

    private static SwingEntity assemble(ServerLevel world, Player player, BlockPos pivot, boolean zAxis, SwingDiagnostics trace) {
        return assemble(world, player, pivot, zAxis, Direction.NORTH, trace);
    }
    private static SwingEntity assemble(ServerLevel world, Player player, BlockPos pivot, boolean zAxis, Direction face, SwingDiagnostics trace) {
        if (!canAssemble(player.getMainHandItem())) return null;
        SwingAssemblyDetector.Result result = SwingAssemblyDetector.detect(world, pivot, trace);
        if (result == null) return null;
        SwingStructure structure = result.structure();
        if (player.isSpectator() || !player.getAbilities().mayBuild
                || structure.blocks().isEmpty() || structure.blocks().size() > SwingStructure.MAX_BLOCKS)
            throw new IllegalArgumentException("当前无法修改此结构");
        java.util.Set<BlockPos> selected = new java.util.HashSet<>();
        for (SwingBlock block : structure.blocks()) {
            BlockPos p = pivot.offset(block.localPos());
            if (!selected.add(p) || block.localPos().getY() >= 0 || !world.hasChunkAt(p)
                    || !world.getWorldBorder().isWithinBounds(p) || !player.mayInteract(world, p)
                    || world.getBlockEntity(p) != null || !world.getBlockState(p).equals(block.state())
                    || block.state().getDestroySpeed(world, p) < 0
                    || !(SwingBlockRoles.rope(block.state()) || SwingBlockRoles.seat(block.state()) || SwingBlockRoles.backrest(block.state())))
                throw new IllegalArgumentException("结构预检查失败：" + p.toShortString());
        }
        int inputSign = inputSign(result.zAxis(), face, player, pivot);
        SwingEntity entity = new SwingEntity(world, pivot.getCenter(), structure, result.zAxis(), inputSign);
        trace.log("COMMIT_BEGIN blocks=" + structure.blocks().size() + " zAxis=" + result.zAxis());
        java.util.List<SwingBlock> removed = new java.util.ArrayList<>();
        try {
            for (SwingBlock block : structure.blocks()) {
                BlockPos p = pivot.offset(block.localPos());
                // Defer neighbor updates until the complete snapshot has been removed.
                if (!world.setBlock(p, block.state().getFluidState().createLegacyBlock(),
                        net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE))
                    throw new IllegalStateException("方块移除失败：" + p.toShortString());
                removed.add(block);
            }
            if (!world.addFreshEntity(entity)) throw new IllegalStateException("实体生成失败");
        } catch (RuntimeException failure) {
            entity.discard();
            for (SwingBlock block : removed) {
                BlockPos p = pivot.offset(block.localPos());
                world.setBlock(p, block.state(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
                if (!world.getBlockState(p).equals(block.state()))
                    trace.log("ROLLBACK_FAILED pos=" + p.toShortString() + " saved=" + block.state());
            }
            trace.log("ROLLBACK restored=" + removed.size() + " reason=" + failure);
            throw new IllegalArgumentException("组装失败，已尝试恢复原结构", failure);
        }
        for (SwingBlock block : removed) {
            BlockPos p = pivot.offset(block.localPos());
            world.updateNeighborsAt(p, block.state().getBlock());
        }
        trace.log("SPAWN result=true uuid=" + entity.getUUID() + " pos=" + entity.position() + " box=" + entity.getBoundingBox());
        return entity;
    }
    private static int inputSign(boolean zAxis, Direction face, Player player, BlockPos pivot) {
        if (zAxis) {
            if (face == Direction.WEST) return -1;
            if (face == Direction.EAST) return 1;
            return player.getX() < pivot.getX() ? -1 : 1;
        }
        if (face == Direction.NORTH) return -1;
        if (face == Direction.SOUTH) return 1;
        return player.getZ() < pivot.getZ() ? -1 : 1;
    }
}
