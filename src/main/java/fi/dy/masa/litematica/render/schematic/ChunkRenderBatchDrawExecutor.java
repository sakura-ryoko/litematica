package fi.dy.masa.litematica.render.schematic;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import org.joml.Vector4f;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.util.profiling.ProfilerFiller;

public record ChunkRenderBatchDrawExecutor(
		GpuTextureView atlasTexture,
		Map<ChunkSectionLayer, List<ChunkRenderBatchDrawGroupSeparate>> drawGroups,
        boolean renderCollidingBlocks,
		boolean renderTranslucent,
        int maxIndicesRequired,
		GpuBufferSlice[] chunkSections,
		GpuBufferSlice terrainTransformUBO,
		GpuBufferSlice colorModulationUBO)
{
    public void draw(LevelTargetBundle targets, final ChunkSectionLayerGroup group, final GpuSampler sampler, ProfilerFiller profiler)
    {
//	    Litematica.LOGGER.error("ChunkRenderBatchDraw::draw({})", group.label());
	    ChunkSectionLayer[] layers = group.layers();
        Minecraft mc = Minecraft.getInstance();
	    RenderTarget mainTarget = targets.main.get();
	    RenderTarget waterTarget = targets.waterMask.get();
	    boolean wf = SharedConstants.DEBUG_HOTKEYS && mc.wireframe;

        profiler.push("draw_group");
		try (RenderPass pass = RenderSystem.getDevice()
		                                   .createCommandEncoder()
		                                   .createRenderPass(() -> "litematica:schematic_chunk/" + group.label(),
		                                                     RenderPassLayouts.COLOR_DEPTH,
		                                                     mainTarget.getColorTextureView(), Optional.of(new Vector4f()),
		                                                     mainTarget.getDepthTextureView(), OptionalDouble.of(0.0)
		                                   )
		)
		{

			RenderSystem.AutoStorageIndexBuffer defaultIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
			GpuBuffer defaultIBO = this.maxIndicesRequired() == 0 ? null : defaultIndices.getBuffer();
			IndexType defaultIndexType = this.maxIndicesRequired() == 0 ? null : defaultIndices.type();
			GpuSampler nearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

			RenderSystem.bindDefaultUniforms(pass);

			pass.setUniform("WaterMaskSampler", waterTarget.getColorTextureView(), nearSampler);
			pass.setUniform("TerrainUniform", this.terrainTransformUBO());
			pass.setUniform("ColorModulation", this.colorModulationUBO());
			pass.setUniform("Sampler0", this.atlasTexture(), sampler);
			pass.setUniform("Sampler2", mc.gameRenderer.lightmap(), nearSampler);

			for (ChunkSectionLayer layer : layers)
			{
				for (ChunkRenderBatchDrawGroupSeparate entry : this.drawGroups.get(layer))
				{
					List<RenderPass.Draw<GpuBufferSlice[]>> draws = entry.draws();

					if (!draws.isEmpty())
					{
						profiler.popPush("draw_group_" + layer.label());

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
						pass.setUniform("TerrainVertexBuffer", entry.vbo());
						IndexType type = entry.type() == null ? defaultIndexType : entry.type();
						pass.setIndexBuffer(entry.ibo() == null ? defaultIBO : entry.ibo().buffer(), type);
						pass.drawMultipleIndexed(draws, List.of("ChunkSection"), this.chunkSections());
						// defaultIBO, indexType,
					}
				}
			}
        }
		catch (Exception ignored) { }

        profiler.pop();
    }
}
