package com.kuilunfuzhe.monvhua.features.block.body.torso;

import com.mojang.serialization.MapCodec;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 躯干方块，继承自 {@link BaseEntityBlock}，关联 {@link TorsoBlockEntity} 进行自定义渲染。
 * 方块本身不可见（{@link RenderShape#INVISIBLE}），通过 BlockEntity 渲染玩家躯干模型。
 * 放置时从物品 NBT 读取皮肤类型（arm_model、local_skin）并传递给方块实体。
 */
public class TorsoBlock extends BaseEntityBlock {
    /** 水平朝向属性，放置时面向玩家的相反方向 */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** 碰撞箱：宽0.5格（x/z方向居中），高0.75格，底部对齐 */
    private static final VoxelShape SHAPE = Shapes.box(0.25, 0, 0.25, 0.75, 0.75, 0.75);

    public TorsoBlock(Properties settings) {
        super(settings);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }


    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        // 必须实现抽象方法，返回一个能够反序列化该方块实例的Codec
        return simpleCodec(TorsoBlock::new);
    }

    // 去掉注释，并添加上日志
    /**
     * 右键交互：在服务端打开方块实体的配置界面。
     */
    @Override
    public InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
//        System.out.println("TorsoBlock.onUse called on " + (world.isClient ? "client" : "server"));
        if (!world.isClientSide) {
            BlockEntity be = world.getBlockEntity(pos);
//            System.out.println("BlockEntity: " + be);
            if (be instanceof BodyPartBlockEntity bodyPart) {
//                System.out.println("Opening screen...");
                player.openMenu(bodyPart);
            }
//            else {
//                System.out.println("BlockEntity is not BodyPartBlockEntity");
//            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
//        System.out.println("TorsoBlock.createBlockEntity called at " + pos);
        return new TorsoBlockEntity(pos, state);
    }

    /**
     * 方块放置回调：将放置者的皮肤信息（Profile）和模型覆盖标记（arm_model、local_skin）
     * 从物品 NBT 写入方块实体，用于后续渲染。
     */
    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        super.setPlacedBy(world, pos, state, placer, itemStack);
        if (world.getBlockEntity(pos) instanceof TorsoBlockEntity torsoEntity) {
            ResolvableProfile itemProfile = itemStack.get(DataComponents.PROFILE);
            if (itemProfile != null) {
                torsoEntity.setOwner(itemProfile);
            } else if (placer instanceof Player player) {
                torsoEntity.setOwner(new ResolvableProfile(player.getGameProfile()));
            }
            // 读取物品栈中的手臂模型覆盖标记
            CustomData customData = itemStack.get(DataComponents.CUSTOM_DATA);
            if (customData != null) {
                CompoundTag nbt = customData.copyTag();
                if (nbt.contains("arm_model")) {
                    nbt.getString("arm_model").ifPresent(torsoEntity::setSkinType);
                }
                if (nbt.contains("local_skin")) {
                    nbt.getString("local_skin").ifPresent(torsoEntity::setLocalSkin);
                }
            }
            torsoEntity.setChanged();
        }
    }
}