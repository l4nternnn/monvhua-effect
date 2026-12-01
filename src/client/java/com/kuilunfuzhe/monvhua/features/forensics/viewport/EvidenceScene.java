package com.kuilunfuzhe.monvhua.features.forensics.viewport;

import com.kuilunfuzhe.monvhua.renderer.body.special.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import java.util.List;

/** Read-only scene with shared geometry for rendering, callouts and focus targets. */
public final class EvidenceScene {
    private final CombinedBodySpecialModelRenderer renderer;
    private final ItemStack appearance;
    private final CompoundTag visual;
    private final Matrix4f root;
    private final boolean fallback;
    private final EvidenceEnvironmentLayer environment;
    private String selectedWound="";
    private boolean showEnvironment=true;
    public EvidenceScene(CompoundTag observation,ListTag wounds){this(observation,wounds,EvidenceBlocks.read(observation.getCompoundOrEmpty("environment")));}
    public EvidenceScene(CompoundTag observation,ListTag wounds,EvidenceEnvironmentLayer environment){
        this.environment=environment;
        renderer=new CombinedBodySpecialModelRenderer(Minecraft.getInstance().getEntityModels());
        visual=observation.getCompoundOrEmpty("visual").copy();
        fallback=observation.getBooleanOr("missing",false)||observation.getBooleanOr("partial",false)||visual.getStringOr("body_pose_mode","").equals("true_skeletal");
        if(fallback) for(String key:List.copyOf(visual.keySet())) if(key.startsWith("pose_")||key.startsWith("bend_")||key.equals("body_pose_mode")) visual.remove(key);
        visual.put("corpse_wounds",wounds.copy());
        appearance=new ItemStack(Items.NETHERITE_SCRAP);appearance.set(DataComponents.CUSTOM_DATA,CustomData.of(visual));
        if(observation.contains("profile")) ResolvableProfile.CODEC.parse(NbtOps.INSTANCE,observation.get("profile")).result().ifPresent(p->appearance.set(DataComponents.PROFILE,p));
        var list=observation.getListOrEmpty("root");float[] m=new float[16];
        root=new Matrix4f().scale(1,-1,1);
        if(!fallback&&list.size()==16){for(int i=0;i<16;i++)m[i]=list.getFloat(i).orElse(0f);Matrix4f supplied=new Matrix4f().set(m);if(supplied.isFinite()&&Math.abs(supplied.determinant())>1e-10)root.set(supplied);}
    }
    public boolean fallback(){return fallback;}
    /** Selection identity remains separate from the screen camera controller. */
    public void requestFocus(String woundId){selectedWound=woundId;}
    public String selectedWound(){return selectedWound;}
    /** Reserved scene layer. A later snapshot adapter can supply blocks without changing camera coordinates. */
    public boolean hasEnvironment(){return environment!=null&&!fallback;}
    public void toggleEnvironment(){showEnvironment=!showEnvironment;}
    public boolean showsEnvironment(){return hasEnvironment()&&showEnvironment;}

