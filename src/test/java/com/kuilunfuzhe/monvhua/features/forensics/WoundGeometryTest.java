package com.kuilunfuzhe.monvhua.features.forensics;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WoundGeometryTest {
    @Test void raysSelectNearestSurfaceAndFace() {
        var front = WoundGeometry.hit(new Vec3(0,3,-20), new Vec3(0,3,20));
        assertEquals("body_upper",front.getStringOr("surface", ""));
        assertEquals("NORTH",front.getStringOr("face", ""));
        assertEquals(.5, front.getDoubleOr("u", -1), 1e-6);
        assertEquals(.5, front.getDoubleOr("v", -1), 1e-6);
        assertEquals("SOUTH",WoundGeometry.hit(new Vec3(0,3,20),new Vec3(0,3,-20)).getStringOr("face", ""));
        assertEquals("head",WoundGeometry.hit(new Vec3(0,-4,-20),new Vec3(0,-4,20)).getStringOr("part", ""));
        assertEquals("left_arm",WoundGeometry.hit(new Vec3(20,3,0),new Vec3(-20,3,0)).getStringOr("part", ""));
        assertEquals("right_leg",WoundGeometry.hit(new Vec3(-2,21,-20),new Vec3(-2,21,20)).getStringOr("part", ""));
        assertTrue(WoundGeometry.hit(new Vec3(20,-20,0),new Vec3(20,30,0)).isEmpty());
    }

    @Test void yawTranslationAndScaleKeepSameSurfaceCoordinates() {
        Vec3 feet = new Vec3(30,60,-20);
        assertEquals(new Vec3(0,8,-16), WoundGeometry.local(feet.add(0,2,2),feet,0,2));
        Vec3 rotated = WoundGeometry.local(feet.add(-2,2,0),feet,90,2);
        assertEquals(0,rotated.x,1e-6); assertEquals(8,rotated.y,1e-6); assertEquals(-16,rotated.z,1e-6);
    }

    @Test void bentForearmMovesButUpperArmDoesNot() {
        var upper=WoundGeometry.SURFACES.stream().filter(s->s.name().equals("left_arm_upper")).findFirst().orElseThrow();
        var lower=WoundGeometry.SURFACES.stream().filter(s->s.name().equals("left_arm_lower")).findFirst().orElseThrow();
        CompoundTag data=new CompoundTag(); data.putFloat("bend_left_arm_pitch",90);
        Vector3f point=new Vector3f(5f/16,12f/16,0);
        var moved=CorpseSurfacePose.transform(lower,data).transformPosition(new Vector3f(point));
        assertEquals(6f/16,moved.y,1e-6); assertEquals(6f/16,moved.z,1e-6);
        assertEquals(point,CorpseSurfacePose.transform(upper,data).transformPosition(new Vector3f(point)));
    }

    @Test void collisionMixinAndDisplayAccessorApplyAtRuntime() {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        assertTrue(CorpseBounds.class.isAssignableFrom(Interaction.class));
        assertTrue(com.kuilunfuzhe.monvhua.mixin.forensics.CorpseDisplayAccessor.class
                .isAssignableFrom(net.minecraft.world.entity.Display.class));
    }

    @Test void fullBodyBoundsRotateAndScaleInsteadOfRemainingHeadSized() {
        var standing=CorpseGeometrySync.bounds(new org.joml.Matrix4f(),new CompoundTag());
        assertEquals(2.08,standing.getYsize(),1e-5);
        assertEquals(1.08,standing.getXsize(),1e-5);
        var lying=CorpseGeometrySync.bounds(new org.joml.Matrix4f().rotateX((float)Math.PI/2).scale(2),new CompoundTag());
        assertEquals(4.08,lying.getZsize(),1e-5);
        assertEquals(1.08,lying.getYsize(),1e-5);
        assertNull(CorpseGeometrySync.bounds(new org.joml.Matrix4f().scale(Float.NaN),new CompoundTag()));
    }
}
