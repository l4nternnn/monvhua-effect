package com.kuilunfuzhe.monvhua.features.block.body.torso;

import com.kuilunfuzhe.monvhua.entity.ModBlockEntities;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 躯干方块实体，继承自 {@link BodyPartBlockEntity}。
 * 仅覆写构造函数以绑定对应的方块实体类型 {@code TORSO_BLOCK_ENTITY}，
 * 具体渲染和交互逻辑由父类统一处理。
 */
public class TorsoBlockEntity extends BodyPartBlockEntity {
    public TorsoBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TORSO_BLOCK_ENTITY, pos, state);
    }
}