    public Prepared prepare(){
        var data=renderer.extractArgument(appearance);
        if(data==null){var texture=ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");data=new BodyPartSpecialModelRenderer.Data(RenderType.entityCutoutNoCull(texture),texture,"default",visual.copy());}
        var surfaces=renderer.evidenceSurfaces(data,root);
        AABB bounds=null;
        for(var surface:surfaces)for(int i=0;i<8;i++){
            AABB b=surface.box();Vector3f p=surface.transform().transformPosition(new Vector3f((float)((i&1)==0?b.minX:b.maxX),(float)((i&2)==0?b.minY:b.maxY),(float)((i&4)==0?b.minZ:b.maxZ)));
            AABB point=new AABB(p.x,p.y,p.z,p.x,p.y,p.z);bounds=bounds==null?point:bounds.minmax(point);
        }
        var activeEnvironment=showsEnvironment()?environment:null;
        if(activeEnvironment!=null)bounds=bounds.minmax(activeEnvironment.bounds());
        var captured=data;
        return new Prepared(bounds.inflate(.04),surfaces,activeEnvironment,(matrices,consumers)->{
            if(activeEnvironment!=null)activeEnvironment.render(matrices,consumers);
            matrices.pushPose();matrices.mulPose(root);
            matrices.last().normal().mul(new Matrix3f(root).invert().transpose());
            renderer.renderEvidence(matrices,consumers,captured);matrices.popPose();
        });
    }
    public record Prepared(AABB bounds,List<CombinedBodySpecialModelRenderer.EvidenceSurface> surfaces,EvidenceEnvironmentLayer environment,EvidenceViewportRenderState.Scene render){
        public Target target(CompoundTag wound){
            String name=wound.getStringOr("surface","");
            var surface=surfaces.stream().filter(s->s.name().equals(name)).findFirst().orElse(null);
            if(surface==null)return null;
            Direction face;try{face=Direction.valueOf(wound.getStringOr("face",""));}catch(IllegalArgumentException e){return null;}
            double u=wound.getDoubleOr("u",Double.NaN),v=wound.getDoubleOr("v",Double.NaN);
            if(!Double.isFinite(u)||!Double.isFinite(v)||u<0||u>1||v<0||v>1)return null;
            AABB b=surface.box();float x=(float)(b.minX+u*b.getXsize()),y=(float)(b.minY+v*b.getYsize()),z=(float)(b.minZ+u*b.getZsize());
            switch(face){case UP,DOWN->{y=(float)(face==Direction.UP?b.minY:b.maxY);z=(float)(b.minZ+v*b.getZsize());}case NORTH,SOUTH->z=(float)(face==Direction.NORTH?b.minZ:b.maxZ);case WEST,EAST->x=(float)(face==Direction.WEST?b.minX:b.maxX);}
            Vector3f normal=new Vector3f(face.getStepX(),face.getStepY(),face.getStepZ());
            if(face.getAxis()==Direction.Axis.Y)normal.y=-normal.y;
            Vector3f local=new Vector3f(x,y,z).fma(.035f,normal);
            Vector3f world=surface.transform().transformPosition(local);
            new Matrix3f(surface.transform()).invert().transpose().transform(normal).normalize();
            float scale=surface.transform().getScale(new Vector3f()).length()/(float)Math.sqrt(3);
            float extent=wound.getStringOr("kinds","").contains("cut")?.55f:.4f;
            return new Target(world,normal,Math.max(.02f,extent*scale));
        }
        public Anchor anchor(CompoundTag wound,EvidenceViewportFrame frame){
            Target target=target(wound);
            if(target==null)return new Anchor(null,"伤口位置未记录");
            Vector3f world=target.position(),normal=target.normal();
            if(normal.dot(frame.eye().sub(world))<=0)return new Anchor(null,"伤口在背面，请用箭头转动视角");
            for(var other:surfaces){
                Matrix4f inverse=new Matrix4f(other.transform()).invert();
                Vector3f from=inverse.transformPosition(frame.eye()),to=inverse.transformPosition(new Vector3f(world));
                if(other.box().clip(new Vec3(from.x,from.y,from.z),new Vec3(to.x,to.y,to.z)).isPresent())return new Anchor(null,"伤口被身体遮挡，请转动视角");
            }
            if(environment!=null&&environment.occludes(new Vec3(frame.eye().x,frame.eye().y,frame.eye().z),new Vec3(world.x,world.y,world.z)))return new Anchor(null,"伤口被方块遮挡，可切换仅遗体");
            var point=frame.project(world);return new Anchor(point,point==null?"伤口位于视口外":"");
        }
    }
    public record Target(Vector3f position,Vector3f normal,float extent){}
    public record Anchor(EvidenceViewportFrame.Point point,String message){}
}
