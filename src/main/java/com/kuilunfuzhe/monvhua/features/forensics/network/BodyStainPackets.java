package com.kuilunfuzhe.monvhua.features.forensics.network;
import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.forensics.blood.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import java.util.*;
/** Public contamination levels only; no blood origin or life ID is sent. */
public final class BodyStainPackets {
    public record Sync(String key,int hands,int torso) implements CustomPacketPayload {
        public static final Type<Sync> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua","body_stains_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Sync> CODEC=StreamCodec.ofMember((p,b)->{b.writeUtf(p.key,64);b.writeByte(p.hands);b.writeByte(p.torso);},b->new Sync(b.readUtf(64),b.readUnsignedByte(),b.readUnsignedByte()));
        public Type<? extends CustomPacketPayload> type(){return ID;}
    }
    private static final Set<ItemDisplay> CORPSES=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<UUID,Map<String,Sync>> SENT=new HashMap<>();
    public static void track(ItemDisplay d){if(Forensics.hasBinding(d.getItemStack()))CORPSES.add(d);}
    public static void initialize(){
        PayloadTypeRegistry.playS2C().register(Sync.ID,Sync.CODEC);
        ServerEntityEvents.ENTITY_LOAD.register((e,w)->{if(e instanceof ItemDisplay d&&Forensics.hasBinding(d.getItemStack()))CORPSES.add(d);});
        ServerEntityEvents.ENTITY_UNLOAD.register((e,w)->{if(e instanceof ItemDisplay d)CORPSES.remove(d);});
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->SENT.remove(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{CORPSES.clear();SENT.clear();});
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(s.getTickCount()%10!=0)return;
            var store=BloodTransferStore.get(s);
            Map<UUID,Map<String,Sync>> wanted=new HashMap<>();
            for(var player:s.getPlayerList().getPlayers()){
                String life=ForensicStore.get(s).life(player.getUUID()).getStringOr("id","");
                var packet=levels(store,"p/"+player.getUUID(),life);
                var viewers=new HashSet<>(PlayerLookup.tracking(player));viewers.add(player);
                for(var v:viewers)wanted.computeIfAbsent(v.getUUID(),id->new HashMap<>()).put(packet.key,packet);
            }
            for(var d:List.copyOf(CORPSES)){
                if(d.isRemoved())continue;
                var binding=Forensics.binding(d.getItemStack());String id=binding.getStringOr("id","");
                String life=ForensicStore.get(s).corpse(id).getStringOr("id","");
                var packet=levels(store,"c/"+id,life);
                for(var v:PlayerLookup.tracking(d))wanted.computeIfAbsent(v.getUUID(),key->new HashMap<>()).put(packet.key,packet);
            }
            for(var v:s.getPlayerList().getPlayers()){
                if(!ServerPlayNetworking.canSend(v,Sync.ID))continue;
                var previous=SENT.getOrDefault(v.getUUID(),Map.of());var next=wanted.getOrDefault(v.getUUID(),Map.of());
                for(var packet:next.values())if(!packet.equals(previous.get(packet.key)))ServerPlayNetworking.send(v,packet);
                for(String key:previous.keySet())if(!next.containsKey(key))ServerPlayNetworking.send(v,new Sync(key,0,0));
                SENT.put(v.getUUID(),next);
            }
        });
    }
    private static Sync levels(BloodTransferStore s,String key,String life){return new Sync(key,BloodTransferService.enabled()?s.visible(life+"/hands"):0,BloodTransferService.enabled()?s.visible(life+"/torso"):0);}
}
