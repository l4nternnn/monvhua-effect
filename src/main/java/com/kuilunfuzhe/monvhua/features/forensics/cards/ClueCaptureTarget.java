package com.kuilunfuzhe.monvhua.features.forensics.cards;

import net.minecraft.world.phys.Vec3;

/** The confirmation dialog must not depend on the user's later crouch state or aim. */
public record ClueCaptureTarget(Vec3 point,Vec3 eye,long expires,String dimension) {
    public void validate(Vec3 currentEye,String currentDimension,long now){
        if(!dimension.equals(currentDimension))throw new IllegalArgumentException("已离开记录点所在维度，请重新选点");
        if(now>expires)throw new IllegalArgumentException("记录点确认已过期，请返回重新选点");
        if(currentEye.distanceToSqr(eye)>1||currentEye.distanceToSqr(point)>4.5*4.5)
            throw new IllegalArgumentException("已离开记录位置，请返回原位重试或重新选点");
    }
}
