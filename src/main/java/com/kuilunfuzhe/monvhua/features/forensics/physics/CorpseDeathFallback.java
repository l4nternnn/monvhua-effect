package com.kuilunfuzhe.monvhua.features.forensics.physics;

import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.features.forensics.*;
import net.minecraft.server.level.ServerPlayer;

/** Authority-thread terminal transitions that can bypass Fabric AFTER_DEATH entirely. */
public final class CorpseDeathFallback {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("monvhua-death-fallback");
    private CorpseDeathFallback() {}
    public static void departure(ServerPlayer player,String reason){
        // Disconnect, kick, spectator and shutdown are never death notifications.
        if(!reason.equals("death"))return;
        var server=player.getServer();
        if(server==null||!server.isSameThread()||server.isShutdown()||!Forensics.enabled(player))return;
        var store=ForensicStore.get(server);var life=store.life(player.getUUID());
        boolean terminal=false;
        if(!TerminalDeathRules.shouldFinalize(life,player.isAlive(),terminal,false))return;
        // Store the exceptional transition explicitly; do not fake damage, health or a rescue.
        life.putString("terminal_transition",reason);life.putBoolean("terminal_without_death_event",true);store.setDirty();
        var source=player.getLastDamageSource();if(source==null)source=player.damageSources().genericKill();
        try {
            BodyPartManager.spawnDeath(player,source);
            if(life.getBooleanOr("spawn_started",false)){
                KomDyingCompat.finishTerminal(player);
                LOG.info("Finalized exceptional death victim={} reason={} corpse={}",player.getUUID(),reason,life.getStringOr("corpse",""));
            }
        } catch(RuntimeException e){LOG.error("Could not finalize exceptional death victim={} reason={}",player.getUUID(),reason,e);}
    }
}
