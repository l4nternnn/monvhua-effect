package com.kuilunfuzhe.monvhua.features.physics_preview;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.forensics.physics.*;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import static com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPreviewChecks.require;

/** Actual block collision sampling and static commit; distinct from the native idealized matrix. */
final class CorpseTerrainGameChecks {
    static void run(ClientGameTestContext context,TestSingleplayerContext world){
        var rows=new ArrayList<String>();
        world.getServer().runCommand("gamemode creative @a");
        for(String scene:List.of("floor","slab_platform","isolated_slab","stairs_edge","wall","corner")){
            var origin=new Vec3(.35,scene.equals("slab_platform")||scene.equals("isolated_slab")?79.5:80,.35);
            world.getServer().runOnServer(server->{
                var w=server.overworld();
                for(BlockPos p:BlockPos.betweenClosed(-5,79,-5,5,83,5))w.setBlockAndUpdate(p,p.getY()==79?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
                if(scene.equals("slab_platform"))for(BlockPos p:BlockPos.betweenClosed(-5,79,-5,5,79,5))w.setBlockAndUpdate(p,Blocks.STONE_SLAB.defaultBlockState());
                if(scene.equals("isolated_slab")){
                    for(BlockPos p:BlockPos.betweenClosed(-5,79,-5,5,79,5))w.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
                    for(BlockPos p:BlockPos.betweenClosed(-5,78,-5,5,78,5))w.setBlockAndUpdate(p,Blocks.STONE.defaultBlockState());
                    w.setBlockAndUpdate(new BlockPos(0,79,0),Blocks.STONE_SLAB.defaultBlockState());
                }
                if(scene.equals("stairs_edge"))for(int x=-1;x<=1;x++)w.setBlockAndUpdate(new BlockPos(x,80,1),Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH));
                if(scene.equals("wall")||scene.equals("corner"))for(BlockPos p:BlockPos.betweenClosed(-5,80,1,5,82,1))w.setBlockAndUpdate(p,Blocks.STONE.defaultBlockState());
                if(scene.equals("corner"))for(BlockPos p:BlockPos.betweenClosed(1,80,-5,1,82,0))w.setBlockAndUpdate(p,Blocks.STONE.defaultBlockState());
            });
            for(boolean slim:new boolean[]{false,true})for(int angle:new int[]{0,90,180,270}){
                ItemDisplay[] carrier={null};var future=new java.util.concurrent.atomic.AtomicReference<CompletableFuture<PhysicsPoseDocument>>();
                world.getServer().runOnServer(server->{
                    var player=server.getPlayerList().getPlayers().getFirst();player.setPos(.5,82,3);player.setYRot(180);player.setXRot(0);
                    carrier[0]=CorpsePoseCommands.createPhysicsTest(player.createCommandSourceStack().withPermission(4));require(carrier[0]!=null,"Terrain carrier missing");carrier[0].setPos(origin);
                    float dx=(float)Math.sin(Math.toRadians(angle)),dz=(float)Math.cos(Math.toRadians(angle));
                    var request=new CorpsePhysicsBridge.Request(slim,0,.4f,CorpseTerrainSnapshot.capture(server.overworld(),origin),new CorpsePhysicsBridge.Motion(dx*.4f,dz*.4f,dx,dz,.5f,.6f),CorpsePhysicsProfiles.F5);
                    future.set(CorpsePhysicsCoordinator.diagnosticProvider(server).solve(request));
                });
                PhysicsPoseDocument result;
                try{result=future.get().get(20,TimeUnit.SECONDS);}catch(Exception e){throw new AssertionError(scene+" initialization failed",e);}
                world.getServer().runOnServer(server->{
                    var display=carrier[0];String stage=result.outcome();
                    if(stage.equals("SETTLED")){
                        var before=display.getItemStack().copy();
                        try{
                            CorpsePoseService.applyGenerated(display,new CorpsePoseRecord(1,"generated",slim?"slim":"default",result.poses(),result.definition()),origin);
                            stage="APPLIED";var data=CorpsePoseRecord.data(display.getItemStack());
                            require(CorpsePoseGeometry.clear(server.overworld(),display,data,origin)&&CorpsePoseGeometry.supported(server.overworld(),display,data,origin),"Committed invalid terrain pose");
                        }catch(IllegalArgumentException rejected){require(net.minecraft.world.item.ItemStack.matches(before,display.getItemStack()),"Rejected terrain commit mutated item");stage="STATIC_COMMIT_REJECTED";}
                    }
                    if(scene.equals("floor")||scene.equals("slab_platform"))require(stage.equals("APPLIED"),"Flat platform regression: "+scene+" "+stage);
                    rows.add(scene+" "+(slim?"slim":"standard")+" "+angle+" solver="+result.outcome()+" host="+stage+" step="+result.step());
                    var linked=BodyPartManager.DISPLAY_TO_INTERACTION.get(display.getUUID());var interaction=linked==null?null:server.overworld().getEntity(linked);if(interaction!=null)interaction.discard();display.discard();
                });
            }
        }
        world.getServer().runOnServer(server->{for(BlockPos p:BlockPos.betweenClosed(-5,79,-5,5,83,5))server.overworld().setBlockAndUpdate(p,p.getY()==79?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());});
        try{Files.writeString(PhysicsPreviewClient.instance.directory().getParent().resolve("physics-g3-block-terrain.txt"),String.join("\n",rows)+"\n");}catch(java.io.IOException e){throw new AssertionError(e);}
    }
}
