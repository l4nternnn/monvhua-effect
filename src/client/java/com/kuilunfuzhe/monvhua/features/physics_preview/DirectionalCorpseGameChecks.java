package com.kuilunfuzhe.monvhua.features.physics_preview;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.forensics.physics.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import static com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPreviewChecks.require;

/** Actual server damage/death calls, including totem rescue and projectile direction provenance. */
final class DirectionalCorpseGameChecks {
    static void run(ClientGameTestContext context,TestSingleplayerContext world) {
        world.getServer().runCommand("mvcorpse physics auto on");
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("tag @a add dead_body");
        // Exercise the public command and capture distinct live frames from an observer position.
        world.getServer().runCommand("tp @a 0.5 80 5.5 180 10");context.waitTicks(4);
        context.runOnClient(client->client.getConnection().sendCommand("mvcorpse physics test-motion front"));context.waitTicks(5);
        java.util.UUID[] debug={null};
        context.runOnClient(client->{debug[0]=CorpsePhysicsCoordinator.liveViews().getFirst().display();client.options.hideGui=true;});
        try {
            context.takeScreenshot("physics-f5-front-start");context.waitTicks(10);context.takeScreenshot("physics-f5-front-falling");
            context.waitFor(client->CorpsePhysicsCoordinator.liveViews().isEmpty(),240);context.takeScreenshot("physics-f5-front-settled");
        }finally{context.runOnClient(client->client.options.hideGui=false);}
        world.getServer().runOnServer(server->{var d=server.overworld().getEntity(debug[0]);if(d!=null)d.discard();});
        // A rescued hit must not carry its direction into a subsequent unrelated death.
        world.getServer().runOnServer(server->{
            var p=server.getPlayerList().getPlayers().getFirst();p.setPos(.5,80,.5);p.setHealth(1);p.invulnerableTime=0;
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
            var mob=EntityType.ZOMBIE.create(server.overworld(),EntitySpawnReason.TRIGGERED);mob.setPos(.5,80,2.5);
            p.hurtServer(server.overworld(),p.damageSources().mobAttack(mob),20);
            require(p.isAlive(),"Totem did not rescue player");require(DeathMotionContext.activeDepth()==0,"Damage context leaked after totem");
            require(CorpsePhysicsCoordinator.liveViews().isEmpty(),"Totem created corpse");p.removeAllEffects();
        });
        for(String side:new String[]{"unknown","front","back","left","right","projectile","trident","vertical","fire"}) {
            world.getServer().runCommand("tp @a 0.5 80 0.5 0 0");context.waitTicks(4);
            String[] corpseId={null};java.util.UUID[] displayId={null};
            world.getServer().runOnServer(server->{
                var p=server.getPlayerList().getPlayers().getFirst();p.yBodyRot=0;p.setYRot(70); // Head/aim differs from body.
                p.setDeltaMovement(Vec3.ZERO);p.setHealth(1);p.invulnerableTime=0;p.removeAllEffects();
                if(side.equals("unknown"))p.kill(server.overworld());
                else if(side.equals("fire")) {
                    var prior=EntityType.ZOMBIE.create(server.overworld(),EntitySpawnReason.TRIGGERED);prior.setPos(.5,80,2.5);
                    p.setHealth(10);p.hurtServer(server.overworld(),p.damageSources().mobAttack(prior),.1f);
                    p.setHealth(1);p.invulnerableTime=0;p.setDeltaMovement(Vec3.ZERO);
                    p.hurtServer(server.overworld(),p.damageSources().onFire(),10);
                }else {
                    var mob=EntityType.ZOMBIE.create(server.overworld(),EntitySpawnReason.TRIGGERED);
                    var direction=CorpseInitialMotionResolver.test(0,java.util.Set.of("projectile","trident","vertical").contains(side)?"right":side);
                    mob.setPos(p.position().add(-direction.dx()*2,0,-direction.dz()*2));
                    if(side.equals("trident")) {
                        var trident=EntityType.TRIDENT.create(server.overworld(),EntitySpawnReason.TRIGGERED);trident.setDeltaMovement(1,0,0);trident.setOwner(mob);
                        p.hurtServer(server.overworld(),p.damageSources().trident(trident,mob),10);
                    }else if(side.equals("projectile")||side.equals("vertical")) {
                        var arrow=EntityType.ARROW.create(server.overworld(),EntitySpawnReason.TRIGGERED);
                        arrow.setPos(p.position());arrow.setDeltaMovement(side.equals("vertical")?new Vec3(0,-1,0):new Vec3(1,0,0));arrow.setOwner(mob);
                        mob.setPos(.5,80,-5); // Shooter position disagrees with incoming projectile.
                        p.hurtServer(server.overworld(),p.damageSources().arrow(arrow,mob),10);
                    }else {
                        // Same-tick previous nonlethal attack comes from the opposite side.
                        var prior=EntityType.ZOMBIE.create(server.overworld(),EntitySpawnReason.TRIGGERED);
                        prior.setPos(p.position().add(direction.dx()*2,0,direction.dz()*2));
                        p.setHealth(10);p.hurtServer(server.overworld(),p.damageSources().mobAttack(prior),.1f);
                        p.setHealth(1);p.invulnerableTime=0;p.setDeltaMovement(Vec3.ZERO);
                        p.hurtServer(server.overworld(),p.damageSources().mobAttack(mob),10);
                    }
                }
                require(!p.isAlive(),"Damage did not kill "+side);require(DeathMotionContext.activeDepth()==0,"Damage scope leaked");
                corpseId[0]=ForensicStore.get(server).life(p.getUUID()).getStringOr("corpse","");
                var v=CorpsePhysicsCoordinator.liveViews().stream().filter(view->p.getUUID().equals(view.victim())).findFirst().orElseThrow();displayId[0]=v.display();
            });
            context.waitFor(client->CorpsePhysicsCoordinator.liveViews().stream().anyMatch(v->v.display().equals(displayId[0])&&v.committedRevision()>0),260);
            world.getServer().runOnServer(server->{
                var d=ForensicStore.get(server).corpse(corpseId[0]).getCompoundOrEmpty("pose_generation_diagnostics");
                require(d.getIntOr("algorithm_version",0)==2,"Missing motion diagnostics: "+side);
                require(d.getFloatOr("yaw",999)==0,"Used head yaw instead of body yaw");
                require(d.getStringOr("incoming","").equals(java.util.Set.of("projectile","trident").contains(side)?"right":java.util.Set.of("vertical","fire").contains(side)?"unknown":side),"Wrong incoming direction: "+side+" "+d);
                if(side.equals("projectile")||side.equals("trident"))require(d.getStringOr("motion_source","").equals("projectile")&&d.getFloatOr("vx",0)>0,"Shooter location overrode projectile velocity");
                var display=(ItemDisplay)server.overworld().getEntity(displayId[0]);
                require(!CorpsePoseRecord.data(display.getItemStack()).contains("pose_generation_diagnostics"),"Private motion leaked into item");
            });
            context.takeScreenshot("physics-direction-"+side);
            context.runOnClient(client->client.player.respawn());context.waitTicks(15);
            world.getServer().runCommand("tp @a 0.5 80 5.5 180 20");context.waitTicks(5);
            context.waitFor(client->CorpsePhysicsCoordinator.liveViews().isEmpty(),100);
            world.getServer().runOnServer(server->{var display=server.overworld().getEntity(displayId[0]);if(display!=null)display.discard();});
        }
        world.getServer().runCommand("mvcorpse physics auto off");
        try{java.nio.file.Files.writeString(PhysicsPreviewClient.instance.directory().getParent().resolve("physics-direction-test.txt"),"PASS: command animation, totem cleanup, same-tick distinct hits, unknown/front/back/left/right death, fire does not inherit attacker, body versus head yaw, arrow/trident versus shooter direction, vertical projectile fallback, private diagnostics, terminal handoff.\n");}
        catch(java.io.IOException e){throw new AssertionError(e);}
    }
}
