package com.kuilunfuzhe.monvhua.features.block.body_skeletal;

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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public abstract class SkeletalBodyPartBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Shapes.box(0.25, 0.0, 0.25, 0.75, 0.85, 0.75);

    private final SkeletalBodyPart part;

    protected SkeletalBodyPartBlock(BlockBehaviour.Properties settings, SkeletalBodyPart part) {
        super(settings);
        this.part = part;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public SkeletalBodyPart getPart() {
        return part;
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

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!world.isClientSide && !player.isShiftKeyDown()) {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof BodyPartBlockEntity bodyPart) {
                player.openMenu(bodyPart);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        super.setPlacedBy(world, pos, state, placer, itemStack);
        if (!(world.getBlockEntity(pos) instanceof BodyPartBlockEntity bodyPart)) {
            return;
        }

        ResolvableProfile itemProfile = itemStack.get(DataComponents.PROFILE);
        if (itemProfile != null) {
            bodyPart.setOwner(itemProfile);
        } else if (placer instanceof Player player) {
            bodyPart.setOwner(new ResolvableProfile(player.getGameProfile()));
        }

        CustomData customData = itemStack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag nbt = customData.copyTag();
            if (nbt.contains("arm_model")) {
                nbt.getString("arm_model").ifPresent(bodyPart::setSkinType);
            }
            if (nbt.contains("local_skin")) {
                nbt.getString("local_skin").ifPresent(bodyPart::setLocalSkin);
            }
            if (bodyPart instanceof SkeletalBodyPartBlockEntity skeletal) {
                float pitch = nbt.getFloat("joint_pitch").orElse(0.0F);
                float yaw = nbt.getFloat("joint_yaw").orElse(0.0F);
                float roll = nbt.getFloat("joint_roll").orElse(0.0F);
                float bendPitch = nbt.getFloat("bend_pitch").orElse(0.0F);
                float bendYaw = nbt.getFloat("bend_yaw").orElse(0.0F);
                float bendRoll = nbt.getFloat("bend_roll").orElse(0.0F);
                skeletal.setSkeletalPose(pitch, yaw, roll, bendPitch, bendYaw, bendRoll);
            }
        }
        bodyPart.setChanged();
    }
}
