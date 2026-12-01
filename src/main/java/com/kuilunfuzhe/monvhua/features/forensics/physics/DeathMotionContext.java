package com.kuilunfuzhe.monvhua.features.forensics.physics;

import com.kuilunfuzhe.monvhua.features.forensics.Forensics;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import java.util.*;

/** Damage scopes exist only on the calling server thread and are removed in finally.
 * Frozen scalar motion is bound to a corpse ID, never searched by last attacker/tick. */
public final class DeathMotionContext {
    private static final ThreadLocal<ArrayDeque<Scope>> ACTIVE=new ThreadLocal<>();
    private record Bound(MinecraftServer server,UUID player,String corpse,int tick,CorpseInitialMotionResolver.Motion motion) {}
    private static final Map<String,Bound> FROZEN=new HashMap<>();
    public static final class Scope implements AutoCloseable {
        private final ServerPlayer player;
        private final DamageSource source;
        private final CorpseInitialMotionResolver.Motion motion;
        private boolean accepted;
        private Scope(ServerPlayer player,DamageSource source){this.player=player;this.source=source;motion=capture(player,source,true);}
        public void close(){var stack=ACTIVE.get();if(stack.peek()!=this)throw new IllegalStateException("Unbalanced damage scope");stack.pop();if(stack.isEmpty())ACTIVE.remove();}
    }
    private DeathMotionContext(){}
    public static Scope begin(ServerPlayer player,DamageSource source) {
        var stack=ACTIVE.get();if(stack==null){stack=new ArrayDeque<>();ACTIVE.set(stack);}
        var scope=new Scope(player,source);stack.push(scope);return scope;
    }
    public static void accepted(ServerPlayer player,DamageSource source) {
        var stack=ACTIVE.get();var s=stack==null?null:stack.peek();if(s!=null&&s.player==player&&s.source==source)s.accepted=true;
    }
    public static synchronized void freeze(ServerPlayer player,DamageSource source,String corpse) {
        var stack=ACTIVE.get();var s=stack==null?null:stack.peek();
        var motion=s!=null&&s.player==player&&s.source==source&&s.accepted?s.motion:capture(player,source,false);
        FROZEN.values().removeIf(v->v.player.equals(player.getUUID())&&v.server==player.getServer());
        FROZEN.put(corpse,new Bound(player.getServer(),player.getUUID(),corpse,player.getServer().getTickCount(),motion));
    }
    public static synchronized CorpseInitialMotionResolver.Motion consume(ServerPlayer player,String corpse) {
        var v=FROZEN.remove(corpse);
        if(v!=null&&v.server==player.getServer()&&v.player.equals(player.getUUID())&&v.tick==player.getServer().getTickCount())return v.motion;
        return CorpseInitialMotionResolver.resolve(player.yBodyRot,0,0,0,0,"unknown","unknown","missing_death_context",CorpseProfileManager.current());
    }
    public static synchronized void expire(MinecraftServer server) {FROZEN.values().removeIf(v->v.server==server&&v.tick<server.getTickCount());}
    public static synchronized void clear(MinecraftServer server) {FROZEN.values().removeIf(v->v.server==server);}
    public static int activeDepth(){var stack=ACTIVE.get();return stack==null?0:stack.size();}
    /** Snapshot the original lethal attack before kom_dying resets health and pose. */
    public static CorpseInitialMotionResolver.Motion current(ServerPlayer player){
        var stack=ACTIVE.get();var s=stack==null?null:stack.peek();
        return s!=null&&s.player==player&&s.accepted?s.motion:
                CorpseInitialMotionResolver.resolve(player.yBodyRot,0,0,0,0,"unknown","unknown","missing_downed_context",CorpseProfileManager.current());
    }
    private static CorpseInitialMotionResolver.Motion capture(ServerPlayer p,DamageSource source,boolean beforeDamage) {
        var direct=source.getDirectEntity();var attacker=source.getEntity();
        String cause=source.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("unknown");
        boolean melee=Set.of("minecraft:player_attack","minecraft:mob_attack","minecraft:mob_attack_no_aggro").contains(cause)
                &&direct==attacker&&attacker instanceof LivingEntity;
        double dx=0,dz=0;String kind="environment",quality="unknown",fallback="no_direct_impact";
        if(direct instanceof Projectile projectile
                &&source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
                &&!source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)
                &&!source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            var v=projectile.getDeltaMovement();dx=v.x;dz=v.z;kind="projectile";quality="impact_velocity";fallback="";
            if(!Double.isFinite(dx)||!Double.isFinite(dz)||Math.hypot(dx,dz)<1e-5){dx=0;dz=0;quality="unknown";fallback="projectile_horizontal_velocity_unavailable";}
        }else if(melee){dx=p.getX()-attacker.getX();dz=p.getZ()-attacker.getZ();kind="melee";quality="source_position";fallback="";}
        var baseline=beforeDamage?p.getDeltaMovement():net.minecraft.world.phys.Vec3.ZERO;
        if(!beforeDamage&&fallback.isEmpty())fallback="baseline_unavailable";
        return CorpseInitialMotionResolver.resolve(p.yBodyRot,dx,dz,baseline.x,baseline.z,kind,quality,fallback,CorpseProfileManager.current());
    }
}
