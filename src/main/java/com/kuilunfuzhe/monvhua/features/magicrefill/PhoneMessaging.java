package com.kuilunfuzhe.monvhua.features.magicrefill;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.protocol.common.ClientboundClearDialogPacket;
import net.minecraft.network.protocol.common.ClientboundShowDialogPacket;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

final class PhoneMessaging {
    enum Phone {
        HANNA("远野 汉娜", 0x55FF55), EMA("樱羽 艾玛", 0xFF5555),
        MILYA("佐伯 米莉亚", 0xFFFF55), CERO("二阶堂 希罗", 0xAA0000),
        COCO("泽渡 可可", 0xEB7114), ANAN("夏目 安安", 0x0000AA),
        YALISA("紫藤 亚里沙", 0xAAAAAA), LEIYA("莲见 蕾雅", 0xFFAA00),
        MAGO("宝生 玛格", 0xAA00AA), NNK("黑部 奈叶香", 0x555555),
        NOA("城崎 诺亚", 0x55FFFF), SHERRY("橘 雪莉", 0x5555FF),
        YUKI("月代 雪", 0xFFFFFF), MLL("冰上 梅露露", 0xFFFFFF),
        MASTER("典狱长", 0xAAAAAA);

        final String title;
        final String key;
        final int color;

        Phone(String title, int color) {
            this.title = title;
            this.color = color;
            this.key = name().toLowerCase(Locale.ROOT);
        }
    }

    record Message(String text, Phone target) {}

