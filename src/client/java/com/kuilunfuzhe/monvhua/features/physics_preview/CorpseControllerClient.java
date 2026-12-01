package com.kuilunfuzhe.monvhua.features.physics_preview;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.forensics.physics.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

public final class CorpseControllerClient {
    private static boolean attackLatched,requestPending;
    public static void tick(Minecraft client){if(!client.options.keyAttack.isDown())attackLatched=false;}
    public static boolean holding(){var c=Minecraft.getInstance();return c.player!=null&&c.player.getMainHandItem().is(CorpseHistoryController.History_Cortol_ITEM);}
    public static boolean attack(){
        if(!holding())return false;
        var target=pick();if(target==null)return false;
        if(!attackLatched){attackLatched=true;request(target,false);}return true;
    }
    public static boolean use(){
        var c=Minecraft.getInstance();if(!holding()||!c.player.isShiftKeyDown())return false;
        request(pick(),true);return true;
    }
    private static UUID pick(){
        var c=Minecraft.getInstance();if(c.level==null||c.player==null)return null;
        double nearest=Double.POSITIVE_INFINITY;UUID target=null;
        for(var e:CorpseHistoryController.entries()){
            if(!e.valid||e.view==null)continue;
            double distance=CorpseHistoryPicking.hit(c.player,e);
            if(distance>=0&&distance<nearest){nearest=distance;target=e.id;}
        }
        if(RemoteCorpsePhysics.remote()){
            var hit=RemoteCorpsePhysics.pick(c.player);if(hit!=null){nearest=hit.distance();target=hit.id();}
        }
        var from=c.player.getEyePosition();var to=from.add(c.player.getViewVector(1).scale(c.player.entityInteractionRange()));
        var block=c.level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,c.player));
        if(block.getType()!=HitResult.Type.MISS)to=block.getLocation();
        for(var entity:c.level.entitiesForRendering())if(entity instanceof ItemDisplay display){
            if(Forensics.binding(display.getItemStack()).getStringOr("id","").isEmpty())continue;
            if(RemoteCorpsePhysics.remote()&&RemoteCorpsePhysics.views().stream().anyMatch(v->v.display().equals(display.getUUID())))continue;
            var existing=CorpseHistoryController.get(display.getUUID());if(existing!=null&&(existing.active||existing.frozen()))continue;
            var hit=CorpsePoseGeometry.pick(display,from,to);
            if(hit!=null){double distance=from.distanceTo(hit.position());if(distance<nearest){nearest=distance;target=display.getUUID();}}
        }
        return target;
    }
    private static void request(UUID id,boolean open){
        var c=Minecraft.getInstance();var server=c.getSingleplayerServer();
        if(c.player==null)return;
        if(server==null){RemoteCorpsePhysics.timelineAction(open?"open":"freeze",id,-1);return;}
        if(requestPending)return;requestPending=true;
        var playerId=c.player.getUUID();var world=c.level;
        server.execute(()->{
            CorpseHistoryController.Entry entry=null;String error=null;
            try {var player=server.getPlayerList().getPlayer(playerId);if(player==null)throw new IllegalArgumentException("玩家已离线");entry=CorpseHistoryController.operate(player,id,open);}
            catch(RuntimeException e){error=e.getMessage();}
            var result=entry;var failure=error;
            c.execute(()->{
                requestPending=false;
                if(c.getSingleplayerServer()!=server||c.level!=world||c.player==null||c.screen!=null){if(result!=null&&open)server.execute(()->CorpseHistoryController.closeTimeline(result.id,playerId));return;}
                if(failure!=null){message(failure);return;}
                if(open)c.setScreen(new CorpseTimelineScreen(result,server,playerId));
                else message(result.manual?"已请求冻结；界面内可查看历史":"已取消手动冻结；返回最新状态");
            });
        });
    }
    private static void message(String text){var p=Minecraft.getInstance().player;if(p!=null)p.displayClientMessage(Component.literal(text),false);}
}
