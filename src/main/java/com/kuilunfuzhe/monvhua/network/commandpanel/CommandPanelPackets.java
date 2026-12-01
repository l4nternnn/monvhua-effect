package com.kuilunfuzhe.monvhua.network.commandpanel;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class CommandPanelPackets {
    private CommandPanelPackets() {}
    private static boolean executeRegistered, requestRegistered, dataRegistered, permissionRegistered, uploadRegistered, sharedRegistered, decisionRegistered, syncRequestRegistered, viewRegistered, rosterRegistered, viewResultRegistered, reloadRegistered, uploadChunkRegistered, sharedChunkRegistered;
    public record PanelViewC2S(byte operation, long sessionId, int requestSeq, String roleTag, String playerUuid) implements CustomPacketPayload {
        public static final Type<PanelViewC2S> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf,PanelViewC2S> CODEC=StreamCodec.ofMember((p,b)->{b.writeByte(p.operation);b.writeVarLong(p.sessionId);b.writeVarInt(p.requestSeq);b.writeUtf(p.roleTag,64);b.writeUtf(p.playerUuid,40);},b->new PanelViewC2S(b.readByte(),b.readVarLong(),b.readVarInt(),b.readUtf(64),b.readUtf(40)));
        public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!viewRegistered){PayloadTypeRegistry.playC2S().register(ID,CODEC);viewRegistered=true;}}
    }
    public record PanelRosterS2C(long sessionId,long revision,String entries) implements CustomPacketPayload {
        public static final Type<PanelRosterS2C> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_roster"));
        public static final StreamCodec<RegistryFriendlyByteBuf,PanelRosterS2C> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarLong(p.sessionId);b.writeVarLong(p.revision);b.writeUtf(p.entries,32767);},b->new PanelRosterS2C(b.readVarLong(),b.readVarLong(),b.readUtf(32767)));
        public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!rosterRegistered){PayloadTypeRegistry.playS2C().register(ID,CODEC);rosterRegistered=true;}}
    }
    public record PanelViewResultS2C(long sessionId,int requestSeq,boolean accepted,String roleTag,String playerUuid) implements CustomPacketPayload {
        public static final Type<PanelViewResultS2C> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_view_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf,PanelViewResultS2C> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarLong(p.sessionId);b.writeVarInt(p.requestSeq);b.writeBoolean(p.accepted);b.writeUtf(p.roleTag,64);b.writeUtf(p.playerUuid,40);},b->new PanelViewResultS2C(b.readVarLong(),b.readVarInt(),b.readBoolean(),b.readUtf(64),b.readUtf(40)));
        public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!viewResultRegistered){PayloadTypeRegistry.playS2C().register(ID,CODEC);viewResultRegistered=true;}}
    }
    public record PermissionS2C(boolean editable) implements CustomPacketPayload { public static final Type<PermissionS2C> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_permission")); public static final StreamCodec<RegistryFriendlyByteBuf,PermissionS2C> CODEC=StreamCodec.ofMember((p,b)->b.writeBoolean(p.editable),b->new PermissionS2C(b.readBoolean())); public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!permissionRegistered){PayloadTypeRegistry.playS2C().register(ID,CODEC);permissionRegistered=true;}} }
    public record ExecuteC2S(String command) implements CustomPacketPayload {
        public static final Type<ExecuteC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "command_panel_execute"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ExecuteC2S> CODEC = StreamCodec.ofMember((p,b)->b.writeUtf(p.command,32767), b->new ExecuteC2S(b.readUtf(32767)));
        public Type<? extends CustomPacketPayload> type(){return ID;}
        public static void register(){if(!executeRegistered){PayloadTypeRegistry.playC2S().register(ID,CODEC);executeRegistered=true;}}
    }
    public record RequestC2S() implements CustomPacketPayload { public static final Type<RequestC2S> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_request")); public static final StreamCodec<RegistryFriendlyByteBuf,RequestC2S> CODEC=StreamCodec.unit(new RequestC2S()); public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!requestRegistered){PayloadTypeRegistry.playC2S().register(ID,CODEC);requestRegistered=true;}} }
    public record DataS2C(long revision, String json) implements CustomPacketPayload { public static final Type<DataS2C> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_data")); public static final StreamCodec<RegistryFriendlyByteBuf,DataS2C> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarLong(p.revision);b.writeUtf(p.json,32767);},b->new DataS2C(b.readVarLong(),b.readUtf(32767))); public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!dataRegistered){PayloadTypeRegistry.playS2C().register(ID,CODEC);dataRegistered=true;}} }
    public record SyncRequestS2C(String targets) implements CustomPacketPayload { public static final Type<SyncRequestS2C> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_sync_request")); public static final StreamCodec<RegistryFriendlyByteBuf,SyncRequestS2C> CODEC=StreamCodec.ofMember((p,b)->b.writeUtf(p.targets,32767),b->new SyncRequestS2C(b.readUtf(32767))); public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!syncRequestRegistered){PayloadTypeRegistry.playS2C().register(ID,CODEC);syncRequestRegistered=true;}} }
    public record SyncUploadC2S(String json) implements CustomPacketPayload { public static final Type<SyncUploadC2S> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_sync_upload")); public static final StreamCodec<RegistryFriendlyByteBuf,SyncUploadC2S> CODEC=StreamCodec.ofMember((p,b)->b.writeUtf(p.json,32767),b->new SyncUploadC2S(b.readUtf(32767))); public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!uploadRegistered){PayloadTypeRegistry.playC2S().register(ID,CODEC);uploadRegistered=true;}} }
    public record SyncUploadChunkC2S(String transferId, int index, int count, String chunk) implements CustomPacketPayload {
        public static final Type<SyncUploadChunkC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "command_panel_sync_upload_chunk"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncUploadChunkC2S> CODEC = StreamCodec.ofMember(
                (p, b) -> { b.writeUtf(p.transferId, 40); b.writeVarInt(p.index); b.writeVarInt(p.count); b.writeUtf(p.chunk, 8000); },
                b -> new SyncUploadChunkC2S(b.readUtf(40), b.readVarInt(), b.readVarInt(), b.readUtf(8000)));
        public Type<? extends CustomPacketPayload> type() { return ID; }
        public static void register() { if (!uploadChunkRegistered) { PayloadTypeRegistry.playC2S().register(ID, CODEC); uploadChunkRegistered = true; } }
    }
    public record SharedPanelS2C(String sourceName,long revision,String json) implements CustomPacketPayload { public static final Type<SharedPanelS2C> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_shared")); public static final StreamCodec<RegistryFriendlyByteBuf,SharedPanelS2C> CODEC=StreamCodec.ofMember((p,b)->{b.writeUtf(p.sourceName,256);b.writeVarLong(p.revision);b.writeUtf(p.json,32767);},b->new SharedPanelS2C(b.readUtf(256),b.readVarLong(),b.readUtf(32767))); public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!sharedRegistered){PayloadTypeRegistry.playS2C().register(ID,CODEC);sharedRegistered=true;}} }
    public record SharedPanelChunkS2C(String sourceName, long revision, String transferId, int index, int count, String chunk) implements CustomPacketPayload {
        public static final Type<SharedPanelChunkS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "command_panel_shared_chunk"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SharedPanelChunkS2C> CODEC = StreamCodec.ofMember(
                (p, b) -> { b.writeUtf(p.sourceName, 256); b.writeVarLong(p.revision); b.writeUtf(p.transferId, 40); b.writeVarInt(p.index); b.writeVarInt(p.count); b.writeUtf(p.chunk, 8000); },
                b -> new SharedPanelChunkS2C(b.readUtf(256), b.readVarLong(), b.readUtf(40), b.readVarInt(), b.readVarInt(), b.readUtf(8000)));
        public Type<? extends CustomPacketPayload> type() { return ID; }
        public static void register() { if (!sharedChunkRegistered) { PayloadTypeRegistry.playS2C().register(ID, CODEC); sharedChunkRegistered = true; } }
    }
    public record SyncDecisionC2S(long revision,boolean accept) implements CustomPacketPayload { public static final Type<SyncDecisionC2S> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_sync_decision")); public static final StreamCodec<RegistryFriendlyByteBuf,SyncDecisionC2S> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarLong(p.revision);b.writeBoolean(p.accept);},b->new SyncDecisionC2S(b.readVarLong(),b.readBoolean())); public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!decisionRegistered){PayloadTypeRegistry.playC2S().register(ID,CODEC);decisionRegistered=true;}} }
    public record ReloadS2C() implements CustomPacketPayload { public static final Type<ReloadS2C> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","command_panel_reload")); public static final StreamCodec<RegistryFriendlyByteBuf,ReloadS2C> CODEC=StreamCodec.unit(new ReloadS2C()); public Type<? extends CustomPacketPayload> type(){return ID;} public static void register(){if(!reloadRegistered){PayloadTypeRegistry.playS2C().register(ID,CODEC);reloadRegistered=true;}} }
}
