package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.kuilunfuzhe.monvhua.features.forensics.blood.BloodPatch;
import com.kuilunfuzhe.monvhua.features.forensics.viewport.*;
import com.kuilunfuzhe.monvhua.features.paint.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Immutable composition of saved blocks, blood geometry and body appearances. */
final class ClueScenePreview implements EvidenceEnvironmentLayer {
    private record Stain(BloodPatch patch,Vec3 offset,List<float[]> spans){}
    private final EvidenceBlocks blocks;
    private final List<EvidenceScene> bodies=new ArrayList<>();
    private final List<Stain> blood=new ArrayList<>();
    ClueScenePreview(CompoundTag scene){
        blocks=EvidenceBlocks.read(scene);
        for(var e:scene.getListOrEmpty("bodies"))if(e instanceof CompoundTag body&&bodies.size()<8)
            bodies.add(new EvidenceScene(body.getCompoundOrEmpty("observation"),body.getListOrEmpty("wounds"),null));
        for(var e:scene.getListOrEmpty("blood"))if(e instanceof CompoundTag n&&blood.size()<128){
            var patch=BloodPatch.read(n);var offset=new Vec3(n.getDoubleOr("x",0),n.getDoubleOr("y",0),n.getDoubleOr("z",0));
            if(!Double.isFinite(offset.lengthSqr())||offset.lengthSqr()>25)continue;
            var spans=new ArrayList<float[]>();
            for(int y=0;y<32;y++){int start=0,alpha=0;for(int x=0;x<=32;x++){
                double u=(x+.5)/32,v=(y+.5)/32;int next=x<32&&patch.covers(u,v)?patch.density(u,v):0;
                if(next!=alpha){if(alpha>0)spans.add(new float[]{start/32f,y/32f,x/32f,(y+1)/32f,alpha});start=x;alpha=next;}
            }}
            blood.add(new Stain(patch,offset,List.copyOf(spans)));
        }
    }
    @Override public long revision(){return blocks==null?0:blocks.revision();}
    @Override public AABB bounds(){return blocks==null?new AABB(-1,-1,-1,1,1,1):blocks.bounds();}
    @Override public void render(PoseStack matrices,MultiBufferSource.BufferSource consumers){
        if(blocks!=null)blocks.render(matrices,consumers);
        for(var body:bodies)body.prepare().render().render(matrices,consumers);
        var out=consumers.getBuffer(PaintRenderLayers.paintOverlay());var matrix=matrices.last().pose();
        for(var stain:blood){var p=stain.patch();var origin=PaintSurface.point(BlockPos.ZERO,p.face(),0,0,1,.006).add(stain.offset());var normal=PaintSurface.normal(p.face());
            for(var s:stain.spans()){
                for(int corner=0;corner<4;corner++){
                    double u=corner==0||corner==3?s[0]:s[2],v=corner<2?s[1]:s[3];var point=origin.add(p.right().scale(u)).add(p.down().scale(v));
                    out.addVertex(matrix,(float)point.x,(float)point.y,(float)point.z).setColor(95+(int)(p.seed()&15),5,12,(int)s[4]).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal((float)normal.x,(float)normal.y,(float)normal.z);
                }
            }
        }
    }
}
