package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static net.minecraft.commands.Commands.*;

/** Opt-in experiment. Normal corpse inspection and existing stage rules are not modified. */
public final class ClueCardService {
    private static final Map<UUID,ClueCaptureTarget> PENDING=new HashMap<>();
    private static final Map<UUID,CompoundTag> PREVIEWS=new HashMap<>();
    private static final Map<UUID,Long> LAST_PROPOSE=new HashMap<>();
    private static final Map<UUID,Long> LAST_REQUEST=new HashMap<>(),LAST_CAPTURE=new HashMap<>();
    private static final Map<UUID,Integer> REQUEST_COUNTS=new HashMap<>();
    private record ItemPreview(int slot,CompoundTag original,long expires){}
    private static final Map<UUID,ItemPreview> ITEM_PREVIEWS=new HashMap<>();
    private ClueCardService(){}
    public static void initialize(){
        ClueCardItems.initialize();ClueCardConfig.load();ClueCardPackets.register();ClueCaseAdmin.initialize();
        ServerPlayNetworking.registerGlobalReceiver(ClueCardPackets.Request.ID,(packet,context)->context.server().execute(()->handle(context.player(),packet)));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server->{if(server.getTickCount()%200==0){
            ITEM_PREVIEWS.entrySet().removeIf(e->server.getTickCount()>e.getValue().expires());
            var expired=PENDING.entrySet().stream().filter(e->server.getTickCount()>e.getValue().expires()).map(Map.Entry::getKey).toList();
            for(var id:expired){PENDING.remove(id);PREVIEWS.remove(id);}
        }});
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->send(handler.player,"","",false,false));
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{UUID id=handler.getPlayer().getUUID();ITEM_PREVIEWS.remove(id);PENDING.remove(id);PREVIEWS.remove(id);LAST_PROPOSE.remove(id);LAST_REQUEST.remove(id);LAST_CAPTURE.remove(id);REQUEST_COUNTS.remove(id);});
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{ITEM_PREVIEWS.clear();PENDING.clear();PREVIEWS.clear();LAST_PROPOSE.clear();LAST_REQUEST.clear();LAST_CAPTURE.clear();REQUEST_COUNTS.clear();});
        CommandRegistrationCallback.EVENT.register((dispatcher,access,environment)->dispatcher.register(literal("mvclue")
            .then(literal("read").then(argument("card",StringArgumentType.word()).executes(ctx->{
                var p=ctx.getSource().getPlayerOrException();try{openSharedCard(p,StringArgumentType.getString(ctx,"card"));return 1;}
                catch(IllegalArgumentException error){ctx.getSource().sendFailure(Component.literal(error.getMessage()));return 0;}
            })))
            .then(literal("receive").then(argument("share",StringArgumentType.word()).executes(ctx->{
                var p=ctx.getSource().getPlayerOrException();try{
                    if(!hasBag(p))throw new IllegalArgumentException("请先携带线索袋");
                    String id=store(p).openShare(p.getUUID(),StringArgumentType.getString(ctx,"share"));
                    if(id.isEmpty())throw new IllegalArgumentException("这条分享不可用或并非分享给你");
                    openSharedCard(p,id);return 1;
                }catch(IllegalArgumentException error){ctx.getSource().sendFailure(Component.literal(error.getMessage()));return 0;}
            })))
            .then(literal("open").executes(ctx->{send(ctx.getSource().getPlayerOrException(),"","",true,false);return 1;}))
            .then(literal("board").executes(ctx->{send(ctx.getSource().getPlayerOrException(),"","",true,false,"board",true);return 1;}))
            .then(literal("craft").executes(ctx->{send(ctx.getSource().getPlayerOrException(),"","",true,false,"craft",true);return 1;}))
            .then(literal("import_wounds").executes(ctx->{var p=ctx.getSource().getPlayerOrException();try{send(p,"",importWounds(p),true,false);return 1;}catch(IllegalArgumentException error){ctx.getSource().sendFailure(Component.literal(error.getMessage()));return 0;}}))
            .then(literal("share").then(argument("card",StringArgumentType.word()).suggests((ctx,builder)->{
                var owner=ctx.getSource().getPlayer();return owner==null?builder.buildFuture():net.minecraft.commands.SharedSuggestionProvider.suggest(store(owner).summaries(owner.getUUID()).stream().map(ClueCardStore.Summary::id),builder);
            }).then(argument("target",EntityArgument.player()).executes(ctx->{var p=ctx.getSource().getPlayerOrException();boolean shared=com.kuilunfuzhe.monvhua.features.forensics.ForensicShowcaseCompat.shareClueCard(p,StringArgumentType.getString(ctx,"card"),EntityArgument.getPlayer(ctx,"target"));send(p,"","",false,false);return shared?1:0;}))))
            .then(ClueCaseAdmin.commands("case"))
            .then(ClueCaseAdmin.commands("experiment"))));
    }
    static void invalidateCaptures(){ITEM_PREVIEWS.clear();PENDING.clear();PREVIEWS.clear();LAST_PROPOSE.clear();}

    private static ClueCardStore store(ServerPlayer p){return ClueCardStore.get(p.getServer());}
    private static Vec3 target(ServerPlayer p){var eye=p.getEyePosition();var hit=((net.minecraft.server.level.ServerLevel)p.level()).clip(new ClipContext(eye,eye.add(p.getViewVector(1).scale(4)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        Vec3 end=hit.getType()==HitResult.Type.BLOCK?hit.getLocation():eye.add(p.getViewVector(1).scale(4));
        Vec3 nearest=null;double distance=eye.distanceToSqr(end);
        for(var display:p.level().getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class,new AABB(eye,end).inflate(2),d->com.kuilunfuzhe.monvhua.features.forensics.Forensics.hasBinding(d.getItemStack()))){
            var body=com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseGeometry.pick(display,eye,end);
            if(body!=null&&body.position().distanceToSqr(eye)<distance){nearest=body.position();distance=eye.distanceToSqr(nearest);}}
        if(nearest!=null)return nearest;
        if(hit.getType()!=HitResult.Type.BLOCK||!p.level().hasChunkAt(hit.getBlockPos()))throw new IllegalArgumentException("请对准四格以内的可见方块或身体表面");return hit.getLocation();}
    private static int blankSlot(ServerPlayer p){String session=store(p).accessToken();for(int i=0;i<p.getInventory().getContainerSize();i++){var s=p.getInventory().getItem(i);if(s.is(ClueCardItems.BLANK)&&session.equals(ClueCardItems.data(s,"clue_session")))return i;}throw new IllegalArgumentException("缺少本次案件的空白卡");}
    private static void requireRecording(ServerPlayer p){
        var ledger=store(p);if(ledger.session().isEmpty())throw new IllegalArgumentException("尚未选择案件，请管理员开启案件");
        if(!ledger.participant(p.getUUID()))throw new IllegalArgumentException("当前账号未加入此案件，请管理员添加参与者或接续原参与者身份");
        if(!ledger.recording(p.getUUID()))throw new IllegalArgumentException("当前案件已关闭记录，请管理员重新开启");
        if(!p.isAlive()||p.isSpectator())throw new IllegalArgumentException("当前状态无法记录");
    }
    public static void propose(ServerPlayer p){requireRecording(p);
        long now=p.getServer().getTickCount();if(now-LAST_PROPOSE.getOrDefault(p.getUUID(),-100L)<20)throw new IllegalArgumentException("采集过于频繁，请稍后重试");
        blankSlot(p);LAST_PROPOSE.put(p.getUUID(),now);
        Vec3 point=target(p);var preview=ClueCardSnapshot.capture(p,point,p.getEyePosition());PREVIEWS.put(p.getUUID(),preview);PENDING.put(p.getUUID(),new ClueCaptureTarget(point,p.getEyePosition(),p.getServer().getTickCount()+1200,p.level().dimension().location().toString()));send(p,"","记录点已选定。松开潜行不会改变记录点；确认后才扣卡。",true,true);}
    private static String capture(ServerPlayer p){
        ClueCaptureTarget pending=PENDING.get(p.getUUID());long now=p.getServer().getTickCount();
        if(pending==null)throw new IllegalArgumentException("尚未选择记录点，请手持空白卡重新选点");
        if(!p.isAlive()||p.isSpectator())throw new IllegalArgumentException("当前状态无法记录");
        pending.validate(p.getEyePosition(),p.level().dimension().location().toString(),now);
        if(now-LAST_CAPTURE.getOrDefault(p.getUUID(),-100L)<40)throw new IllegalArgumentException("记录操作过快，请稍后重试");
        int slot=blankSlot(p);
        var snapshot=PREVIEWS.get(p.getUUID());if(snapshot==null)throw new IllegalArgumentException("预览已失效，请重新选点");var audit=new CompoundTag();audit.putDouble("x",pending.point().x);audit.putDouble("y",pending.point().y);audit.putDouble("z",pending.point().z);audit.putString("dimension",pending.dimension());audit.putLong("tick",now);audit.putInt("spatial_schema",2);audit.putDouble("camera_x",pending.eye().x);audit.putDouble("camera_y",pending.eye().y);audit.putDouble("camera_z",pending.eye().z);audit.putLong("observed_tick",snapshot.getCompoundOrEmpty("scene").getLongOr("revision",now));audit.putBoolean("complete_volume",false);
        var fields=new ClueCardStore.Fields("现场记录",ClueCardConfig.time(p),ClueCardConfig.place(p,pending.point()),"","");
        com.kuilunfuzhe.monvhua.features.forensics.EvidenceClock.stamp(audit,p);
        String id=store(p).create(p.getUUID(),fields,snapshot,audit);p.getInventory().getItem(slot).shrink(1);p.getInventory().setChanged();LAST_CAPTURE.put(p.getUUID(),now);PENDING.remove(p.getUUID());PREVIEWS.remove(p.getUUID());return id;
    }
    private static ItemStack investigationItem(ServerPlayer p,int slot){
        if(slot<0||slot>40)throw new IllegalArgumentException("无效的物品栏位置");
        var stack=p.getInventory().getItem(slot);
        if(stack.isEmpty()||stack.is(ClueCardItems.BLANK)||stack.is(ClueCardItems.CARD)||stack.is(ClueCardItems.BAG)||stack.is(ClueCardItems.MANAGER))throw new IllegalArgumentException("请选择需要调查的物品");
        return stack;
    }
    private static void previewItem(ServerPlayer p,String slotText){
        requireRecording(p);
        int slot;try{slot=Integer.parseInt(slotText);}catch(NumberFormatException e){throw new IllegalArgumentException("无效的物品栏位置");}
        blankSlot(p);var original=ClueItemSnapshot.encode(investigationItem(p,slot),p.registryAccess());
        if(original.toString().length()>65536)throw new IllegalArgumentException("该物品内容超出记录容量，无法制作线索卡");
        ITEM_PREVIEWS.put(p.getUUID(),new ItemPreview(slot,original,p.getServer().getTickCount()+1200));
    }
    private static String captureItem(ServerPlayer p){
        var preview=ITEM_PREVIEWS.get(p.getUUID());long now=p.getServer().getTickCount();
        if(preview==null||now>preview.expires())throw new IllegalArgumentException("物品预览已过期，请重新选择");
        requireRecording(p);
        if(!preview.original().equals(ClueItemSnapshot.encode(investigationItem(p,preview.slot()),p.registryAccess())))throw new IllegalArgumentException("物品已变化，请重新选择后记录");
        if(now-LAST_CAPTURE.getOrDefault(p.getUUID(),-100L)<40)throw new IllegalArgumentException("记录操作过快，请稍后重试");
        int blank=blankSlot(p);var stack=investigationItem(p,preview.slot());
        var audit=new CompoundTag();audit.put("original_item",preview.original().copy());audit.putLong("tick",now);audit.putString("dimension",p.level().dimension().location().toString());
        var fields=new ClueCardStore.Fields(stack.getHoverName().getString(),ClueCardConfig.time(p),ClueCardConfig.place(p,p.position()),"","");
        com.kuilunfuzhe.monvhua.features.forensics.EvidenceClock.stamp(audit,p);
        String id=store(p).create(p.getUUID(),fields,ClueItemSnapshot.snapshot(preview.original()),audit);
        p.getInventory().getItem(blank).shrink(1);p.getInventory().setChanged();ITEM_PREVIEWS.remove(p.getUUID());LAST_CAPTURE.put(p.getUUID(),now);return id;
    }
    private static void handle(ServerPlayer p,ClueCardPackets.Request request){
        if(request==null||request.op()==null||request.id()==null||request.other()==null)return;
        long now=p.getServer().getTickCount();if(now!=LAST_REQUEST.getOrDefault(p.getUUID(),-100L)){LAST_REQUEST.put(p.getUUID(),now);REQUEST_COUNTS.put(p.getUUID(),0);}
        int count=REQUEST_COUNTS.merge(p.getUUID(),1,Integer::sum);if(count>8){if(count==9)send(p,"","操作失败：请求过于频繁，请稍后重试",false,false,request.op(),false);return;}
        String selected=request.id(),notice="";try{
            if(!store(p).participant(p.getUUID()))throw new IllegalArgumentException("当前账号未加入此案件，请管理员添加参与者或接续原参与者身份");
            switch(request.op()){
                case "list" -> {if(store(p).recording(p.getUUID()))notice=importWounds(p);}
                case "item_preview" -> {previewItem(p,request.id());selected="__item";notice="物品已选定，确认记录后保留原物品";}
                case "capture_item" -> {selected=captureItem(p);notice="物品记录已保存，原物品保留";}
                case "cancel_item" -> {ITEM_PREVIEWS.remove(p.getUUID());selected="";}
                case "capture" -> {selected=capture(p);notice="记录已保存到卡袋";}
                case "cancel" -> {PENDING.remove(p.getUUID());PREVIEWS.remove(p.getUUID());}
                case "import_wounds" -> {notice=importWounds(p);selected="";}
                case "view" -> {boolean fresh=store(p).collect(p.getUUID(),selected);if(fresh)notice="已收录出示的记录";}
                case "save" -> {if(request.fields()==null)throw new IllegalArgumentException("缺少卡片内容");store(p).edit(p.getUUID(),selected,request.revision(),request.fields());notice="记录已保存";}
                case "copy" -> {int cost=store(p).copyCost(p.getUUID(),selected),slot=cost>0?blankSlot(p):-1;selected=store(p).duplicate(p.getUUID(),selected);if(cost>0){p.getInventory().getItem(slot).shrink(cost);p.getInventory().setChanged();}notice=cost==0?"伤情副本已生成，不另行消耗空白卡":"副本已生成，原卡保留";}
                case "publish" -> {store(p).publish(p.getUUID(),selected);notice="记录已出示，内容已定稿";broadcast(p);announce(p,selected);}
                case "compare" -> {store(p).compare(p.getUUID(),selected,request.other());notice="比较已公开，相关记录已定稿";broadcast(p);announce(p,selected);announce(p,request.other());}
                case "withdraw" -> {withdraw(p,selected);notice="记录卡已取出；手持记录卡潜行右键可放回卡袋";}
                default -> throw new IllegalArgumentException("无法执行此项线索卡操作");
            }
            send(p,selected,notice,false,false,request.op(),true);
        }catch(IllegalArgumentException e){send(p,"","操作失败："+e.getMessage(),false,false,request.op(),false);}
    }
    private static void broadcast(ServerPlayer source){for(var p:source.getServer().getPlayerList().getPlayers())if(p!=source&&store(p).participant(p.getUUID()))send(p,"","已有新的公开记录或线索比较",false,false);}
    public static boolean hasBag(ServerPlayer p){for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(ClueCardItems.BAG))return true;return false;}
    public static void openSharedCard(ServerPlayer p,String id){if(!hasBag(p))throw new IllegalArgumentException("请先携带线索袋");openCard(p,id);}
    public static void announceShare(ServerPlayer source,ServerPlayer target,String card,String token){
        if(!hasBag(target))return;
        var summary=store(source).summaries(source.getUUID()).stream().filter(c->c.id().equals(card)).findFirst().orElse(null);if(summary==null)return;
        target.displayClientMessage(Component.literal(source.getName().getString()+"分享了线索 ").append(Component.literal("⌈"+summary.fields().title()+"⌋").withStyle(s->s.withColor(net.minecraft.ChatFormatting.GOLD).withUnderlined(true)
            .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/mvclue receive "+token)))),false);
    }
    public static void announce(ServerPlayer source,String id){
        var summary=store(source).summaries(source.getUUID()).stream().filter(c->c.id().equals(id)).findFirst().orElse(null);if(summary==null)return;
        for(var p:source.getServer().getPlayerList().getPlayers())if(hasBag(p)&&store(p).readable(p.getUUID(),id))
            p.displayClientMessage(Component.literal(source.getName().getString()+"分享了线索 ").append(Component.literal("⌈"+summary.fields().title()+"⌋").withStyle(s->s.withColor(net.minecraft.ChatFormatting.GOLD).withUnderlined(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/mvclue read "+id)))),false);
    }
    public static void onShowcaseViewed(ServerPlayer viewer,String shareId){
        viewer.getServer().execute(()->{String id=store(viewer).openShare(viewer.getUUID(),shareId);if(id.isEmpty())return;boolean fresh=store(viewer).collect(viewer.getUUID(),id);
            var summary=store(viewer).summaries(viewer.getUUID()).stream().filter(c->c.id().equals(id)).findFirst().orElseThrow();
            send(viewer,id,fresh?"已收录"+summary.presenter()+"出示的记录":"该记录已收录",false,false);
            if(hasBag(viewer))viewer.displayClientMessage(Component.literal("查看线索 ⌈"+summary.fields().title()+"⌋").withStyle(s->s.withColor(net.minecraft.ChatFormatting.GOLD).withUnderlined(true).withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/mvclue read "+id))),false);
        });
    }
    public static void send(ServerPlayer p,String selected,String notice,boolean open,boolean confirm){
        send(p,selected,notice,open,confirm,"",true);
    }
    private static void send(ServerPlayer p,String selected,String notice,boolean open,boolean confirm,String responseOp,boolean success){
        if(!ServerPlayNetworking.canSend(p,ClueCardPackets.State.ID))return;
        var s=store(p);if(open&&!confirm&&s.recording(p.getUUID())){String imported=importWounds(p);if(!imported.isEmpty())notice=notice.isEmpty()?imported:notice+"；"+imported;}if(open&&notice.isEmpty()&&!s.session().isEmpty()&&!s.participant(p.getUUID()))notice="当前账号未加入此案件，请管理员添加参与者或接续原参与者身份";var latest=s.latest(p.getUUID());ClueCardPackets.Detail detail=null;
        if(selected.equals("__item")&&ITEM_PREVIEWS.containsKey(p.getUUID()))detail=projectDetail("__item",ClueItemSnapshot.snapshot(ITEM_PREVIEWS.get(p.getUUID()).original()));
        if(confirm&&PREVIEWS.containsKey(p.getUUID()))detail=projectDetail("__capture",PREVIEWS.get(p.getUUID()));
        if(!selected.isEmpty()&&s.readable(p.getUUID(),selected))detail=projectDetail(selected,s.snapshot(p.getUUID(),selected));
        ServerPlayNetworking.send(p,new ClueCardPackets.State(s.participant(p.getUUID())?s.accessToken():"",s.recording(p.getUUID()),s.summaries(p.getUUID()).stream().map(c->c.withPreciseTime(com.kuilunfuzhe.monvhua.features.forensics.EvidenceClock.master(p)?s.preciseTime(p.getUUID(),c.id()):"" )).toList(),latest[0],latest[1],selected,detail,notice,open,confirm,responseOp,success,s.history(p.getUUID())));
    }
    private static ClueCardPackets.Detail projectDetail(String id,CompoundTag n){
        return new ClueCardPackets.Detail(id,n.getIntOr("width",0),n.getIntOr("height",0),n.getIntArray("pixels").orElse(new int[0]),json(n,"body"),sceneJson(n),json(n,"item"));
    }
    private static String sceneJson(CompoundTag n){
        if(!n.contains("scene"))return "";
        var projection=n.getCompoundOrEmpty("scene").copy();projection.remove("revision");
        return CompoundTag.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,projection).getOrThrow().toString();
    }
    private static String json(CompoundTag n,String key){return n.contains(key)?CompoundTag.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,n.getCompoundOrEmpty(key)).getOrThrow().toString():"";}
    public static void openCard(ServerPlayer p,String id){if(!store(p).readable(p.getUUID(),id))throw new IllegalArgumentException("无权读取该卡片");store(p).collect(p.getUUID(),id);send(p,id,"",true,false);}
    private static void withdraw(ServerPlayer p,String id){if(p.getInventory().getFreeSlot()<0)throw new IllegalArgumentException("背包已满");if(!store(p).inBag(p.getUUID(),id))throw new IllegalArgumentException("该记录卡已取出");
        if(!p.getInventory().add(ClueCardItems.card(id)))throw new IllegalArgumentException("背包已满");store(p).setInBag(p.getUUID(),id,false);p.getInventory().setChanged();}
    private static String importWounds(ServerPlayer p){
        var ledger=store(p);if(!ledger.recording(p.getUUID()))throw new IllegalArgumentException("当前未开放伤情记录收录");
        var forensic=com.kuilunfuzhe.monvhua.features.forensics.ForensicStore.get(p.getServer());var observations=forensic.observations(p.getUUID());int before=ledger.ownedCount(p.getUUID()),spent=0;String blocked="";
        corpses:for(String corpse:forensic.collectedCaseIds(p.getUUID()).stream().sorted().toList())for(String part:com.kuilunfuzhe.monvhua.features.forensics.Forensics.PARTS)for(var hit:forensic.collected(p.getUUID(),corpse,part)){
            if(!ledger.canImportCorpse(p.getUUID(),corpse))continue corpses;
            String evidence=hit.getStringOr("id","");if(evidence.isEmpty())continue;
            var wound=com.kuilunfuzhe.monvhua.features.forensics.EvidenceSnapshots.publicWound(hit);wound.remove("death_trigger");
            var body=new CompoundTag();var observation=observations.getCompoundOrEmpty(corpse).copy();observation.remove("environment");
            var visual=observation.getCompoundOrEmpty("visual");visual.remove("model_paint_faces");visual.remove("local_skin");observation.put("visual",visual);
            body.put("observation",observation);var wounds=new net.minecraft.nbt.ListTag();wounds.add(wound);body.put("wounds",wounds);var snapshot=new CompoundTag();snapshot.put("body",body);
            String name=observation.getStringOr("name","遗体");String partName=switch(part){case "head"->"头部";case "torso"->"躯干";case "left_arm"->"左臂";case "right_arm"->"右臂";case "left_leg"->"左腿";case "right_leg"->"右腿";default->"未知部位";};
            var fields=new ClueCardStore.Fields(name+" · "+partName,"","","已探查的伤口："+wound.getStringOr("kinds","")+"；程度："+wound.getStringOr("severity",""),"");
            int slot=-1;if(!ledger.corpseRecorded(p.getUUID(),corpse))try{slot=blankSlot(p);}catch(IllegalArgumentException e){blocked="空白卡不足，部分遗体伤情尚未收录";continue corpses;}
            try{var result=ledger.importWound(p.getUUID(),corpse+"/"+evidence,corpse,name,fields,snapshot,slot>=0?1:0);ledger.recordedTimes(p.getUUID(),result.id(),hit.getStringOr("event_time",""),forensic.corpse(corpse).getStringOr("death_time",""));if(result.blankCost()>0){p.getInventory().getItem(slot).shrink(result.blankCost());p.getInventory().setChanged();spent+=result.blankCost();}}catch(IllegalArgumentException e){blocked=e.getMessage();continue corpses;}
        }
        int added=ledger.ownedCount(p.getUUID())-before;return (added>0?"已收录 "+added+" 条伤情记录，消耗 "+spent+" 张空白卡":"")+(blocked.isEmpty()?"":(added>0?"；":"")+blocked);
    }
    public static void onWoundsObserved(ServerPlayer p,String corpse){if(!store(p).recording(p.getUUID()))return;store(p).observeCorpse(p.getUUID(),corpse);String notice=importWounds(p);if(!notice.isEmpty())send(p,"",notice,false,false);}
    public static void deposit(ServerPlayer p,String id){var stack=p.getMainHandItem();if(!stack.is(ClueCardItems.CARD)||!id.equals(ClueCardItems.data(stack,"clue_id")))throw new IllegalArgumentException("请手持对应记录卡");
        store(p).setInBag(p.getUUID(),id,true);stack.shrink(1);p.getInventory().setChanged();p.displayClientMessage(Component.literal("卡片已放回卡袋"),true);}
}
