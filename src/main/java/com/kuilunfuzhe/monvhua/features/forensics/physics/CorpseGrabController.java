package com.kuilunfuzhe.monvhua.features.forensics.physics;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.physics_preview.*;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** All writes occur on the authority server. Client sees immutable status only. */
public final class CorpseGrabController {
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath("monvhua","corpse_physics_grabber");
    public static final Item ITEM=Registry.register(BuiltInRegistries.ITEM,ID,new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM,ID)).stacksTo(1)));
    public record Hit(UUID id,String part,Vec3 local,Vec3 world,double distance){}
    public record Status(UUID id,String part,boolean local,boolean frozen,double distance,Vec3 actual,Vec3 target,String message){}
    private static final Map<UUID,Grab> grabs=new ConcurrentHashMap<>();
    private static final Map<UUID,Status> status=new ConcurrentHashMap<>();
    private record StaticConfirmation(UUID target,CorpsePhysicsBridge.Session session,long tick,long sequence,boolean pinned,long expires){}
    private record PendingPin(CorpseHistoryController.Entry entry,long sequence,boolean resume){}
    private static final Map<UUID,PendingPin> pendingPins=new ConcurrentHashMap<>();
    private static boolean pinPending(CorpseHistoryController.Entry e){var pin=pendingPins.get(e.id);return pin!=null&&pin.entry()==e&&e.session.controlSequence()<pin.sequence();}
    private static final Map<UUID,StaticConfirmation> staticConfirmations=new ConcurrentHashMap<>();
    private static final class Grab {
        UUID player,id;String part;Vec3 local,target;double distance;boolean partial,rotating,wasFrozen;Vec3 angular=Vec3.ZERO;long sequence,lastInput,processedTick=Long.MIN_VALUE;ItemDisplay display;Vec3 previousTorso;
        CorpseHistoryController.Entry entry;
    }
    public static void initialize(){}
    public static boolean held(UUID id){return grabs.values().stream().anyMatch(g->g.id.equals(id));}
    public static Status status(UUID player){return status.get(player);}
    public static void reset(){pendingPins.clear();staticConfirmations.clear();for(var id:List.copyOf(grabs.keySet()))release(id);status.clear();}
    private static void require(ServerPlayer p){if(CorpseTransportController.carrying(p.getUUID()))throw new IllegalArgumentException("请先放下搬运对象");if(!p.hasPermissions(2)||!p.getMainHandItem().is(ITEM)||!CorpsePhysicsCoordinator.localControl(p.getServer()))throw new IllegalArgumentException("物理抓取工具需要管理员权限及可用服务器物理核心");}
    public static Hit pick(net.minecraft.world.entity.player.Player player){
        var from=player.getEyePosition();var to=from.add(player.getViewVector(1).scale(Math.min(6,player.entityInteractionRange())));
        var wall=player.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));if(wall.getType()!=HitResult.Type.MISS)to=wall.getLocation();
        Hit best=null;
        for(var e:CorpseHistoryController.entries()){
            if(!e.valid||e.view==null||e.session==null||!e.view.dimension().equals(player.level().dimension().location().toString()))continue;
            var frames=e.session.frames();if(frames.isEmpty())continue;var pose=frames.getLast();
            var hit=pickPose(e.id,e.view.origin(),e.view.slim(),pose,from,to);
            if(hit!=null&&(best==null||hit.distance()<best.distance()))best=hit;
        }
        return best;
    }
    static Hit pickPose(UUID id,Vec3 origin,boolean slim,PhysicsPoseDocument pose,Vec3 from,Vec3 to){
        Hit best=null;
        for(var part:pose.poses().entrySet()){
            var p=part.getValue();var inverse=p.rotation().conjugate();
            var offset=origin.add(p.x(),p.y(),p.z());
            var a=from.subtract(offset);var b=to.subtract(offset);
            var aa=inverse.transform(new Vector3f((float)a.x,(float)a.y,(float)a.z));
            var bb=inverse.transform(new Vector3f((float)b.x,(float)b.y,(float)b.z));
            var size=StandardBodyPhysicsAdapter.size(part.getKey(),slim).mul(.5f*pose.scale());
            var box=new AABB(-size.x,-size.y,-size.z,size.x,size.y,size.z);
            var start=new Vec3(aa.x,aa.y,aa.z);
            var hit=box.contains(start)?Optional.of(start):box.clip(start,new Vec3(bb.x,bb.y,bb.z));
            if(hit.isEmpty())continue;
            double distance=start.distanceTo(hit.get());
            if(best==null||distance<best.distance())
                best=new Hit(id,part.getKey(),hit.get(),from.add(to.subtract(from).normalize().scale(distance)),distance);
        }
        return best;
    }
    public static void toggle(ServerPlayer p,boolean partial){
        clearStaticConfirmation(p.getUUID());require(p);var held=grabs.get(p.getUUID());if(held!=null){
            if(held.entry.manual&&!held.entry.timeline){pinFrozen(p,held.entry);return;}
            release(p.getUUID());return;
        }
        var hit=pick(p);
        if(hit==null){
            // Import only canonical generated six-body poses; arbitrary edited geometry fails closed.
            var from=p.getEyePosition();var to=from.add(p.getViewVector(1).scale(Math.min(6,p.entityInteractionRange())));
            var wall=p.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));if(wall.getType()!=HitResult.Type.MISS)to=wall.getLocation();
            ItemDisplay nearest=null;double d=Double.POSITIVE_INFINITY;
            for(var entity:p.level().getEntitiesOfClass(ItemDisplay.class,new AABB(from,to).inflate(3),e->Forensics.hasBinding(e.getItemStack()))){var h=CorpsePoseGeometry.pick(entity,from,to);if(h!=null&&h.position().distanceTo(from)<d){d=h.position().distanceTo(from);nearest=entity;}}
            if(nearest==null)throw new IllegalArgumentException("请瞄准完整尸体的表面");
            if(com.kuilunfuzhe.monvhua.features.binding.PlayerBindingFeature.isCorpseBound(nearest.getUUID())||CorpseSeparationService.busy(nearest.getUUID())||CorpseTransportController.held(nearest.getUUID())||held(nearest.getUUID()))
                throw new IllegalArgumentException("遗体正在被其他操作占用");
            var record=seedRecord(p.level(),nearest);
            var pose=seedPose(record);
            var slim=record.armModel().equals("slim");
            var seedHit=pickPose(nearest.getUUID(),nearest.position(),slim,pose,from,to);
            if(seedHit==null)throw new IllegalArgumentException("请瞄准遗体的物理部位");
            openSeed(p,nearest,pose,slim);
            try{
                // Submit the grab before the resident tick can advance the seeded pose.
                begin(p,nearest,CorpseHistoryController.get(nearest.getUUID()),seedHit,pose,partial);
            }catch(RuntimeException error){
                CorpseResidentManager.remove(nearest.getUUID());
                throw error;
            }
            return;
        }
        if(com.kuilunfuzhe.monvhua.features.binding.PlayerBindingFeature.isCorpseBound(hit.id()))throw new IllegalArgumentException("请先解开尸体拴绳");
        if(CorpseSeparationService.busy(hit.id()))throw new IllegalArgumentException("正在分离肢体");
        var e=CorpseHistoryController.get(hit.id());
        if(e!=null&&e.manual&&!e.timeline){pinFrozen(p,e);return;}
        if(e==null||!e.session.continuous()||e.frozen()||e.timeline)throw new IllegalArgumentException("请先结束冻结/时间轴并等待尸体稳定");
        var phase=e.session.residentState().phase();
        if(pinPending(e)||CorpseResidentManager.relocating(e.id)||CorpseResidentManager.recovering(e.id))
            throw new IllegalArgumentException("正在更新遗体物理位置");
        if(!phase.equals("SLEEPING")&&!phase.equals("SUPPORTED")&&!phase.equals("PINNED"))throw new IllegalArgumentException("尸体仍在运动，请先冻结当前肢体");
        String slot=e.session.dynamicPart();
        partial=localSelection(partial,slot,hit.part(),e.session.frames().getLast().poses().size());
        if(partial&&!hit.part().equals("torso")&&slot!=null&&!slot.equals("none")&&!slot.equals(hit.part()))
            throw new IllegalArgumentException("当前活动槽位仍由其他肢体占用，请先按 F 固定该肢体");
        if(grabs.values().stream().anyMatch(g->g.id.equals(e.id)))throw new IllegalArgumentException("尸体已被抓取");
        var entity=p.level().getEntity(e.id);
        if(!(entity instanceof ItemDisplay display)||!Forensics.valid(p.level(),display.getItemStack(),e.id.toString())||CorpseCarryService.isCarried(display)||!CorpsePoseRecord.present(display.getItemStack()))throw new IllegalArgumentException("尸体载体不可用");
        begin(p,display,e,hit,e.session.frames().getLast(),partial);
    }
    private static void begin(ServerPlayer p,ItemDisplay display,CorpseHistoryController.Entry entry,
                              Hit hit,PhysicsPoseDocument pose,boolean partial){
        var g=new Grab();
        g.player=p.getUUID();g.id=hit.id();g.display=display;g.entry=entry;
        g.part=hit.part();g.local=hit.local();g.distance=hit.distance();g.target=hit.world();
        g.partial=localSelection(partial,entry.session.dynamicPart(),g.part,pose.poses().size());
        g.sequence=entry.session.controlSequence();g.lastInput=p.level().getGameTime();
        var root=pose.poses().get(pose.rootPart());
        g.previousTorso=entry.view.origin().add(root.x(),root.y(),root.z());
        send(g,true);
        com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTraceService.beginPhysicsMove(display);
        grabs.put(g.player,g);
        CorpseResidentManager.manipulated(g.id);
        publish(g,hit.world(),"已抓取");
    }
    static void seed(ServerPlayer p,ItemDisplay d){
        var record=seedRecord(p.level(),d);
        openSeed(p,d,seedPose(record),record.armModel().equals("slim"));
    }
    static CorpsePoseRecord seedRecord(net.minecraft.server.level.ServerLevel world,ItemDisplay d){
        if(CorpsePhysicsCoordinator.pending(d)||CorpseResidentManager.contains(d.getUUID())||CorpseCarryService.isCarried(d)||!Forensics.valid(world,d.getItemStack(),d.getUUID().toString())||!CorpsePoseRecord.present(d.getItemStack()))throw new IllegalArgumentException("尸体暂不可接管");
        var data=CorpsePoseRecord.data(d.getItemStack());
        com.kuilunfuzhe.monvhua.features.physics_preview.CorpseScale.require(data.getFloatOr("corpse_scale",1));
        if(data.getStringOr("body_pose_mode","").equals("true_skeletal"))throw new IllegalArgumentException("非标准模型暂不支持抓取");
        for(String key:data.keySet())if((key.startsWith("pose_")||key.startsWith("bend_"))&&data.getFloatOr(key,Float.NaN)!=(key.endsWith("_scale")?1:0))throw new IllegalArgumentException("非中性模型编辑暂不支持抓取："+key);
        var record=CorpsePoseRecord.read(CorpsePoseRecord.data(d.getItemStack())).orElseThrow(()->new IllegalArgumentException("该尸体没有六部位物理姿态，请先生成物理姿态"));
        var matrix=com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor.monvhua$transform(d.getEntityData()).getMatrix();
        if(d.getYRot()!=0||d.getXRot()!=0||!matrix.equals(new org.joml.Matrix4f(),1e-6f)||d.getItemTransform()!=ItemDisplayContext.NONE)throw new IllegalArgumentException("该载体有额外模型变换，暂不支持抓取");
        return record;
    }
    static PhysicsPoseDocument seedPose(CorpsePoseRecord record){
        return new PhysicsPoseDocument("SETTLED",0,record.parts(),0,"static seed",record.definition(),record.scale());
    }
    private static void openSeed(ServerPlayer p,ItemDisplay d,PhysicsPoseDocument pose,boolean slim){
        var request=new CorpsePhysicsBridge.Request(slim,0,0,CorpseTerrainSnapshot.capture(p.level(),d.position()),null,null,pose.scale(),pose.poses().keySet());
        if(!CorpseResidentManager.open(d,d.position(),request,CorpsePhysicsCoordinator.diagnosticProvider(p.getServer()),null,pose))throw new IllegalArgumentException("接入失败，保留旧姿态");
    }
    public static void input(ServerPlayer p,double scroll,Vec3 angular,boolean rotating){
        require(p);var g=grabs.get(p.getUUID());if(g==null)return;g.lastInput=p.level().getGameTime();
        if(!Double.isFinite(scroll)||!Double.isFinite(angular.lengthSqr()))return;
        if(g.entry.frozen()){g.angular=Vec3.ZERO;g.rotating=false;return;}
        g.distance=Math.clamp(g.distance-Math.clamp(scroll,-4,4)*.25,.75,6);
        g.angular=angular.length()>2?angular.normalize().scale(2):angular;g.rotating=rotating;
    }
    /** A pinned body's next non-torso selection is local regardless of the client's range toggle. */
    public static boolean localSelection(boolean partial,String slot,String part,int count){
        return count>1&&!part.equals("torso")&&(partial||slot!=null);
    }
    public static void range(ServerPlayer p){
        clearStaticConfirmation(p.getUUID());require(p);var g=grabs.get(p.getUUID());
        if(g!=null){
            if(CorpseResidentManager.relocating(g.id)||CorpseResidentManager.recovering(g.id)||g.entry.frozen())return;
            var frames=g.entry.session.frames();
            if(frames.isEmpty()||frames.getLast().poses().size()<2)return;
            g.partial=!g.partial;
            try{send(g,true);}
            catch(RuntimeException error){g.partial=!g.partial;throw error;}
            publish(g,actual(g),g.partial?"局部":"整体");
        }
    }
    /** Each call represents a distinct key-down edge, not key repeat. */
    public static void staticPress(ServerPlayer p){
        var previous=staticConfirmations.remove(p.getUUID());
        require(p);
        var g=grabs.get(p.getUUID());var hit=g==null?pick(p):null;
        UUID target=g!=null?g.id:hit==null?null:hit.id();
        var e=target==null?null:CorpseHistoryController.get(target);
        boolean pinned=e!=null&&e.session!=null&&e.session.residentState()!=null&&e.session.residentState().phase().equals("PINNED")&&!pinPending(e);
        if(e==null||e.view==null||e.session==null||!e.session.continuous()||!e.current()
                ||(!pinned&&(!e.manual||!e.confirmed()))||e.timeline||!CorpseResidentManager.contains(target))
            throw new IllegalArgumentException("请先用 F 全冻结尸体，等待冻结生效后再双击转静态键");
        var state=e.session.residentState();
        if(state==null||(!pinned&&!state.paused())||state.phase().equals("FAILED")||state.phase().equals("CLOSED"))throw new IllegalArgumentException("物理会话已失效");
        var entity=p.level().getEntity(target);
        if(!(entity instanceof ItemDisplay display)||!Forensics.valid(p.level(),display.getItemStack(),target.toString())||CorpseCarryService.isCarried(display))throw new IllegalArgumentException("尸体载体已失效");
        if(!e.view.dimension().equals(p.level().dimension().location().toString()))throw new IllegalArgumentException("尸体不在当前维度");
        var frames=e.session.frames();if(frames.isEmpty())throw new IllegalArgumentException("没有可保存的冻结姿态");
        var frame=frames.getLast();var torso=frame.poses().get(frame.rootPart());
        if(e.view.origin().add(torso.x(),torso.y(),torso.z()).distanceTo(p.getEyePosition())>8)throw new IllegalArgumentException("尸体距离过远");
        long now=System.nanoTime();
        if(previous==null||!previous.target().equals(target)||previous.session()!=e.session||previous.pinned()!=pinned||previous.sequence()!=e.session.controlSequence()||(!pinned&&previous.tick()!=state.tick())||now>previous.expires()){
            staticConfirmations.put(p.getUUID(),new StaticConfirmation(target,e.session,state.tick(),e.session.controlSequence(),pinned,now+600_000_000L));
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("请在 0.6 秒内再次按下转静态键，将保存当前冻结姿态"),true);return;
        }
        // Normalize only the coordinate origin; all world-space part transforms remain unchanged.
        var center=new Vec3(Math.floor(torso.x()),Math.floor(torso.y()),Math.floor(torso.z()));
        var poses=new LinkedHashMap<String,PhysicsPoseDocument.Pose>();
        for(var part:frame.poses().entrySet()){var v=part.getValue();poses.put(part.getKey(),new PhysicsPoseDocument.Pose(v.x()-(float)center.x,v.y()-(float)center.y,v.z()-(float)center.z,v.qx(),v.qy(),v.qz(),v.qw()));}
        long revision=CorpsePoseRecord.data(display.getItemStack()).getLongOr("corpse_pose_revision",0)+1;
        var record=new CorpsePoseRecord(revision,"frozen_static",e.view.slim()?"slim":"default",poses,frame.definition(),frame.scale());
        CorpsePoseService.applyFrozen(display,record,e.view.origin().add(center));
        // Commit first. A rejected candidate leaves the frozen live session intact.
        releaseTarget(target);CorpseResidentManager.remove(target);
        // Keep the exact frozen frame until the tracked static revision reaches the client.
        CorpsePhysicsCoordinator.publish(new CorpsePhysicsCoordinator.LiveView(target,e.view.dimension(),e.view.origin(),display.getItemStack().copy(),e.view.slim(),e.session,null,revision));
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("已保留当前姿态转为静态，物理计算已结束"),true);
    }
    public static void clearStaticConfirmation(UUID player){staticConfirmations.remove(player);}
    public static void freeze(ServerPlayer p){freeze(p,false);}
    public static void freeze(ServerPlayer p,boolean partialMode){
        clearStaticConfirmation(p.getUUID());require(p);var g=grabs.get(p.getUUID());
        if(g!=null){
            if(g.entry.timeline)throw new IllegalArgumentException("请先关闭时间轴回放");
            if(g.entry.manual){pinFrozen(p,g.entry);return;}
            pin(p,g.entry,g.sequence);return;
        }
        var hit=pick(p);if(hit==null)return;var e=CorpseHistoryController.get(hit.id());
        if(e==null||e.timeline||!e.current()||!e.session.continuous())throw new IllegalArgumentException("当前遗体不能固定，请先关闭时间轴");
        if(CorpseSeparationService.busy(e.id)||CorpseTransportController.held(e.id)||held(e.id))throw new IllegalArgumentException("遗体正在被其他操作占用");
        if(pinPending(e))return;
        if(e.manual){pinFrozen(p,e);return;}
        if("none".equals(e.session.dynamicPart())){
            if(!CorpsePhysicsCoordinator.validateResume(e.id))return;
            e.session.control(new CorpsePhysicsBridge.Grab(e.session.controlSequence()+1,null,0,0,0,0,0,0,0,0,0,false,null));
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("已解除固定，恢复全身物理"),true);return;
        }
        pin(p,e,e.session.controlSequence());
    }
    /** A confirmed global pause becomes kinematic pinning before any body is made dynamic. */
    private static void pinFrozen(ServerPlayer p,CorpseHistoryController.Entry e){
        if(!e.manual||e.timeline||!e.confirmed()||!e.current()||!e.session.continuous())throw new IllegalArgumentException("请等待全身冻结生效；时间轴冻结不能直接调姿");
        if(grabs.values().stream().anyMatch(g->g.id.equals(e.id)&&!g.player.equals(p.getUUID())))throw new IllegalArgumentException("尸体已被其他玩家抓取");
        var g=grabs.get(p.getUUID());pin(p,e,g!=null&&g.entry==e?g.sequence:e.session.controlSequence(),true);
    }
    private static void pin(ServerPlayer p,CorpseHistoryController.Entry e,long sequence){pin(p,e,sequence,false);}
    private static void pin(ServerPlayer p,CorpseHistoryController.Entry e,long sequence,boolean resume){
        if(CorpseResidentManager.relocating(e.id)||CorpseResidentManager.recovering(e.id))
            throw new IllegalArgumentException("正在更新遗体物理位置");
        if(!e.current()||e.timeline||!e.session.continuous())throw new IllegalArgumentException("当前尸体不能固定肢体");
        if(pinPending(e))return;
        long next=Math.max(sequence,e.session.controlSequence())+1;
        // Queue a zero-slot state first, then drop ownership WITHOUT sending the ordinary release state.
        e.session.control(new CorpsePhysicsBridge.Grab(next,null,0,0,0,0,0,0,0,0,0,false,"none"));
        pendingPins.put(e.id,new PendingPin(e,next,resume));
        var g=grabs.remove(p.getUUID());status.remove(p.getUUID());
        if(g!=null)com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTraceService.endCarry(g.display,null);
        p.displayClientMessage(net.minecraft.network.chat.Component.literal(resume?"正在固定全身并释放抓取":"已固定当前姿态并松开抓取，直接右键其他肢体可继续调整；空闲时 F 解除固定"),true);
    }
    public static void releaseTarget(UUID id){for(var g:List.copyOf(grabs.values()))if(g.id.equals(id))release(g.player);}
    public static void release(UUID player){clearStaticConfirmation(player);var g=grabs.remove(player);status.remove(player);if(g!=null){CorpseResidentManager.cancelRebase(g.id);com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTraceService.endCarry(g.display,null);if(g.entry.valid&&!CorpseResidentManager.recovering(g.id))try{send(g,false);}catch(RuntimeException error){CorpseResidentManager.controlFailed(g.id,error);}}}
    private static void send(Grab g,boolean held){var target=g.target.subtract(g.entry.view.origin());g.entry.session.control(new CorpsePhysicsBridge.Grab(++g.sequence,held?g.part:null,(float)g.local.x,(float)g.local.y,(float)g.local.z,(float)target.x,(float)target.y,(float)target.z,(float)g.angular.x,(float)g.angular.y,(float)g.angular.z,g.rotating,g.partial?g.part:null));}
    private static Vec3 torso(Grab g){var frames=g.entry.session.frames();if(frames.isEmpty())return g.display.position();var p=frames.getLast().poses().get(frames.getLast().rootPart());return g.entry.view.origin().add(p.x(),p.y(),p.z());}
    private static Vec3 actual(Grab g){var frames=g.entry.session.frames();if(frames.isEmpty())return g.target;var p=frames.getLast().poses().get(g.part);var v=p.rotation().transform(new Vector3f((float)g.local.x,(float)g.local.y,(float)g.local.z));return g.entry.view.origin().add(p.x()+v.x,p.y()+v.y,p.z()+v.z);}
    private static void publish(Grab g,Vec3 actual,String message){status.put(g.player,new Status(g.id,g.part,g.partial,g.entry.frozen(),g.distance,actual,g.target,message));}
    private static void finishPins(){
        for(var pair:List.copyOf(pendingPins.entrySet())){
            var pending=pair.getValue();var e=pending.entry();
            if(!e.valid||!e.current()){pendingPins.remove(pair.getKey(),pending);continue;}
            if(e.session.controlSequence()<pending.sequence())continue;
            pendingPins.remove(pair.getKey(),pending);
            if(!pending.resume()||e.timeline)continue;
            // The native control is acknowledged while paused: all six (or remaining) bodies are fixed now.
            if(!"none".equals(e.session.dynamicPart())||!CorpsePhysicsCoordinator.validateResume(e.id))continue;
            e.manual=false;e.session.setPaused(false);

        }
    }
    public static void tick(MinecraftServer server){finishPins();staticConfirmations.entrySet().removeIf(e->System.nanoTime()>e.getValue().expires());for(var g:List.copyOf(grabs.values()))try{
        var p=server.getPlayerList().getPlayer(g.player);
        if(p==null||!p.isAlive()||!p.getMainHandItem().is(ITEM)||!g.entry.valid||!g.entry.view.dimension().equals(p.level().dimension().location().toString())||p.level().getGameTime()-g.lastInput>20){release(g.player);continue;}
        if(CorpseResidentManager.relocating(g.id))continue;
        long now=p.level().getGameTime();if(now==g.processedTick)continue;g.processedTick=now;
        var actual=actual(g);if(g.entry.frozen()){g.wasFrozen=true;publish(g,actual,"冻结");continue;}
        if(g.wasFrozen){g.target=actual;g.distance=Math.clamp(p.getEyePosition().distanceTo(actual),.75,6);g.wasFrozen=false;g.angular=Vec3.ZERO;g.rotating=false;}
        var desired=p.getEyePosition().add(p.getViewVector(1).scale(g.distance));
        var wall=p.level().clip(new ClipContext(p.getEyePosition(),desired,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));if(wall.getType()!=HitResult.Type.MISS)desired=wall.getLocation().subtract(p.getViewVector(1).scale(.15));
        if(actual.distanceTo(p.getEyePosition())>8||g.target.distanceTo(actual)>2.5){release(g.player);p.displayClientMessage(net.minecraft.network.chat.Component.literal("抓取距离过大，已解除牵引"),true);continue;}
        var delta=desired.subtract(g.target);g.target=g.target.add(delta.length()>.12?delta.normalize().scale(.12):delta);
        var currentTorso=torso(g);com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTraceService.physicsMoved(g.display,g.previousTorso,currentTorso,p);g.previousTorso=currentTorso;
        send(g,true);publish(g,actual,g.partial?"局部":"整体");
        g.angular=Vec3.ZERO;
    }catch(RuntimeException ex){release(g.player);var p=server.getPlayerList().getPlayer(g.player);if(p!=null)p.displayClientMessage(net.minecraft.network.chat.Component.literal("抓取停止："+ex.getMessage()),false);}}
}
