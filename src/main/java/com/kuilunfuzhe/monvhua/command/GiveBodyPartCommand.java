package com.kuilunfuzhe.monvhua.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;
import com.kuilunfuzhe.monvhua.config.BodyPoseDefaultsConfig;
import com.kuilunfuzhe.monvhua.features.block.body.BodyModelSelectionCatalog;
import com.kuilunfuzhe.monvhua.item.modblock.moditems.Assembly_ModItems;

public class GiveBodyPartCommand {
    // 内置皮肤列表（文件名不含扩展名）
    public static final String[] LOCAL_SKINS = BodyModelSelectionCatalog.LOCAL_SKINS;

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext registryAccess,
                                Commands.CommandSelection environment) {
        dispatcher.register(Commands.literal("clairvoyance-body-give_肢体获取")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("target", EntityArgument.player())
                        // 原始：从指定玩家获取肢体
                        .then(Commands.argument("source", EntityArgument.player())
                                .then(Commands.literal("all_全部")
                                        .executes(ctx -> giveAllParts(
                                                EntityArgument.getPlayer(ctx, "target"),
                                                EntityArgument.getPlayer(ctx, "source"),
                                                defaultSlim()
                                        ))
                                        .then(Commands.literal("slim_纤细")
                                                .executes(ctx -> giveAllParts(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        EntityArgument.getPlayer(ctx, "source"),
                                                        true
                                                ))
                                        )
                                )
                                .then(Commands.literal("torso_躯干")
                                        .executes(ctx -> giveBodyPart(
                                                EntityArgument.getPlayer(ctx, "target"),
                                                EntityArgument.getPlayer(ctx, "source"),
                                                "torso",
                                                defaultSlim()
                                        ))
                                        .then(Commands.literal("slim_纤细")
                                                .executes(ctx -> giveBodyPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        EntityArgument.getPlayer(ctx, "source"),
                                                        "torso",
                                                        true
                                                ))
                                        )
                                )
                                .then(Commands.literal("left_arm_左臂")
                                        .executes(ctx -> giveBodyPart(
                                                EntityArgument.getPlayer(ctx, "target"),
                                                EntityArgument.getPlayer(ctx, "source"),
                                                "left_arm",
                                                defaultSlim()
                                        ))
                                        .then(Commands.literal("slim_纤细")
                                                .executes(ctx -> giveBodyPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        EntityArgument.getPlayer(ctx, "source"),
                                                        "left_arm",
                                                        true
                                                ))
                                        )
                                )
                                .then(Commands.literal("right_arm_右臂")
                                        .executes(ctx -> giveBodyPart(
                                                EntityArgument.getPlayer(ctx, "target"),
                                                EntityArgument.getPlayer(ctx, "source"),
                                                "right_arm",
                                                defaultSlim()
                                        ))
                                        .then(Commands.literal("slim_纤细")
                                                .executes(ctx -> giveBodyPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        EntityArgument.getPlayer(ctx, "source"),
                                                        "right_arm",
                                                        true
                                                ))
                                        )
                                )
                                .then(Commands.literal("left_leg_左腿")
                                        .executes(ctx -> giveBodyPart(
                                                EntityArgument.getPlayer(ctx, "target"),
                                                EntityArgument.getPlayer(ctx, "source"),
                                                "left_leg",
                                                defaultSlim()
                                        ))
                                        .then(Commands.literal("slim_纤细")
                                                .executes(ctx -> giveBodyPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        EntityArgument.getPlayer(ctx, "source"),
                                                        "left_leg",
                                                        true
                                                ))
                                        )
                                )
                                .then(Commands.literal("right_leg_右腿")
                                        .executes(ctx -> giveBodyPart(
                                                EntityArgument.getPlayer(ctx, "target"),
                                                EntityArgument.getPlayer(ctx, "source"),
                                                "right_leg",
                                                defaultSlim()
                                        ))
                                        .then(Commands.literal("slim_纤细")
                                                .executes(ctx -> giveBodyPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        EntityArgument.getPlayer(ctx, "source"),
                                                        "right_leg",
                                                        true
                                                ))
                                        )
                                )
                                .then(Commands.literal("head_头")
                                        .executes(ctx -> giveBodyPart(
                                                EntityArgument.getPlayer(ctx, "target"),
                                                EntityArgument.getPlayer(ctx, "source"),
                                                "head",
                                                defaultSlim()
                                        ))
                                )
                        )
                        // 新增：使用内置皮肤
                        .then(Commands.literal("localskin_内置")
                                .then(Commands.argument("skinName", StringArgumentType.string())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(LOCAL_SKINS, builder))
                                        .then(Commands.literal("all_全部")
                                                .executes(ctx -> giveAllLocalSkinParts(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        StringArgumentType.getString(ctx, "skinName"),
                                                        defaultSlim()
                                                ))
                                                .then(Commands.literal("slim_纤细")
                                                        .executes(ctx -> giveAllLocalSkinParts(
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                StringArgumentType.getString(ctx, "skinName"),
                                                                true
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("torso_躯干")
                                                .executes(ctx -> giveLocalSkinPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        StringArgumentType.getString(ctx, "skinName"),
                                                        "torso",
                                                        defaultSlim()
                                                ))
                                                .then(Commands.literal("slim_纤细")
                                                        .executes(ctx -> giveLocalSkinPart(
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                StringArgumentType.getString(ctx, "skinName"),
                                                                "torso",
                                                                true
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("left_arm_左臂")
                                                .executes(ctx -> giveLocalSkinPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        StringArgumentType.getString(ctx, "skinName"),
                                                        "left_arm",
                                                        defaultSlim()
                                                ))
                                                .then(Commands.literal("slim_纤细")
                                                        .executes(ctx -> giveLocalSkinPart(
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                StringArgumentType.getString(ctx, "skinName"),
                                                                "left_arm",
                                                                true
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("right_arm_右臂")
                                                .executes(ctx -> giveLocalSkinPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        StringArgumentType.getString(ctx, "skinName"),
                                                        "right_arm",
                                                        defaultSlim()
                                                ))
                                                .then(Commands.literal("slim_纤细")
                                                        .executes(ctx -> giveLocalSkinPart(
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                StringArgumentType.getString(ctx, "skinName"),
                                                                "right_arm",
                                                                true
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("left_leg_左腿")
                                                .executes(ctx -> giveLocalSkinPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        StringArgumentType.getString(ctx, "skinName"),
                                                        "left_leg",
                                                        defaultSlim()
                                                ))
                                                .then(Commands.literal("slim_纤细")
                                                        .executes(ctx -> giveLocalSkinPart(
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                StringArgumentType.getString(ctx, "skinName"),
                                                                "left_leg",
                                                                true
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("right_leg_右腿")
                                                .executes(ctx -> giveLocalSkinPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        StringArgumentType.getString(ctx, "skinName"),
                                                        "right_leg",
                                                        defaultSlim()
                                                ))
                                                .then(Commands.literal("slim_纤细")
                                                        .executes(ctx -> giveLocalSkinPart(
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                StringArgumentType.getString(ctx, "skinName"),
                                                                "right_leg",
                                                                true
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("head_头")
                                                .executes(ctx -> giveLocalSkinPart(
                                                        EntityArgument.getPlayer(ctx, "target"),
                                                        StringArgumentType.getString(ctx, "skinName"),
                                                        "head",
                                                        defaultSlim()
                                                ))
                                                .then(Commands.literal("slim_纤细")
                                                        .executes(ctx -> giveLocalSkinPart(
                                                                EntityArgument.getPlayer(ctx, "target"),
                                                                StringArgumentType.getString(ctx, "skinName"),
                                                                "head",
                                                                true
                                                        ))
                                                )
                                        )
                                )
                        )
                )
        );
    }

    private static boolean defaultSlim() {
        return BodyPoseDefaultsConfig.getDefaultSlimModel();
    }

    private static int giveBodyPart(Player target, Player source, String part, boolean slim) {
        ItemStack stack = createPartStack(source, part, slim);
        if (stack.isEmpty()) return 0;
        if (!target.getInventory().add(stack)) {
            target.drop(stack, false);
        }
        target.displayClientMessage(Component.literal("获得了 " + source.getName().getString() + "的" + part), false);
        return 1;
    }

    private static int giveAllParts(Player target, Player source, boolean slim) {
        String[] parts = {"head", "torso", "left_arm", "right_arm", "left_leg", "right_leg"};
        for (String part : parts) {
            giveBodyPart(target, source, part, slim);
        }
        // 额外给予玩家头颅
        ItemStack headStack = new ItemStack(Items.PLAYER_HEAD);
        headStack.set(DataComponents.PROFILE, new ResolvableProfile(source.getGameProfile()));
        if (!target.getInventory().add(headStack)) {
            target.drop(headStack, false);
        }
        target.displayClientMessage(Component.literal("获得" + source.getName().getString() + "所有的身体部件"), false);
        return 1;
    }

    private static int giveLocalSkinPart(Player target, String skinName, String part, boolean slim) {
        ItemStack stack = createLocalSkinPartStack(skinName, part, slim);
        if (stack.isEmpty()) return 0;
        if (!target.getInventory().add(stack)) {
            target.drop(stack, false);
        }
        target.displayClientMessage(Component.literal("获得了 " + skinName + " 的" + part), false);
        return 1;
    }

    private static int giveAllLocalSkinParts(Player target, String skinName, boolean slim) {
        String[] parts = {"head", "torso", "left_arm", "right_arm", "left_leg", "right_leg"};
        for (String part : parts) {
            giveLocalSkinPart(target, skinName, part, slim);
        }
        target.displayClientMessage(Component.literal("获得内置皮肤 " + skinName + " 所有的身体部件"), false);
        return 1;
    }

    private static ItemStack createPartStack(Player source, String part, boolean slim) {
        Item item;
        String chineseName;
        switch (part) {
            case  "head":
                item = Assembly_ModItems.HEAD_ITEM;
                chineseName = "头";
                break;
            case "torso":
                item = Assembly_ModItems.TORSO_ITEM;
                chineseName = "躯干";
                break;
            case "left_arm":
                item = Assembly_ModItems.LEFT_ARM_ITEM;
                chineseName = "左臂";
                break;
            case "right_arm":
                item = Assembly_ModItems.RIGHT_ARM_ITEM;
                chineseName = "右臂";
                break;
            case "left_leg":
                item = Assembly_ModItems.LEFT_LEG_ITEM;
                chineseName = "左腿";
                break;
            case "right_leg":
                item = Assembly_ModItems.RIGHT_LEG_ITEM;
                chineseName = "右腿";
                break;
            default:
                return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.PROFILE, new ResolvableProfile(source.getGameProfile()));
        if (slim) {
            CompoundTag nbt = new CompoundTag();
            nbt.putString("arm_model", "slim");
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
        }
        String playerName = source.getName().getString();
        Component displayName = Component.literal("§6§k13§4" + playerName + "§r§6§k13§r" + "的" + chineseName);
        stack.set(DataComponents.CUSTOM_NAME, displayName);
        return stack;
    }

    private static ItemStack createLocalSkinPartStack(String skinName, String part, boolean slim) {
        Item item;
        String chineseName;
        switch (part) {
            case  "head":
                item = Assembly_ModItems.HEAD_ITEM;
                chineseName = "head";
                break;
            case "torso":
                item = Assembly_ModItems.TORSO_ITEM;
                chineseName = "躯干";
                break;
            case "left_arm":
                item = Assembly_ModItems.LEFT_ARM_ITEM;
                chineseName = "左臂";
                break;
            case "right_arm":
                item = Assembly_ModItems.RIGHT_ARM_ITEM;
                chineseName = "右臂";
                break;
            case "left_leg":
                item = Assembly_ModItems.LEFT_LEG_ITEM;
                chineseName = "左腿";
                break;
            case "right_leg":
                item = Assembly_ModItems.RIGHT_LEG_ITEM;
                chineseName = "右腿";
                break;
            default:
                return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item);
        // 存储内置皮肤信息
        CompoundTag nbt = new CompoundTag();
        nbt.putString("local_skin", skinName);
        if (slim) {
            nbt.putString("arm_model", "slim");
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
        Component displayName = Component.literal("§6§k13§4" + skinName + "§r§6§k13§r" + "的" + chineseName);
        stack.set(DataComponents.CUSTOM_NAME, displayName);
        return stack;
    }
}
