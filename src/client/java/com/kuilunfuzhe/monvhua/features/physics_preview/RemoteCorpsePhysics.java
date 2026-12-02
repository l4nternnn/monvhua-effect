package com.kuilunfuzhe.monvhua.features.physics_preview;
import com.kuilunfuzhe.monvhua.features.forensics.physics.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Client-only bounded pose cache; it never starts native physics on remote connections. */
public final class RemoteCorpsePhysics {
    private static final Map<UUID,CorpsePhysicsCoordinator.LiveView> views=new HashMap<>();
    private static CorpseGrabController.Status status;
    public record Timeline(UUID id,boolean confirmed,boolean manual,boolean active,long selected,long[] steps){}
    private static Timeline timeline;
    private static UUID pendingTimeline;
    public static Timeline timeline(){return System.nanoTime()-received>2_000_000_000L?null:timeline;}
    public static void timelineAction(String action,UUID target,long frame){
        if(action.equals("open"))pendingTimeline=target==null?new UUID(0,0):target;
        if(action.equals("close"))pendingTimeline=null;
        if(ClientPlayNetworking.canSend(CorpsePhysicsNetwork.Timeline.ID))ClientPlayNetworking.send(new CorpsePhysicsNetwork.Timeline(action,target==null?"":target.toString(),frame));
    }
    private static long received;
    private static Object world;
    private static final Map<UUID,Long> acknowledged=new HashMap<>();
    public static void tick(Minecraft client){if(world!=client.level){clear();world=client.level;}}

