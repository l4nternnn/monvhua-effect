package com.kuilunfuzhe.monvhua.features.forensics.physics;

import com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Frame IDs use server game time expressed in 60 Hz units. */
final class CorpseRollingHistory {
    static final int SECONDS = 60;
    private static final long WINDOW = SECONDS * 60L;
    record Frame(long tick, Vec3 origin, PhysicsPoseDocument pose) {}

    private final ArrayDeque<Frame> samples = new ArrayDeque<>();
    private Frame latest;

    synchronized void record(long tick, Vec3 origin, PhysicsPoseDocument pose) {
        if (latest != null && tick < latest.tick()) return;
        latest = new Frame(tick, origin, pose);
        expire(tick);
        if (samples.isEmpty() || samples.getLast().tick() / 5 != tick / 5) {
            samples.addLast(latest);
        }
    }

    synchronized void expire(long tick) {
        while (!samples.isEmpty() && samples.getFirst().tick() < tick - WINDOW) samples.removeFirst();
        if (latest != null && latest.tick() < tick - WINDOW) latest = null;
    }

    synchronized List<Frame> snapshot() {
        var frames = new ArrayList<>(samples);
        if (latest != null) {
            if (!frames.isEmpty() && frames.getLast().tick() == latest.tick()) frames.removeLast();
            frames.add(latest);
        }
        return List.copyOf(frames);
    }

    synchronized PhysicsPoseDocument poseAt(long tick, Vec3 targetOrigin) {
        if (latest != null && latest.tick() == tick) return translated(latest, targetOrigin);
        for (var frame : samples) if (frame.tick() == tick) return translated(frame, targetOrigin);
        return null;
    }

    static PhysicsPoseDocument translated(Frame frame, Vec3 targetOrigin) {
        var pose = frame.pose();
        var delta = frame.origin().subtract(targetOrigin);
        if (delta.lengthSqr() == 0) return pose;
        var parts = new LinkedHashMap<String, PhysicsPoseDocument.Pose>();
        pose.poses().forEach((id, p) -> parts.put(id, new PhysicsPoseDocument.Pose(
                (float) (p.x() + delta.x), (float) (p.y() + delta.y), (float) (p.z() + delta.z),
                p.qx(), p.qy(), p.qz(), p.qw())));
        return new PhysicsPoseDocument(pose.outcome(), pose.step(), parts, pose.tilt(), pose.reason(),
                pose.definition(), pose.scale());
    }
}
