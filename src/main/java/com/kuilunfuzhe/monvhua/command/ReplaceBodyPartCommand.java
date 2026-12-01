package com.kuilunfuzhe.monvhua.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.item.modblock.moditems.Assembly_ModItems;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;

/**
 * /clairvoyance-肢体替换 命令，将玩家附近 3 格范围内的肢体展示实体的皮肤替换为内置皮肤或指定玩家的皮肤。
 * 支持 slim 手臂模型选项和分离整体肢体功能。
 */
public class ReplaceBodyPartCommand {
    /** 所有肢体物品（头、躯干、左/右臂、左/右腿），用于筛选附近的 ItemDisplayEntity */
    private static final Set<Item> BODY_PART_ITEMS = Set.of(
            Assembly_ModItems.HEAD_ITEM, Assembly_ModItems.TORSO_ITEM,
            Assembly_ModItems.LEFT_ARM_ITEM, Assembly_ModItems.RIGHT_ARM_ITEM,
            Assembly_ModItems.LEFT_LEG_ITEM, Assembly_ModItems.RIGHT_LEG_ITEM
    );

    /**
     * 注册 /clairvoyance-肢体替换 命令及其子命令（localskin / player / split）。
     */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext registryAccess,
                                Commands.CommandSelection environment) {
        dispatcher.register(Commands.literal("clairvoyance-body-replace_肢体替换")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("localskin_内置")
                        .then(Commands.argument("skinName", StringArgumentType.string())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(GiveBodyPartCommand.LOCAL_SKINS, builder))
                                .executes(ctx -> replaceWithLocalSkin(ctx, false))
                                .then(Commands.literal("slim_纤细")
                                        .executes(ctx -> replaceWithLocalSkin(ctx, true))
                                )
                        )
                )
                .then(Commands.literal("player_玩家")
                        .then(Commands.argument("playerName", StringArgumentType.string())
                                .executes(ctx -> replaceWithPlayer(ctx, false))
                                .then(Commands.literal("slim_纤细")
                                        .executes(ctx -> replaceWithPlayer(ctx, true))
                                )
                        )
                )
                .then(Commands.literal("split_分离")
                        .executes(ReplaceBodyPartCommand::splitCombined)
                )
        );
    }

    /**
     * 将附近肢体展示实体替换为指定内置皮肤。
     * @param slim 是否使用 slim 手臂模型
     */
    private static int replaceWithLocalSkin(CommandContext<CommandSourceStack> ctx, boolean slim) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String skinName = StringArgumentType.getString(ctx, "skinName");
        int count = replaceItemDisplays(player, skinName, slim);
        ctx.getSource().sendSuccess(() -> Component.literal("已将 " + count + " 个肢体展示实体替换为内置皮肤 " + skinName), true);
        return count;
    }

    /**
     * 将附近肢体展示实体替换为指定在线玩家的皮肤。
     * @param slim 是否使用 slim 手臂模型
     */
    private static int replaceWithPlayer(CommandContext<CommandSourceStack> ctx, boolean slim) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String targetName = StringArgumentType.getString(ctx, "playerName");
        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            source.sendFailure(Component.literal("玩家 " + targetName + " 不在线"));
            return 0;
        }
        int count = replaceItemDisplays(player, target, slim);
        source.sendSuccess(() -> Component.literal("已将 " + count + " 个肢体展示实体替换为玩家 " + targetName), true);
        return count;
    }

    /**
     * 替换玩家周围 3 格范围内的肢体 ItemDisplayEntity 为内置皮肤。
     * @param localSkin 内置皮肤名称
     * @param slim 是否使用 slim 模型
     * @return 替换的实体数量
     */
    private static int replaceItemDisplays(ServerPlayer player, String localSkin, boolean slim) {
        ServerLevel world = (ServerLevel) player.level();
        AABB box = new AABB(player.blockPosition()).inflate(3);
        List<ItemDisplay> entities = world.getEntitiesOfClass(ItemDisplay.class, box,
                e -> BODY_PART_ITEMS.contains(e.getItemStack().getItem()));

        for (ItemDisplay display : entities) {
            Item item = display.getItemStack().getItem();
            ItemStack newStack = createStackWithLocalSkin(item, localSkin, slim);
            display.setItemStack(newStack);
        }
        return entities.size();
    }

    /**
     * 替换玩家周围 3 格范围内的肢体 ItemDisplayEntity 为目标玩家的皮肤（使用 PROFILE 组件）。
     * @param target 皮肤来源玩家
     * @param slim 是否使用 slim 模型
     * @return 替换的实体数量
     */
    private static int replaceItemDisplays(ServerPlayer player, ServerPlayer target, boolean slim) {
        ServerLevel world = (ServerLevel) player.level();
        AABB box = new AABB(player.blockPosition()).inflate(3);
        List<ItemDisplay> entities = world.getEntitiesOfClass(ItemDisplay.class, box,
                e -> BODY_PART_ITEMS.contains(e.getItemStack().getItem()));

        ResolvableProfile profile = new ResolvableProfile(target.getGameProfile());
        for (ItemDisplay display : entities) {
            Item item = display.getItemStack().getItem();
            ItemStack newStack = createStackWithProfile(item, profile, slim);
            display.setItemStack(newStack);
        }
        return entities.size();
    }

    /**
     * 创建带有内置皮肤 NBT 数据的 ItemStack，通过 CUSTOM_DATA 组件存储 local_skin 和 arm_model。
     */
    private static ItemStack createStackWithLocalSkin(Item item, String skinName, boolean slim) {
        ItemStack stack = new ItemStack(item);
        CompoundTag nbt = new CompoundTag();
        nbt.putString("local_skin", skinName);
        if (slim) {
            nbt.putString("arm_model", "slim");
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("§6§k13§4" + skinName + "§r§6§k13§r的" + chineseName(item)));
        return stack;
    }

    /**
     * 创建带有 PROFILE 组件的 ItemStack，使其显示目标玩家的皮肤。
     */
    private static ItemStack createStackWithProfile(Item item, ResolvableProfile profile, boolean slim) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.PROFILE, profile);
        if (slim) {
            CompoundTag nbt = new CompoundTag();
            nbt.putString("arm_model", "slim");
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
        }
        String name = profile.gameProfile().getName();
        if (name != null) {
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("§6§k13§4" + name + "§r§6§k13§r的" + chineseName(item)));
        }
        return stack;
    }

    /**
     * 根据肢体物品返回其中文名称。
     * @return 中文名称，非肢体物品返回空字符串
     */
    private static String chineseName(Item item) {
        if (item == Assembly_ModItems.HEAD_ITEM) return "头";
        if (item == Assembly_ModItems.TORSO_ITEM) return "躯干";
        if (item == Assembly_ModItems.LEFT_ARM_ITEM) return "左臂";
        if (item == Assembly_ModItems.RIGHT_ARM_ITEM) return "右臂";
        if (item == Assembly_ModItems.LEFT_LEG_ITEM) return "左腿";
        if (item == Assembly_ModItems.RIGHT_LEG_ITEM) return "右腿";
        return "";
    }

    /**
     * 将玩家附近的整体肢体展示实体分离为单独的头/躯干/四肢展示实体。
     */
    private static int splitCombined(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int count = BodyPartManager.splitCombinedBody(player);
        ctx.getSource().sendSuccess(() -> Component.literal("已将 " + count + " 个整体肢体分离为单独肢体"), true);
        return count;
    }
}