    public static void initialize(){ClientPlayNetworking.registerGlobalReceiver(CorpsePhysicsNetwork.Snapshot.ID,(packet,context)->context.client().execute(()->accept(packet.data())));}
    public static boolean remote(){return Minecraft.getInstance().getSingleplayerServer()==null;}
    /** Empty-hand right click forwards a ray request, never a victim identity or a command. */
    public static boolean rescueDowned(){
        var client=Minecraft.getInstance();
        if(client.player==null||client.screen!=null||!client.player.getMainHandItem().isEmpty())return false;
        var hit=pick(client.player);if(hit==null)return false;
        var view=views().stream().filter(v->v.display().equals(hit.id())).findFirst().orElse(null);
        if(view==null||!KomDyingCompat.proxy(view.skin()))return false;
        action("rescue",false,0,Vec3.ZERO,false);return true;
    }
    public static List<CorpsePhysicsCoordinator.LiveView> views(){
        var values=remote()?(System.nanoTime()-received>2_000_000_000L?List.<CorpsePhysicsCoordinator.LiveView>of():List.copyOf(views.values())):CorpsePhysicsCoordinator.liveViews();
        if(values.isEmpty())return List.of();
        var client=Minecraft.getInstance();if(client.level==null)return List.of();
        var displays=loadedDisplays(client);
        return values.stream().filter(v->{
            var d=displays.get(v.display());if(d!=null){
                var pose=com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.read(com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.data(d.getItemStack()));
                var frames=v.session().frames();return pose.isEmpty()||frames.isEmpty()||pose.get().parts().keySet().equals(frames.getLast().poses().keySet());
            }return false;
        }).toList();
    }
    private static Map<UUID,ItemDisplay> loadedDisplays(Minecraft client){
        var result=new HashMap<UUID,ItemDisplay>();
        if(client.level!=null)for(var entity:client.level.entitiesForRendering())if(entity instanceof ItemDisplay d)result.put(d.getUUID(),d);
        return result;
    }
    public static boolean pinned(UUID id){
        if(!remote()){var e=CorpseHistoryController.get(id);return e!=null&&"none".equals(e.session.dynamicPart());}
        var v=views.get(id);return System.nanoTime()-received<=2_000_000_000L&&v!=null&&((Session)v.session()).pinned;
    }
    public static CorpseGrabController.Status status(UUID id){return remote()?(System.nanoTime()-received>2_000_000_000L?null:status):CorpseGrabController.status(id);}
    public static void clear(){views.clear();acknowledged.clear();status=null;timeline=null;pendingTimeline=null;received=0;world=null;}
    public static void acknowledge(UUID id,long revision){if(remote()){acknowledged.put(id,revision);views.remove(id);}}
    public static void action(String action,boolean partial,double wheel,Vec3 angular,boolean rotating){if(ClientPlayNetworking.canSend(CorpsePhysicsNetwork.Input.ID))ClientPlayNetworking.send(new CorpsePhysicsNetwork.Input(action,partial,wheel,angular.x,angular.y,angular.z,rotating));}
    public static List<CorpsePhysicsCoordinator.LiveView> overlayViews(){
        var result=new ArrayList<>(views());var c=Minecraft.getInstance();
        if(!remote()){
            for(var e:CorpseHistoryController.entries())if(e.valid&&e.view!=null&&result.stream().noneMatch(v->v.display().equals(e.id)))result.add(e.view);
        }
        if(c.level!=null&&c.player!=null){
            for(var entity:c.level.entitiesForRendering())if(entity instanceof ItemDisplay display&&display.distanceToSqr(c.player)<=16*16&&result.stream().noneMatch(v->v.display().equals(display.getUUID()))){
                // Only the neutral canonical carrier can be reconstituted directly from its persisted six-body pose.
                if(display.getYRot()!=0||display.getXRot()!=0||display.getItemTransform()!=net.minecraft.world.item.ItemDisplayContext.NONE
                        ||!com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix().equals(new org.joml.Matrix4f(),1e-6f))continue;
                var record=com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.read(com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.data(display.getItemStack()));if(record.isEmpty())continue;
                var p=record.get();var session=new Session();session.add(0,new PhysicsPoseDocument("SETTLED",0,p.parts(),0,"overlay",p.definition(),p.scale()),System.nanoTime());
                result.add(new CorpsePhysicsCoordinator.LiveView(display.getUUID(),c.level.dimension().location().toString(),display.position(),display.getItemStack(),p.armModel().equals("slim"),session,null,p.revision()));
            }
        }return result;
    }
    public static CorpseGrabController.Hit pick(net.minecraft.world.entity.player.Player player){
        var from=player.getEyePosition();var to=from.add(player.getViewVector(1).scale(Math.min(6,player.entityInteractionRange())));
        var wall=player.level().clip(new net.minecraft.world.level.ClipContext(from,to,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,player));
        if(wall.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)to=wall.getLocation();
        CorpseGrabController.Hit best=null;
        for(var view:overlayViews()){
            if(!view.dimension().equals(player.level().dimension().location().toString()))continue;
            var frames=view.session().frames();if(frames.isEmpty())continue;
            for(var part:frames.getLast().poses().entrySet()){
                var p=part.getValue();var inverse=p.rotation().conjugate();
                var a=from.subtract(view.origin()).subtract(p.x(),p.y(),p.z());var b=to.subtract(view.origin()).subtract(p.x(),p.y(),p.z());
                var aa=inverse.transform(new org.joml.Vector3f((float)a.x,(float)a.y,(float)a.z));var bb=inverse.transform(new org.joml.Vector3f((float)b.x,(float)b.y,(float)b.z));
                var size=StandardBodyPhysicsAdapter.size(part.getKey(),view.slim()).mul(.5f*frames.getLast().scale());
                var box=new net.minecraft.world.phys.AABB(-size.x,-size.y,-size.z,size.x,size.y,size.z);var la=new Vec3(aa.x,aa.y,aa.z);
                var hit=box.contains(la)?Optional.of(la):box.clip(la,new Vec3(bb.x,bb.y,bb.z));if(hit.isEmpty())continue;
                double distance=la.distanceTo(hit.get());if(best==null||distance<best.distance())best=new CorpseGrabController.Hit(view.display(),part.getKey(),hit.get(),from.add(to.subtract(from).normalize().scale(distance)),distance);
            }
        }return best;
    }
    private static void accept(CompoundTag data){
        if(!remote())return;var c=Minecraft.getInstance();if(c.level==null||!c.level.dimension().location().toString().equals(data.getStringOr("dimension","")))return;received=System.nanoTime();
        var keep=new HashSet<UUID>();
        var displays=loadedDisplays(c);
        for(var element:data.getListOrEmpty("views")){if(!(element instanceof CompoundTag n)||keep.size()>=24)continue;
            try{UUID id=UUID.fromString(n.getStringOr("id",""));if(n.getLongOr("revision",0)>0&&acknowledged.getOrDefault(id,-1L)==n.getLongOr("revision",0)){keep.add(id);continue;}ItemDisplay display=displays.get(id);if(display==null)continue;
            var parts=new LinkedHashMap<String,PhysicsPoseDocument.Pose>();for(var item:n.getListOrEmpty("parts"))if(item instanceof CompoundTag p)parts.put(p.getStringOr("id",""),new PhysicsPoseDocument.Pose(p.getFloatOr("x",0),p.getFloatOr("y",0),p.getFloatOr("z",0),p.getFloatOr("qx",0),p.getFloatOr("qy",0),p.getFloatOr("qz",0),p.getFloatOr("qw",1)));
            PhysicsPoseDocument.validateParts(parts.keySet());
            var old=views.get(id);
            var origin=new Vec3(n.getDoubleOr("x",0),n.getDoubleOr("y",0),n.getDoubleOr("z",0));
            long topology=n.getLongOr("topology",0);
            if(topology<0||old!=null&&((Session)old.session()).topology>topology){keep.add(id);continue;}
            boolean frozen=n.getBooleanOr("frozen",false);
            var session=old==null||!origin.equals(old.origin())||old.session().paused()!=frozen
                    ||((Session)old.session()).topology!=topology||old.session().frames().isEmpty()
                    ||!old.session().frames().getLast().poses().keySet().equals(parts.keySet())?new Session():(Session)old.session();
            session.topology=topology;var pose=new PhysicsPoseDocument("SIMULATING",n.getIntOr("step",0),parts,0,"server",n.getStringOr("definition","standard_six_v1"),n.getFloatOr("scale",1));session.frozen=frozen;session.pinned=n.getBooleanOr("pinned",false);session.resting=n.getBooleanOr("resting",false);session.predict=n.getBooleanOr("predict",false);
            session.add(n.getLongOr("tick",0),pose,received);
            String victim=n.getStringOr("victim","");views.put(id,new CorpsePhysicsCoordinator.LiveView(id,data.getStringOr("dimension",""),origin,display.getItemStack().copy(),n.getBooleanOr("slim",false),session,victim.isEmpty()?null:UUID.fromString(victim),n.getLongOr("revision",0)));keep.add(id);
        }catch(IllegalArgumentException ignored){} }views.keySet().retainAll(keep);acknowledged.keySet().retainAll(keep);
        var timelineData=data.getCompoundOrEmpty("timeline");timeline=timelineData.isEmpty()?null:new Timeline(UUID.fromString(timelineData.getStringOr("id","")),timelineData.getBooleanOr("confirmed",false),timelineData.getBooleanOr("manual",false),timelineData.getBooleanOr("active",false),timelineData.getLongOr("selected",-1),timelineData.getLongArray("steps").orElse(new long[0]));
        if(timeline!=null&&pendingTimeline!=null&&c.screen==null){pendingTimeline=null;c.setScreen(new RemoteCorpseTimelineScreen(timeline.id()));}
        status=CorpsePhysicsNetwork.decodeGrabStatus(data.getCompoundOrEmpty("grab"));
    }
    static boolean canPredict(CorpsePhysicsBridge.Session source){
        return source instanceof Session session&&session.predict&&!session.frozen&&!session.pinned&&!session.resting;
    }
    static Vec3 prediction(CorpsePhysicsBridge.Session source,long now){
        if(!canPredict(source))return Vec3.ZERO;
        var session=(Session)source;
        double seconds=Math.clamp((now-session.lastSample)*1e-9,0,.2);
        var offset=session.velocity.scale(seconds);
        return offset.lengthSqr()>.09?offset.normalize().scale(.3):offset;
    }

