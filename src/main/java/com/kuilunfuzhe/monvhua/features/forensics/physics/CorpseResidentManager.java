package com.kuilunfuzhe.monvhua.features.forensics.physics;
import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.binding.PlayerBindingFeature;
import com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import java.util.concurrent.CompletableFuture;

/** Server resident ownership. Native state never lives on this thread. */
public final class CorpseResidentManager {
    private static final Map<UUID,Resident> objects=new ConcurrentHashMap<>();
    private static int cursor;private static long lastTick=Long.MIN_VALUE;private static String last="";
    private static final class Resident {
        final ItemDisplay display;final ServerLevel world;Vec3 origin;CorpsePhysicsBridge.Session session;final boolean slim;final CorpsePhysicsBridge.Request input;final CorpseInitialMotionResolver.Motion motion;final long started=System.nanoTime();UUID victim;
        CorpseRollingHistory.Frame reference;
        long referenceTime, recoveryAfter=Long.MIN_VALUE, lastTrackTime=Long.MIN_VALUE;
        boolean wasHeld, pendingPlacement, waitingTerrain;
        Rebase rebase;
        Freeze freeze;
        long retryFreezeAt;
        CorpsePhysicsBridge.Session ropeSession;
        CorpsePhysicsBridge.Rope appliedRope;
        Iterator<CorpseRollingHistory.Frame> recovery;
        Vec3 region=Vec3.ZERO;boolean manipulated;List<CorpsePhysicsBridge.Box> terrain;long terrainRevision,generation,progressTime,clock,sampledTick=Long.MIN_VALUE;boolean dirty;
        net.minecraft.nbt.CompoundTag visual;Vec3 position;String token;float yaw,pitch;org.joml.Matrix4f root;String context;
        Resident(ItemDisplay d,Vec3 o,CorpsePhysicsBridge.Request input,CorpsePhysicsBridge.Session s,CorpseInitialMotionResolver.Motion motion){display=d;world=(ServerLevel)d.level();origin=o;session=s;this.input=input;this.motion=motion;slim=input.slim();terrain=input.terrain();progressTime=world.getGameTime();refresh();}
        void refresh(){visual=EvidenceSnapshots.visualOnly(CorpsePoseRecord.data(display.getItemStack()));position=display.position();yaw=display.getYRot();pitch=display.getXRot();context=display.getItemTransform().name();root=new org.joml.Matrix4f(com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix());token=Forensics.binding(display.getItemStack()).getStringOr("token","");}
        boolean valid(){return !display.isRemoved()&&world.getEntity(display.getUUID())==display&&(!CorpseCarryService.isCarried(display)||CorpseTransportController.owns(display.getUUID(),session))&&position.equals(display.position())&&yaw==display.getYRot()&&pitch==display.getXRot()&&context.equals(display.getItemTransform().name())&&root.equals(com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix(),1e-6f)&&visual.equals(EvidenceSnapshots.visualOnly(CorpsePoseRecord.data(display.getItemStack())))&&token.equals(Forensics.binding(display.getItemStack()).getStringOr("token",""))&&Forensics.valid(world,display.getItemStack(),display.getUUID().toString());}
        boolean moving(){var s=session.residentState();return dirty||s==null||!s.phase().equals("SLEEPING");}
    }
    private record Freeze(CompletableFuture<CorpsePhysicsBridge.Transfer> capture, boolean manual,
                          PlayerBindingFeature.CorpseRope rope) {}

