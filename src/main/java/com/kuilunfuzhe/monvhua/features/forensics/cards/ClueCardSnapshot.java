package com.kuilunfuzhe.monvhua.features.forensics.cards;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server-constructed visible block scene with a fixed camera and legacy color-raster fallback. */
public final class ClueCardSnapshot {
    public static final int WIDTH=64,HEIGHT=48;
    public static final double RADIUS=1.5;
    private ClueCardSnapshot(){}
    public static CompoundTag capture(ServerPlayer player,Vec3 center){
        return capture(player,center,player.getEyePosition());
    }
    public static CompoundTag capture(ServerPlayer player,Vec3 center,Vec3 eye){
        if(!Double.isFinite(center.lengthSqr())||!Double.isFinite(eye.lengthSqr())||center.distanceToSqr(eye)<.0001)throw new IllegalArgumentException("记录相机位置无效");
        var world=((net.minecraft.server.level.ServerLevel)player.level());Vec3 forward=center.subtract(eye).normalize();
        Vec3 right=forward.cross(new Vec3(0,1,0));if(right.lengthSqr()<.001)right=new Vec3(1,0,0);right=right.normalize();
        Vec3 up=right.cross(forward).normalize();double distance=eye.distanceTo(center);
        double tangent=Math.min(1.8,RADIUS/Math.max(.5,distance-RADIUS*.35));
        int[] colors=new int[WIDTH*HEIGHT];int visible=0;
        var surfaces=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(int y=0;y<HEIGHT;y++)for(int x=0;x<WIDTH;x++){
            Vec3 direction=forward.add(right.scale((2*(x+.5)/WIDTH-1)*tangent)).add(up.scale((1-2*(y+.5)/HEIGHT)*tangent*HEIGHT/WIDTH)).normalize();
            Vec3 far=eye.add(direction.scale(distance+RADIUS+1));
            // Never force a chunk load along a ray, including the path before the sampled sphere.
            boolean loaded=true;for(double d=0;d<distance+RADIUS+1;d+=.5)if(!world.hasChunkAt(BlockPos.containing(eye.add(direction.scale(d))))){loaded=false;break;}
            if(!loaded)continue;
            var hit=world.clip(new ClipContext(eye,far,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));
            if(hit.getType()!=HitResult.Type.BLOCK||hit.getLocation().distanceToSqr(center)>RADIUS*RADIUS+.001)continue;
            var state=world.getBlockState(hit.getBlockPos());surfaces.putIfAbsent(hit.getBlockPos().immutable(),state);int color=state.getMapColor(world,hit.getBlockPos()).col;
            if(color==0)color=0x777777;
            float light=switch(hit.getDirection()){case UP->1f;case DOWN->.5f;case NORTH,SOUTH->.72f;case EAST,WEST->.85f;};
            int r=(int)((color>>16&255)*light),g=(int)((color>>8&255)*light),b=(int)((color&255)*light);
            colors[y*WIDTH+x]=0xff000000|(r<<16)|(g<<8)|b;visible++;
        }
        var n=new CompoundTag();n.putInt("width",WIDTH);n.putInt("height",HEIGHT);n.putIntArray("pixels",colors);
        n.putString("kind","constructed_scene_v2");
        var scene=new CompoundTag();var blocks=new net.minecraft.nbt.ListTag();int unsupported=0;
        // Only ray-visible blocks enter the projection, never the complete surrounding volume.
        for(var entry:surfaces.entrySet()){
            if(entry.getValue().getRenderShape()!=net.minecraft.world.level.block.RenderShape.MODEL){unsupported++;continue;}
            var block=new CompoundTag();var pos=entry.getKey();block.putDouble("x",pos.getX()-center.x);block.putDouble("y",pos.getY()-center.y);block.putDouble("z",pos.getZ()-center.z);
            net.minecraft.world.level.block.state.BlockState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,entry.getValue()).result().ifPresent(state->block.put("state",state));
            if(block.contains("state"))blocks.add(block);
        }
        scene.put("blocks",blocks);scene.putLong("revision",world.getGameTime());scene.putDouble("radius",RADIUS);
        scene.putDouble("eye_x",eye.x-center.x);scene.putDouble("eye_y",eye.y-center.y);scene.putDouble("eye_z",eye.z-center.z);
        scene.putDouble("tangent",tangent);scene.putInt("schema",2);scene.putBoolean("locked_view",true);scene.putBoolean("has_entities",false);scene.putBoolean("complete_volume",false);
        scene.putInt("unsupported_blocks",unsupported);
        ClueSceneEvidence.capture(player,center,eye,scene);
        if(visible==0&&scene.getListOrEmpty("bodies").isEmpty())throw new IllegalArgumentException("未记录到可见方块或身体，请调整位置");
        n.put("scene",scene);return n;
    }
}
