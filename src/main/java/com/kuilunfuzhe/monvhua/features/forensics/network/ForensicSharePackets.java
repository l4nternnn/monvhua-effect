package com.kuilunfuzhe.monvhua.features.forensics.network;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Notice sent after a Showcase share was successfully opened and disclosed. */
public final class ForensicSharePackets {
    public record Notice(String corpse,String part,String evidenceId) implements CustomPacketPayload {
        public static final Type<Notice> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","forensic_share_notice"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Notice> CODEC=StreamCodec.ofMember((p,b)->{b.writeUtf(p.corpse,64);b.writeUtf(p.part,32);b.writeUtf(p.evidenceId,64);},b->new Notice(b.readUtf(64),b.readUtf(32),b.readUtf(64)));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    private ForensicSharePackets(){}
    public static void register(){PayloadTypeRegistry.playS2C().register(Notice.ID,Notice.CODEC);}
    public static void send(net.minecraft.server.level.ServerPlayer player,String corpse,String part,String evidence){
        if(ServerPlayNetworking.canSend(player,Notice.ID))ServerPlayNetworking.send(player,new Notice(corpse,part,evidence));
    }
}
