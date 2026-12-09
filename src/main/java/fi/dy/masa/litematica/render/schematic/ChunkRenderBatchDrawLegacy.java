package fi.dy.masa.litematica.render.schematic;

import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.util.profiling.ProfilerFiller;

import fi.dy.masa.litematica.render.renderpass.SchematicRenderPass;
import fi.dy.masa.litematica.render.renderpass.SchematicRenderPassFrontend;

@Deprecated
public record ChunkRenderBatchDrawLegacy(
		GpuTextureView atlasTexture,
		Map<ChunkSectionLayer, List<SchematicRenderPass.SchematicDraw<GpuBufferSlice[]>>> drawData,
        boolean renderCollidingBlocks,
		boolean renderTranslucent,
        int maxIndicesRequired,
		GpuBufferSlice[] dynamicTransforms,
		GpuBufferSlice chunkFixUBO)
{
    public void draw(LevelTargetBundle targets, final ChunkSectionLayerGroup group, final GpuSampler sampler, ProfilerFiller profiler)
    {
//	    Litematica.LOGGER.error("ChunkRenderBatchDraw::draw({})", group.label());
	    RenderSystem.AutoStorageIndexBuffer defaultIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
	    GpuBuffer defaultIBO = this.maxIndicesRequired() == 0 ? null : defaultIndices.getBuffer(this.maxIndicesRequired());
	    IndexType indexType = this.maxIndicesRequired() == 0 ? null : defaultIndices.type();
	    ChunkSectionLayer[] layers = group.layers();
        Minecraft mc = Minecraft.getInstance();
		RenderTarget main = targets.main.get();
	    boolean wf = SharedConstants.DEBUG_HOTKEYS && mc.wireframe;

        profiler.push("draw_group");
	    CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

		try (SchematicRenderPassFrontend pass = (SchematicRenderPassFrontend) encoder.createRenderPass(
				() -> "litematica:schematic_chunk/" + group.label(),
				RenderPassLayouts.COLOR_DEPTH,
				main.getColorTextureView(), main.getDepthTextureView())
		)
		{
			pass.setStrict();
			RenderSystem.bindDefaultUniforms(pass);

//			if (renderTranslucent() && this.dynamicTransform() != null)
//			{
//				pass.setUniform("DynamicTransforms", this.dynamicTransform());
//			}

			pass.setUniform("LegacyTerrainFix", this.chunkFixUBO);
			pass.setUniform("Sampler0", this.atlasTexture, sampler);
			pass.setUniform("Sampler2", mc.gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));

			for (ChunkSectionLayer layer : layers)
			{
				List<SchematicRenderPass.SchematicDraw<GpuBufferSlice[]>> draws = this.drawData().get(layer);
                profiler.popPush("draw_group_" + layer.label());

                if (!draws.isEmpty())
                {
                    if (layer.translucent() && !mc.gameRenderer.useImprovedTransparency())
                    {
	                    draws = draws.reversed();
                    }

                    RenderPipeline pipeline;

                    if (wf)
                    {
                        pipeline = this.renderCollidingBlocks()
                                   ? ChunkRenderLayers.getWireframe().getRight()
                                   : ChunkRenderLayers.getWireframe().getLeft();
                    }
                    else
                    {
                        if (this.renderTranslucent())
                        {
                            pipeline = this.renderCollidingBlocks()
                                       ? ChunkRenderLayers.PIPELINE_MAP.get(ChunkSectionLayer.TRANSLUCENT).getRight()
                                       : ChunkRenderLayers.PIPELINE_MAP.get(ChunkSectionLayer.TRANSLUCENT).getLeft();
                        }
                        else
                        {
                            pipeline = this.renderCollidingBlocks()
                                       ? ChunkRenderLayers.PIPELINE_MAP.get(layer).getRight()
                                       : ChunkRenderLayers.PIPELINE_MAP.get(layer).getLeft();
                        }
                    }

                    pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
                    pass.drawSchematic(draws, defaultIBO, indexType, List.of("DynamicTransforms"), this.dynamicTransforms());
                    // defaultIBO, indexType,
				}
			}

			pass.endDraw();
        }
		catch (Exception ignored) { }
		finally
		{
			((FrontendCommandEncoder) encoder).submitRenderPass();
		}

        profiler.pop();
    }
}
