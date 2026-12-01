package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.kuilunfuzhe.monvhua.features.forensics.viewport.*;
import com.kuilunfuzhe.monvhua.mixin.BodyPoseDrawContextAccessor;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.nbt.CompoundTag;
import org.joml.Matrix3x2f;
import org.joml.Vector3f;
import java.util.*;

/** Reconstructs saved blocks using a locked camera. Does not read live chunks or capture pixels. */
final class ClueCardEnvironmentPreview {
    private record Model(String source,ClueScenePreview blocks,Vector3f eye,float fov){}
    private static final Map<String,Model> MODELS=new LinkedHashMap<>(16,.75f,true);
    static void clear(){MODELS.clear();}
    static boolean render(GuiGraphics c,ClueCardPackets.Detail detail,int x,int y,int width,int height){
        if(detail.scene()==null||detail.scene().isEmpty())return false;
        try{
            var model=MODELS.get(detail.id());
            if(model==null||!model.source().equals(detail.scene())){
                var n=CompoundTag.CODEC.parse(JsonOps.INSTANCE,JsonParser.parseString(detail.scene())).getOrThrow();
                var eye=new Vector3f((float)n.getDoubleOr("eye_x",0),(float)n.getDoubleOr("eye_y",0),(float)n.getDoubleOr("eye_z",0));
                double tangent=n.getDoubleOr("tangent",1);
                if(!eye.isFinite()||eye.lengthSquared()<.001||!Double.isFinite(tangent)||tangent<=0||tangent>2)return false;
                var blocks=new ClueScenePreview(n);
                model=new Model(detail.scene(),blocks,eye,(float)(2*Math.atan(tangent*.75)));MODELS.put(detail.id(),model);
                while(MODELS.size()>24)MODELS.remove(MODELS.keySet().iterator().next());
            }
            int w=Math.min(width,height*4/3),h=w*3/4;if(w<1||h<1)return true;x+=(width-w)/2;y+=(height-h)/2;
            var frame=EvidenceViewportFrame.fixed(x,y,w,h,model.eye(),model.fov());
            var pose=new Matrix3x2f(c.pose());var clip=new ScreenRectangle(x,y,w,h).transformMaxBounds(pose);
            var blocks=model.blocks();
            ((BodyPoseDrawContextAccessor)c).monvhua$getPoseGuiState().submitPicturesInPictureState(new EvidenceViewportRenderState(x,y,x+w,y+h,pose,clip,frame,blocks::render));
            return true;
        }catch(IllegalArgumentException|IllegalStateException error){return false;}
    }
}
