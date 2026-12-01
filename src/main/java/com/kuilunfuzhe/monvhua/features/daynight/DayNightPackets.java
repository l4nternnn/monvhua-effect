package com.kuilunfuzhe.monvhua.features.daynight;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;

public final class DayNightPackets {
    private static DayNightConfig read(RegistryFriendlyByteBuf b) {
        boolean enabled=b.readBoolean();int count=b.readVarInt();
        if(count<1||count>32) throw new IllegalArgumentException("Invalid segment count");
        ArrayList<DayNightSegment> list=new ArrayList<>();
        for(int i=0;i<count;i++) list.add(new DayNightSegment(b.readUtf(64),b.readUtf(64),
                b.readInt(),b.readInt(),b.readInt(),b.readBoolean()?b.readInt():null));
        return new DayNightConfig(enabled,list);
    }
    private static void write(RegistryFriendlyByteBuf b,DayNightConfig c) {
        b.writeBoolean(c.enabled());b.writeVarInt(c.segments().size());
        for(DayNightSegment s:c.segments()) {
            b.writeUtf(s.id(),64);b.writeUtf(s.name(),64);b.writeInt(s.start());b.writeInt(s.end());b.writeInt(s.seconds());
            b.writeBoolean(s.color()!=null);if(s.color()!=null) b.writeInt(s.color());
        }
    }
    // 0=read; 1=apply+save; 2=resume daylight; 3=save draft only; 4=recheck adapter.
    public record Request(int action,long revision,DayNightConfig config) implements CustomPacketPayload {
        public static final Type<Request> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","daynight_request_v3"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.ofMember(Request::write,Request::new);
        private Request(RegistryFriendlyByteBuf b) { this(b.readInt(),b.readLong(),DayNightPackets.read(b)); }
        private void write(RegistryFriendlyByteBuf b) { b.writeInt(action);b.writeLong(revision);DayNightPackets.write(b,config); }
        public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    public record State(long revision,DayNightConfig config,DayNightConfig draft,boolean editable,boolean daylight,
                        boolean bridgeReady,boolean paused,int result,String message,String diagnostic) implements CustomPacketPayload {
        public static final Type<State> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","daynight_state_v3"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=StreamCodec.ofMember(State::write,State::new);
        private State(RegistryFriendlyByteBuf b) { this(b.readLong(),DayNightPackets.read(b),DayNightPackets.read(b),
                b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readInt(),b.readUtf(512),b.readUtf(512)); }
        private void write(RegistryFriendlyByteBuf b) {
            b.writeLong(revision);DayNightPackets.write(b,config);DayNightPackets.write(b,draft);
            b.writeBoolean(editable);b.writeBoolean(daylight);b.writeBoolean(bridgeReady);b.writeBoolean(paused);
            b.writeInt(result);b.writeUtf(message,512);b.writeUtf(diagnostic,512);
        }
        public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    public static void register() {
        PayloadTypeRegistry.playC2S().register(Request.ID,Request.CODEC);
        PayloadTypeRegistry.playS2C().register(State.ID,State.CODEC);
    }
}
