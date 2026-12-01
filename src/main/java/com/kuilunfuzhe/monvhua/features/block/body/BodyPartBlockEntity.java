package com.kuilunfuzhe.monvhua.features.block.body;

import com.kuilunfuzhe.monvhua.screen.BodyPartScreenHandler;
import com.kuilunfuzhe.monvhua.util.ImplementedInventory;
import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.Base64;

/**
 * 肢体方块实体。
 * 存储皮肤 Profile 数据（异步解析玩家皮肤纹理）、内置皮肤名称、
 * 皮肤类型检测（Steve/Alex）、9 格物品栏，并提供 GUI 接口。
 * 支持从 NBT 读写数据以在方块实体中持久化。
 */
public class BodyPartBlockEntity extends BlockEntity implements ImplementedInventory, MenuProvider {
    // ========== 皮肤数据部分 ==========
    @Nullable private ResolvableProfile owner;
    @Nullable private CompletableFuture<ResolvableProfile> loadingFuture;
    @Nullable private UUID playerUuid;
    private String skinType = "default"; // "default" = Steve, "slim" = Alex
    @Nullable private String localSkin; // 内置皮肤名称，null表示使用玩家皮肤

    public BodyPartBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Nullable
    public ResolvableProfile getOwner() {
        return owner;
    }

    /**
     * 设置方块实体的皮肤拥有者，提取 UUID 和皮肤类型。
     * 如果 Profile 不完整（isCompleted=false），则异步解析皮肤纹理，完成后同步到客户端。
     * @param owner 玩家 Profile 组件
     */
    public void setOwner(ResolvableProfile owner) {
        this.owner = owner;
        // 提取UUID和皮肤类型
        if (owner != null && owner.gameProfile() != null) {
            this.playerUuid = owner.gameProfile().getId();
            this.skinType = detectSkinType(owner.gameProfile());
        }
        this.setChanged();
        // 仅在服务端且 owner 不完整时触发异步解析
        if (this.level != null && !this.level.isClientSide && owner != null && !owner.isResolved()) {
            if (this.loadingFuture != null) this.loadingFuture.cancel(false);
            this.loadingFuture = owner.resolve().thenApplyAsync(resolved -> {
                if (resolved != null && !resolved.equals(this.owner)) {
                    this.owner = resolved;
                    if (resolved.gameProfile() != null) {
                        this.playerUuid = resolved.gameProfile().getId();
                        this.skinType = detectSkinType(resolved.gameProfile());
                    }
                    this.setChanged();
                    // 同步到客户端
                    if (this.level != null && !this.level.isClientSide) {
                        ((ServerLevel) this.level).getChunkSource().blockChanged(this.worldPosition);
                    }
                }
                return resolved;
            }, Util.backgroundExecutor());
        } else {
            // 如果 owner 完整或为客户端，直接同步
            if (this.level != null && !this.level.isClientSide) {
                ((ServerLevel) this.level).getChunkSource().blockChanged(this.worldPosition);
            }
        }
    }

    @Nullable
    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getSkinType() {
        return skinType;
    }

    /**
     * 设置皮肤类型并同步到客户端。
     * @param skinType "default" 表示 Steve，"slim" 表示 Alex
     */
    public void setSkinType(String skinType) {
        this.skinType = skinType;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            ((ServerLevel) this.level).getChunkSource().blockChanged(this.worldPosition);
        }
    }

    @Nullable
    public String getLocalSkin() {
        return localSkin;
    }

    /**
     * 设置内置皮肤名称并同步到客户端。为 null 时表示使用玩家皮肤。
     * @param localSkin 内置皮肤名称，null 表示使用玩家 Profile 皮肤
     */
    public void setLocalSkin(@Nullable String localSkin) {
        this.localSkin = localSkin;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            ((ServerLevel) this.level).getChunkSource().blockChanged(this.worldPosition);
        }
    }

    /**
     * 从GameProfile的纹理属性中检测皮肤类型（"slim"=Alex, "default"=Steve）
     */
    public static String detectSkinType(GameProfile profile) {
        if (profile == null) return "default";
        for (Property prop : profile.getProperties().get("textures")) {
            try {
                String json = new String(Base64.getDecoder().decode(prop.value()));
                JsonObject root = JsonParser.parseString(json).getAsJsonObject();
                if (root.has("textures") && root.get("textures").isJsonObject()) {
                    JsonObject textures = root.get("textures").getAsJsonObject();
                    if (textures.has("SKIN") && textures.get("SKIN").isJsonObject()) {
                        JsonObject skin = textures.get("SKIN").getAsJsonObject();
                        if (skin.has("metadata") && skin.get("metadata").isJsonObject()) {
                            JsonObject metadata = skin.get("metadata").getAsJsonObject();
                            if (metadata.has("model") && "slim".equals(metadata.get("model").getAsString())) {
                                return "slim";
                            }
                        }
                    }
                }
            } catch (Exception ignored) { }
        }
        return "default";
    }

    @Override
    protected void loadAdditional(ValueInput view) {
        super.loadAdditional(view);
        // 读取物品栏
        ContainerHelper.loadAllItems(view, inventory);
        // 读取 owner
        Optional<ResolvableProfile> optional = view.read("owner", ResolvableProfile.CODEC);
        this.owner = optional.orElse(null);
        // 读取持久化的UUID和皮肤类型
        Optional<UUID> uuidOpt = view.read("player_uuid", UUIDUtil.AUTHLIB_CODEC);
        this.playerUuid = uuidOpt.orElse(null);
        this.skinType = view.read("skin_type", Codec.STRING).orElse("default");
        this.localSkin = view.read("local_skin", Codec.STRING).orElse(null);
        // 如果 owner 存在且不完整，尝试解析（仅在服务端）
        if (this.owner != null && !this.owner.isResolved() && this.level != null && !this.level.isClientSide) {
            this.setOwner(this.owner);
        } else if (this.owner != null && this.owner.isResolved() && this.level != null && !this.level.isClientSide) {
            // 已完成，同步到客户端（确保纹理立即显示）
            ((ServerLevel) this.level).getChunkSource().blockChanged(this.worldPosition);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput view) {
        super.saveAdditional(view);
        ContainerHelper.saveAllItems(view, inventory);
        if (this.owner != null) {
            view.store("owner", ResolvableProfile.CODEC, this.owner);
        }
        if (this.playerUuid != null) {
            view.store("player_uuid", UUIDUtil.AUTHLIB_CODEC, this.playerUuid);
        }
        view.store("skin_type", Codec.STRING, this.skinType);
        if (this.localSkin != null) {
            view.store("local_skin", Codec.STRING, this.localSkin);
        }
    }

    // ========== 物品栏部分 ==========
    private final NonNullList<ItemStack> inventory = NonNullList.withSize(9, ItemStack.EMPTY);

    @Override
    public NonNullList<ItemStack> getItems() {
        return inventory;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        getItems().set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        this.setChanged();
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack result = ImplementedInventory.super.removeItem(slot, count);
        if (!result.isEmpty()) this.setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack result = ImplementedInventory.super.removeItemNoUpdate(slot);
        if (!result.isEmpty()) this.setChanged();
        return result;
    }

    @Override
    public void clearContent() {
        getItems().clear();
        this.setChanged();
    }

    // ========== GUI 部分 ==========
    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player player) {
        return new BodyPartScreenHandler(syncId, inv, this);
    }
}