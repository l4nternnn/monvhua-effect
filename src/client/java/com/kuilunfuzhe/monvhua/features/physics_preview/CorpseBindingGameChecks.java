package com.kuilunfuzhe.monvhua.features.physics_preview;

import com.kuilunfuzhe.monvhua.features.binding.PlayerBindingClient;
import com.kuilunfuzhe.monvhua.features.binding.PlayerBindingFeature;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseHistoryController;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseResidentManager;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

import static com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPreviewChecks.require;

final class CorpseBindingGameChecks {
    private static int command(net.minecraft.server.MinecraftServer game,
                               net.minecraft.commands.CommandSourceStack source, String value) {
        try {
            return game.getCommands().getDispatcher().execute(value, source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
            throw new AssertionError(value, error);
        }
    }

    static void run(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            var server = world.getServer();
            var fence = new BlockPos(2, 80, 2);
            UUID[] corpse = {null};
            UUID[] cowId = {null};
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0.5 80 3.5 180 20");
            server.runCommand("mvcorpse physics mode continuous");
            server.runOnServer(game -> {
                var level = game.overworld();
                for (BlockPos pos : BlockPos.betweenClosed(-8, 79, -8, 8, 79, 8)) {
                    level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
                level.setBlockAndUpdate(fence, Blocks.OAK_FENCE.defaultBlockState());
            });
            context.waitTicks(10);
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                int result = command(game, player.createCommandSourceStack().withPermission(4), "mvcorpse physics test-motion front");
                require(result == 1, "Could not create fixture: " + CorpsePhysicsCoordinator.status());
            });
            context.waitFor(c -> CorpsePhysicsCoordinator.liveViews().size() == 1, 120);
            corpse[0] = CorpsePhysicsCoordinator.liveViews().getFirst().display();
            context.waitFor(c -> {
                var entry = CorpseHistoryController.get(corpse[0]);
                return entry != null && !entry.session.frames().isEmpty() && entry.session.resting();
            }, 240);
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                var entry = CorpseHistoryController.get(corpse[0]);
                var frame = entry.session.frames().getLast();
                var root = frame.poses().get(frame.rootPart());
                var center = entry.view.origin().add(root.x(), root.y(), root.z());
                player.teleportTo(center.x, center.y + .2, center.z + 2.2);
                player.lookAt(EntityAnchorArgument.Anchor.EYES, center);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LEAD));
            });
            context.waitTicks(8);
            context.runOnClient(c -> require(PlayerBindingClient.tryBindCorpse(), "Client did not pick the settled corpse"));
            context.waitFor(c -> PlayerBindingClient.isHoldingBinding(c.player), 100);
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                var cow = EntityType.COW.create(player.level(), EntitySpawnReason.TRIGGERED);
                require(cow != null, "Could not create vanilla cow");
                cow.setPos(3, 80, 2);
                player.level().addFreshEntity(cow);
                cow.setLeashedTo(player, true);
                cowId[0] = cow.getUUID();
                player.teleportTo(2.5, 80, 4.5);
            });
            context.waitTicks(6);
            context.runOnClient(c -> c.gameMode.useItemOn(c.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(fence), Direction.SOUTH, fence, false)));
            context.waitFor(c -> !PlayerBindingClient.isHoldingBinding(c.player), 100);
            server.runOnServer(game -> {
                var level = game.overworld();
                var knots = level.getEntitiesOfClass(LeashFenceKnotEntity.class, new AABB(fence).inflate(1),
                        knot -> knot.getPos().equals(fence));
                require(knots.size() == 1, "Fence has no unique vanilla knot");
                var knot = knots.getFirst();
                var cow = (net.minecraft.world.entity.animal.Cow) level.getEntity(cowId[0]);
                require(cow.getLeashHolder() == knot, "Vanilla cow did not transfer to the corpse's knot");
                cow.dropLeash();
                require(!knot.isRemoved(), "Dropping the last vanilla leash removed a used knot");
            });
            context.waitFor(c -> !CorpseResidentManager.contains(corpse[0]), 360);
            server.runOnServer(game -> require(PlayerBindingFeature.isCorpseBound(corpse[0]),
                    "Static conversion dropped the leash"));

            server.runCommand("mvcorpse physics force " + corpse[0] + " direction 1 0 0 8");
            context.waitFor(c -> CorpseResidentManager.contains(corpse[0]), 100);
            context.waitTicks(5);
            server.runCommand("mvcorpse physics freeze " + corpse[0]);
            context.waitFor(c -> !CorpseResidentManager.contains(corpse[0]), 100);
            server.runCommand("mvcorpse physics force " + corpse[0] + " random 5");
            context.waitFor(c -> CorpseResidentManager.contains(corpse[0]), 100);
            server.runOnServer(game -> game.overworld().setBlockAndUpdate(fence, Blocks.AIR.defaultBlockState()));
            context.waitFor(c -> !PlayerBindingFeature.isCorpseBound(corpse[0]), 100);
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                require(command(game, game.createCommandSourceStack(), "mvcorpse physics force " + corpse[0] + " direction 0 0 0 5") == 0,
                        "Zero direction accepted");
                require(!game.getCommands().getDispatcher().getRoot().getChild("mvcorpse").getChild("physics")
                        .canUse(player.createCommandSourceStack().withPermission(0)), "Non-operator can use physics commands");
                var level = player.level();
                level.setBlockAndUpdate(fence, Blocks.OAK_FENCE.defaultBlockState());
                var holder = new net.minecraft.server.level.ServerPlayer(game, level,
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "BindingTestHolder"),
                        net.minecraft.server.level.ClientInformation.createDefault()) {
                    @Override public void displayClientMessage(net.minecraft.network.chat.Component message, boolean overlay) {}
                };
                holder.setPos(player.position().add(1, 0, 0));
                holder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LEAD));
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                var result = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
                        .interact(holder, level, InteractionHand.MAIN_HAND, player, null);
                require(result.consumesAction() && PlayerBindingFeature.isBoundTarget(player), "Player could not be leashed");
                result = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker()
                        .interact(holder, level, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(fence), Direction.SOUTH, fence, false));
                require(result.consumesAction() && level.getEntitiesOfClass(LeashFenceKnotEntity.class, new AABB(fence).inflate(1),
                        PlayerBindingFeature::usesKnot).size() == 1, "Player did not transfer to a vanilla knot");
            });
            context.waitFor(c -> PlayerBindingClient.isBoundTarget(c.player), 100);
            context.runOnClient(c -> c.options.keyShift.setDown(true));
            context.waitTicks(4);
            for (int click = 1; click <= 3; click++) {
                context.runOnClient(c -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                        new com.kuilunfuzhe.monvhua.network.binding.BindingPackets.StruggleC2S()));
                context.waitTicks(3);
                boolean expectedBound = click < 3;
                context.runOnClient(c -> require(PlayerBindingClient.isBoundTarget(c.player) == expectedBound,
                        "Incorrect number of attempts to escape a fence leash"));
            }
            context.runOnClient(c -> c.options.keyShift.setDown(false));
            System.out.println("PASS game binding packet, mixed vanilla knot, automatic/manual freeze, directed/random wake, fence removal, player transfer and three struggles");
        }
    }
}
