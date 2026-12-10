package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import static net.minecraft.commands.Commands.*;

/** Admin-only case metadata; never sends case evidence or private snapshots. */
public final class ClueCaseAdmin {
    public record Request(String op,String id,String players,int bags,int cards,int revision,String previous) implements CustomPacketPayload {
        public Request(String op,String id,String players,int bags,int cards,int revision){this(op,id,players,bags,cards,revision,"");}
        public static final Type<Request> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","clue_case_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.ofMember((p,b)->b.writeUtf(ClueCardPackets.JSON.toJson(p),4096),b->ClueCardPackets.JSON.fromJson(b.readUtf(4096),Request.class));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    public record State(List<ClueCardStore.CaseEntry> cases,int bags,int cards,int revision,String notice,boolean open) implements CustomPacketPayload {
        public static final Type<State> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","clue_case_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=StreamCodec.ofMember((p,b)->b.writeUtf(ClueCardPackets.JSON.toJson(p),262144),b->ClueCardPackets.JSON.fromJson(b.readUtf(262144),State.class));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    private static final Map<UUID,Integer> LAST=new HashMap<>();
    private ClueCaseAdmin(){}
    public static void initialize(){
        ClueCaseInventory.initialize();
        PayloadTypeRegistry.playC2S().register(Request.ID,Request.CODEC);PayloadTypeRegistry.playS2C().register(State.ID,State.CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->LAST.remove(h.player.getUUID()));
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            var store=ClueCardStore.get(server);
            try {
                if(store.caseOpen() && store.participant(handler.player.getUUID())){
                    ClueCaseInventory.restore(server,store,store.session(),List.of(handler.player));
                }else{
                    ClueCaseInventory.recover(server,handler.player);
                }
            } catch (IllegalArgumentException e) {
                handler.player.sendSystemMessage(Component.literal(e.getMessage()));
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->LAST.clear());
        ServerPlayNetworking.registerGlobalReceiver(Request.ID,(r,c)->c.server().execute(()->{
            var p=c.player();if(!p.hasPermissions(2))return;int tick=c.server().getTickCount();if(tick-LAST.getOrDefault(p.getUUID(),tick-5)<3){send(p,"操作过快，请稍后重试",false);return;}LAST.put(p.getUUID(),tick);
            var store=ClueCardStore.get(c.server());String notice="";
            try{
                if(r.op()==null||r.id()==null||r.players()==null)throw new IllegalArgumentException("无法识别此项操作");
                if(!r.op().equals("list")&&r.revision()!=store.adminRevision())throw new IllegalArgumentException("案件列表已更新，请核对后重新操作");
                switch(r.op()){
                    case "list" -> {}
                    case "add" -> {store.addCase(r.id().isBlank()?store.nextDefaultCaseId():r.id(),members(resolve(p.createCommandSourceStack(),defaultPlayers(r.players()))));notice="案件已添加";}
                    case "members" -> {store.addMembers(r.id(),members(resolve(p.createCommandSourceStack(),r.players())));changed(p.getServer());notice="参与者已添加";}
                    case "rebind" -> {var target=resolve(p.createCommandSourceStack(),r.players());if(target.size()!=1)throw new IllegalArgumentException("接续身份须指定一名玩家");var player=target.iterator().next();rebind(p.getServer(),store,r.id(),r.previous()==null?"":r.previous(),player);changed(p.getServer());notice="参与者身份及线索已接续";}
                    case "open" -> {String id=r.id();if(id.isBlank()){id=store.nextDefaultCaseId();store.addCase(id,members(resolve(p.createCommandSourceStack(),r.players().isBlank()?"@a":r.players())));}openCase(p.getServer(),store,id);notice="案件已开启："+id;}
                    case "close" -> {String id=r.id().isBlank()?store.session():r.id();closeCase(p.getServer(),store,id);notice="案件已关闭，线索物资已收回";}
                    case "delete" -> {deleteCase(p.getServer(),store,r.id());notice="案件及其记录已删除";}
                    case "defaults" -> {store.defaults(r.bags(),r.cards());notice="默认发放数量已保存";}
                    case "give_bags" -> {give(p.createCommandSourceStack(),recipients(p.createCommandSourceStack(),store,r.players()),r.bags(),false);notice="卡袋已发放";}
                    case "give_cards" -> {give(p.createCommandSourceStack(),recipients(p.createCommandSourceStack(),store,r.players()),r.cards(),true);notice="空白卡已发放";}
                    default -> throw new IllegalArgumentException("无法执行此项管理操作");
                }
            }catch(IllegalArgumentException|CommandSyntaxException e){notice="操作失败："+e.getMessage();}
            send(p,notice,false);
        }));
    }
    public static void open(ServerPlayer p){if(!p.hasPermissions(2))throw new IllegalArgumentException("案件管理需要管理员权限");send(p,"",true);}
    private static void send(ServerPlayer p,String notice,boolean open){if(!p.hasPermissions(2)||!ServerPlayNetworking.canSend(p,State.ID))return;var s=ClueCardStore.get(p.getServer());ServerPlayNetworking.send(p,new State(s.cases(),s.defaultBags(),s.defaultCards(),s.adminRevision(),notice,open));}
    private static Collection<ServerPlayer> resolve(CommandSourceStack source,String text) throws CommandSyntaxException {
        if(text.isBlank())throw new IllegalArgumentException("请填写玩家名或玩家选择器");var reader=new StringReader(text.strip());var selector=EntityArgument.players().parse(reader);if(reader.canRead())throw new IllegalArgumentException("请填写一个玩家名或选择器");return selector.findPlayers(source);
    }
    private static String defaultPlayers(String text) {
        return text.isBlank() ? "@a" : text;
    }

    private static Collection<ServerPlayer> recipients(CommandSourceStack source, ClueCardStore store, String text) throws CommandSyntaxException {
        var matches = resolve(source, defaultPlayers(text));
        return text.isBlank() ? matches.stream().filter(player -> store.participant(player.getUUID())).toList() : matches;
    }

    private static void openCase(MinecraftServer server, ClueCardStore store, String id) {
        store.caseToken(id);
        if (store.caseOpen() && !store.session().equals(id)) {
            ClueCaseInventory.collect(server, store, store.session(), true);
        }
        store.openCase(id);
        try {
            ClueCaseInventory.restore(server, store, id, server.getPlayerList().getPlayers());
        } finally {
            changed(server);
        }
    }

    private static void closeCase(MinecraftServer server, ClueCardStore store, String id) {
        ClueCaseInventory.collect(server, store, id, id.equals(store.session()) && store.caseOpen());
        store.closeCase(id);
        changed(server);
    }

    private static void deleteCase(MinecraftServer server, ClueCardStore store, String id) {
        ClueCaseInventory.delete(server, store, id);
        store.deleteCase(id);
        changed(server);
    }

    private static void rebind(MinecraftServer server, ClueCardStore store, String id, String previous, ServerPlayer player) {
        store.rebindMember(id, previous, player.getUUID(), player.getName().getString(),
            (from, to) -> ClueCaseInventory.rebind(server, store.caseToken(id), from, to));
    }

    private static Map<UUID,String> members(Collection<ServerPlayer> players){var out=new LinkedHashMap<UUID,String>();for(var p:players)out.put(p.getUUID(),p.getName().getString());return out;}
    private static void changed(net.minecraft.server.MinecraftServer server){ClueCardService.invalidateCaptures();for(var p:server.getPlayerList().getPlayers())ClueCardService.send(p,"","案件状态已更新",false,false);}
    private static com.mojang.brigadier.Command<CommandSourceStack> guard(com.mojang.brigadier.Command<CommandSourceStack> action){return c->{try{return action.run(c);}catch(IllegalArgumentException e){c.getSource().sendFailure(Component.literal(e.getMessage()));return 0;}};}
    public static LiteralArgumentBuilder<CommandSourceStack> commands(String root){
        var node=literal(root).requires(s->s.hasPermission(2));
        node.then(literal("manage").executes(guard(c->{open(c.getSource().getPlayerOrException());return 1;})));
        node.then(literal("add").then(argument("id",StringArgumentType.word()).then(argument("players",EntityArgument.players()).executes(guard(c->{ClueCardStore.get(c.getSource().getServer()).addCase(StringArgumentType.getString(c,"id"),members(EntityArgument.getPlayers(c,"players")));c.getSource().sendSuccess(()->Component.literal("案件已添加"),true);return 1;})))));
        node.then(literal("start").executes(guard(c->startDefault(c.getSource(),resolve(c.getSource(),"@a"))))
            .then(caseArg().executes(guard(c->{var s=ClueCardStore.get(c.getSource().getServer());openCase(c.getSource().getServer(),s,StringArgumentType.getString(c,"id"));c.getSource().sendSuccess(()->Component.literal("案件已开启，已归还在线参与者的库存"),true);return 1;}))
            .then(argument("players",EntityArgument.players()).executes(guard(c->{var s=ClueCardStore.get(c.getSource().getServer());String id=StringArgumentType.getString(c,"id");if(s.hasCase(id))throw new IllegalArgumentException("已有案件请使用 start <id> 开启，参与者保持原记录");s.addCase(id,members(EntityArgument.getPlayers(c,"players")));openCase(c.getSource().getServer(),s,id);c.getSource().sendSuccess(()->Component.literal("案件已建立并开启，物资需另行发放"),true);return 1;})))));
        // Keep the named-case branch first: a case ID is also valid player-name syntax.
        node.then(literal("start").then(argument("default_players",EntityArgument.players()).executes(guard(c->startDefault(c.getSource(),EntityArgument.getPlayers(c,"default_players"))))));
        for(String op:List.of("close","delete"))node.then(literal(op).then(caseArg().executes(guard(c->{var s=ClueCardStore.get(c.getSource().getServer());String id=StringArgumentType.getString(c,"id");if(op.equals("delete"))deleteCase(c.getSource().getServer(),s,id);else closeCase(c.getSource().getServer(),s,id);c.getSource().sendSuccess(()->Component.literal(op.equals("delete")?"案件已删除":"案件已关闭记录"),true);return 1;}))));
        node.then(literal("close").executes(guard(c->{var s=ClueCardStore.get(c.getSource().getServer());if(s.session().isEmpty())throw new IllegalArgumentException("当前没有案件");closeCase(c.getSource().getServer(),s,s.session());c.getSource().sendSuccess(()->Component.literal("已关闭当前案件："+s.session()),true);return 1;})));
        node.then(literal("members").then(caseArg().then(argument("players",EntityArgument.players()).executes(guard(c->{ClueCardStore.get(c.getSource().getServer()).addMembers(StringArgumentType.getString(c,"id"),members(EntityArgument.getPlayers(c,"players")));changed(c.getSource().getServer());c.getSource().sendSuccess(()->Component.literal("参与者已添加"),true);return 1;})))));
        node.then(literal("rebind").then(caseArg().then(argument("previous",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(ClueCardStore.get(c.getSource().getServer()).cases().stream().filter(e->e.id().equals(StringArgumentType.getString(c,"id"))).flatMap(e->e.players().stream()),b)).then(argument("player",EntityArgument.player()).executes(guard(c->{var player=EntityArgument.getPlayer(c,"player");rebind(c.getSource().getServer(),ClueCardStore.get(c.getSource().getServer()),StringArgumentType.getString(c,"id"),StringArgumentType.getString(c,"previous"),player);changed(c.getSource().getServer());c.getSource().sendSuccess(()->Component.literal("参与者身份及线索已接续"),true);return 1;}))))));
        node.then(literal("close_recording").executes(guard(c->{var s=ClueCardStore.get(c.getSource().getServer());if(!s.session().isEmpty())closeCase(c.getSource().getServer(),s,s.session());return 1;})));
        node.then(literal("list").executes(guard(c->{var s=ClueCardStore.get(c.getSource().getServer());for(var entry:s.cases())c.getSource().sendSuccess(()->Component.literal(entry.id()+" · "+(entry.open()?"开启":entry.current()?"当前/关闭":"关闭")+" · "+entry.players().size()+"人 · "+entry.cards()+"张"),false);return s.cases().size();})));
        node.then(literal("defaults").then(argument("bags",IntegerArgumentType.integer(1,64)).then(argument("cards",IntegerArgumentType.integer(1,64)).executes(guard(c->{ClueCardStore.get(c.getSource().getServer()).defaults(IntegerArgumentType.getInteger(c,"bags"),IntegerArgumentType.getInteger(c,"cards"));c.getSource().sendSuccess(()->Component.literal("默认发放数量已保存"),true);return 1;})))));
        for(boolean cards:new boolean[]{false,true})node.then(literal(cards?"give_cards":"give_bags").then(argument("players",EntityArgument.players()).then(argument("count",IntegerArgumentType.integer(1,64)).executes(guard(c->give(c.getSource(),EntityArgument.getPlayers(c,"players"),IntegerArgumentType.getInteger(c,"count"),cards))))));
        node.then(literal("reload").executes(c->{ClueCardConfig.load();c.getSource().sendSuccess(()->Component.literal("案件记录预填设置已重新加载"),false);return 1;}));return node;
    }
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack,String> caseArg(){return argument("id",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(ClueCardStore.get(c.getSource().getServer()).cases().stream().map(ClueCardStore.CaseEntry::id),b));}
    private static int startDefault(CommandSourceStack source,Collection<ServerPlayer> players){
        var people=members(players);ClueCardStore.validatePlayers(people);
        var store=ClueCardStore.get(source.getServer());String id=store.nextDefaultCaseId();store.addCase(id,people);openCase(source.getServer(),store,id);
        source.sendSuccess(()->Component.literal("案件已建立并开启："+id+"（"+people.size()+" 人）；物资需另行发放"),true);return 1;
    }
    private static int give(CommandSourceStack source,Collection<ServerPlayer> players,int count,boolean cards){
        if(count<1||count>64||players.isEmpty())throw new IllegalArgumentException("请选择接收者，单人数量为 1 至 64");var s=ClueCardStore.get(source.getServer());s.requireDistribution(players.stream().map(ServerPlayer::getUUID).toList());
        // Validate every inventory before issuing any item; no overflow drops or partial batch grants.
        for(var p:players){int space=0;var incoming=cards?ClueCardItems.blanks(s.accessToken(),1):ClueCardItems.bag(s.accessToken());for(int i=0;i<36;i++){var stack=p.getInventory().getItem(i);if(stack.isEmpty())space+=incoming.getMaxStackSize();else if(ItemStack.isSameItemSameComponents(stack,incoming))space+=Math.max(0,stack.getMaxStackSize()-stack.getCount());}if(space<count)throw new IllegalArgumentException(p.getName().getString()+" 的背包空间不足，未发放任何物品");}
        for(var p:players){if(cards)p.getInventory().add(ClueCardItems.blanks(s.accessToken(),count));else for(int i=0;i<count;i++)p.getInventory().add(ClueCardItems.bag(s.accessToken()));p.getInventory().setChanged();p.displayClientMessage(Component.literal("已收到案件物资："+(cards?"空白卡":"卡袋")+" × "+count),false);}
        source.sendSuccess(()->Component.literal("已向 "+players.size()+" 名玩家各发放 "+count+(cards?" 张空白卡":" 个线索卡袋")),true);return players.size();
    }
}