    private static final class Rebase {
        final CompletableFuture<CorpsePhysicsBridge.Transfer> captured;
        final long started;
        CorpsePhysicsBridge.Session next;
        Vec3 origin;
        List<CorpsePhysicsBridge.Box> terrain;
        Rebase(Resident resident,long started){
            captured=resident.session.captureForTransfer();
            this.started=started;
        }
    }
    static boolean capacity(int extra){return objects.size()+KomDyingCompat.count()+extra<=16;}
    /** Transfers ownership of an existing living session; it must not be closed by its former owner. */
    static boolean adopt(ItemDisplay display,Vec3 origin,CorpsePhysicsBridge.Request input,CorpsePhysicsBridge.Session session,UUID victim,long terrainRevision){
        if(!capacity(1)||!CorpseHistoryController.separationCapacity(1))return false;
        if(!commitDownedFrame(display,origin,input,session))return false;
        var r=new Resident(display,origin,input,session,null);r.victim=victim;r.terrainRevision=terrainRevision;
        var view=new CorpsePhysicsCoordinator.LiveView(display.getUUID(),r.world.dimension().location().toString(),origin,display.getItemStack().copy(),input.slim(),session,victim,0);
        if(!CorpseHistoryController.register(display,view))return false;
        objects.put(display.getUUID(),r);CorpsePhysicsCoordinator.publish(view);return true;
    }
    /** A frame from our own solver may be midair; do not require static ground support during ownership transfer. */
    static boolean commitDownedFrame(ItemDisplay display,Vec3 origin,CorpsePhysicsBridge.Request input,CorpsePhysicsBridge.Session session){
        var frames=session.frames();if(frames.isEmpty())return false;
        var pose=frames.getLast();var data=CorpsePoseRecord.data(display.getItemStack());
        var record=new CorpsePoseRecord(data.getLongOr("corpse_pose_revision",0)+1,"generated",input.slim()?"slim":"default",pose.poses(),pose.definition(),pose.scale());
        data.put(CorpsePoseRecord.KEY,record.encode());data.putLong("corpse_pose_revision",record.revision());data.putString("arm_model",record.armModel());
        display.setTransformation(new com.mojang.math.Transformation(new org.joml.Matrix4f()));display.setYRot(0);display.setXRot(0);
        display.setItemTransform(net.minecraft.world.item.ItemDisplayContext.NONE);display.setPos(origin);
        CorpsePoseService.commitStatic(display,data);
        var store=ForensicStore.get(display.level().getServer());var corpse=store.corpse(Forensics.binding(display.getItemStack()).getStringOr("id",""));
        if(!corpse.contains("initial_generated_pose"))corpse.put("initial_generated_pose",record.encode());
        corpse.putString("last_pose_operation","kom_dying_handoff");store.setDirty();return true;
    }
    static boolean residentValid(UUID id){var r=objects.get(id);return r!=null&&r.valid();}
    static void installSeparation(ItemDisplay parent,Vec3 parentOrigin,CorpsePhysicsBridge.Request parentInput,CorpsePhysicsBridge.Session parentSession,
                                  ItemDisplay child,Vec3 childOrigin,CorpsePhysicsBridge.Request childInput,CorpsePhysicsBridge.Session childSession){
        var oldHistory=CorpseHistoryController.get(parent.getUUID());
        var a=new Resident(parent,parentOrigin,parentInput,parentSession,null);a.manipulated=true;
        var b=new Resident(child,childOrigin,childInput,childSession,null);b.manipulated=true;
        var av=new CorpsePhysicsCoordinator.LiveView(parent.getUUID(),a.world.dimension().location().toString(),parentOrigin,parent.getItemStack().copy(),parentInput.slim(),parentSession,null,0);
        var bv=new CorpsePhysicsCoordinator.LiveView(child.getUUID(),b.world.dimension().location().toString(),childOrigin,child.getItemStack().copy(),childInput.slim(),childSession,null,0);
        if(!CorpseHistoryController.register(parent,av)||!CorpseHistoryController.register(child,bv)){
            CorpseHistoryController.remove(parent.getUUID());CorpseHistoryController.remove(child.getUUID());
            if(oldHistory!=null&&oldHistory.view!=null)CorpseHistoryController.register(parent,oldHistory.view);
            throw new IllegalStateException("分离历史预算不足");
        }
        objects.put(parent.getUUID(),a);objects.put(child.getUUID(),b);
        CorpsePhysicsCoordinator.publish(av);CorpsePhysicsCoordinator.publish(bv);
    }
    public static void victim(UUID id,UUID victim){var r=objects.get(id);if(r!=null)r.victim=victim;}
    public static boolean contains(UUID id){return objects.containsKey(id);}
    public static boolean moving(UUID id){var r=objects.get(id);return r!=null&&(r.recovery!=null||r.rebase!=null||r.moving()||r.session.residentState().generation()>r.generation);}
    public static boolean relocating(UUID id){var r=objects.get(id);return r!=null&&r.rebase!=null;}
    static boolean recovering(UUID id){var r=objects.get(id);return r!=null&&r.recovery!=null;}
    static boolean waitingTerrain(UUID id){var r=objects.get(id);return r!=null&&r.waitingTerrain;}
    public static String status(){return "resident="+objects.size()+"/16 moving="+objects.values().stream().filter(Resident::moving).count()+" "+last;}
    static boolean open(ItemDisplay display,Vec3 origin,CorpsePhysicsBridge.Request request,CorpsePhysicsBridge provider,CorpseInitialMotionResolver.Motion motion){
        if(!capacity(1)){CorpsePhysicsDiagnostics.rejected(CorpsePhysicsDiagnostics.Stage.CAPACITY);last="驻留容量已满，保留旧尸体";return false;}
        return open(display,origin,request,provider,motion,null);
    }
    static boolean open(ItemDisplay display,Vec3 origin,CorpsePhysicsBridge.Request request,CorpsePhysicsBridge provider,CorpseInitialMotionResolver.Motion motion,com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument seed){
        if(!capacity(1))throw new IllegalArgumentException("驻留容量已满");
        var session=seed==null?provider.openContinuous(request):provider.openSeeded(request,seed);
        try{
        var r=new Resident(display,origin,request,session,motion);objects.put(display.getUUID(),r);
        var view=new CorpsePhysicsCoordinator.LiveView(display.getUUID(),r.world.dimension().location().toString(),origin,display.getItemStack().copy(),request.slim(),session,null,0);
        CorpsePhysicsCoordinator.publish(view);
        if(!CorpseHistoryController.register(display,view)){remove(display.getUUID());last="历史预算不足";return false;}
        last="持续物理已接入";return true;
        }catch(RuntimeException|LinkageError error){session.close();objects.remove(display.getUUID());CorpsePhysicsCoordinator.unpublish(display.getUUID());CorpseHistoryController.remove(display.getUUID());throw error;}
    }
    public static boolean acceptsWounds(ItemDisplay display){var r=objects.get(display.getUUID());return r==null||r.valid();}
    /** Only for the server's validated wound update, never a pose or ownership edit. */
    public static void woundsUpdated(ItemDisplay display){
        var r=objects.get(display.getUUID());if(r==null)return;
        r.refresh();CorpseHistoryController.completed(display);
        if(r.recovery!=null)return;
        CorpsePhysicsCoordinator.publish(new CorpsePhysicsCoordinator.LiveView(display.getUUID(),r.world.dimension().location().toString(),r.origin,display.getItemStack().copy(),r.slim,r.session,r.victim,CorpsePoseRecord.data(display.getItemStack()).getLongOr("corpse_pose_revision",0)));
    }
    public static void manipulated(UUID id){var r=objects.get(id);if(r!=null)r.manipulated=true;}
    public static void remove(UUID id){
        var r=objects.remove(id);
        if(r!=null){
            if(r.rebase!=null&&r.rebase.next!=null)r.rebase.next.close();
            r.session.close();
        }
        CorpsePhysicsCoordinator.unpublish(id);CorpseHistoryController.remove(id);
    }
    public static void reset(){for(var id:List.copyOf(objects.keySet()))remove(id);cursor=0;lastTick=Long.MIN_VALUE;last="";}
    public static boolean resume(UUID id){var r=objects.get(id);if(r==null)return false;try{if(!r.valid())throw new IllegalArgumentException("载体已改变");sample(r);return true;}catch(CorpseTerrainSnapshot.Unloaded e){r.waitingTerrain=true;return true;}catch(RuntimeException e){fail(r,e.getMessage());return false;}}
    static void controlFailed(UUID id,RuntimeException error){
        var r=objects.get(id);
        if(r!=null)fail(r,error.getMessage());
    }
    private static Vec3 localRoot(PhysicsPoseDocument pose){
        var p=pose.poses().get(pose.rootPart());
        return new Vec3(p.x(),p.y(),p.z());
    }
    private static Vec3 floor(Vec3 v){return new Vec3(Math.floor(v.x),Math.floor(v.y),Math.floor(v.z));}
    private static void sample(Resident r){
        Vec3 center=r.region;
        var frames=r.session.frames();
        if(!frames.isEmpty()){
            var next=floor(localRoot(frames.getLast()));
            if(next.distanceToSqr(r.region)>1)center=next;
        }
        if(center.length()>120)throw new IllegalArgumentException("坐标原点重建未能在物理边界内完成");
        var terrain=CorpseTerrainSnapshot.capture(r.world,r.origin.add(center));r.sampledTick=r.world.getGameTime();r.waitingTerrain=false;
        if(!terrain.equals(r.terrain)||!center.equals(r.region)){r.terrain=terrain;r.region=center;r.dirty=true;r.session.region(terrain,++r.terrainRevision,(float)center.x,(float)center.y,(float)center.z);}
    }
    public static ItemDisplay leashTarget(ServerPlayer player, UUID id) {
        var resident = objects.get(id);
        if (occupied(id)) return null;
        var world = player.level();
        if (resident != null) {
            if (!availableForRope(resident) || resident.world != world) return null;
            var hit = CorpseGrabController.pick(player);
            return hit != null && hit.id().equals(id) ? resident.display : null;
        }
        if (!(world.getEntity(id) instanceof ItemDisplay display)) return null;
        try {
            var record = CorpseGrabController.seedRecord(world, display);
            var from = player.getEyePosition();
            var to = from.add(player.getViewVector(1).scale(Math.min(6, player.entityInteractionRange())));
            var wall = world.clip(new net.minecraft.world.level.ClipContext(from, to,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            if (wall.getType() != net.minecraft.world.phys.HitResult.Type.MISS) to = wall.getLocation();
            var pose = CorpseGrabController.seedPose(record);
            if (CorpseGrabController.pickPose(id, display.position(), record.armModel().equals("slim"), pose, from, to) == null
                    || !reopen(display, record)) return null;
            if (availableForRope(objects.get(id))) return display;
            remove(id);
        } catch (IllegalArgumentException unavailable) {
            return null;
        }
        return null;
    }

    public static boolean leashAvailable(Entity entity) {
        if (!(entity instanceof ItemDisplay display) || !(display.level() instanceof ServerLevel world)
                || CorpseCarryService.isCarried(display)) return false;
        UUID id = display.getUUID();
        var resident = objects.get(id);
        if (resident != null) return resident.display == display && resident.recovery == null;
        return CorpsePoseRecord.read(CorpsePoseRecord.data(display.getItemStack()))
                .filter(pose -> pose.source().equals("frozen_static")).isPresent()
                && Forensics.valid(world, display.getItemStack(), id.toString());
    }

    private static boolean occupied(UUID id) {
        return CorpseGrabController.held(id) || CorpseTransportController.held(id)
                || CorpseHistoryController.locked(id) || CorpseSeparationService.busy(id);
    }

    private static boolean availableForRope(Resident resident) {
        return resident != null && resident.recovery == null && resident.rebase == null && resident.freeze == null
                && resident.valid() && resident.session.continuous() && resident.session.supportsRopeAndImpulse()
                && resident.session.dynamicPart() == null && !resident.session.paused();
    }

    public static boolean wake(ItemDisplay display) {
        UUID id = display.getUUID();
        if (objects.containsKey(id)) return wake(id);
        return reopenFrozen(display);
    }

    private static boolean reopenFrozen(ItemDisplay display) {
        var world = (ServerLevel)display.level();
        if (display.isRemoved()) return false;
        try {
            var record = CorpseGrabController.seedRecord(world, display);
            return record.source().equals("frozen_static") && reopen(display, record);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private static boolean reopen(ItemDisplay display, CorpsePoseRecord record) {
        var world = (ServerLevel) display.level();
        var backend = CorpsePhysicsCoordinator.diagnosticProvider(world.getServer());
        if (backend == null) return false;
        try {
            var pose = CorpseGrabController.seedPose(record);
            var input = new CorpsePhysicsBridge.Request(record.armModel().equals("slim"), 0, 0,
                    CorpseTerrainSnapshot.capture(world, display.position()), null, null, pose.scale(), pose.poses().keySet());
            return open(display, display.position(), input, backend, null, pose);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    public static boolean impulse(ItemDisplay display, Vec3 impulse) {
        UUID id = display.getUUID();
        if (occupied(id)) return false;
        boolean reopened = !objects.containsKey(id);
        if (reopened && !reopenFrozen(display)) return false;
        var resident = objects.get(id);
        boolean accepted = false;
        if (availableForRope(resident)) {
            updateRope(resident, PlayerBindingFeature.corpseRope(id));
            accepted = resident.session.impulse((float)impulse.x, (float)impulse.y, (float)impulse.z);
            if (accepted) {
                resident.manipulated = true;
                resident.referenceTime = 0;
            }
        }
        if (!accepted && reopened) remove(id);
        return accepted;
    }

    public static boolean freeze(ItemDisplay display) {
        UUID id = display.getUUID();
        var resident = objects.get(id);
        if (resident == null || resident.recovery != null || resident.rebase != null || resident.freeze != null
                || resident.session.paused() || occupied(id) || !resident.valid() || resident.session.frames().isEmpty()) return false;
        return requestFreeze(resident, true, PlayerBindingFeature.corpseRope(id));
    }

    private static boolean requestFreeze(Resident resident, boolean manual, PlayerBindingFeature.CorpseRope rope) {
        var capture = resident.session.captureForTransfer();
        if (capture.isCompletedExceptionally()) return false;
        resident.freeze = new Freeze(capture, manual, rope);
        return true;
    }

    private static void updateRope(Resident resident, PlayerBindingFeature.CorpseRope rope) {
        if (!resident.session.supportsRopeAndImpulse()) return;
        Vec3 local = rope == null ? null : rope.anchor().subtract(resident.origin);
        var next = local == null ? null : new CorpsePhysicsBridge.Rope(
                (float)local.x, (float)local.y, (float)local.z, (float)rope.length(), rope.fixed());
        if (resident.ropeSession != resident.session || !Objects.equals(next, resident.appliedRope)) {
            resident.session.rope(next);
            resident.ropeSession = resident.session;
            resident.appliedRope = next;
        }
    }

    private static boolean finishFreeze(Resident resident, PlayerBindingFeature.CorpseRope rope) {
        var freeze = resident.freeze;
        if (!freeze.capture().isDone()) return true;
        resident.freeze = null;
        try {
            var captured = freeze.capture().join();
            if (!freeze.manual() && (!Objects.equals(rope, freeze.rope()) || resident.session.ropeQuietSteps() < 60)) return false;
            var frame = new CorpseRollingHistory.Frame(resident.world.getGameTime() * 3, resident.origin, captured.pose());
            var anchor = floor(frame.origin().add(localRoot(frame.pose())));
            var record = staticRecord(resident, frame, anchor, false);
            CorpsePoseService.applyFrozen(resident.display, record, anchor);
            var id = resident.display.getUUID();
            remove(id);
            CorpsePhysicsCoordinator.publish(new CorpsePhysicsCoordinator.LiveView(id,
                    resident.world.dimension().location().toString(), resident.origin,
                    resident.display.getItemStack().copy(), resident.slim, resident.session, resident.victim, record.revision()));
            last = "已定格尸体 " + id;
            return true;
        } catch (IllegalArgumentException | java.util.concurrent.CompletionException rejected) {
            last = "无法定格尸体：" + rejected.getMessage();
            resident.retryFreezeAt = resident.world.getGameTime() + 20;
            return false;
        } finally {
            if (objects.get(resident.display.getUUID()) == resident) resident.session.releaseTransfer();
        }
    }

    public static boolean wake(UUID id){
        var r=objects.get(id);if(r==null||r.recovery!=null||r.rebase!=null)return false;
        try{
            var terrain=CorpseTerrainSnapshot.capture(r.world,r.origin.add(r.region));
            r.terrain=terrain;r.dirty=true;r.referenceTime=0;
            r.session.region(terrain,++r.terrainRevision,(float)r.region.x,(float)r.region.y,(float)r.region.z);
            return true;
        }catch(CorpseTerrainSnapshot.Unloaded e){r.waitingTerrain=true;return true;}
        catch(RuntimeException e){fail(r,e.getMessage());return false;}
    }
    private static void fail(Resident r,String reason){
        if(r.recovery!=null)return;
        var id=r.display.getUUID();
        var entry=CorpseHistoryController.get(id);
        if(entry==null||entry.rolling==null||!r.valid()){remove(id);return;}
        entry.rolling.expire(r.world.getGameTime()*3);
        r.recovery=entry.rolling.snapshot().iterator();
        cancelRebase(id);
        CorpseTransportController.releaseTarget(id);
        CorpseGrabController.releaseTarget(id);
        r.session.close();
        CorpsePhysicsCoordinator.unpublish(id);
        CorpseHistoryController.remove(id);
        reason=Objects.toString(reason,"unknown failure");
        last="持续模拟停止："+reason;
        org.slf4j.LoggerFactory.getLogger("monvhua-corpse-physics").warn("{} {}",id,last);
        var stage=reason.startsWith("TIMEOUT")?CorpsePhysicsDiagnostics.Stage.SOLVER_TIMEOUT:reason.startsWith("LEFT_REGION")?CorpsePhysicsDiagnostics.Stage.LEFT_REGION:CorpsePhysicsDiagnostics.Stage.CONTINUOUS_STOPPED;
        CorpsePhysicsDiagnostics.rejected(stage);
    }

    private static CorpsePoseRecord staticRecord(Resident r, CorpseRollingHistory.Frame frame, Vec3 anchor, boolean tracking){
        var pose=CorpseRollingHistory.translated(frame,anchor);
        long revision=Math.max(1,CorpsePoseRecord.data(r.display.getItemStack()).getLongOr("corpse_pose_revision",0)
                +(tracking?0:1));
        return new CorpsePoseRecord(revision,"frozen_static",r.slim?"slim":"default",pose.poses(),pose.definition(),pose.scale());
    }

    private static void recover(Resident r){
        var id=r.display.getUUID();
        if(!r.valid()){remove(id);return;}
        long oldest=r.recoveryAfter;
        // Keep the search chronological while limiting world collision queries per server tick.
        for(int i=0;i<8&&r.recovery.hasNext();i++){
            var frame=r.recovery.next();
            if(frame.tick()<oldest)continue;
            var anchor=floor(frame.origin().add(localRoot(frame.pose())));
            try{
                CorpsePoseService.applyFrozen(r.display,staticRecord(r,frame,anchor,false),anchor);
                remove(id);
                last="异常恢复到历史帧 "+frame.tick();
                return;
            }catch(IllegalArgumentException rejected){/* Try the next available frame. */}
        }
        if(!r.recovery.hasNext()){
            last="没有可放置的历史帧，保留已提交姿势；参考帧="+(r.reference==null?"无":r.reference.tick());
            remove(id);
        }
    }

    public static void cancelRebase(UUID id){
        var r=objects.get(id);
        if(r==null||r.rebase==null)return;
        if(r.rebase.next!=null)r.rebase.next.close();
        r.rebase=null;
        r.session.releaseTransfer();
    }

    private static void rebase(Resident r){
        var transaction=r.rebase;
        if(r.world.getGameTime()-transaction.started>60)throw new IllegalStateException("坐标原点重建超时");
        if(!transaction.captured.isDone())return;
        if(transaction.next==null){
            var transfer=transaction.captured.join();
            transaction.origin=floor(r.origin.add(localRoot(transfer.pose())));
            transaction.terrain=CorpseTerrainSnapshot.capture(r.world,transaction.origin);
            var shifted=CorpseRollingHistory.translated(new CorpseRollingHistory.Frame(0,r.origin,transfer.pose()),transaction.origin);
            var input=r.input;
            var request=new CorpsePhysicsBridge.Request(input.slim(),input.yaw(),input.speed(),transaction.terrain,
                    input.motion(),input.profile(),input.scale(),input.parts());
            transaction.next=CorpsePhysicsCoordinator.diagnosticProvider(r.world.getServer()).prepare(request,
                    new CorpsePhysicsBridge.Transfer(shifted,transfer.velocities()));
        }
        if(!transaction.next.ready().isDone())return;
        transaction.next.ready().join();
        var old=r.session;
        transaction.next.historySeconds(1);
        transaction.next.releaseTransfer();
        r.session=transaction.next;
        r.origin=transaction.origin;
        r.terrain=transaction.terrain;
        r.region=Vec3.ZERO;
        r.terrainRevision=r.generation=r.clock=0;
        r.progressTime=r.world.getGameTime();
        r.rebase=null;
        r.dirty=false;
        r.waitingTerrain=false;
        var view=view(r,0);
        CorpseHistoryController.replaceSession(r.display,view);
        CorpsePhysicsCoordinator.publish(view);
        old.close();
        last="物理原点已重定位至 "+r.origin;
    }

    private static CorpsePhysicsCoordinator.LiveView view(Resident r,long revision){
        return new CorpsePhysicsCoordinator.LiveView(r.display.getUUID(),r.world.dimension().location().toString(),
                r.origin,r.display.getItemStack().copy(),r.slim,r.session,r.victim,revision);
    }

    private static void record(Resident r, CorpseHistoryController.Entry entry, boolean held, boolean sleeping, long now){
        if(entry.rolling==null)return;
        var frames=r.session.published();
        if(frames.isEmpty()){entry.rolling.expire(now*3);return;}
        var pose=frames.getLast().pose();
        for(var part:pose.poses().values()){
            if(!Float.isFinite(part.x())||!Float.isFinite(part.y())||!Float.isFinite(part.z())
                    ||!part.rotation().isFinite()||Math.abs(part.rotation().lengthSquared()-1)>1e-3f)
                throw new IllegalArgumentException("无效物理姿态");
        }
        entry.rolling.record(now*3,r.origin,pose);
        var frame=new CorpseRollingHistory.Frame(now*3,r.origin,pose);
        long time=System.nanoTime();
        if(r.wasHeld&&!held)r.pendingPlacement=true;
        if(held)r.pendingPlacement=false;
        r.wasHeld=held;
        boolean checkpoint=time-r.referenceTime>=5_000_000_000L||r.pendingPlacement;
        if(sleeping){
            // The sleeping generation is committed through applyGenerated, including ground support checks.
            if(!entry.frozen()&&!r.dirty&&r.generation>0&&checkpoint){
                r.reference=frame;
                r.referenceTime=time;
            }
            return;
        }
        Vec3 root=r.origin.add(localRoot(pose));
        if(!entry.frozen()&&(r.lastTrackTime==Long.MIN_VALUE||now-r.lastTrackTime>=4)
                &&(checkpoint||root.distanceToSqr(r.display.position())>.25)){
            r.lastTrackTime=now;
            Vec3 anchor=root;
            try{
                var previous=CorpsePoseRecord.read(CorpsePoseRecord.data(r.display.getItemStack()));
                var record=staticRecord(r,frame,anchor,true);
                if(previous.isEmpty()||!previous.get().parts().equals(record.parts())||!anchor.equals(r.display.position())){
                    CorpsePoseService.trackResident(r.display,record,anchor);
                    r.refresh();
                    CorpseHistoryController.completed(r.display);
                    entry.view=view(r,0);
                }
                if(checkpoint||r.reference==null){
                    r.reference=frame;
                    r.referenceTime=time;
                    if(r.pendingPlacement){
                        r.recoveryAfter=frame.tick();
                        r.pendingPlacement=false;
                    }
                    CorpseSeparationService.recordObject(r.display);
                }
            }catch(IllegalArgumentException rejected){
                // Native contact settling can temporarily disagree with display geometry.
                // Retain the last validated carrier and cap the retry rate during movement.
                r.referenceTime=time;
            }
        }
    }

    private static boolean nearTerrainEdge(PhysicsPoseDocument pose, Vec3 center, boolean slim){
        for(var part:pose.poses().entrySet()){
            var p=part.getValue();
            var size=com.kuilunfuzhe.monvhua.features.physics_preview.StandardBodyPhysicsAdapter.size(part.getKey(),slim);
            double radius=size.length()*.5*pose.scale();
            // Reserve room for the next worker batch even if a part rotates before resampling.
            if(Math.abs(p.x()-center.x)+radius>3||Math.abs(p.z()-center.z)+radius>3
                    ||p.y()-center.y-radius < -3||p.y()-center.y+radius>5)return true;
        }
        return false;
    }
    public static void tick(){
        var all=List.copyOf(objects.values());
        if(all.isEmpty())return;long currentTick=all.getFirst().world.getGameTime();if(currentTick==lastTick)return;lastTick=currentTick;
        for(int i=0;i<Math.min(2,all.size());i++){
            var r=all.get(Math.floorMod(cursor++,all.size()));
            if(r.recovery!=null||r.rebase!=null||r.freeze!=null||CorpseSeparationService.busy(r.display.getUUID()))continue;
            try{if(r.valid())sample(r);}
            catch(CorpseTerrainSnapshot.Unloaded e){r.waitingTerrain=true;}
            catch(RuntimeException e){fail(r,e.getMessage());}
        }
        for(var r:List.copyOf(objects.values()))try{
            if(CorpseSeparationService.busy(r.display.getUUID())){r.progressTime=r.world.getGameTime();continue;}
            if(!r.valid()){org.slf4j.LoggerFactory.getLogger("monvhua-corpse-physics").info("Resident carrier invalidated: removed={} carried={} position={} visual={} token={}",r.display.isRemoved(),CorpseCarryService.isCarried(r.display),r.position.equals(r.display.position()),r.visual.equals(EvidenceSnapshots.visualOnly(CorpsePoseRecord.data(r.display.getItemStack()))),r.token.equals(Forensics.binding(r.display.getItemStack()).getStringOr("token","")));remove(r.display.getUUID());continue;}
            if(r.recovery!=null){recover(r);continue;}
            var id=r.display.getUUID();
            var entry=CorpseHistoryController.get(id);
            if(entry==null){fail(r,"历史载体已改变或丢失");continue;}
            long now=r.world.getGameTime();
            if(r.rebase!=null){
                try{rebase(r);}
                catch(CorpseTerrainSnapshot.Unloaded e){cancelRebase(id);r.waitingTerrain=true;}
                catch(java.util.concurrent.CompletionException e){
                    boolean capturing=r.rebase.next==null;
                    long started=r.rebase.started;
                    cancelRebase(id);
                    if(!capturing)throw e;
                    // This tick's controllers were held back. Retry after the queued control drained.
                    r.rebase=new Rebase(r,started);
                }
                entry.rolling.expire(now*3);r.progressTime=now;continue;
            }
            var rope = PlayerBindingFeature.corpseRope(id);
            if (r.freeze != null && finishFreeze(r, rope)) continue;
            updateRope(r, rope);
            boolean held=CorpseGrabController.held(id)||CorpseTransportController.held(id);
            if (rope != null && rope.fixed() && r.session.supportsRopeAndImpulse()
                    && !r.waitingTerrain && !r.dirty && now >= r.retryFreezeAt
                    && r.session.ropeQuietSteps() >= 60 && requestFreeze(r, false, rope)) continue;
            var state=r.session.residentState();
            if(state.phase().equals("FAILED")||state.phase().equals("CLOSED")){fail(r,state.failure());continue;}
            record(r,entry,held,state.phase().equals("SLEEPING"),now);
            var frames=r.session.frames();
            if(!state.paused()&&!entry.frozen()&&!r.waitingTerrain
                    &&!frames.isEmpty()&&localRoot(frames.getLast()).lengthSqr()>80*80){
                r.rebase=new Rebase(r,now);
                continue;
            }
            boolean edge=!frames.isEmpty()&&nearTerrainEdge(frames.getLast(),r.region,r.slim);
            if(r.waitingTerrain||edge&&r.sampledTick!=now){
                r.progressTime=now;
                continue;
            }
            if(state.tick()!=r.clock||state.paused()||CorpseIdlePolicy.resting(state)){r.clock=state.tick();r.progressTime=now;}
            if(now-r.progressTime>60){fail(r,"无模拟进展");continue;}
            if(state.terrainRevision()==r.terrainRevision)r.dirty=false;
            if(!r.dirty&&CorpseIdlePolicy.advance(state,held,false)){
                r.session.advanceClock(state.tick()+3);CorpsePerformance.count(CorpsePerformance.Counter.PHYSICS_ADVANCED);
            }else if(CorpseIdlePolicy.resting(state))CorpsePerformance.count(CorpsePerformance.Counter.PHYSICS_IDLE_SKIPPED);
            if(rope==null&&!r.moving()&&state.generation()>r.generation){
                // Commit only on this object's scheduled capture tick, within the two-captures budget.
                if(r.sampledTick!=now||r.dirty)continue;
                var pose=state.stable();var normalized=new java.util.LinkedHashMap<String,com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument.Pose>();
                for(var part:pose.poses().entrySet()){var p=part.getValue();normalized.put(part.getKey(),new com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument.Pose(p.x()-(float)r.region.x,p.y()-(float)r.region.y,p.z()-(float)r.region.z,p.qx(),p.qy(),p.qz(),p.qw()));}
                var old=CorpsePoseRecord.read(CorpsePoseRecord.data(r.display.getItemStack()));
                if(old.isEmpty()||!old.get().parts().equals(normalized)||!r.display.position().equals(r.origin.add(r.region))){
                    long revision=CorpsePoseRecord.data(r.display.getItemStack()).getLongOr("corpse_pose_revision",0)+1;
                    CorpsePoseService.applyGenerated(r.display,new CorpsePoseRecord(revision,"generated",r.slim?"slim":"default",normalized,pose.definition(),pose.scale()),r.origin.add(r.region));
                }
                if(r.generation==0&&r.terrainRevision==0)CorpsePhysicsDiagnostics.record(CorpsePhysicsDiagnostics.Stage.APPLIED,r.input,pose,r.session.metrics(),System.nanoTime()-r.started);
                var store=ForensicStore.get(r.world.getServer());var corpse=store.corpse(Forensics.binding(r.display.getItemStack()).getStringOr("id",""));
                if(r.generation==0&&r.motion!=null){
                    var m=r.motion;var diagnostics=new net.minecraft.nbt.CompoundTag();
                    diagnostics.putString("motion_source",m.source());diagnostics.putString("direction_quality",m.quality());diagnostics.putString("incoming",m.incoming());diagnostics.putString("motion_fallback",m.fallback());
                    diagnostics.putFloat("vx",m.vx());diagnostics.putFloat("vz",m.vz());diagnostics.putString("profile_id",m.profile().id());diagnostics.putString("profile_hash",m.profile().hash());diagnostics.putString("profile_snapshot",new com.google.gson.Gson().toJson(m.profile()));
                    diagnostics.putString("run_policy","CONTINUOUS");diagnostics.putInt("algorithm_version",CorpsePhysicsBridge.ALGORITHM_VERSION);corpse.put("pose_generation_diagnostics",diagnostics);
                }
                corpse.putLong("continuous_generation",state.generation());corpse.putLong("continuous_tick",state.tick());store.setDirty();
                r.reference=new CorpseRollingHistory.Frame(now*3,r.origin,pose);
                r.referenceTime=System.nanoTime();
                if(r.pendingPlacement){
                    r.recoveryAfter=now*3;
                    r.pendingPlacement=false;
                }
                r.generation=state.generation();r.refresh();CorpseHistoryController.completed(r.display);var h=CorpseHistoryController.get(r.display.getUUID());if(h!=null){var v=h.view;CorpsePhysicsCoordinator.publish(new CorpsePhysicsCoordinator.LiveView(v.display(),v.dimension(),v.origin(),r.display.getItemStack().copy(),v.slim(),v.session(),r.victim,CorpsePoseRecord.data(r.display.getItemStack()).getLongOr("corpse_pose_revision",0)));}last="休眠 generation="+r.generation+" tick="+state.tick();
            }else if(r.moving()&&!CorpseHistoryController.paused(r.display.getUUID())){
                var history=CorpseHistoryController.get(r.display.getUUID());if(history!=null){var v=history.view;CorpsePhysicsCoordinator.publish(new CorpsePhysicsCoordinator.LiveView(v.display(),v.dimension(),v.origin(),v.skin(),v.slim(),v.session(),r.victim,0));}
            }
        }catch(RuntimeException e){fail(r,e.getMessage());}
    }
}
