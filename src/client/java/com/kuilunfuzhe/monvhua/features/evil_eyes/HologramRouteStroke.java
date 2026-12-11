package com.kuilunfuzhe.monvhua.features.evil_eyes;

import com.kuilunfuzhe.monvhua.features.forensics.viewport.EvidenceViewportFrame;
import com.kuilunfuzhe.monvhua.mixin.BodyPoseDrawContextAccessor;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

final class HologramRouteStroke {
    private HologramRouteStroke() {}

    static void render(GuiGraphics gui, ScreenRectangle clip, EvidenceViewportFrame frame,
                       BlockPos origin, Vec3 start, WallEyeRoute route, boolean paired) {
        List<Quad> quads = new ArrayList<>();
        Vec3 previous = start;
        var steps = route.steps();
        for (int i = 0; i < steps.size(); i++) {
            Vec3 current = steps.get(i);
            if (i > 0 && i + 1 < steps.size()) {
                Vec3 incoming = steps.get(i - 1).subtract(current);
                Vec3 outgoing = steps.get(i + 1).subtract(current);
                if (incoming.y == 0 && outgoing.y == 0 && Math.abs(incoming.dot(outgoing)) < .001
                        && incoming.lengthSqr() > .01 && outgoing.lengthSqr() > .01) {
                    double radius = Math.min(.28, Math.min(incoming.length(), outgoing.length()) * .4);
                    Vec3 enter = current.add(incoming.normalize().scale(radius));
                    Vec3 exit = current.add(outgoing.normalize().scale(radius));
                    segment(quads, frame, origin, previous, enter, false);
                    previous = enter;
                    for (int j = 1; j <= 5; j++) {
                        double t = j / 5.0;
                        Vec3 point = enter.lerp(current, t).lerp(current.lerp(exit, t), t);
                        segment(quads, frame, origin, previous, point, false);
                        previous = point;
                    }
                    continue;
                }
            }
            segment(quads, frame, origin, previous, current, false);
            previous = current;
        }
        segment(quads, frame, origin, previous, route.target(), !route.complete());
        var target = project(frame, origin, route.target());
        if (target != null) {
            disc(quads, target, paired ? 5.5f : 3.5f, paired ? 0xAA96242F : 0xFF795624);
            disc(quads, target, paired ? 3.7f : 2.4f, paired ? 0xFFFF535C : 0xFFFFDC65);
            if (paired) disc(quads, target, 1.3f, 0xFFFFD0CE);
        }
        if (!quads.isEmpty()) ((BodyPoseDrawContextAccessor) gui).monvhua$getPoseGuiState()
                .submitGuiElement(new Mesh(new Matrix3x2f(gui.pose()), clip, quads));
    }

    private static void segment(List<Quad> mesh, EvidenceViewportFrame frame, BlockPos origin,
                                Vec3 a, Vec3 b, boolean dashed) {
        int samples = Math.max(1, (int) Math.ceil(Math.min(96, a.distanceTo(b)) * 4));
        Vector2f last = project(frame, origin, a);
        Vector2f run = last;
        float phase = 0;
        for (int i = 1; i <= samples; i++) {
            Vector2f next = project(frame, origin, a.lerp(b, i / (double) samples));
            if (!dashed) {
                if (next == null) {
                    if (run != null && last != null) capsule(mesh, run, last, 1.25f, 0xFFFFD451);
                    run = null;
                } else if (run == null) {
                    run = next;
                }
            } else if (last != null && next != null) {
                float length = last.distance(next);
                for (float at = 0; at < length;) {
                    float part = Math.min(length - at, (phase < 6 ? 6 : 11) - phase);
                    if (phase < 6) capsule(mesh, new Vector2f(last).lerp(next, at / length),
                            new Vector2f(last).lerp(next, (at + part) / length), .85f, 0xFFFFCA58);
                    at += part;
                    phase += part;
                    if (phase >= 10.999f) phase = 0;
                    if (part < .0001f) break;
                }
            }
            last = next;
        }
        if (!dashed && last != null && run != null) capsule(mesh, run, last, 1.25f, 0xFFFFD451);
    }

    private static Vector2f project(EvidenceViewportFrame frame, BlockPos origin, Vec3 p) {
        var point = frame.project(new Vector3f((float) (p.x - origin.getX()),
                (float) (p.y - origin.getY() + .12), (float) (p.z - origin.getZ())));
        return point == null ? null : new Vector2f(point.x(), point.y());
    }

    private static void capsule(List<Quad> mesh, Vector2f a, Vector2f b, float radius, int color) {
        var delta = new Vector2f(b).sub(a);
        if (delta.lengthSquared() < .0001f) return;
        delta.normalize(radius);
        var offset = new Vector2f(-delta.y, delta.x);
        mesh.add(new Quad(new Vector2f(a).add(offset), new Vector2f(a).sub(offset),
                new Vector2f(b).sub(offset), new Vector2f(b).add(offset), color));
        disc(mesh, a, radius, color);
        disc(mesh, b, radius, color);
    }

    private static void disc(List<Quad> mesh, Vector2f center, float radius, int color) {
        Vector2f previous = new Vector2f(center.x + radius, center.y);
        for (int i = 1; i <= 12; i++) {
            double angle = i * Math.PI / 6;
            Vector2f next = new Vector2f(center.x + radius * (float) Math.cos(angle),
                    center.y + radius * (float) Math.sin(angle));
            mesh.add(new Quad(center, previous, next, next, color));
            previous = next;
        }
    }

    private record Quad(Vector2f a, Vector2f b, Vector2f c, Vector2f d, int color) {}

    private record Mesh(Matrix3x2f pose, ScreenRectangle bounds, List<Quad> quads) implements GuiElementRenderState {
        @Override public com.mojang.blaze3d.pipeline.RenderPipeline pipeline() { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
        @Override public ScreenRectangle scissorArea() { return bounds; }

        @Override public void buildVertices(VertexConsumer out, float depth) {
            for (Quad quad : quads) {
                out.addVertexWith2DPose(pose, quad.a.x, quad.a.y, depth).setColor(quad.color);
                out.addVertexWith2DPose(pose, quad.d.x, quad.d.y, depth).setColor(quad.color);
                out.addVertexWith2DPose(pose, quad.c.x, quad.c.y, depth).setColor(quad.color);
                out.addVertexWith2DPose(pose, quad.b.x, quad.b.y, depth).setColor(quad.color);
            }
        }
    }
}
