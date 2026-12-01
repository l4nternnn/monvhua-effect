package com.kuilunfuzhe.monvhua.features.forensics.cards;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClueCaptureTargetTest {
    @Test void releasingSneakAfterSelectingFlatGroundDoesNotInvalidateTarget(){
        Vec3 crouchedEye=new Vec3(.5,2.27,.5),ground=new Vec3(.5,1,2.5);
        var target=new ClueCaptureTarget(ground,crouchedEye,1200,"overworld");
        Vec3 standingEye=new Vec3(.5,2.62,.5);
        assertDoesNotThrow(()->target.validate(standingEye,"overworld",20));
        // Re-aiming from the standing eye hits a different spot; confirmation must use the saved ray.
        Vec3 originalDirection=ground.subtract(crouchedEye).normalize();
        double changedDistance=(standingEye.y-1)/-originalDirection.y;
        Vec3 newHit=standingEye.add(originalDirection.scale(changedDistance));
        assertTrue(newHit.distanceToSqr(ground)>.04,"The old current-aim validation rejects this valid grass-ground capture");
        var block=new AABB(0,0,2,1,1,3);
        assertTrue(block.clip(target.eye(),target.point().add(originalDirection.scale(.02))).isPresent());
    }
    @Test void movingAwayChangingDimensionAndExpiredTargetRemainRejected(){
        var target=new ClueCaptureTarget(new Vec3(0,0,2),new Vec3(0,1.5,0),1200,"overworld");
        assertThrows(IllegalArgumentException.class,()->target.validate(new Vec3(3,1.5,0),"overworld",20));
        assertThrows(IllegalArgumentException.class,()->target.validate(target.eye(),"nether",20));
        assertThrows(IllegalArgumentException.class,()->target.validate(target.eye(),"overworld",1201));
        assertDoesNotThrow(()->target.validate(target.eye(),"overworld",1200));
    }
    @Test void failedValidationDoesNotConsumeTargetAndReturningToPositionAllowsRetry(){
        var target=new ClueCaptureTarget(new Vec3(0,0,2),new Vec3(0,1.5,0),1200,"overworld");
        assertThrows(IllegalArgumentException.class,()->target.validate(new Vec3(8,1.5,0),"overworld",20));
        assertDoesNotThrow(()->target.validate(target.eye(),"overworld",21));
    }
}
