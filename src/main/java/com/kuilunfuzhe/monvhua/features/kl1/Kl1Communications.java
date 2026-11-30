package com.kuilunfuzhe.monvhua.features.kl1;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtString;
import net.minecraft.network.packet.c2s.common.CustomClickActionC2SPacket;
import net.minecraft.network.packet.s2c.common.ClearDialogS2CPacket;
import net.minecraft.network.packet.s2c.common.ShowDialogS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class Kl1Communications {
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

    private static final Identifier WARDEN = Identifier.of("monvhua", "warden_message");
    private static final Identifier PRIVATE = Identifier.of("monvhua", "phone_message");
    private static final Identifier CLOSE = Identifier.of("monvhua", "phone_close");
    private static final Map<Identifier, Phone> MODELS = new HashMap<>();
    private static final Map<String, Phone> TARGETS = new HashMap<>();
    private static final SoundEvent SENT = SoundEvent.of(Identifier.ofVanilla("block.amethyst_block.resonate"));
    private static final SoundEvent RECEIVED = SoundEvent.of(Identifier.of("manosaba", "gugu"));

    static {
        for (var phone : Phone.values()) {
            TARGETS.put(phone.key, phone);
            if (phone != Phone.MASTER) {
                MODELS.put(Identifier.of("manosaba", "phone_" + phone.key), phone);
            }
        }
    }

    static boolean handles(Identifier id) {
        return WARDEN.equals(id) || PRIVATE.equals(id) || CLOSE.equals(id);
    }

    static boolean warden(Identifier id) {
        return WARDEN.equals(id);
    }

    static boolean close(Identifier id) {
        return CLOSE.equals(id);
    }

    static Message read(CustomClickActionC2SPacket packet) {
        if (!(packet.payload().orElse(null) instanceof NbtCompound data)
                || !(data.get("msg") instanceof NbtString text)) {
            return null;
        }
        String body = text.asString().orElseThrow().replace("\r\n", "\n").replace('\r', '\n');
        if (body.length() > 1000 || 1 + body.chars().filter(ch -> ch == '\n').count() > 30) {
            return null;
        }
        return new Message(body, data.getString("target").map(TARGETS::get).orElse(null));
    }

    private static Phone model(ItemStack stack) {
        return stack.isEmpty() ? null : MODELS.get(stack.get(DataComponentTypes.ITEM_MODEL));
    }

    static EnumSet<Phone> heldPhones(ServerPlayerEntity player) {
        var held = EnumSet.noneOf(Phone.class);
        for (var stack : player.getInventory().getMainStacks()) {
            addPhone(held, stack);
        }
        addPhone(held, player.getOffHandStack());
        if (player.getCommandTags().contains("master") || player.getCommandTags().contains("changwu")) {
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

    static boolean holds(ServerPlayerEntity player, Phone phone) {
        if (phone == Phone.MASTER) {
            return player.getCommandTags().contains("master") || player.getCommandTags().contains("changwu");
        }
        return model(player.getOffHandStack()) == phone
                || player.getInventory().getMainStacks().stream().anyMatch(stack -> model(stack) == phone);
    }

    static Phone openPhone(ServerPlayerEntity player) {
        Phone main = model(player.getMainHandStack());
        Phone off = model(player.getOffHandStack());
        Phone sender = main == null ? off : main;
        if (sender == null) {
            return null;
        }
        if (player.getCommandTags().contains("master")) {
            sender = Phone.MASTER;
        }
        var key = RegistryKey.of(RegistryKeys.DIALOG, Identifier.of("manosaba", "message"));
        var dialog = player.getRegistryManager().getOrThrow(RegistryKeys.DIALOG).getOptional(key);
        if (dialog.isEmpty()) {
            return null;
        }
        player.networkHandler.sendPacket(new ShowDialogS2CPacket(dialog.orElseThrow()));
        return sender;
    }

    static boolean isWardenRecipient(ServerPlayerEntity player) {
        return !player.getCommandTags().contains("player");
    }

    static void putDownPhone(ServerPlayerEntity player) {
        player.networkHandler.sendPacket(ClearDialogS2CPacket.INSTANCE);
        player.sendMessage(Text.literal("你想了想，放下了手机").formatted(Formatting.GRAY), false);
    }

    private static Text body(String message) {
        return Text.literal(message).styled(style -> style.withColor(Formatting.WHITE).withBold(false));
    }

    private static Text name(ServerPlayerEntity player) {
        return Text.literal(player.getGameProfile().getName());
    }

    private static Text recipientHover(Phone target) {
        return Text.literal("收件人: ").formatted(Formatting.GRAY)
                .append(Text.literal(target.title).formatted(Formatting.AQUA));
    }

    static void sendToWarden(ServerPlayerEntity sender, String message, List<ServerPlayerEntity> recipients) {
        var text = Text.empty()
                .append(Text.literal("[紧急消息] ").formatted(Formatting.GOLD, Formatting.BOLD)
                        .styled(style -> style.withHoverEvent(new HoverEvent.ShowText(
                                Text.literal("此消息仅典狱长及场务可见")))))
                .append(name(sender).copy().formatted(Formatting.YELLOW))
                .append(Text.literal(" 向典狱长发送了：").formatted(Formatting.GRAY))
                .append(body(message));
        recipients.forEach(player -> player.sendMessage(text, false));
    }

    static void sendPrivate(ServerPlayerEntity sender, Phone from, Message message,
                            List<ServerPlayerEntity> recipients, List<ServerPlayerEntity> auditors) {
        if (recipients.isEmpty()) {
            sender.sendMessage(Text.literal("发送失败：对方手机未开机或不在服务区。")
                    .formatted(Formatting.RED), false);
            return;
        }
        var target = message.target();
        var hover = new HoverEvent.ShowText(recipientHover(target));
        var targetName = Text.literal(target.title).formatted(Formatting.AQUA);
        play(sender, SENT, 2);
        sender.sendMessage(Text.empty()
                .append(Text.literal("[↗ 已发送] ").formatted(Formatting.GREEN, Formatting.BOLD)
                        .styled(style -> style.withHoverEvent(hover)))
                .append(Text.literal("给 ").formatted(Formatting.GRAY)).append(targetName)
                .append(Text.literal(" 发送了：").formatted(Formatting.GRAY)).append(body(message.text())), false);
        var prefix = from == Phone.MASTER
                ? Text.literal("[典狱长私信] ").formatted(Formatting.RED, Formatting.BOLD)
                : Text.literal("[✉ 手机消息] ").formatted(Formatting.GRAY);
        var incoming = Text.empty().append(prefix.styled(style -> style.withHoverEvent(hover)))
                .append(Text.literal(from.title + ": ").styled(style -> style.withColor(from.color)
                        .withBold(from == Phone.MASTER))).append(body(message.text()));
        var auditHover = Text.literal("此消息仅场务与观众可见\n\n").formatted(Formatting.GRAY)
                .append(Text.literal("真实发件人: ")).append(name(sender))
                .append(Text.literal("\n实际收件人: "));
        for (int i = 0; i < recipients.size(); i++) {
            if (i > 0) {
                auditHover.append(", ");
            }
            var recipient = recipients.get(i);
            auditHover.append(name(recipient).copy().formatted(Formatting.YELLOW));
            play(recipient, RECEIVED, 1);
            recipient.sendMessage(incoming, false);
        }
        var audit = Text.empty()
                .append(Text.literal("【消息记录】").formatted(Formatting.YELLOW, Formatting.BOLD)
                        .styled(style -> style.withHoverEvent(new HoverEvent.ShowText(auditHover))))
                .append(Text.literal(from.title).formatted(Formatting.WHITE, Formatting.BOLD))
                .append(Text.literal(" 给 ")).append(Text.literal(target.title))
                .append(Text.literal(" 发送了：")).append(body(message.text()));
        auditors.forEach(player -> player.sendMessage(audit, false));
    }

    private static void play(ServerPlayerEntity player, SoundEvent sound, float volume) {
        player.networkHandler.sendPacket(new PlaySoundS2CPacket(RegistryEntry.of(sound), SoundCategory.MASTER,
                player.getX(), player.getY(), player.getZ(), volume, 1, player.getRandom().nextLong()));
    }
}
