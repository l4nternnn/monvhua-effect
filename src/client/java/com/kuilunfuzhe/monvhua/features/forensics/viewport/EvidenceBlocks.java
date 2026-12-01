package com.kuilunfuzhe.monvhua.features.forensics.viewport;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;

/** Small immutable block scene, independent of live chunks and block-entity contents. */
public final class EvidenceBlocks implements EvidenceEnvironmentLayer {
    private record Block(BlockState state,Vec3 offset) {}
    private final List<Block> blocks;
    private final List<AABB> occluders;
    private final AABB bounds;
    private final long revision;
    private EvidenceBlocks(CompoundTag snapshot) {
        revision=snapshot.getLongOr("revision",0);
        List<Block> entries=new ArrayList<>();List<AABB> shapes=new ArrayList<>();AABB extent=null;
        for(var element:snapshot.getListOrEmpty("blocks")) {
            if(entries.size()>=128)break;
            if(!(element instanceof CompoundTag entry)||!entry.contains("state"))continue;
            var state=BlockState.CODEC.parse(NbtOps.INSTANCE,entry.get("state")).result().orElse(Blocks.AIR.defaultBlockState());
            // Fluid and dynamic block-entity renderers require a dedicated snapshot adapter.
            if(state.getRenderShape()!=RenderShape.MODEL)continue;
            Vec3 offset=new Vec3(entry.getDoubleOr("x",0),entry.getDoubleOr("y",0),entry.getDoubleOr("z",0));
            if(!Double.isFinite(offset.lengthSqr())||offset.lengthSqr()>25)continue;
            entries.add(new Block(state,offset));
            AABB box=new AABB(offset,offset.add(1,1,1));extent=extent==null?box:extent.minmax(box);
            if(state.canOcclude())for(AABB shape:state.getShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO).toAabbs())shapes.add(shape.move(offset));
        }
        blocks=List.copyOf(entries);occluders=List.copyOf(shapes);bounds=extent==null?new AABB(0,0,0,0,0,0):extent;
    }
    public static EvidenceBlocks read(CompoundTag snapshot){return snapshot.contains("blocks")?new EvidenceBlocks(snapshot):null;}
    @Override public long revision(){return revision;}
    @Override public AABB bounds(){return bounds;}
    @Override public boolean occludes(Vec3 from,Vec3 to){return occluders.stream().anyMatch(b->b.contains(from)||b.clip(from,to).isPresent());}
    @Override public void render(PoseStack matrices,MultiBufferSource.BufferSource consumers){
        var manager=Minecraft.getInstance().getBlockRenderer();
        for(Block block:blocks){
            matrices.pushPose();matrices.translate(block.offset.x,block.offset.y,block.offset.z);
            manager.renderSingleBlock(block.state,matrices,consumers,15728880,OverlayTexture.NO_OVERLAY);
            matrices.popPose();
        }
    }
}
