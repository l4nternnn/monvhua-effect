package com.kuilunfuzhe.monvhua.features.forensics.blood;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.forensics.network.BloodTracePackets;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;
import java.util.*;

public final class BloodTraceService {
    private static final Set<ItemDisplay> SOURCES = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<UUID> CARRIED = new HashSet<>();
    private static final Map<UUID, Vec3> LAST_DRIP = new HashMap<>();
    private static final Map<UUID, Long> LAST_DRIP_TIME = new HashMap<>();
    private static final Map<UUID, Double> DRIP_DISTANCE = new HashMap<>();
    private static long lastError;
    private static long lastCapacityWarning;
    private static int validationCursor;
    private BloodTraceService() {}
    public static long now(MinecraftServer server) { return server.overworld().getGameTime(); }
    public static void safe(Runnable work) {
        try { work.run(); } catch (RuntimeException error) {
            long time = System.nanoTime();
            if (time - lastError > 5_000_000_000L) { lastError = time; LoggerFactory.getLogger("monvhua-blood").error("Blood effect failed; normal combat/corpse processing continues", error); }
        }
    }
    public static void initialize() {
        com.kuilunfuzhe.monvhua.features.forensics.butterfly.BloodButterflyService.initialize();
        BloodTracePackets.register();
        com.kuilunfuzhe.monvhua.features.forensics.network.BodyStainPackets.initialize();
        com.kuilunfuzhe.monvhua.features.forensics.cleaning.CleaningCommands.initialize();
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> { if (entity instanceof ItemDisplay display) track(display); });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> { if (entity instanceof ItemDisplay display) SOURCES.remove(display); });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> { BloodVisibility.reset(); BloodMotionEvidenceService.reset(); SOURCES.clear(); CARRIED.clear(); LAST_DRIP.clear(); validationCursor = 0; lastError = 0; lastCapacityWarning = 0; });
        ServerTickEvents.END_SERVER_TICK.register(server -> safe(() -> {
            if (BloodRules.generating() && server.getTickCount() % 10 == 0) {
                for (ItemDisplay display : List.copyOf(SOURCES)) {
                    if (display.isRemoved()) { SOURCES.remove(display); continue; }
                    safe(() -> pool(display));
                }
            }
            if (server.getTickCount() % 20 == 0) for (ServerLevel world : server.getAllLevels()) {
                var store = BloodTraceStore.get(world); List<Long> keys = new ArrayList<>(store.chunkKeys()); Collections.sort(keys);
                if (!keys.isEmpty()) {
                    long key = keys.get(Math.floorMod(validationCursor, keys.size())); ChunkPos chunk = new ChunkPos(key);
                    if (world.hasChunk(chunk.x, chunk.z)) store.chunk(key).stream().map(e -> e.patch().pos()).distinct().toList().forEach(p -> validate(world, p));
                }
            }
            if (server.getTickCount() % 20 == 0) validationCursor++;
            BloodTracePackets.tick(server);
        }));
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            var target = Commands.argument("to", BlockPosArgument.blockPos());
            for (boolean preview : new boolean[]{true, false}) {
                target.then(Commands.literal(preview ? "preview" : "confirm").executes(c -> clear(
                        c.getSource().getLevel(), BlockPosArgument.getBlockPos(c, "from"),
                        BlockPosArgument.getBlockPos(c, "to"), preview, c.getSource())));
            }
            var nearby=Commands.argument("radius",IntegerArgumentType.integer(0,2048));
            for(boolean preview:new boolean[]{true,false})nearby.then(Commands.literal(preview?"preview":"confirm").executes(c->{
                var center=BlockPos.containing(c.getSource().getPosition());int radius=IntegerArgumentType.getInteger(c,"radius");
                return clear(c.getSource().getLevel(),center.offset(-radius,-radius,-radius),center.offset(radius,radius,radius),preview,c.getSource());
            }));
            dispatcher.register(Commands.literal("monvhua-blood").requires(s -> s.hasPermission(2))
                    .then(Commands.literal("clear").then(Commands.argument("from", BlockPosArgument.blockPos()).then(target))
                            .then(Commands.literal("near").then(nearby))));
        });
    }

    private static int clear(ServerLevel world, BlockPos from, BlockPos to, boolean preview, net.minecraft.commands.CommandSourceStack source) {
        var before=BloodTraceStore.get(world).entries();
        int count = BloodTraceStore.get(world).clear(from, to, preview);
        if(!preview)discardOrphans(world,before);
        source.sendSuccess(() -> Component.literal((preview ? "将清除" : "已清除") + count + " 个血迹补丁"), false); return count;
    }
    public static void track(ItemDisplay display) { if (Forensics.hasBinding(display.getItemStack())) {SOURCES.add(display);com.kuilunfuzhe.monvhua.features.forensics.network.BodyStainPackets.track(display);} }
    public static void beginPhysicsMove(ItemDisplay display) {
        CARRIED.add(display.getUUID());LAST_DRIP.put(display.getUUID(),display.position());
        LAST_DRIP_TIME.put(display.getUUID(),now(display.level().getServer()));DRIP_DISTANCE.put(display.getUUID(),0.0);SOURCES.remove(display);
    }
    public static void physicsMoved(ItemDisplay display,Vec3 previous,Vec3 current,ServerPlayer operator){
        safe(()->{
            if(!CARRIED.contains(display.getUUID()))return;
            var config=ForensicConfig.current.transfer;long time=now(operator.getServer());
            double distance=DRIP_DISTANCE.getOrDefault(display.getUUID(),0.0)+previous.distanceTo(current);DRIP_DISTANCE.put(display.getUUID(),distance);
            long elapsed=time-LAST_DRIP_TIME.getOrDefault(display.getUUID(),time);
            if(!config.enabled||!config.corpseDrips||time%config.sampleTicks!=0||elapsed<config.dripMinTicks)return;
            if(distance<config.dripDistance&&elapsed<config.stationaryDripTicks)return;
            LAST_DRIP_TIME.put(display.getUUID(),time);DRIP_DISTANCE.put(display.getUUID(),0.0);drip(display,current,operator);
        });
    }
    public static void beginCarry(ItemDisplay display, ServerPlayer carrier) {
        CARRIED.add(display.getUUID());
        LAST_DRIP.put(display.getUUID(), display.position());
        LAST_DRIP_TIME.put(display.getUUID(), now(display.level().getServer()));
        DRIP_DISTANCE.put(display.getUUID(), 0.0);
        SOURCES.remove(display);
        BloodTransferService.contact(display, carrier);
    }
    public static void endCarry(ItemDisplay display, ServerPlayer carrier) {
        CARRIED.remove(display.getUUID()); LAST_DRIP.remove(display.getUUID());
        LAST_DRIP_TIME.remove(display.getUUID()); DRIP_DISTANCE.remove(display.getUUID());
        track(display);
    }
    public static void moved(ItemDisplay display, Vec3 previous, Vec3 current, ServerPlayer carrier) {
        if (!CARRIED.contains(display.getUUID())) return;
        var config = ForensicConfig.current.transfer; long time = now(carrier.getServer());
        double distance = DRIP_DISTANCE.getOrDefault(display.getUUID(), 0.0) + previous.distanceTo(current);
        DRIP_DISTANCE.put(display.getUUID(), distance);
        long elapsed = time - LAST_DRIP_TIME.getOrDefault(display.getUUID(), time);
        if (time % 100 == 0) BloodTransferService.contact(display, carrier);
        if (!config.enabled || !config.corpseDrips || time % config.sampleTicks != 0 || elapsed < config.dripMinTicks) return;
        if (distance < config.dripDistance && elapsed < config.stationaryDripTicks) return;
        // Attempt time is consumed even without a valid surface. Never replay missed drops later.
        LAST_DRIP_TIME.put(display.getUUID(), time); DRIP_DISTANCE.put(display.getUUID(), 0.0);
        safe(() -> drip(display, com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseGeometry.bloodOrigin(display), carrier));
    }
    private static void drip(ItemDisplay display, Vec3 current, ServerPlayer carrier) {
        if (!(display.level() instanceof ServerLevel world) || carrier == null || !BloodRules.generating()) return;
        if (!Forensics.valid(world, display.getItemStack(), display.getUUID().toString())) return;
        CompoundTag binding = Forensics.binding(display.getItemStack());
        String id = binding.getStringOr("id", ""), part = budgetPart(display, binding.getStringOr("part", "all"));
        CompoundTag corpse = ForensicStore.get(world.getServer()).corpse(id), ledger = corpse.getCompoundOrEmpty("blood");
        if (!BloodRules.active(ledger, now(world.getServer())) || BloodRules.remaining(ledger, part) <= 0) return;
        var landing = BloodSurfaceProjection.cast(world, current.add(0, .15, 0), current.add(0, -ForensicConfig.current.transfer.maxDropDistance, 0), display);
        if (landing == null || landing.getDirection() != Direction.UP) return;
        int amount = Math.min(1, BloodRules.remaining(ledger, part));
        BloodPatch patch = BloodSurfaceProjection.impact(landing, .045f, new Random().nextLong());
        CompoundTag sites = ledger.getCompoundOrEmpty("drip_sites");
        String key = world.dimension().location() + "/" + part + "/" + patch.pos().asLong() + "/" + (int)(patch.u() * 4) + "/" + (int)(patch.v() * 4);
        if (!sites.contains(key) && sites.keySet().size() >= 256) return;
        CompoundTag site = sites.getCompoundOrEmpty(key); int used = site.getIntOr("used", 0);
        if (used >= 4) return;
        String event = site.getStringOr("event", UUID.randomUUID().toString());
        if (!site.contains("patch")) site.put("patch", patch.write());
        BloodPatch original = BloodPatch.read(site.getCompoundOrEmpty("patch"));
        BloodPatch drop = new BloodPatch(original.id(), original.pos(), original.face(), original.u(), original.v(), .045f + used * .01f, 2, original.seed(), used + 1);
        if (submit(world, new BloodTraceStore.Entry(drop, id, event, world.getBlockState(patch.pos()).toString(), false))) {
            BloodRules.consume(ledger, part, amount);
            BloodTransferService.deposit(world.getServer(), event, corpse.getStringOr("id", "mixed"), amount);
            site.putString("event", event); site.putInt("used", used + 1); sites.put(key, site); ledger.put("drip_sites", sites);
            ForensicStore.get(world.getServer()).setDirty();
            LAST_DRIP.put(display.getUUID(), current);
        }
    }
    public static void validate(ServerLevel world, BlockPos pos) {
        if (!world.hasChunkAt(pos)) return;
        var store = BloodTraceStore.get(world);
        var before=List.copyOf(store.at(pos));
        for (var entry : before) if (!BloodSurfaceProjection.supported(world, pos)
                || !world.getBlockState(pos).toString().equals(entry.support())) store.remove(entry.patch().id());
        discardOrphans(world,before);
    }
    private static void discardOrphans(ServerLevel world,Collection<BloodTraceStore.Entry> candidates){
        var traces=BloodTraceStore.get(world);var events=new HashSet<String>();
        for(var e:candidates)if(traces.entry(e.patch().id())==null)events.add(e.event());
        if(events.isEmpty())return;
        for(var e:traces.entries())events.remove(e.event());
        for(String event:events)BloodTransferStore.get(world.getServer()).discard(event);
    }
    public static void blockChanged(ServerLevel world, BlockPos pos) { safe(() -> validate(world, pos)); }
    public static boolean submit(ServerLevel world, BloodTraceStore.Entry entry) {
        boolean accepted = BloodTraceStore.get(world).submit(entry);
        if (!accepted && System.nanoTime() - lastCapacityWarning > 30_000_000_000L) {
            lastCapacityWarning = System.nanoTime();
            LoggerFactory.getLogger("monvhua-blood").warn("Blood trace capacity reached or stale update rejected in {}; existing evidence retained", world.dimension().location());
        }
        return accepted;
    }
    /** Immediate cosmetic feedback plus a bounded evidence drop at the actual struck joint. */
    public static void jointCut(ItemDisplay display,Vec3 position,String part,String attack){
        safe(()->{
            if(!(display.level() instanceof ServerLevel world)||!BloodRules.generating()
                    ||!Forensics.valid(world,display.getItemStack(),display.getUUID().toString()))return;
            world.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x9e1020,1.1f),position.x,position.y,position.z,16,.06,.08,.06,.02);
            world.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x530714,.8f),position.x,position.y-.08,position.z,10,.035,.10,.035,.01);
            var store=ForensicStore.get(world.getServer());String id=Forensics.binding(display.getItemStack()).getStringOr("id","");
            var corpse=store.corpse(id);var ledger=corpse.getCompoundOrEmpty("blood");
            // Feedback never replenishes the finite blood ledger, including legacy/dried corpses.
            if(!BloodRules.active(ledger,now(world.getServer())))return;
            int impact=ledger.getIntOr("impact_remaining",0);if(impact<=0&&BloodRules.remaining(ledger,part)<=0)return;
            var landing=BloodSurfaceProjection.cast(world,position.add(0,.03,0),position.add(0,-ForensicConfig.current.transfer.maxDropDistance,0),display);
            if(landing==null)return;
            var patch=BloodSurfaceProjection.impact(landing,.065f,attack.hashCode());
            if(submit(world,new BloodTraceStore.Entry(patch,id,attack,world.getBlockState(patch.pos()).toString(),false))){
                if(impact>0)ledger.putInt("impact_remaining",impact-1);else BloodRules.consume(ledger,part,1);
                BloodTransferService.deposit(world.getServer(),attack,id,1);store.setDirty();
            }
        });
    }
    public static void hit(ServerPlayer victim, Entity attacker, Entity direct, boolean melee, WeaponProfiles.Selection selection, CompoundTag hit) {
        safe(() -> impact(victim, attacker, direct, melee, selection, hit));
    }
    private static void impact(ServerPlayer victim, Entity attacker, Entity direct, boolean melee, WeaponProfiles.Selection selection, CompoundTag hit) {
        if (!BloodRules.generating()) return;
        var forensic = ForensicStore.get(victim.getServer()); CompoundTag life = forensic.life(victim.getUUID());
        CompoundTag ledger = BloodRules.ledger(life);
        double factor = BloodRules.factor(selection, hit.getStringOr("kinds", "unknown"));
        hit.putInt("blood_schema", 1); hit.putBoolean("external_bleeding", factor > 0); hit.putDouble("bleeding_factor", factor);
        hit.putString("impact_precision", "unknown"); hit.putString("direction_precision", "unknown");
        if (factor <= 0) { forensic.setDirty(); return; }
        long time = now(victim.getServer());
        if (ledger.getStringOr("last_hit", "").equals(hit.getStringOr("id", ""))) return;
        ledger.putString("last_hit", hit.getStringOr("id", ""));
        BloodRules.remember(ledger, hit, time); forensic.setDirty();
        if (!BodyHitGeometry.normalGravity(GravityMagic.getSurfaceGravityDirection(victim))) return;
        Vec3 origin = victim.position().add(0, victim.getBbHeight() * .55, 0);
        Vec3 direction = Vec3.ZERO;
        if (direct instanceof Projectile projectile) {
            direction = projectile instanceof ProjectileEvidence evidence ? evidence.monvhua$impactVelocity() : projectile.getDeltaMovement();
            var point = victim.getBoundingBox().clip(projectile.position(), projectile.position().add(direction));
            if (point.isPresent()) { origin = point.get(); hit.putString("impact_precision", "approximate"); }
        } else if (melee && attacker != null) {
            var point = victim.getBoundingBox().clip(attacker.getEyePosition(), attacker.getEyePosition().add(attacker.getViewVector(1).scale(6)));
            if (point.isPresent()) { origin = point.get(); hit.putString("impact_precision", "approximate"); }
            direction = origin.subtract(attacker.getEyePosition());
        }
        if (!Double.isFinite(direction.lengthSqr()) || direction.lengthSqr() < .0001) return;
        direction = direction.normalize();
        hit.putDouble("impact_x", origin.x); hit.putDouble("impact_y", origin.y); hit.putDouble("impact_z", origin.z);
        hit.putDouble("travel_x", direction.x); hit.putDouble("travel_y", direction.y); hit.putDouble("travel_z", direction.z);
        hit.putString("direction_precision", "approximate");
        int cost = BloodRules.impactCost(hit.getFloatOr("amount", 0), factor, ledger.getIntOr("impact_remaining", 0));
        if (cost == 0) return;
        if (melee && attacker instanceof ServerPlayer actor && BloodTransferService.generating() && ForensicConfig.current.transfer.weaponStains) {
            AttackContexts.Attack context = AttackContexts.current(actor.getUUID());
            net.minecraft.world.item.ItemStack weapon = context != null ? context.original() : actor.getWeaponItem();
            cost -= WeaponBloodDeposits.contact(actor, weapon, life, hit, false);
        }
        ServerLevel world = (ServerLevel) victim.level(); long seed = new Random().nextLong(); Random random = new Random(seed);
        hit.putLong("blood_seed", seed); hit.putInt("blood_rule_version", 1);
        String event = hit.getStringOr("id", ""); int landed = 0;
        int rays = Math.min(12, Math.max(3, cost));
        for (int i = 0; i < rays && landed < Math.min(8, cost); i++) {
            Vec3 ray = direction.add((random.nextDouble() - .5) * .9, (random.nextDouble() - .5) * .9, (random.nextDouble() - .5) * .9).normalize();
            var landing = BloodSurfaceProjection.cast(world, origin, origin.add(ray.scale(3)), victim);
            if (landing == null) continue;
            BloodPatch patch = BloodSurfaceProjection.impact(landing, .035f + cost * .003f, random.nextLong());
            if (submit(world, new BloodTraceStore.Entry(patch, life.getStringOr("id", ""), event, world.getBlockState(patch.pos()).toString(), true))) landed++;
        }
        if (landed > 0) {
            int used = Math.min(cost, landed * 3);
            ledger.putInt("impact_remaining", Math.max(0, ledger.getIntOr("impact_remaining", 0) - used));
            BloodTransferService.deposit(world.getServer(), event, life.getStringOr("id", "mixed"), used);
        }
        forensic.setDirty();
    }
    public static void death(ServerPlayer player, String corpse) {
        safe(() -> {
            if (!BloodRules.generating()) return;
            var store = ForensicStore.get(player.getServer());
            BloodRules.freeze(store.corpse(corpse), now(player.getServer()), BodyHitGeometry.normalGravity(GravityMagic.getSurfaceGravityDirection(player)));
            store.setDirty();
        });
    }
    private static String budgetPart(ItemDisplay display,String legacy){
        var pose=com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.read(com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.data(display.getItemStack()));
        if(pose.isEmpty()||pose.get().parts().size()==6)return legacy;
        var world=(ServerLevel)display.level();var ledger=ForensicStore.get(world.getServer()).corpse(Forensics.binding(display.getItemStack()).getStringOr("id","")).getCompoundOrEmpty("blood");
        return pose.get().parts().keySet().stream().filter(p->BloodRules.remaining(ledger,p)>0).sorted().findFirst().orElse(pose.get().rootPart());
    }
    private static void pool(ItemDisplay display) {
        if(com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator.simulating(display))return;
        if (CARRIED.contains(display.getUUID()) || CorpseCarryService.isCarried(display)) return;
        if (!(display.level() instanceof ServerLevel world) || world.getEntity(display.getUUID()) != display
                || !world.hasChunkAt(display.blockPosition()) || !Forensics.valid(world, display.getItemStack(), display.getUUID().toString())) return;
        CompoundTag binding = Forensics.binding(display.getItemStack());
        String id = binding.getStringOr("id", ""), part = budgetPart(display, binding.getStringOr("part", "all"));
        var forensic = ForensicStore.get(world.getServer()); CompoundTag corpse = forensic.corpse(id);
        CompoundTag ledger = corpse.getCompoundOrEmpty("blood");
        if (!BloodRules.active(ledger, now(world.getServer())) || BloodRules.remaining(ledger, part) <= 0) { SOURCES.remove(display); return; }
        // A complete carrier takes precedence; a staged split cannot spend the same shares.
        if (!part.equals("all") && !com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord.present(display.getItemStack()) && !corpse.getCompoundOrEmpty("carriers").getCompoundOrEmpty("all").isEmpty()) return;
        var origin=com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseGeometry.bloodOrigin(display);
        var landing = BloodSurfaceProjection.cast(world, origin.add(0, .05, 0), origin.add(0, -1.25, 0), display);
        if (landing == null || landing.getDirection() != Direction.UP) return;
        BlockPos anchor = landing.getBlockPos();
        String siteKey = world.dimension().location() + "/" + part + "/" + anchor.asLong();
        CompoundTag sites = ledger.getCompoundOrEmpty("sites");
        if (!sites.contains(siteKey) && sites.keySet().size() >= 128) return;
        CompoundTag site = sites.getCompoundOrEmpty(siteKey);
        int used = site.getIntOr("used", 0), cost = Math.min(4, Math.min(40 - used, BloodRules.remaining(ledger, part)));
        if (cost <= 0) return;
        if (!site.contains("event")) {
            site.putString("event", UUID.randomUUID().toString()); site.putLong("seed", new Random().nextLong());
            site.putDouble("x", landing.getLocation().x); site.putDouble("z", landing.getLocation().z);
        }
        float radius = (float) (.12 + .73 * Math.sqrt((used + cost) / 40.0));
        boolean wrote = false;
        int revision = site.getIntOr("revision", 0) + 1;
        for (BlockPos pos : BloodSurfaceProjection.poolSupports(world, anchor)) {
            float u = (float) (site.getDoubleOr("x", anchor.getX() + .5) - pos.getX());
            float v = (float) (site.getDoubleOr("z", anchor.getZ() + .5) - pos.getZ());
            if (u + radius < 0 || u - radius > 1 || v + radius < 0 || v - radius > 1) continue;
            String patchKey = "patch_" + pos.asLong();
            String patchId = site.getStringOr(patchKey, "");
            if (patchId.isEmpty()) { patchId = UUID.randomUUID().toString(); site.putString(patchKey, patchId); }
            BloodPatch patch = new BloodPatch(patchId, pos, Direction.UP, u, v, radius, 1, site.getLongOr("seed", 0), revision);
            wrote |= submit(world, new BloodTraceStore.Entry(patch, id, site.getStringOr("event", ""), world.getBlockState(pos).toString(), false));
        }
        if (wrote) {
            BloodRules.consume(ledger, part, cost); site.putInt("used", used + cost); site.putInt("revision", revision);
            BloodTransferService.deposit(world.getServer(), site.getStringOr("event", ""), corpse.getStringOr("id", "mixed"), cost);
        }
        sites.put(siteKey, site); ledger.put("sites", sites); forensic.setDirty();
    }
}
