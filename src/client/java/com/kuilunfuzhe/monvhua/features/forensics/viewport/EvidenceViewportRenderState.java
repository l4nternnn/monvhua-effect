package com.kuilunfuzhe.monvhua.features.forensics.viewport;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix3x2f;

/** The draw operation captures pose values when submitted, not when GUI rendering is deferred. */
public record EvidenceViewportRenderState(int x0, int y0, int x1, int y1, Matrix3x2f pose,
                                      ScreenRectangle scissorArea, EvidenceViewportFrame frame, Scene scene,
                                      Composite composite)
        implements PictureInPictureRenderState {
    public EvidenceViewportRenderState(int x0, int y0, int x1, int y1, Matrix3x2f pose,
                                       ScreenRectangle scissorArea, EvidenceViewportFrame frame, Scene scene) {
        this(x0, y0, x1, y1, pose, scissorArea, frame, scene, Composite.DEFAULT);
    }

    public enum Composite { DEFAULT, HOLOGRAM_GRID, HOLOGRAM_DEPTH }

    @Override public float scale() { return 1; }
    @Override public ScreenRectangle bounds() {
        return new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(IDENTITY_POSE).intersection(scissorArea);
    }

    @FunctionalInterface
    public interface Scene {
        void render(PoseStack matrices, MultiBufferSource.BufferSource consumers);
    }
}
