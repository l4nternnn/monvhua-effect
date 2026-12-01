package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.google.gson.Gson;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.List;

public final class ClueCardPackets {
    public static final Gson JSON=new Gson();
    public record Request(String op,String id,String other,int revision,ClueCardStore.Fields fields) implements CustomPacketPayload {
        public static final Type<Request> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","clue_card_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.ofMember((p,b)->b.writeUtf(JSON.toJson(p),4096),b->JSON.fromJson(b.readUtf(4096),Request.class));
        @Override public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    public record Detail(String id,int width,int height,int[] pixels,String body,String scene,String item){
        public Detail(String id,int width,int height,int[] pixels,String body){this(id,width,height,pixels,body,"","");}
    }
    public record State(String session,boolean recording,List<ClueCardStore.Summary> cards,String latestA,String latestB,String selected,Detail detail,String notice,boolean open,boolean confirmCapture,String responseOp,boolean success,List<ClueCardStore.Comparison> history) implements CustomPacketPayload {
        public static final Type<State> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","clue_card_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=StreamCodec.ofMember((p,b)->b.writeUtf(JSON.toJson(p),524288),b->JSON.fromJson(b.readUtf(524288),State.class));
        @Override public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    private ClueCardPackets(){}
    public static void register(){PayloadTypeRegistry.playC2S().register(Request.ID,Request.CODEC);PayloadTypeRegistry.playS2C().register(State.ID,State.CODEC);}
}
