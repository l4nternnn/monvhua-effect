package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument;
import com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.component.CustomData;
import org.joml.Matrix4f;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static net.minecraft.commands.Commands.*;

/** Deliberately administrator-only, local files only, opt-in development operation. */
public final class CorpsePoseCommands {
    private CorpsePoseCommands() {}
    public static void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher,access,environment)->dispatcher.register(commands()));
    }
    static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> commands(){
            // This root also hosts ordinary players' private evidence commands. Gate each admin branch.
            var root=literal("mvcorpse");
            root.then(literal("create-test").requires(s->s.hasPermission(2)).executes(c->createTest(c.getSource())));
            root.then(literal("samples").requires(s->s.hasPermission(2)).executes(c->samples(c.getSource())));
            for(String action:new String[]{"status","verify","clear"})root.then(literal(action).requires(s->s.hasPermission(2)).then(argument("target",EntityArgument.entity()).executes(c->
                    execute(c.getSource(),EntityArgument.getEntity(c,"target"),action,""))));
            root.then(literal("apply").requires(s->s.hasPermission(2)).then(argument("target",EntityArgument.entity()).then(argument("filename",StringArgumentType.string()).executes(c->
                    execute(c.getSource(),EntityArgument.getEntity(c,"target"),"apply",StringArgumentType.getString(c,"filename"))))));
        return root;
    }
    private static int samples(CommandSourceStack source) {
        try {
            if(!Boolean.getBoolean("monvhua.physicsCorpseDebug"))throw new IllegalArgumentException("文件导入开发开关关闭：runClient -PphysicsCorpseDebug=true；自动物理试验用 /mvcorpse physics test");
            Path dir=FabricLoader.getInstance().getConfigDir().resolve("simplephysics-corpses");Files.createDirectories(dir);
            for(String name:new String[]{"floor","slab","stairs"})try(var in=CorpsePoseCommands.class.getResourceAsStream("/assets/monvhua/physics_preview/fixtures/"+name+".json")) {
                if(in==null)throw new IllegalArgumentException("Missing sample "+name);
                try{Files.write(dir.resolve(name+".json"),in.readAllBytes(),StandardOpenOption.CREATE_NEW);}
                catch(FileAlreadyExistsException existing){/* Keep local edits. */}
            }
            source.sendSuccess(()->Component.literal("服务端样例目录："+dir.toAbsolutePath()+"（未覆盖已有文件）"),false);return 1;
        }catch(Exception e){source.sendFailure(Component.literal(e.getMessage()));return 0;}
    }
    private static int createTest(CommandSourceStack source) {
        if(!Boolean.getBoolean("monvhua.physicsCorpseDebug")){source.sendFailure(Component.literal("文件导入开发开关关闭：runClient -PphysicsCorpseDebug=true；自动物理试验请用 /mvcorpse physics test"));return 0;}
        return createPhysicsTest(source)==null?0:1;
    }
    public static ItemDisplay createPhysicsTest(CommandSourceStack source) {
        try {
            var player=source.getPlayerOrException();var world=source.getLevel();
            var direction=player.getViewVector(1);var pos=player.position().add(new net.minecraft.world.phys.Vec3(direction.x,0,direction.z).normalize().scale(2));
            var hit=world.clip(new net.minecraft.world.level.ClipContext(pos.add(0,2,0),pos.add(0,-4,0),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,player));
            if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||hit.getDirection()!=net.minecraft.core.Direction.UP)throw new IllegalArgumentException("前方没有测试地面");
            var display=net.minecraft.world.entity.EntityType.ITEM_DISPLAY.create(world,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if(display==null)throw new IllegalStateException("Cannot create display");
            display.setPos(hit.getLocation().add(0,.01,0));display.addTag("monvhua_physics_test");
            var stack=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SCRAP);
            stack.set(DataComponents.ITEM_MODEL,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monvhua","combined_body"));
            var n=new CompoundTag();n.putString("arm_model","slim");stack.set(DataComponents.CUSTOM_DATA,CustomData.of(n));display.setItemStack(stack);
            var interaction=new Interaction(net.minecraft.world.entity.EntityType.INTERACTION,world);interaction.setPos(display.position());
            if(!world.addFreshEntity(display))throw new IllegalStateException("Display spawn rejected");
            if(!world.addFreshEntity(interaction)){display.discard();throw new IllegalStateException("Interaction spawn rejected");}
            BodyPartManager.DISPLAY_TO_INTERACTION.put(display.getUUID(),interaction.getUUID());
            BodyPartManager.INTERACTION_TO_DISPLAY.put(interaction.getUUID(),display.getUUID());Forensics.link(display,interaction);
            var store=ForensicStore.get(source.getServer());String id=store.freeze(java.util.UUID.randomUUID(),"[物理调试] 合成测试尸体",world.dimension().location().toString(),world.getGameTime(),display.getX(),display.getY(),display.getZ(),"imported_debug_fixture");
            CompoundTag binding=new CompoundTag();binding.putString("id",id);binding.putString("part","all");Forensics.setBinding(stack,binding);display.setItemStack(stack);Forensics.claim(display);CorpseGeometrySync.update(display);
            source.sendSuccess(()->Component.literal("已创建 slim 测试载体 "+display.getUUID()+"（合成测试绑定，不是真实死亡记录）"),false);return display;
        }catch(Exception e){source.sendFailure(Component.literal(e.getMessage()));return null;}
    }
    private static int execute(CommandSourceStack source,net.minecraft.world.entity.Entity entity,String action,String file) {
        try {
            if(entity instanceof Interaction i) {
                var id=BodyPartManager.INTERACTION_TO_DISPLAY.get(i.getUUID());entity=id==null?null:source.getLevel().getEntity(id);
            }
            if(!(entity instanceof ItemDisplay display))throw new IllegalArgumentException("请选择单一尸体 display 或 interaction");
            if(action.equals("status")||action.equals("verify")) {
                var data=CorpsePoseRecord.data(display.getItemStack());var pose=CorpsePoseRecord.read(data);
                source.sendSuccess(()->Component.literal("corpse_pose="+pose.map(p->p.source()+" revision="+p.revision()+" "+p.armModel()+" scale="+p.scale()).orElse(data.contains(CorpsePoseRecord.KEY)?"invalid (legacy fallback)":"legacy")
                        +" | clear="+CorpsePoseGeometry.clear(source.getLevel(),display,data,display.position())
                        +" | support="+CorpsePoseGeometry.supported(source.getLevel(),display,data,display.position())),false);return 1;
            }
            if(!Boolean.getBoolean("monvhua.physicsCorpseDebug"))throw new IllegalArgumentException("开发开关关闭：添加 JVM 参数 -Dmonvhua.physicsCorpseDebug=true 后重启");
            validateTarget(display);
            var old=CorpsePoseRecord.data(display.getItemStack());CompoundTag next=old.copy();
            long revision=Math.addExact(old.getLongOr("corpse_pose_revision",0),1);
            if(action.equals("apply")) {
                validateNeutral(display,old);
                var document=read(file);
                var record=CorpsePoseRecord.imported(document,revision,old.getStringOr("arm_model","slim"));
                next.putFloat("corpse_scale",record.scale());next.put(CorpsePoseRecord.KEY,record.encode());
                CorpsePoseService.validateGeometry(display,next,display.position());
            } else next.remove(CorpsePoseRecord.KEY);
            next.putLong("corpse_pose_revision",revision);
            var bounds=CorpseGeometrySync.bounds(CorpseGeometrySync.placement(display,next),next);
            if(bounds==null)throw new IllegalArgumentException("Invalid geometry");
            // All validation finishes before the tracked stack and interaction bounds are committed.
            CorpsePoseService.commitStatic(display,next);
            var stack=display.getItemStack();
            var store=ForensicStore.get(source.getServer());var corpse=store.corpse(Forensics.binding(stack).getStringOr("id",""));
            if(action.equals("apply")&&!corpse.contains("initial_debug_pose"))corpse.put("initial_debug_pose",next.getCompoundOrEmpty(CorpsePoseRecord.KEY).copy());
            corpse.putLong("last_pose_revision",revision);corpse.putString("last_pose_operation",action);store.setDirty();
            source.sendSuccess(()->Component.literal("已"+(action.equals("apply")?"应用 imported_debug 静态姿态":"恢复旧姿态")+"，revision="+revision),true);return 1;
        }catch(Exception e){source.sendFailure(Component.literal("尸体姿态："+e.getMessage()));return 0;}
    }
    public static void validateTarget(ItemDisplay display) {
        if(!display.getTags().contains("monvhua_physics_test"))throw new IllegalArgumentException("仅允许 monvhua_physics_test 测试载体");
        if(!(display.level() instanceof ServerLevel world)||!Forensics.hasBinding(display.getItemStack())
                ||!Forensics.binding(display.getItemStack()).getStringOr("part","").equals("all")
                ||!Forensics.valid(world,display.getItemStack(),display.getUUID().toString()))throw new IllegalArgumentException("不是有效完整尸体绑定");
        if(!net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("monvhua","combined_body").equals(display.getItemStack().get(DataComponents.ITEM_MODEL)))throw new IllegalArgumentException("需要完整标准身体模型");
        var id=BodyPartManager.DISPLAY_TO_INTERACTION.get(display.getUUID());
        if(id==null||!(world.getEntity(id) instanceof Interaction))throw new IllegalArgumentException("交互实体尚未加载");
        if(com.kuilunfuzhe.monvhua.features.forensics.physics.CorpsePhysicsCoordinator.pending(display))throw new IllegalArgumentException("姿态正在生成，请稍候");
        if(CorpseCarryService.isCarried(display))throw new IllegalArgumentException("搬运/恢复期间不可修改姿态");
    }
    private static void validateNeutral(ItemDisplay display,CompoundTag n) {
        if(display.getItemTransform()!=net.minecraft.world.item.ItemDisplayContext.NONE
                ||!CorpseDisplayAccessor.monvhua$transform(display.getEntityData()).getMatrix().equals(new Matrix4f(),1e-5f)
                ||display.getXRot()!=0)throw new IllegalArgumentException("仅支持中性 display transform、pitch=0、item_display=none 的测试载体；旧载体未被改写");
        if(!com.kuilunfuzhe.monvhua.features.physics_preview.CorpseScale.supported(n.getFloatOr("corpse_scale",1))||n.getStringOr("body_pose_mode","").equals("true_skeletal"))throw new IllegalArgumentException("仅支持 0.5–2.0 整体倍率，不支持 true_skeletal");
        for(String key:n.keySet())if(key.startsWith("pose_")||key.startsWith("bend_")) {
            float expected=key.endsWith("_scale")?1:0;
            if(n.getFloatOr(key,Float.NaN)!=expected)throw new IllegalArgumentException("存在非中性旧姿态："+key);
        }
    }
    public static PhysicsPoseDocument read(String filename) throws java.io.IOException {
        if(!filename.matches("[A-Za-z0-9_-]+\\.json"))throw new IllegalArgumentException("仅允许目录内的 JSON 文件名");
        Path dir=FabricLoader.getInstance().getConfigDir().resolve("simplephysics-corpses");Files.createDirectories(dir);
        Path base=dir.toRealPath(),file=base.resolve(filename).toRealPath();
        if(!file.getParent().equals(base)||!Files.isRegularFile(file)||Files.size(file)>256*1024)throw new IllegalArgumentException("文件路径或大小不合法");
        try(var in=Files.newInputStream(file)){byte[] bytes=in.readNBytes(256*1024+1);if(bytes.length>256*1024)throw new IllegalArgumentException("文件过大");return PhysicsPoseDocument.parse(new String(bytes,StandardCharsets.UTF_8));}
    }
}
