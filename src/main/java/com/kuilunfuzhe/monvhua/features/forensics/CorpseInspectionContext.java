package com.kuilunfuzhe.monvhua.features.forensics;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.phys.Vec3;

/** Server-validated wheel selection. Standing up or moving the UI cursor does not retarget it. */
public final class CorpseInspectionContext {
    public record Selection(UUID target,String part,String dimension,Vec3 feet,Vec3 eye,Vec3 direction,long expires){
        public boolean matches(UUID target,String part,String dimension,Vec3 feet,long tick){
            return this.target.equals(target)&&this.part.equals(part)&&this.dimension.equals(dimension)
                &&tick<=expires&&this.feet.distanceToSqr(feet)<=.75*.75;
        }
    }
    private static final Map<UUID,Selection> selections=new HashMap<>();
    private CorpseInspectionContext(){}
    public static void clear(UUID player){selections.remove(player);}
    public static void clear(){selections.clear();}
    public static void remember(ServerPlayer player,ItemDisplay target,String part,Vec3 eye,Vec3 direction){
        selections.put(player.getUUID(),new Selection(target.getUUID(),part,player.level().dimension().location().toString(),player.position(),eye,direction,player.getServer().getTickCount()+600L));
    }
    public static Selection find(ServerPlayer player,ItemDisplay target,String part){
        var selection=selections.get(player.getUUID());
        return selection!=null&&selection.matches(target.getUUID(),part,player.level().dimension().location().toString(),player.position(),player.getServer().getTickCount())?selection:null;
    }
}
