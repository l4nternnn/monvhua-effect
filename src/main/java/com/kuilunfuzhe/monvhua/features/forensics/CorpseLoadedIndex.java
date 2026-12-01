package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import java.util.*;
import net.minecraft.world.entity.Display.ItemDisplay;

/** Loaded displays only. Maintained by server entity lifecycle, never loads a chunk to find a UUID. */
public final class CorpseLoadedIndex {
    private static final Map<UUID, ItemDisplay> loaded = new HashMap<>();
    public static void track(ItemDisplay display) {
        if (!display.isRemoved() && (Forensics.hasBinding(display.getItemStack())
                || BodyPartManager.BODY_PART_DISPLAY_ITEMS.contains(display.getItemStack().getItem())
                || net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monvhua", "combined_body").equals(display.getItemStack().get(net.minecraft.core.component.DataComponents.ITEM_MODEL))
                || BodyPartManager.DISPLAY_TO_INTERACTION.containsKey(display.getUUID()))) loaded.put(display.getUUID(), display);
    }
    public static void unload(ItemDisplay display) {
        if (loaded.remove(display.getUUID(), display)) {
            CorpseGeometrySync.forget(display.getUUID());
            CorpseInventoryCache.forget(display.getUUID());
        }
    }
    public static List<ItemDisplay> snapshot() { return List.copyOf(loaded.values()); }
    public static int size() { return loaded.size(); }
    public static String status() {
        var dimensions = new TreeMap<String,Integer>();
        int linked=0, inventories=0;
        for (var display : loaded.values()) {
            dimensions.merge(display.level().dimension().location().toString(),1,Integer::sum);
            if (BodyPartManager.DISPLAY_TO_INTERACTION.containsKey(display.getUUID())) linked++;
            if (BodyPartManager.BODY_PART_DISPLAY_INVENTORIES.containsKey(display.getUUID())) inventories++;
        }
        return "loaded="+loaded.size()+" linked="+linked+" inventories="+inventories+" dimensions="+dimensions;
    }
    public static void clear() { loaded.clear(); CorpseGeometrySync.clear(); CorpseInventoryCache.clear(); CorpsePerformance.reset(); }
}
