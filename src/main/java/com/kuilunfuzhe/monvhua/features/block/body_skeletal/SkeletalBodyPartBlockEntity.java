package com.kuilunfuzhe.monvhua.features.block.body_skeletal;

import com.kuilunfuzhe.monvhua.features.block.body.BodyPartBlockEntity;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public class SkeletalBodyPartBlockEntity extends BodyPartBlockEntity implements GeoBlockEntity {
    private final SkeletalBodyPart part;
    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);
    private float jointPitch;
    private float jointYaw;
    private float jointRoll;
    private float bendPitch;
    private float bendYaw;
    private float bendRoll;

    public SkeletalBodyPartBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, SkeletalBodyPart part) {
        super(type, pos, state);
        this.part = part;
    }

    public SkeletalBodyPart getPart() {
        return part;
    }

    public String getBoneId() {
        return part.id();
    }

    @Nullable
    public String getParentBoneId() {
        return part.parentId();
    }

    public float getJointPitch() {
        return jointPitch;
    }

    public float getJointYaw() {
        return jointYaw;
    }

    public float getJointRoll() {
        return jointRoll;
    }

    public float getBendPitch() {
        return bendPitch;
    }

    public float getBendYaw() {
        return bendYaw;
    }

    public float getBendRoll() {
        return bendRoll;
    }

    public void setJointPose(float pitch, float yaw, float roll) {
        setSkeletalPose(pitch, yaw, roll, this.bendPitch, this.bendYaw, this.bendRoll);
    }

    public void setBendPose(float pitch, float yaw, float roll) {
        setSkeletalPose(this.jointPitch, this.jointYaw, this.jointRoll, pitch, yaw, roll);
    }

    public void setSkeletalPose(float jointPitch, float jointYaw, float jointRoll,
                                float bendPitch, float bendYaw, float bendRoll) {
        this.jointPitch = jointPitch;
        this.jointYaw = jointYaw;
        this.jointRoll = jointRoll;
        this.bendPitch = bendPitch;
        this.bendYaw = bendYaw;
        this.bendRoll = bendRoll;
        this.setChanged();
        if (this.level instanceof ServerLevel serverWorld) {
            serverWorld.getChunkSource().blockChanged(this.worldPosition);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animatableCache;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    protected void loadAdditional(ValueInput view) {
        super.loadAdditional(view);
        this.jointPitch = view.read("joint_pitch", Codec.FLOAT).orElse(0.0F);
        this.jointYaw = view.read("joint_yaw", Codec.FLOAT).orElse(0.0F);
        this.jointRoll = view.read("joint_roll", Codec.FLOAT).orElse(0.0F);
        this.bendPitch = view.read("bend_pitch", Codec.FLOAT).orElse(0.0F);
        this.bendYaw = view.read("bend_yaw", Codec.FLOAT).orElse(0.0F);
        this.bendRoll = view.read("bend_roll", Codec.FLOAT).orElse(0.0F);
    }

    @Override
    protected void saveAdditional(ValueOutput view) {
        super.saveAdditional(view);
        view.store("part", Codec.STRING, part.id());
        view.store("parent_part", Codec.STRING, part.parentId() == null ? "" : part.parentId());
        view.store("joint_pitch", Codec.FLOAT, jointPitch);
        view.store("joint_yaw", Codec.FLOAT, jointYaw);
        view.store("joint_roll", Codec.FLOAT, jointRoll);
        view.store("bend_pitch", Codec.FLOAT, bendPitch);
        view.store("bend_yaw", Codec.FLOAT, bendYaw);
        view.store("bend_roll", Codec.FLOAT, bendRoll);
    }
}
