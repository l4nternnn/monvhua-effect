package com.kuilunfuzhe.monvhua.features.mirror;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3x2f;

public final class MirrorSplitCompositor {
	private static final int FULL_WHITE = 0xFFFFFFFF;
	private static final RenderPipeline MIRROR_TRIANGLE_PIPELINE = RenderPipelines.register(
		RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
			.withLocation(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "pipeline/mirror_diagonal_split"))
			.withoutBlend()
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withCull(false)
			.withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.TRIANGLES)
			.build()
	);

	private MirrorSplitCompositor() {
	}

	public static void renderDiagonalSplit(GuiGraphics context, GpuTextureView mirrorTexture) {
		int width = context.guiWidth();
		int height = context.guiHeight();
		if (width <= 0 || height <= 0) return;

		context.guiRenderState.submitGuiElement(new MirrorTriangleRenderState(
			MIRROR_TRIANGLE_PIPELINE,
			TextureSetup.singleTextureWithLightmap(mirrorTexture),
			new Matrix3x2f(context.pose()),
			width,
			height,
			FULL_WHITE,
			new ScreenRectangle(0, 0, width, height)
		));
	}

	private record MirrorTriangleRenderState(
		RenderPipeline pipeline,
		TextureSetup textureSetup,
		Matrix3x2f pose,
		int width,
		int height,
		int color,
		ScreenRectangle bounds
	) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer vertices, float depth) {
			vertex(vertices, 0.0F, 0.0F, 0.0F, 1.0F, depth);
			vertex(vertices, width, 0.0F, 1.0F, 1.0F, depth);
			vertex(vertices, 0.0F, height, 0.0F, 0.0F, depth);
		}

		@Override
		public ScreenRectangle scissorArea() {
			return null;
		}

		private void vertex(VertexConsumer vertices, float x, float y, float u, float v, float depth) {
			vertices.addVertexWith2DPose(pose, x, y, depth).setUv(u, v).setColor(color);
		}
	}
}
