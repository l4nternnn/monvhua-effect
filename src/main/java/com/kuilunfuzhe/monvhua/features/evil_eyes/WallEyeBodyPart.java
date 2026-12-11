package com.kuilunfuzhe.monvhua.features.evil_eyes;

public enum WallEyeBodyPart {
    HEAD, TORSO, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG;

    public int bit() {
        return 1 << ordinal();
    }
}