    private static final class Session implements CorpsePhysicsBridge.Session {
        private boolean frozen,pinned,resting,predict;private long topology,lastSample;
        private Vec3 velocity=Vec3.ZERO;
        public boolean paused(){return frozen;}
        public boolean resting(){return resting;}
        private final List<CorpsePhysicsBridge.TimedPose> frames=new ArrayList<>();
        void add(long tick,PhysicsPoseDocument p,long receivedAt){
            if(!frames.isEmpty()&&frames.getLast().tick()>tick){frames.clear();velocity=Vec3.ZERO;}
            if(!frames.isEmpty()&&frames.getLast().tick()==tick){
                frames.removeLast();
            }else{
                if(!frames.isEmpty()&&predict&&receivedAt-lastSample<=400_000_000L){
                    var old=frames.getLast();
                    var a=old.pose().poses().get(p.rootPart());var b=p.poses().get(p.rootPart());
                    double dt=Math.max((tick-old.tick())/60.0,(receivedAt-lastSample)*1e-9);
                    velocity=new Vec3(b.x()-a.x(),b.y()-a.y(),b.z()-a.z()).scale(1/dt);
                    if(!Double.isFinite(velocity.lengthSqr())||velocity.lengthSqr()>144)velocity=Vec3.ZERO;
                }else velocity=Vec3.ZERO;
                lastSample=receivedAt;
            }
            if(!predict||resting)velocity=Vec3.ZERO;
            frames.add(new CorpsePhysicsBridge.TimedPose(tick,p));
            while(frames.size()>8)frames.removeFirst();
        }
        public List<PhysicsPoseDocument> frames(){return frames.stream().map(CorpsePhysicsBridge.TimedPose::pose).toList();}
        public List<CorpsePhysicsBridge.TimedPose> published(){return List.copyOf(frames);}
        public void advanceTo(int step){}public CompletableFuture<PhysicsPoseDocument> completion(){return new CompletableFuture<>();}public void close(){frames.clear();}
    }
}
