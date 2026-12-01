package com.kuilunfuzhe.monvhua.features.forensics.cards;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import java.util.Set;

/** Public appearance is an explicit projection; the original stack stays in server audit data. */
public final class ClueItemSnapshot {
    private static final Set<String> VISIBLE=Set.of("minecraft:custom_name","minecraft:item_name",
        "minecraft:lore","minecraft:damage","minecraft:max_damage","minecraft:unbreakable",
        "minecraft:enchantments","minecraft:stored_enchantments","minecraft:enchantment_glint_override",
        "minecraft:custom_model_data","minecraft:item_model","minecraft:dyed_color",
        "minecraft:rarity","minecraft:tooltip_display","minecraft:trim","minecraft:attribute_modifiers",
        "minecraft:repair_cost","minecraft:max_stack_size");
    private ClueItemSnapshot(){}
    public static CompoundTag encode(ItemStack stack,HolderLookup.Provider registries){
        return ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),stack.copy()).result()
                .filter(n->n instanceof CompoundTag).map(n->(CompoundTag)n).orElseGet(()->{
                    var fallback=new CompoundTag();fallback.putString("id",BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());fallback.putInt("count",stack.getCount());
                    return fallback;
                });
    }
    public static CompoundTag project(CompoundTag encoded){
        var out=new CompoundTag();out.putString("id",encoded.getStringOr("id","minecraft:air"));out.putInt("count",encoded.getIntOr("count",1));
        var components=encoded.getCompoundOrEmpty("components");var visible=new CompoundTag();
        for(String key:components.keySet())if(VISIBLE.contains(key)||key.startsWith("!")&&VISIBLE.contains(key.substring(1)))visible.put(key,components.get(key).copy());
        // Explicit removals also strip sensitive defaults supplied by a custom item type.
        for(String key:Set.of("custom_data","container","bundle_contents","charged_projectiles","written_book_content","writable_book_content","block_entity_data","entity_data","bees","lock","container_loot","profile"))visible.put("!minecraft:"+key,new CompoundTag());
        out.put("components",visible);return out;
    }
    public static CompoundTag snapshot(CompoundTag encoded){var n=new CompoundTag();n.putString("kind","item_v1");n.put("item",project(encoded));return n;}
}
