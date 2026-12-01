package com.kuilunfuzhe.monvhua.features.forensics;

import com.mojang.brigadier.arguments.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
import static net.minecraft.commands.Commands.*;

/** Ownership comes exclusively from the authenticated connection, never from C2S data. */
public final class EvidenceAnchorNetwork {
    public record Snapshot(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Snapshot> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","evidence_anchors"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Snapshot> CODEC=StreamCodec.ofMember((p,b)->b.writeNbt(p.data),b->new Snapshot(Objects.requireNonNull(b.readNbt())));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    public record Edit(String action,String id,double x,double y,double z,float yaw,float pitch,float roll,float width) implements CustomPacketPayload {
        public static final Type<Edit> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","evidence_anchor_edit"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Edit> CODEC=StreamCodec.ofMember((p,b)->{b.writeUtf(p.action,16);b.writeUtf(p.id,36);b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);b.writeFloat(p.yaw);b.writeFloat(p.pitch);b.writeFloat(p.roll);b.writeFloat(p.width);},b->new Edit(b.readUtf(16),b.readUtf(36),b.readDouble(),b.readDouble(),b.readDouble(),b.readFloat(),b.readFloat(),b.readFloat(),b.readFloat()));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    private static final Map<UUID,Integer> lastEdit=new HashMap<>();
    private static com.mojang.brigadier.Command<CommandSourceStack> guard(com.mojang.brigadier.Command<CommandSourceStack> command){
        return context->{try{return command.run(context);}catch(IllegalArgumentException error){throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.literal(Objects.toString(error.getMessage(),"无效的面板操作"))).create();}};
    }
    public static void initialize(){
        PayloadTypeRegistry.playS2C().register(Snapshot.ID,Snapshot.CODEC);PayloadTypeRegistry.playC2S().register(Edit.ID,Edit.CODEC);
        ServerPlayConnectionEvents.JOIN.register((h,s,server)->sync(h.player));
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->lastEdit.remove(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s->lastEdit.clear());
        ServerPlayNetworking.registerGlobalReceiver(Edit.ID,(p,c)->c.server().execute(()->{
            var player=c.player();int tick=c.server().getTickCount();
            if(tick-lastEdit.getOrDefault(player.getUUID(),tick-10)<2)return;lastEdit.put(player.getUUID(),tick);
            try{edit(player,p);}catch(IllegalArgumentException error){player.displayClientMessage(Component.literal(error.getMessage()),false);sync(player);}
        }));
        CommandRegistrationCallback.EVENT.register((dispatcher,access,environment)->dispatcher.register(commands()));
    }
    static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> commands(){
            var root=literal("evidence");
            root.then(literal("place").executes(guard(c->{var p=c.getSource().getPlayerOrException();placeFront(p);return 1;})));
            root.then(placement("place_at",false));
            root.then(literal("place_board").executes(guard(c->{placeFront(c.getSource().getPlayerOrException(),1.5f,true);return 1;})));
            root.then(placement("place_board_at",false,true));
            root.then(literal("clear_all").executes(guard(c->{var p=c.getSource().getPlayerOrException();EvidenceAnchorStore.get(p.getServer()).clear(p.getUUID());sync(p);return 1;})));
            root.then(literal("remove").then(argument("id",StringArgumentType.word()).executes(guard(c->{var p=c.getSource().getPlayerOrException();EvidenceAnchorStore.get(p.getServer()).remove(p.getUUID(),UUID.fromString(StringArgumentType.getString(c,"id")));sync(p);return 1;}))));
            root.then(literal("status").executes(guard(c->{var p=c.getSource().getPlayerOrException();var list=EvidenceAnchorStore.get(p.getServer()).owned(p.getUUID());c.getSource().sendSuccess(()->Component.literal("私人世界面板 "+list.size()+"/20 "+list.stream().map(a->a.id().toString()).toList()),false);return list.size();})));
            root.then(literal("for").requires(s->s.hasPermission(2)).then(argument("player",EntityArgument.player()).then(placement("place_at",true)).then(placement("place_board_at",true,true))
                .then(literal("clear_all").executes(guard(c->{var p=EntityArgument.getPlayer(c,"player");EvidenceAnchorStore.get(p.getServer()).clear(p.getUUID());sync(p);return 1;})))));
            root.then(literal("clear_server").requires(s->s.hasPermission(2)).executes(guard(c->{EvidenceAnchorStore.get(c.getSource().getServer()).clearAll();for(var p:c.getSource().getServer().getPlayerList().getPlayers())sync(p);return 1;})));
        return literal("mvcorpse").then(root);
    }
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> placement(String name,boolean other){
        return placement(name,other,false);
    }
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> placement(String name,boolean other,boolean board){
        return literal(name).requires(s->s.hasPermission(2)).then(argument("x",DoubleArgumentType.doubleArg(-30_000_000,30_000_000)).then(argument("y",DoubleArgumentType.doubleArg(-30_000_000,30_000_000)).then(argument("z",DoubleArgumentType.doubleArg(-30_000_000,30_000_000)).then(argument("yaw",FloatArgumentType.floatArg(-360,360)).then(argument("pitch",FloatArgumentType.floatArg(-360,360)).then(argument("roll",FloatArgumentType.floatArg(-360,360)).executes(guard(c->{
            var player=other?EntityArgument.getPlayer(c,"player"):c.getSource().getPlayerOrException();
            create(player,c.getSource().getLevel().dimension().location().toString(),DoubleArgumentType.getDouble(c,"x"),DoubleArgumentType.getDouble(c,"y"),DoubleArgumentType.getDouble(c,"z"),FloatArgumentType.getFloat(c,"yaw"),FloatArgumentType.getFloat(c,"pitch"),FloatArgumentType.getFloat(c,"roll"),1.5f,board);return 1;
        }))))))));
    }
    private static void placeFront(ServerPlayer p){placeFront(p,1.5f);}
    private static void placeFront(ServerPlayer p,float width){placeFront(p,width,false);}
    private static void placeFront(ServerPlayer p,float width,boolean board){var pos=p.getEyePosition().add(p.getViewVector(1).scale(3));create(p,p.level().dimension().location().toString(),pos.x,pos.y,pos.z,180-p.getYRot(),-p.getXRot(),0,width,board);}
    private static void create(ServerPlayer p,String dim,double x,double y,double z,float yaw,float pitch,float roll,float width){create(p,dim,x,y,z,yaw,pitch,roll,width,false);}
    private static void create(ServerPlayer p,String dim,double x,double y,double z,float yaw,float pitch,float roll,float width,boolean board){if(!p.isAlive()||p.isSpectator())throw new IllegalArgumentException("当前状态不能生成面板");EvidenceAnchorStore.get(p.getServer()).put(new EvidenceAnchorStore.Anchor(UUID.randomUUID(),p.getUUID(),dim,x,y,z,yaw,pitch,roll,width,board));sync(p);}
    private static void edit(ServerPlayer p,Edit e){
        var store=EvidenceAnchorStore.get(p.getServer());
        if(e.action.equals("sync")){sync(p);return;}
        if(!p.isAlive()||p.isSpectator())throw new IllegalArgumentException("当前状态不能编辑线索面板");
        switch(e.action){
            case "place" -> placeFront(p,e.width);
            case "place_board" -> placeFront(p,e.width,true);
            case "board_at" -> {if(!p.hasPermissions(2))throw new IllegalArgumentException("指定坐标生成需要管理员权限");create(p,p.level().dimension().location().toString(),e.x,e.y,e.z,e.yaw,e.pitch,e.roll,e.width,true);}
            case "place_at" -> {if(!p.hasPermissions(2))throw new IllegalArgumentException("指定坐标生成需要管理员权限");create(p,p.level().dimension().location().toString(),e.x,e.y,e.z,e.yaw,e.pitch,e.roll,e.width);}
            case "clear" -> {store.clear(p.getUUID());sync(p);}
            case "remove" -> {store.remove(p.getUUID(),UUID.fromString(e.id));sync(p);}
            case "rotate" -> {var a=store.require(p.getUUID(),UUID.fromString(e.id));store.put(new EvidenceAnchorStore.Anchor(a.id(),a.owner(),a.dimension(),a.x(),a.y(),a.z(),e.yaw,e.pitch,e.roll,a.width(),a.board()));sync(p);}
            case "transform" -> {var a=store.require(p.getUUID(),UUID.fromString(e.id));
                if(!a.dimension().equals(p.level().dimension().location().toString())||p.getEyePosition().distanceToSqr(new net.minecraft.world.phys.Vec3(a.x(),a.y(),a.z()))>64)throw new IllegalArgumentException("请靠近要编辑的面板");
                if(!Double.isFinite(e.x)||!Double.isFinite(e.y)||!Double.isFinite(e.z)||p.getEyePosition().distanceToSqr(new net.minecraft.world.phys.Vec3(e.x,e.y,e.z))>64)throw new IllegalArgumentException("新位置须在身边 8 格内");
                store.put(new EvidenceAnchorStore.Anchor(a.id(),a.owner(),a.dimension(),e.x,e.y,e.z,e.yaw,e.pitch,e.roll,a.width(),a.board()));sync(p);}
            case "size" -> {if(!Float.isFinite(e.width)||e.width<.5f||e.width>8)throw new IllegalArgumentException("尺寸需要在 0.5 至 8 格之间");for(var a:store.owned(p.getUUID()))store.put(new EvidenceAnchorStore.Anchor(a.id(),a.owner(),a.dimension(),a.x(),a.y(),a.z(),a.yaw(),a.pitch(),a.roll(),e.width,a.board()));sync(p);}
            default -> throw new IllegalArgumentException("未知面板操作");
        }
    }
    public static void sync(ServerPlayer p){
        if(!ServerPlayNetworking.canSend(p,Snapshot.ID))return;
        var store=EvidenceAnchorStore.get(p.getServer());var n=new CompoundTag();n.putLong("revision",store.revision());var list=new ListTag();for(var a:store.owned(p.getUUID()))list.add(a.nbt());n.put("anchors",list);ServerPlayNetworking.send(p,new Snapshot(n));
    }
}