    private static final ResourceLocation WARDEN = ResourceLocation.fromNamespaceAndPath("monvhua", "warden_message");
    private static final ResourceLocation PRIVATE = ResourceLocation.fromNamespaceAndPath("monvhua", "phone_message");
    private static final ResourceLocation CLOSE = ResourceLocation.fromNamespaceAndPath("monvhua", "phone_close");
    private static final ResourceKey<Dialog> DIALOG =
            ResourceKey.create(Registries.DIALOG, ResourceLocation.fromNamespaceAndPath("manosaba", "message"));
    private static final Map<ResourceLocation, Phone> MODELS = new HashMap<>();
    private static final Map<String, Phone> TARGETS = new HashMap<>();
    private static final SoundEvent SENT = SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace("block.amethyst_block.resonate"));
    private static final SoundEvent RECEIVED = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("manosaba", "gugu"));

    static {
        for (var phone : Phone.values()) {
            TARGETS.put(phone.key, phone);
            if (phone != Phone.MASTER) {
                MODELS.put(ResourceLocation.fromNamespaceAndPath("manosaba", "phone_" + phone.key), phone);
            }
        }
    }

    static boolean handles(ResourceLocation id) {
        return WARDEN.equals(id) || PRIVATE.equals(id) || CLOSE.equals(id);
    }

    static boolean available(MinecraftServer server) {
        return server.registryAccess().lookup(Registries.DIALOG).flatMap(lookup -> lookup.get(DIALOG)).isPresent();
    }

    static boolean warden(ResourceLocation id) {
        return WARDEN.equals(id);
    }

    static boolean close(ResourceLocation id) {
        return CLOSE.equals(id);
    }

    static Message read(ServerboundCustomClickActionPacket packet) {
        if (!(packet.payload().orElse(null) instanceof CompoundTag data)
                || !(data.get("msg") instanceof StringTag text)) {
            return null;
        }
        String body = text.asString().orElseThrow().replace("\r\n", "\n").replace('\r', '\n');
        if (body.length() > 1000 || 1 + body.chars().filter(ch -> ch == '\n').count() > 30) {
            return null;
        }
        return new Message(body, data.getString("target").map(TARGETS::get).orElse(null));
    }

    private static Phone model(ItemStack stack) {
        return stack.isEmpty() ? null : MODELS.get(stack.get(DataComponents.ITEM_MODEL));
    }

    static EnumSet<Phone> heldPhones(ServerPlayer player) {
        var held = EnumSet.noneOf(Phone.class);
        for (var stack : player.getInventory().getNonEquipmentItems()) {
            addPhone(held, stack);
        }
        addPhone(held, player.getOffhandItem());
        if (player.getTags().contains("master") || player.getTags().contains("changwu")) {
            held.add(Phone.MASTER);
        }
        return held;
    }

    private static void addPhone(EnumSet<Phone> phones, ItemStack stack) {
        Phone phone = model(stack);
        if (phone != null) {
            phones.add(phone);
        }
    }

    static boolean holds(ServerPlayer player, Phone phone) {
        if (phone == Phone.MASTER) {
            return player.getTags().contains("master") || player.getTags().contains("changwu");
        }
        return model(player.getOffhandItem()) == phone
                || player.getInventory().getNonEquipmentItems().stream().anyMatch(stack -> model(stack) == phone);
    }

    static Phone openPhone(ServerPlayer player) {
        Phone main = model(player.getMainHandItem());
        Phone off = model(player.getOffhandItem());
        Phone sender = main == null ? off : main;
        if (sender == null) {
            return null;
        }
        if (player.getTags().contains("master")) {
            sender = Phone.MASTER;
        }
        var dialog = player.registryAccess().lookup(Registries.DIALOG).flatMap(lookup -> lookup.get(DIALOG));
        if (dialog.isEmpty()) {
            return null;
        }
        player.connection.send(new ClientboundShowDialogPacket(dialog.orElseThrow()));
        return sender;
    }

    static boolean isWardenRecipient(ServerPlayer player) {
        return !player.getTags().contains("player");
    }

    static void putDownPhone(ServerPlayer player) {
        player.connection.send(ClientboundClearDialogPacket.INSTANCE);
        player.displayClientMessage(Component.literal("你想了想，放下了手机").withStyle(ChatFormatting.GRAY), false);
    }

    private static Component body(String message) {
        return Component.literal(message).withStyle(style -> style.withColor(ChatFormatting.WHITE).withBold(false));
    }

    private static Component name(ServerPlayer player) {
        return Component.literal(player.getGameProfile().getName());
    }

    private static Component recipientHover(Phone target) {
        return Component.literal("收件人: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(target.title).withStyle(ChatFormatting.AQUA));
    }

    static void sendToWarden(ServerPlayer sender, String message, List<ServerPlayer> recipients) {
        var text = Component.empty()
                .append(Component.literal("[紧急消息] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(
                                Component.literal("此消息仅典狱长及场务可见")))))
                .append(name(sender).copy().withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" 向典狱长发送了：").withStyle(ChatFormatting.GRAY))
                .append(body(message));
        recipients.forEach(player -> player.displayClientMessage(text, false));
    }

    static void sendPrivate(ServerPlayer sender, Phone from, Message message,
                            List<ServerPlayer> recipients, List<ServerPlayer> auditors) {
        if (recipients.isEmpty()) {
            sender.displayClientMessage(Component.literal("发送失败：对方手机未开机或不在服务区。")
                    .withStyle(ChatFormatting.RED), false);
            return;
        }
        var target = message.target();
        var hover = new HoverEvent.ShowText(recipientHover(target));
        var targetName = Component.literal(target.title).withStyle(ChatFormatting.AQUA);
        play(sender, SENT, 2);
        sender.displayClientMessage(Component.empty()
                .append(Component.literal("[↗ 已发送] ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                        .withStyle(style -> style.withHoverEvent(hover)))
                .append(Component.literal("给 ").withStyle(ChatFormatting.GRAY)).append(targetName)
                .append(Component.literal(" 发送了：").withStyle(ChatFormatting.GRAY)).append(body(message.text())), false);
        var prefix = from == Phone.MASTER
                ? Component.literal("[典狱长私信] ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                : Component.literal("[✉ 手机消息] ").withStyle(ChatFormatting.GRAY);
        var incoming = Component.empty().append(prefix.withStyle(style -> style.withHoverEvent(hover)))
                .append(Component.literal(from.title + ": ").withStyle(style -> style.withColor(from.color)
                        .withBold(from == Phone.MASTER))).append(body(message.text()));
        var auditHover = Component.literal("此消息仅场务与观众可见\n\n").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("真实发件人: ")).append(name(sender))
                .append(Component.literal("\n实际收件人: "));
        for (int i = 0; i < recipients.size(); i++) {
            if (i > 0) {
                auditHover.append(", ");
            }
            var recipient = recipients.get(i);
            auditHover.append(name(recipient).copy().withStyle(ChatFormatting.YELLOW));
            play(recipient, RECEIVED, 1);
            recipient.displayClientMessage(incoming, false);
        }
        var audit = Component.empty()
                .append(Component.literal("【消息记录】").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
                        .withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(auditHover))))
                .append(Component.literal(from.title).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                .append(Component.literal(" 给 ")).append(Component.literal(target.title))
                .append(Component.literal(" 发送了：")).append(body(message.text()));
        auditors.forEach(player -> player.displayClientMessage(audit, false));
    }

    private static void play(ServerPlayer player, SoundEvent sound, float volume) {
        player.connection.send(new ClientboundSoundPacket(Holder.direct(sound), SoundSource.MASTER,
                player.getX(), player.getY(), player.getZ(), volume, 1, player.getRandom().nextLong()));
    }
}
