package com.kuilunfuzhe.monvhua.features.physics_preview;
import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.forensics.physics.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPreviewChecks.require;

final class CorpseTransportGameChecks {
    private static UUID id,player;private static net.minecraft.nbt.CompoundTag saved;
    private static Vec3 position(String part){var e=CorpseHistoryController.get(id);var p=e.session.frames().getLast().poses().get(part);return e.view.origin().add(p.x(),p.y(),p.z());}
    private static void settle(ClientGameTestContext c){c.waitFor(client->{var e=CorpseHistoryController.get(id);require(e!=null,"Transport lost physics: "+CorpsePhysicsCoordinator.status());return e.session.residentState().phase().equals("SLEEPING");},400);c.waitTicks(8);}
    private static void aim(TestSingleplayerContext world,String part){world.getServer().runOnServer(server->{
        var p=server.getPlayerList().getPlayer(player);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);p.getAbilities().flying=true;p.onUpdateAbilities();
        var display=(ItemDisplay)server.overworld().getEntity(id);
        var data=CorpsePoseRecord.data(display.getItemStack());
        for(var surface:CorpsePoseGeometry.surfaces(display,data)){
            if(!surface.part().equals(part))continue;
            var target=CorpsePoseGeometry.bounds(surface).getCenter().add(display.position());
            for(var offset:List.of(new Vec3(0,2.4,0),new Vec3(1.3,1.8,0),
                    new Vec3(-1.3,1.8,0),new Vec3(0,1.8,1.3),new Vec3(0,1.8,-1.3))){
                var eye=target.add(offset);
                var direction=target.subtract(eye).normalize();
                var hit=CorpsePoseGeometry.pick(display,eye,eye.add(direction.scale(5)));
                if(hit==null||!hit.part().equals(part))continue;
                var feet=eye.subtract(0,p.getEyeHeight(),0);
                p.teleportTo(feet.x,feet.y,feet.z);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,target);
                p.yBodyRot=p.getYRot();
                CorpseInspectionContext.remember(p,display,part,eye,direction);
                return;
            }
        }
        throw new AssertionError("Could not aim at "+part);
    });}
    static void run(ClientGameTestContext context,TestSingleplayerContext world){
        world.getServer().runCommand("gamemode creative @a");world.getServer().runCommand("tp @a 0.5 80 3.5 180 20");world.getServer().runCommand("mvcorpse physics mode continuous");
        context.runOnClient(c->c.getConnection().sendCommand("mvcorpse physics test-motion front"));context.waitTicks(5);
        world.getServer().runOnServer(server->{id=CorpsePhysicsCoordinator.liveViews().getFirst().display();player=server.getPlayerList().getPlayers().getFirst().getUUID();});settle(context);
        if(Boolean.getBoolean("monvhua.physicsLongTransportGameTest")){
            aim(world,"torso");
            world.getServer().runOnServer(server->{
                var p=server.getPlayerList().getPlayer(player);
                var display=(ItemDisplay)server.overworld().getEntity(id);
                var result=CorpseTransportController.start(p,display.getId(),"carry","torso");
                require(CorpseTransportController.carrying(player),"Long carry failed to start: "+result);
            });
            context.waitTicks(45);
            verifyLongTransport(context,world);
            world.getServer().runOnServer(server->CorpseTransportController.release(player));
            settle(context);
            world.getServer().runOnServer(server->{
                var display=(ItemDisplay)server.overworld().getEntity(id);
                saved=CorpsePoseRecord.data(display.getItemStack()).getCompoundOrEmpty("corpse_pose").copy();
                CorpseHistoryController.get(id).session.close();
            });
            context.waitFor(c->!CorpseResidentManager.contains(id),100);
            world.getServer().runOnServer(server->{
                var display=(ItemDisplay)server.overworld().getEntity(id);
                var data=CorpsePoseRecord.data(display.getItemStack());
                require(display.getX()>120&&CorpsePoseRecord.read(data).orElseThrow().source().equals("frozen_static"),
                        "Recovery failed to keep the corpse past 120 blocks after a completed carry");
                saved=data.getCompoundOrEmpty("corpse_pose").copy();
            });
            return;
        }
        for(String part:CorpseTransportController.LIMBS){
            aim(world,part);
            world.getServer().runOnServer(server->{var p=server.getPlayerList().getPlayer(player);var d=(ItemDisplay)server.overworld().getEntity(id);var result=CorpseTransportController.start(p,d.getId(),"drag",part);require(CorpseTransportController.carrying(player),"Drag refused "+part+": "+result);require(CorpseTransportController.part(player).equals(part),"Wrong dragged limb");require(CorpseCarryService.isCarried(d),"Carry exclusion absent");});
            context.waitTicks(16);
            world.getServer().runOnServer(server->{require(CorpseTransportController.carrying(player),"Drag released prematurely "+part);var p=server.getPlayerList().getPlayer(player);p.teleportTo(p.getX()+.3,p.getY(),p.getZ());});context.waitTicks(12);
            world.getServer().runOnServer(server->{var p=server.getPlayerList().getPlayer(player);CorpseCarryService.handle(p,-1,true);require(!CorpseTransportController.carrying(player),"Release retained ownership");});settle(context);
        }
        aim(world,"torso");
        world.getServer().runOnServer(server->{var p=server.getPlayerList().getPlayer(player);var d=(ItemDisplay)server.overworld().getEntity(id);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.STICK));CorpseTransportController.start(p,d.getId(),"carry","torso");require(!CorpseTransportController.carrying(player),"Occupied hands accepted");p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);});
        // Exercise actual C2S codec and registered receiver for the carry action.
        int[] target={0};double[] before={0};world.getServer().runOnServer(server->{target[0]=server.overworld().getEntity(id).getId();before[0]=position("torso").y;});
        context.runOnClient(c->net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.kuilunfuzhe.monvhua.features.forensics.network.ForensicPackets.CarryRequest(target[0],false,"carry","torso")));
        context.waitTicks(4);world.getServer().runOnServer(server->require(CorpseTransportController.mode(player).equals("carry"),"Carry packet did not start"));
        context.waitTicks(65);world.getServer().runOnServer(server->{require(CorpseTransportController.carrying(player),"Carry stopped");require(position("torso").y>before[0]+.5,"Carry did not lift");});context.runOnClient(c->{c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);c.player.setXRot(15);});context.waitTicks(4);context.takeScreenshot("physics-g7-carry");context.runOnClient(c->c.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        world.getServer().runOnServer(server->{var e=CorpseHistoryController.get(id);e.manual=true;e.session.setPaused(true);});context.waitTicks(4);
        world.getServer().runOnServer(server->{require(!CorpseTransportController.carrying(player),"Frozen object still follows player");var e=CorpseHistoryController.get(id);require(e.session.paused(),"Freeze lost");e.manual=false;e.session.setPaused(false);});settle(context);
        aim(world,"torso");world.getServer().runOnServer(server->{var p=server.getPlayerList().getPlayer(player);var d=(ItemDisplay)server.overworld().getEntity(id);String result=CorpseTransportController.start(p,d.getId(),"drag","torso");require(CorpseTransportController.LIMBS.contains(CorpseTransportController.part(player)),"Torso automatic limb failed: "+result);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.STICK));});context.waitTicks(3);
        world.getServer().runOnServer(server->require(!CorpseTransportController.carrying(player),"Changed hands retained carry"));settle(context);
        world.getServer().runOnServer(server->{var d=(ItemDisplay)server.overworld().getEntity(id);require(!CorpsePhysicsCoordinator.pending(d),"Released body remains locked");saved=CorpsePoseRecord.data(d.getItemStack()).getCompoundOrEmpty("corpse_pose").copy();});
        context.takeScreenshot("physics-g7-released");
        try{java.nio.file.Files.writeString(PhysicsPreviewClient.instance.directory().getParent().resolve("physics-g7-test.txt"),"PASS four limb drag/release, carry C2S, lift, freeze/detach, occupied hands, automatic limb selection and settled commit\n");}catch(java.io.IOException e){throw new AssertionError(e);}
    }
    private static void verifyLongTransport(ClientGameTestContext context,TestSingleplayerContext world){
        var entry=CorpseHistoryController.get(id);
        var initialSession=entry.session;
        var initial=position("torso");
        var startTick=entry.last();
        for(int i=0;i<130;i++){
            world.getServer().runOnServer(server->{
                require(CorpseTransportController.carrying(player),"Long carry released: "+CorpsePhysicsCoordinator.status());
                var p=server.getPlayerList().getPlayer(player);
                var level=server.overworld();
                var center=BlockPos.containing(p.getX(),79,p.getZ());
                for(var pos:BlockPos.betweenClosed(center.offset(-4,0,-5),center.offset(6,0,5))){
                    if(level.hasChunkAt(pos)&&!level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.STONE))
                        level.setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                }
                if(!CorpseResidentManager.relocating(id))p.teleportTo(p.getX()+1.1,p.getY(),p.getZ());
            });
            context.waitTicks(8);
        }
        world.getServer().runOnServer(server->{
            require(CorpseHistoryController.get(id)==entry&&entry.session!=initialSession,"Long carry lost its history or did not rebase");
            require(entry.first()<=startTick&&position("torso").x-initial.x>120,"Long carry did not cross the old boundary");
            var display=(ItemDisplay)server.overworld().getEntity(id);
            require(display!=null&&display.position().distanceTo(position("torso"))<2,"Carrier did not follow long carry");
        });
    }
    static void verifyReload(ClientGameTestContext c,TestSingleplayerContext w){c.waitTicks(10);w.getServer().runOnServer(server->{var d=(ItemDisplay)server.overworld().getEntity(id);require(d!=null&&saved.equals(CorpsePoseRecord.data(d.getItemStack()).getCompoundOrEmpty("corpse_pose")),"Transport pose failed reload");require(!CorpseTransportController.carrying(player)&&!CorpseResidentManager.contains(id),"Reload retained transport/native session");});}
}
