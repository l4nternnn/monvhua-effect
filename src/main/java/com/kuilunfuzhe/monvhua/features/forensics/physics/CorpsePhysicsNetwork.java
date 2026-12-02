package com.kuilunfuzhe.monvhua.features.forensics.physics;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import com.kuilunfuzhe.monvhua.features.forensics.CorpsePerformance;
import java.util.*;

/** Server-authoritative snapshots and bounded grab inputs. Never accepts poses from clients. */
public final class CorpsePhysicsNetwork {
    public record Snapshot(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Snapshot> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","corpse_live_snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Snapshot> CODEC=StreamCodec.ofMember((v,b)->b.writeNbt(v.data),b->new Snapshot(Objects.requireNonNull(b.readNbt())));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    public record Input(String action,boolean partial,double wheel,double x,double y,double z,boolean rotating) implements CustomPacketPayload {
        public static final Type<Input> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","corpse_live_input"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Input> CODEC=StreamCodec.ofMember((v,b)->{b.writeUtf(v.action,16);b.writeBoolean(v.partial);b.writeDouble(v.wheel);b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);b.writeBoolean(v.rotating);},b->new Input(b.readUtf(16),b.readBoolean(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readBoolean()));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    public record Timeline(String action,String target,long frame) implements CustomPacketPayload {
        public static final Type<Timeline> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","corpse_timeline"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Timeline> CODEC=StreamCodec.ofMember((p,b)->{b.writeUtf(p.action,16);b.writeUtf(p.target,36);b.writeLong(p.frame);},b->new Timeline(b.readUtf(16),b.readUtf(36),b.readLong()));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    private static final Map<UUID,Integer> lastInput=new HashMap<>(),lastAction=new HashMap<>();
    private static final Map<ServerPlayer,CorpseSnapshotGate> snapshots=new HashMap<>();
    private record Prepared(String dimension,Vec3 anchor,Set<ServerPlayer> observers,CompoundTag data) {}
    public static boolean validInput(double wheel,double x,double y,double z){return Double.isFinite(wheel)&&Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&Math.abs(wheel)<=8&&x*x+y*y+z*z<=4.000001;}
    public static CompoundTag encodeGrabStatus(CorpseGrabController.Status status){
        var n=new CompoundTag();n.putString("id",status.id().toString());n.putString("part",status.part());n.putBoolean("local",status.local());n.putBoolean("frozen",status.frozen());n.putDouble("distance",status.distance());
        n.put("actual",point(status.actual()));n.put("target",point(status.target()));return n;
    }
    public static CorpseGrabController.Status decodeGrabStatus(CompoundTag n){
        if(n.isEmpty())return null;
        try{return new CorpseGrabController.Status(UUID.fromString(n.getStringOr("id","")),n.getStringOr("part","torso"),n.getBooleanOr("local",false),n.getBooleanOr("frozen",false),n.getDoubleOr("distance",0),point(n.getCompoundOrEmpty("actual")),point(n.getCompoundOrEmpty("target")),"");}
        catch(IllegalArgumentException error){return null;}
    }
    private static CompoundTag point(Vec3 p){var n=new CompoundTag();n.putDouble("x",p.x);n.putDouble("y",p.y);n.putDouble("z",p.z);return n;}
    private static Vec3 point(CompoundTag n){
        double x=n.getDoubleOr("x",Double.NaN),y=n.getDoubleOr("y",Double.NaN),z=n.getDoubleOr("z",Double.NaN);
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))throw new IllegalArgumentException("Invalid grab marker");
        return new Vec3(x,y,z);
    }
    public static void initialize(){
        PayloadTypeRegistry.playS2C().register(Snapshot.ID,Snapshot.CODEC);PayloadTypeRegistry.playC2S().register(Input.ID,Input.CODEC);PayloadTypeRegistry.playC2S().register(Timeline.ID,Timeline.CODEC);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server->{lastInput.clear();lastAction.clear();snapshots.clear();});
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->server.execute(()->{
            snapshots.remove(handler.player);
            var id=handler.player.getUUID();var current=server.getPlayerList().getPlayer(id);
            if(current!=null&&current!=handler.player)return; // A delayed old disconnect cannot clear a new connection's controls.
            CorpseGrabController.release(id);CorpseTransportController.release(id);CorpseHistoryController.disconnect(id);lastInput.remove(id);lastAction.remove(id);
        }));
        ServerPlayNetworking.registerGlobalReceiver(Input.ID,(packet,context)->context.server().execute(()->{
            var p=context.player();if(!p.isAlive()||p.isSpectator())return;
            var limits=packet.action.equals("input")?lastInput:lastAction;int now=context.server().getTickCount();
            if(!packet.action.equals("release")&&limits.getOrDefault(p.getUUID(),-100)==now)return;limits.put(p.getUUID(),now);
            if(!validInput(packet.wheel,packet.x,packet.y,packet.z))return;
            try{switch(packet.action){
                case "rescue"->KomDyingCompat.rescue(p);
                case "toggle"->CorpseGrabController.toggle(p,packet.partial);
                case "freeze"->CorpseGrabController.freeze(p,packet.partial);
                case "range"->CorpseGrabController.range(p);
                case "static"->CorpseGrabController.staticPress(p);
                case "release"->CorpseGrabController.release(p.getUUID());
                case "input"->CorpseGrabController.input(p,packet.wheel,new Vec3(packet.x,packet.y,packet.z),packet.rotating);
                default->{}
            }}catch(RuntimeException error){p.displayClientMessage(Component.literal(error.getMessage()==null?"物理操作失败":error.getMessage()),true);}
        }));
        ServerPlayNetworking.registerGlobalReceiver(Timeline.ID,(packet,context)->context.server().execute(()->{
            var p=context.player();if(!p.isAlive()||p.isSpectator())return;
            int now=context.server().getTickCount();if(!packet.action.equals("close")&&lastAction.getOrDefault(p.getUUID(),-100)==now)return;lastAction.put(p.getUUID(),now);
            try{
                UUID target=packet.target.isEmpty()?null:UUID.fromString(packet.target);
                switch(packet.action){
                    case "open","freeze" -> CorpseHistoryController.operate(p,target,packet.action.equals("open"));
                    case "select" -> CorpseHistoryController.selectTimeline(p,target,packet.frame);
                    case "close" -> {if(target!=null)CorpseHistoryController.closeTimeline(target,p.getUUID());}
                    default -> {}
                }
            }catch(IllegalArgumentException error){p.displayClientMessage(Component.literal(error.getMessage()),true);}
        }));
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(server.getTickCount()%2!=0)return;
            long performanceStarted=com.kuilunfuzhe.monvhua.features.forensics.CorpsePerformance.begin();
            try {
            var players=server.getPlayerList().getPlayers().stream().filter(p->ServerPlayNetworking.canSend(p,Snapshot.ID)).toList();
            snapshots.keySet().retainAll(players); // Respawn replaces the player entity without a disconnect event.
            if(players.isEmpty())return;
            var views=prepare(server);
            for(var player:players){
                var root=new CompoundTag();var list=new ListTag();root.putString("dimension",player.level().dimension().location().toString());
                for(var view:views){
                    if(list.size()>=24||!view.dimension().equals(root.getStringOr("dimension",""))||!view.observers().contains(player)
                            ||player.position().distanceToSqr(view.anchor())>64*64)continue;
                    list.add(view.data()); // Read-only shared snapshot; no observer-specific fields are stored here.
                }root.put("views",list);
                var status=CorpseGrabController.status(player.getUUID());if(status!=null)root.put("grab",encodeGrabStatus(status));
                var timeline=CorpseHistoryController.timeline(player.getUUID());if(timeline!=null){var n=new CompoundTag();n.putString("id",timeline.id.toString());n.putBoolean("confirmed",timeline.confirmed());n.putBoolean("manual",timeline.manual);n.putBoolean("active",timeline.active);n.putLong("selected",timeline.selectedFrame);n.putLongArray("steps",timeline.steps().stream().limit(721).mapToLong(Long::longValue).toArray());root.put("timeline",n);}
                var gate=snapshots.computeIfAbsent(player,p->new CorpseSnapshotGate());long now=System.nanoTime();
                if(gate.shouldSend(root,now)){
                    ServerPlayNetworking.send(player,new Snapshot(root));gate.sent(root,now);
                    CorpsePerformance.count(CorpsePerformance.Counter.NETWORK_PACKET_SENT);
                }else CorpsePerformance.count(CorpsePerformance.Counter.NETWORK_PACKET_SKIPPED);
            }
            } finally { com.kuilunfuzhe.monvhua.features.forensics.CorpsePerformance.end(com.kuilunfuzhe.monvhua.features.forensics.CorpsePerformance.Metric.NETWORK,performanceStarted); }
        });
    }
    /** Capture each visible session once per broadcast, never once per observer. */
    private static List<Prepared> prepare(MinecraftServer server){
        var views=new LinkedHashMap<UUID,CorpsePhysicsCoordinator.LiveView>();
        for(var view:CorpsePhysicsCoordinator.liveViews())views.put(view.display(),view);
        for(var entry:CorpseHistoryController.entries())if(entry.valid&&entry.frozen()&&entry.view!=null)views.putIfAbsent(entry.id,entry.view);
        var worlds=new HashMap<String,ServerLevel>();for(var world:server.getAllLevels())worlds.put(world.dimension().location().toString(),world);
        var result=new ArrayList<Prepared>();
        for(var view:views.values()){
            if(CorpseResidentManager.recovering(view.display()))continue;
            var world=worlds.get(view.dimension());if(world==null)continue;
            var entity=world.getEntity(view.display());if(entity==null||entity.isRemoved())continue;
            var observers=Set.copyOf(PlayerLookup.tracking(entity));if(observers.isEmpty())continue;
            var frames=view.session().published();if(frames.isEmpty())continue;
            var latest=frames.getLast();var pose=latest.pose();long poseTick=latest.tick();
            var history=CorpseHistoryController.get(view.display());boolean frozen=history!=null&&history.frozen();
            if(frozen){var selected=history.pose();if(selected!=null){pose=selected;poseTick=history.selectedFrame<0?history.last():history.nearest(history.selectedFrame);}}
            var torso=pose.poses().get(pose.rootPart());if(torso==null)continue;
            var data=encodeView(view,pose,poseTick,frozen,"none".equals(view.session().dynamicPart()));
            result.add(new Prepared(view.dimension(),view.origin().add(torso.x(),torso.y(),torso.z()),observers,data));
            CorpsePerformance.count(CorpsePerformance.Counter.NETWORK_VIEW_ENCODED);
        }
        return result;
    }
    static CompoundTag encodeView(CorpsePhysicsCoordinator.LiveView view,com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument pose,long poseTick,boolean frozen,boolean pinned){
        // Optional field: old servers omit it, updated clients then retain the previous interpolation behavior.
        var n=new CompoundTag();n.putString("id",view.display().toString());n.putString("victim",view.victim()==null?"":view.victim().toString());n.putDouble("x",view.origin().x);n.putDouble("y",view.origin().y);n.putDouble("z",view.origin().z);n.putBoolean("slim",view.slim());n.putLong("revision",frozen?0:view.committedRevision());n.putBoolean("frozen",frozen);n.putBoolean("pinned",pinned);n.putLong("tick",poseTick);n.putInt("step",pose.step());n.putString("definition",pose.definition());n.putFloat("scale",pose.scale());n.putLong("topology",com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.data(view.skin()).getLongOr("corpse_topology_revision",0));
        n.putBoolean("resting",view.session().resting());
        n.putBoolean("predict",view.session().continuous()&&!frozen&&!pinned&&!CorpseGrabController.held(view.display())
                &&!CorpseTransportController.held(view.display())&&!CorpseResidentManager.relocating(view.display())
                &&!CorpseResidentManager.waitingTerrain(view.display()));
        var parts=new ListTag();for(var id:pose.poses().keySet()){var t=pose.poses().get(id);var part=new CompoundTag();part.putString("id",id);part.putFloat("x",t.x());part.putFloat("y",t.y());part.putFloat("z",t.z());part.putFloat("qx",t.qx());part.putFloat("qy",t.qy());part.putFloat("qz",t.qz());part.putFloat("qw",t.qw());parts.add(part);}n.put("parts",parts);return n;
    }
}
