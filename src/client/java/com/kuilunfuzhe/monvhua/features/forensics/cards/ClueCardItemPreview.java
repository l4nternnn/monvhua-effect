package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import java.util.*;

/** Uses only the frozen public item projection, never the live inventory or hidden audit. */
final class ClueCardItemPreview {
    private record Cached(String source,ItemStack stack){}
    private static final Map<String,Cached> CACHE=new LinkedHashMap<>(16,.75f,true);
    static void clear(){CACHE.clear();}
    static ItemStack stack(ClueCardPackets.Detail detail){
        if(detail==null||detail.item()==null||detail.item().isEmpty())return ItemStack.EMPTY;
        var client=Minecraft.getInstance();if(client.level==null)return ItemStack.EMPTY;
        var cached=CACHE.get(detail.id());if(cached!=null&&cached.source().equals(detail.item()))return cached.stack();
        try{
            var n=CompoundTag.CODEC.parse(JsonOps.INSTANCE,JsonParser.parseString(detail.item())).getOrThrow();
            var stack=ItemStack.CODEC.parse(client.level.registryAccess().createSerializationContext(NbtOps.INSTANCE),n).getOrThrow();
            CACHE.put(detail.id(),new Cached(detail.item(),stack));while(CACHE.size()>64)CACHE.remove(CACHE.keySet().iterator().next());return stack;
        }catch(RuntimeException error){return ItemStack.EMPTY;}
    }
    static boolean isItem(String id){var detail=ClueCardClient.DETAILS.get(id);var card=ClueCardClient.find(id);return card!=null&&"item".equals(card.kind())||detail!=null&&detail.item()!=null&&!detail.item().isEmpty();}
    static boolean render(GuiGraphics c,ClueCardPackets.Detail detail,int x,int y,int w,int h){
        if(detail==null||detail.item()==null||detail.item().isEmpty())return false;
        var stack=stack(detail);if(stack.isEmpty())return true;
        c.fill(x,y,x+w,y+h,0xffb6a584);float scale=Math.min(4,Math.min(w,h)/20f);
        c.pose().pushMatrix();c.pose().translate(x+w/2f-8*scale,y+h/2f-8*scale);c.pose().scale(scale,scale);c.renderItem(stack,0,0);c.pose().popMatrix();
        var font=Minecraft.getInstance().font;if(h>=30)c.drawString(font,"×"+stack.getCount(),x+w-font.width("×"+stack.getCount())-4,y+h-12,ClueFolioScreen.INK,false);return true;
    }
    static List<Component> tooltip(String id){
        var client=Minecraft.getInstance();var stack=stack(ClueCardClient.DETAILS.get(id));
        if(stack.isEmpty()||client.level==null)return List.of(Component.literal("正在读取物品记录……"));
        var lines=new ArrayList<>(stack.getTooltipLines(Item.TooltipContext.of(client.level),client.player,TooltipFlag.NORMAL));
        lines.add(Component.literal("记录数量："+stack.getCount()));if(stack.isDamageableItem())lines.add(Component.literal("耐久："+(stack.getMaxDamage()-stack.getDamageValue())+" / "+stack.getMaxDamage()));return lines;
    }
    static List<net.minecraft.util.FormattedCharSequence> lines(String id,int width){
        var font=Minecraft.getInstance().font;var out=new ArrayList<net.minecraft.util.FormattedCharSequence>();
        for(var text:tooltip(id))out.addAll(font.split(text,width));return out;
    }
    static void hover(GuiGraphics c,String id,int mx,int my,int x,int y,int w,int h){
        var stack=stack(ClueCardClient.DETAILS.get(id));if(!stack.isEmpty()&&mx>=x&&mx<x+w&&my>=y&&my<y+h)c.setTooltipForNextFrame(Minecraft.getInstance().font,stack,mx,my);
    }
    static void open(net.minecraft.client.gui.screens.Screen parent,String id){Minecraft.getInstance().setScreen(new ClueCardItemScreen(parent,id));}
}
