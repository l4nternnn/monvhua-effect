package com.kuilunfuzhe.monvhua.features.forensics.physics;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.concurrent.*;
import static net.minecraft.commands.Commands.*;

/** Server control authority. No history is written to public corpse data. */
public final class CorpseHistoryController {
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath("monvhua","corpse_physics_controller");
    public static final Item History_Cortol_ITEM =Registry.register(BuiltInRegistries.ITEM,ID,new Item(new Item.Properties()
            .setId(ResourceKey.create(Registries.ITEM,ID)).stacksTo(1)));
    private static final int MAX_OBJECTS=16;
    private static final long BUDGET=32L*1024*1024, BYTES_PER_FRAME=4096;
    private static final Map<UUID,Entry> entries=new ConcurrentHashMap<>();
    private static final Map<UUID,UUID> selected=new ConcurrentHashMap<>();
    private static int defaultSeconds=5;
    private static long sequence;

    public static final class Entry {
        public final UUID id;
        public volatile CorpsePhysicsCoordinator.LiveView view;
        public volatile CorpsePhysicsBridge.Session session;
        final CorpseRollingHistory rolling;
        private final ItemDisplay display;
        private final long order=sequence++;
        private ItemStack expected;
        private Vec3 position;
        private float yaw,pitch;
        private org.joml.Matrix4f root;
        public volatile boolean manual,timeline,active,valid=true;
        public volatile long selectedFrame=-1;public volatile int seconds;
        private UUID viewer;
        Entry(ItemDisplay display,CorpsePhysicsCoordinator.LiveView view,int seconds){
            this.id=display.getUUID();this.display=display;this.view=view;
            this.session=view==null?null:view.session();
            rolling=session!=null&&session.continuous()?new CorpseRollingHistory():null;
            this.seconds=seconds;active=view!=null;refresh();
        }
        private void refresh(){expected=display.getItemStack().copy();position=display.position();yaw=display.getYRot();pitch=display.getXRot();
            root=new org.joml.Matrix4f(com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix());}
        public boolean current(){return valid&&matches();}
        public boolean frozen(){return manual||timeline;}
        public boolean confirmed(){return !active||session!=null&&session.paused();}
        public long first(){var ticks=steps();return ticks.isEmpty()?-1:ticks.getFirst();}
        public long last(){var ticks=steps();return ticks.isEmpty()?-1:ticks.getLast();}
        public List<Long> steps(){return rolling!=null?rolling.snapshot().stream().map(CorpseRollingHistory.Frame::tick).toList():session==null?List.of():session.historyTicks();}
        public long nearest(double requested){
            var ids=steps();if(ids.isEmpty())return -1;
            long best=ids.getFirst();for(long id:ids)if(Math.abs(id-requested)<Math.abs(best-requested))best=id;
            return best;
        }
        public long adjacent(long step,int direction){
            var ids=steps();if(ids.isEmpty())return -1;
            if(direction<0){for(int i=ids.size()-1;i>=0;i--)if(ids.get(i)<step)return ids.get(i);return ids.getFirst();}
            for(long id:ids)if(id>step)return id;return ids.getLast();
        }
        Vec3 targetPoint(){return CorpsePoseGeometry.bloodOrigin(display);}
        public PhysicsPoseDocument pose(){
            if(session==null||!confirmed())return null;
            long first=first(),last=last();if(first<0)return null;
            long step=selectedFrame<0?last:nearest(selectedFrame);
            return rolling==null?session.poseAt(step):rolling.poseAt(step,view.origin());
        }
        private boolean sameItem(){
            var current=display.getItemStack();if(ItemStack.matches(expected,current))return true;
            // Inventory persistence is not a pose/skin/paint edit and must not destroy a live timeline.
            var a=expected.copy();var b=current.copy();
            for(var stack:List.of(a,b)){var data=CorpsePoseRecord.data(stack);data.remove("body_part_inv_items");stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(data));}
            if(!ItemStack.matches(a,b))return false;expected=current.copy();return true;
        }
        private boolean matches(){return !display.isRemoved()&&display.level().getEntity(display.getId())==display
                &&position.equals(display.position())&&yaw==display.getYRot()&&pitch==display.getXRot()
                &&root.equals(com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix(),1e-6f)
                &&sameItem()&&(!CorpseCarryService.isCarried(display)||CorpseTransportController.owns(display.getUUID(),session));}
    }
    static boolean separationCapacity(int extra){return entries.size()+extra<=MAX_OBJECTS&&used()+extra*reservation(CorpseRollingHistory.SECONDS)<=BUDGET;}
    public static void initialize(){ /* forces item registration */ }
    public static List<Entry> entries(){return List.copyOf(entries.values());}
    public static Entry get(UUID id){return entries.get(id);}
    public static boolean locked(UUID id){var e=entries.get(id);return e!=null&&e.valid&&e.frozen();}
    private static long reservation(int seconds){return (seconds*12L+1)*BYTES_PER_FRAME+64*1024;}
    private static long used(){return entries.values().stream().mapToLong(e->reservation(e.seconds)).sum();}
    private static boolean reserve(long extra,boolean newEntry,UUID except){
        while(used()+extra>BUDGET||newEntry&&entries.size()>=MAX_OBJECTS){
            var handoffs=CorpsePhysicsCoordinator.liveViews().stream().map(CorpsePhysicsCoordinator.LiveView::display).collect(java.util.stream.Collectors.toSet());
            var oldest=entries.values().stream().filter(e->!e.active&&!e.frozen()&&!e.id.equals(except)&&!handoffs.contains(e.id)).min(Comparator.comparingLong(e->e.order)).orElse(null);
            if(oldest==null)return false;remove(oldest.id);
        }
        return true;
    }
    public static boolean register(ItemDisplay display,CorpsePhysicsCoordinator.LiveView view){
        if(!view.session().supportsHistory()||view.session().historyHz()!=12)return true; // old provider still supports ordinary deaths
        remove(display.getUUID()); // a new solve invalidates the previous timeline and its selection
        int seconds=view.session().continuous()?CorpseRollingHistory.SECONDS:defaultSeconds;
        if(!reserve(reservation(seconds),true,display.getUUID()))return false;
        view.session().historySeconds(view.session().continuous()?1:seconds);
        entries.put(display.getUUID(),new Entry(display,view,seconds));return true;
    }
    static void replaceSession(ItemDisplay display, CorpsePhysicsCoordinator.LiveView view) {
        var entry=entries.get(display.getUUID());
        if(entry==null||entry.rolling==null)throw new IllegalStateException("缺少持续历史");
        entry.session=view.session();
        entry.view=view;
        entry.refresh();
    }
    public static void completed(ItemDisplay display){var e=entries.get(display.getUUID());if(e!=null){e.refresh();e.active=e.session!=null&&e.session.continuous();}}
    public static void remove(UUID id){var e=entries.remove(id);if(e!=null)e.valid=false;selected.values().removeIf(id::equals);}
    public static void reset(){entries.values().forEach(e->e.valid=false);entries.clear();selected.clear();defaultSeconds=5;sequence=0;}
    public static void tick(){
        for(var e:entries.values()){
            if(!e.matches()){remove(e.id);continue;}
            var viewer=e.viewer==null?null:e.display.level().getServer().getPlayerList().getPlayer(e.viewer);
            if(e.rolling!=null&&e.selectedFrame>=0&&e.first()>e.selectedFrame){
                e.selectedFrame=e.first();
                if(viewer!=null)viewer.displayClientMessage(Component.literal("所选帧已过期，已移至最早记录"),true);
            }
            if(e.timeline&&(viewer==null||viewer.level()!=e.display.level()||!viewer.isAlive()||!viewer.hasPermissions(2)||!viewer.getMainHandItem().is(History_Cortol_ITEM)&&!viewer.getMainHandItem().is(CorpseGrabController.ITEM)||!CorpseHistoryPicking.reachable(viewer,e))){
                e.timeline=false;e.viewer=null;updatePause(e);
            }
        }
    }
    private static void updatePause(Entry e){
        if(!e.frozen())e.selectedFrame=-1;
        if(e.active){
            if(!e.frozen()&&!CorpsePhysicsCoordinator.validateResume(e.id))return;
            e.session.setPaused(e.frozen());
        }
    }
    public static boolean paused(UUID id){var e=entries.get(id);return e!=null&&e.frozen();}

    /** Called only on the authority server, after the client has selected a visible model. */
    public static Entry operate(ServerPlayer player,UUID target,boolean open){
        if(!player.isAlive()||player.isSpectator()||!player.hasPermissions(2)||(!player.getMainHandItem().is(History_Cortol_ITEM)&&!player.getMainHandItem().is(CorpseGrabController.ITEM)))throw new IllegalArgumentException("仅管理员持控制器可操作尸体");
        if(!CorpsePhysicsCoordinator.localControl(player.getServer()))throw new IllegalArgumentException("未连接本地物理核心");
        boolean previouslySelected=target==null;
        if(target==null)target=selected.get(player.getUUID());
        if(target==null)throw new IllegalArgumentException("请先瞄准尸体");
        var entity=player.level().getEntity(target);
        if(entity!=null&&!(entity instanceof ItemDisplay)){
            var mapped=BodyPartManager.INTERACTION_TO_DISPLAY.get(target);entity=mapped==null?null:player.level().getEntity(mapped);
        }
        if(!(entity instanceof ItemDisplay display)||!Forensics.valid(player.level(),display.getItemStack(),display.getUUID().toString()))throw new IllegalArgumentException("尸体已失效");
        if(com.kuilunfuzhe.monvhua.features.binding.PlayerBindingFeature.isCorpseBound(display.getUUID()))throw new IllegalArgumentException("请先解开尸体拴绳");
        if(CorpseSeparationService.busy(display.getUUID()))throw new IllegalArgumentException("正在分离肢体");
        if(CorpseResidentManager.relocating(display.getUUID())||CorpseResidentManager.recovering(display.getUUID()))throw new IllegalArgumentException("正在更新遗体物理位置");
        var e=entries.get(display.getUUID());
        if(e==null){
            if(CorpsePhysicsCoordinator.pending(display))throw new IllegalArgumentException("当前核心不支持历史工具");
            if(!reserve(reservation(1),true,display.getUUID()))throw new IllegalArgumentException("历史预算已满");
            e=new Entry(display,null,1);entries.put(e.id,e);
        }
        if(!e.matches())throw new IllegalArgumentException("尸体已改变，请重新选择");
        if(e.timeline&&!Objects.equals(e.viewer,player.getUUID()))throw new IllegalArgumentException("其他管理员正在查看该尸体时间轴");
        // Validate an unobstructed ray to an actual body volume on the authority thread.
        boolean visible=previouslySelected&&open?CorpseHistoryPicking.reachable(player,e):CorpseHistoryPicking.hit(player,e)>=0;
        if(!visible)throw new IllegalArgumentException("目标超出距离、被遮挡或未瞄准尸体");
        selected.put(player.getUUID(),e.id);
        CorpseTransportController.releaseTarget(e.id);
        if(open){for(var previous:entries.values())if(!previous.id.equals(e.id)&&Objects.equals(previous.viewer,player.getUUID()))closeTimeline(previous.id,player.getUUID());CorpseGrabController.releaseTarget(e.id);e.timeline=true;e.viewer=player.getUUID();}
        else e.manual=!e.manual;
        updatePause(e);return e;
    }
    public static void closeTimeline(UUID id,UUID player){var e=entries.get(id);if(e!=null&&Objects.equals(e.viewer,player)){e.timeline=false;e.viewer=null;updatePause(e);}}
    public static Entry timeline(UUID player){return entries.values().stream().filter(e->e.timeline&&Objects.equals(e.viewer,player)).findFirst().orElse(null);}
    public static void disconnect(UUID player){for(var e:entries.values())if(Objects.equals(e.viewer,player))closeTimeline(e.id,player);selected.remove(player);}
    public static void selectTimeline(ServerPlayer player,UUID id,long frame){
        var e=timeline(player.getUUID());
        if(e==null||!e.id.equals(id)||!e.current()||!player.hasPermissions(2)||!player.getMainHandItem().is(History_Cortol_ITEM)
                ||e.display.level()!=player.level()||!CorpseHistoryPicking.reachable(player,e))throw new IllegalArgumentException("时间轴已失效或目标不可达");
        e.selectedFrame=frame<0?-1:e.nearest(frame);
    }
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> commands(){
        var root=literal("history").requires(s->s.hasPermission(2));
        root.then(literal("status").executes(c->{
            var p=c.getSource().getPlayer();var id=p==null?null:selected.get(p.getUUID());var e=id==null?null:entries.get(id);
            String detail=e==null?"": "；所选窗口="+e.seconds+"s，可用帧="+e.first()+".."+e.last()+"，手动冻结="+e.manual+"，界面冻结="+e.timeline;
            c.getSource().sendSuccess(()->Component.literal("历史默认="+defaultSeconds+"s，对象="+entries.size()+"/16，预留="+used()+"/"+BUDGET+" bytes；一次性模式最多 300 帧；持续模式按活动段限额"+detail),false);return 1;
        }));
        var duration=literal("duration");
        for(boolean all:new boolean[]{true,false})duration.then(literal(all?"default":"selected").then(argument("seconds",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,60)).executes(c->{
            int n=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"seconds");
            if(all)defaultSeconds=n;
            else {var e=selection(c.getSource());if(e==null)return 0;
                if(e.session==null){c.getSource().sendFailure(Component.literal("该尸体没有过程记录"));return 0;}
                if(e.rolling!=null){c.getSource().sendFailure(Component.literal("持续遗体固定保留最近 60 秒"));return 0;}
                if(!reserve(Math.max(0,reservation(n)-reservation(e.seconds)),false,e.id)){c.getSource().sendFailure(Component.literal("历史内存预算不足"));return 0;}
                e.session.historySeconds(n);e.seconds=n;
                if(e.selectedFrame>=0)e.selectedFrame=e.nearest(e.selectedFrame);
            }
            c.getSource().sendSuccess(()->Component.literal("记录窗口="+n+"s；已淘汰帧不会恢复，运行上限不变"),false);return 1;
        })));
        root.then(duration);
        root.then(literal("clear").then(literal("selected").executes(c->{var e=selection(c.getSource());if(e==null)return 0;if(e.rolling!=null){c.getSource().sendFailure(Component.literal("持续遗体回退记录由 60 秒窗口自动清除"));return 0;}if(e.session!=null)e.session.clearHistory();e.selectedFrame=-1;return 1;})));
        return root;
    }
    private static Entry selection(CommandSourceStack source){
        var p=source.getPlayer();var id=p==null?null:selected.get(p.getUUID());var e=id==null?null:entries.get(id);
        if(e==null)source.sendFailure(Component.literal("请先用控制器选择尸体"));return e;
    }
}
