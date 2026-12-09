package fi.dy.masa.litematica.render.schematic;

import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import org.apache.logging.log4j.Logger;
import org.joml.*;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.config.Hotkeys;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.buffers.ChunkRenderGpuBuffers;
import fi.dy.masa.litematica.render.schematic.upload.ChunkRenderGpuUploader;

/**
 * If it works; so be it.
 */
public class ChunkRenderBatchDrawSimple
{
	private static final Logger LOGGER = Litematica.LOGGER;
	private final LinkedBlockingQueue<Entry> opaqueQueue = new LinkedBlockingQueue<>();
	private final LinkedBlockingQueue<Entry> translucentQueue = new LinkedBlockingQueue<>();
	private final LinkedBlockingQueue<OverlayEntry> overlayQueue = new LinkedBlockingQueue<>();

	public ChunkRenderBatchDrawSimple() {}

	public void drainQueue(IWorldSchematicRenderer renderer, RenderTarget target, ChunkSectionLayerGroup group)
	{
		if (RenderSystem.isOnRenderThread())
		{
			if (group == ChunkSectionLayerGroup.OPAQUE)
			{
				while (!this.opaqueQueue.isEmpty())
				{
					Entry entry = this.opaqueQueue.poll();

					if (entry != null)
					{
						this.drawEntryInternal(entry, renderer, target);
					}
				}
			}
			else if (group == ChunkSectionLayerGroup.TRANSLUCENT)
			{
				while (!this.translucentQueue.isEmpty())
				{
					Entry entry = this.translucentQueue.poll();

					if (entry != null)
					{
						this.drawEntryInternal(entry, renderer, target);
					}
				}
			}
		}
	}

	public void drainOverlayQueue(IWorldSchematicRenderer renderer, RenderTarget target)
	{
		if (RenderSystem.isOnRenderThread())
		{
			while (!this.overlayQueue.isEmpty())
			{
				OverlayEntry entry = this.overlayQueue.poll();

				if (entry != null)
				{
					this.drawOverlayEntryInternal(entry, renderer, target);
				}
			}
		}
	}

	public void reset()
	{
		while (!this.opaqueQueue.isEmpty())
		{
			Entry entry = this.opaqueQueue.poll();

			if (entry != null)
			{
				try
				{
					entry.buffers().close();
				}
				catch (Exception _) {}
			}
		}

		while (!this.translucentQueue.isEmpty())
		{
			Entry entry = this.translucentQueue.poll();

			if (entry != null)
			{
				try
				{
					entry.buffers().close();
				}
				catch (Exception _) {}
			}
		}

		while (!this.overlayQueue.isEmpty())
		{
			OverlayEntry entry = this.overlayQueue.poll();

			if (entry != null)
			{
				try
				{
					entry.buffers().close();
				}
				catch (Exception _) {}
			}
		}
	}

	public int extractLoadedChunks(IWorldSchematicRenderer renderer, List<ChunkRendererSchematicVbo> chunks,
	                               Matrix4fc matrix4fc, double cameraX, double cameraY, double cameraZ)
	{
		int startIndex = 0;
		int stopIndex = chunks.size();
		int increment = 1;
		int total = 0;

		for (int i = startIndex; i != stopIndex; i += increment)
		{
			ChunkRendererSchematicVbo chunk = chunks.get(i);
			total += this.extractChunk(renderer, chunk, matrix4fc, cameraX, cameraY, cameraZ);
		}

		return total;
	}

	private int extractChunk(IWorldSchematicRenderer wr, final ChunkRendererSchematicVbo renderer,
	                          Matrix4fc matrix4fc, double cameraX, double cameraY, double cameraZ)
	{
		boolean renderAsTranslucent = Configs.Visuals.RENDER_BLOCKS_AS_TRANSLUCENT.getBooleanValue();
		boolean renderCollidingBlocks = Configs.Visuals.RENDER_COLLIDING_SCHEMATIC_BLOCKS.getBooleanValue();

		final ChunkRenderDataSchematic data = renderer.getChunkRenderData();
		final ChunkMeshDataSchematic chunkMeshData = data.getMeshDataCache();
		final BlockPos chunkOrigin = renderer.getOrigin();
		final ChunkPos chunkPos = renderer.getChunkPos();
		final ChunkRenderGpuUploader gpuUploader = wr.getChunkRendererGpuDispatcher().addOrGetUploader(chunkPos.x(), chunkPos.z());

		int count = 0;

		for (ChunkSectionLayer layer : ChunkSectionLayer.values())
		{
			if (!data.isBlockLayerEmpty(layer))
			{
				ChunkRenderGpuBuffers buffers = gpuUploader.buffersOrNull(layer);

				if (buffers == null || buffers.isClosed() || !chunkMeshData.hasMeshData(layer))
				{
					continue;
				}

				RenderPipeline pipeline = ChunkRenderLayers.getPipeline(layer, renderAsTranslucent, renderCollidingBlocks);
				Entry e = new Entry(layer, pipeline, buffers, chunkOrigin, renderAsTranslucent, cameraX, cameraY, cameraZ);

				if (layer.translucent() || renderAsTranslucent)
				{
					this.translucentQueue.offer(e);
				}
				else
				{
					this.opaqueQueue.offer(e);
				}

				count++;
			}
		}

		for (OverlayRenderType type : OverlayRenderType.values())
		{
			if (!data.isOverlayTypeEmpty(type))
			{
				ChunkRenderGpuBuffers buffers = gpuUploader.buffersOrNull(type);

				if (buffers == null || buffers.isClosed() || !chunkMeshData.hasMeshData(type))
				{
					continue;
				}

				boolean renderThrough = Configs.Visuals.SCHEMATIC_OVERLAY_RENDER_THROUGH.getBooleanValue() || Hotkeys.RENDER_OVERLAY_THROUGH_BLOCKS.getKeybind().isKeybindHeld();
				RenderPipeline pipeline = renderThrough ? type.renderThrough() : type.pipeline();
				OverlayEntry e = new OverlayEntry(type, pipeline, buffers, chunkOrigin, renderAsTranslucent, cameraX, cameraY, cameraZ);

				this.overlayQueue.offer(e);

				count++;
			}
		}

		return count;
	}

	private void drawEntryInternal(Entry entry, IWorldSchematicRenderer renderer, RenderTarget target)
			throws RuntimeException
	{
        Minecraft mc = Minecraft.getInstance();
        @SuppressWarnings("deprecation")
        GpuTextureView blockAtlas = mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
        int atlasWidth = blockAtlas.getWidth(0);        // todo 4096
        int atlasHeight = blockAtlas.getHeight(0);      // todo 2048

        Vector4f colorMod = new Vector4f(1f, 1f, 1f, 1f);
        Matrix4f texMatrix = new Matrix4f();

        if (entry.renderAsTranslucent())
        {
            colorMod.set(1.0f, 1.0f, 1.0f, (float) Configs.Visuals.GHOST_BLOCK_ALPHA.getDoubleValue());
        }

//        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        final ChunkSectionLayer layer = entry.layer();
        RenderPipeline pipeline = entry.pipeline();
        ChunkRenderGpuBuffers buffers = entry.buffers();
		final BlockPos origin = entry.origin();
		final double cameraX = entry.cameraX();
		final double cameraY = entry.cameraY();
		final double cameraZ = entry.cameraZ();
        Vector3f offset = new Vector3f((float) (origin.getX() - cameraX), (float) (origin.getY() - cameraY), (float) (origin.getZ() - cameraZ));

        GpuTextureView texture1 = target.getColorTextureView();
        GpuTextureView texture2 = target.hasDepth() ? target.getDepthTextureView() : null;
        RenderSystem.AutoStorageIndexBuffer shapeIndexBuffer = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBuffer indexBuffer;
        IndexType indexType;

        if (buffers.getIndexBuffer() == null)
        {
            if (buffers.getIndexCount() > 0)
            {
                indexBuffer = shapeIndexBuffer.getBuffer(buffers.getIndexCount());
                indexType = shapeIndexBuffer.type();
            }
            else
            {
                LOGGER.error("ChunkRenderBatchDrawSimple#drawInternal() [{}] --> setup IndexBuffer --> NO INDEX COUNT!", buffers.getName());
                return;
            }
        }
        else
        {
            indexBuffer = buffers.getIndexBuffer();
            indexType = buffers.getIndexType();
        }

        GpuBufferSlice gpuSlice = RenderSystem.getDynamicUniforms()
                                              .writeTransform(
                                                      RenderSystem.getModelViewMatrixCopy(),
                                                      colorMod, offset, texMatrix);
        renderer.getLegacyTerrainFixUniform().updateBuffer(atlasWidth, atlasHeight, 1.0f);

        GpuBufferSlice chunkFixUBO = renderer.getLegacyTerrainFixUniform().getCurrentBufferSlice();

        // Attach Frame buffers
        try (RenderPass pass = RenderSystem.getDevice()
                                           .createCommandEncoder()
                                           .createRenderPass(() -> "litematica:drawInternal/schematic_" + layer.label(),
                                                             RenderPassLayouts.COLOR_DEPTH, texture1, texture2))
        {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", gpuSlice);
            pass.setUniform("LegacyTerrainFix", chunkFixUBO);
            pass.setUniform("Sampler0", blockAtlas, renderer.getGpuSampler());
            pass.setUniform("Sampler2", mc.gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.setVertexBuffer(0, buffers.getVertexBuffer().slice());
            pass.setIndexBuffer(indexBuffer, indexType);
            pass.drawIndexed(buffers.getIndexCount(), 1, 0, 0, 0);
        }
	}

	private void drawOverlayEntryInternal(OverlayEntry entry, IWorldSchematicRenderer renderer, RenderTarget target)
			throws RuntimeException
	{
		Vector4f colorMod = new Vector4f(1f, 1f, 1f, 1f);
		Vector3f modelOffset = new Vector3f();
		Matrix4f texMatrix = new Matrix4f();
//		float[] offset = new float[]{0.3f, 0.0f, 0.6f};

		final OverlayRenderType type = entry.type();
		RenderPipeline pipeline = entry.pipeline();
		ChunkRenderGpuBuffers buffers = entry.buffers();
		final BlockPos origin = entry.origin();
		final double cameraX = entry.cameraX();
		final double cameraY = entry.cameraY();
		final double cameraZ = entry.cameraZ();

		GpuTextureView texture1 = target.getColorTextureView();
		GpuTextureView texture2 = target.hasDepth() ? target.getDepthTextureView() : null;
		RenderSystem.AutoStorageIndexBuffer shapeIndexBuffer = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		GpuBuffer indexBuffer;
		IndexType indexType;

		if (buffers.getIndexBuffer() == null)
		{
			if (buffers.getIndexCount() > 0)
			{
				indexBuffer = shapeIndexBuffer.getBuffer(buffers.getIndexCount());
				indexType = shapeIndexBuffer.type();
			}
			else
			{
				LOGGER.error("ChunkRenderBatchDrawSimple#drawOverlayEntryInternal() [{}] --> setup IndexBuffer --> NO INDEX COUNT!", buffers.getName());
				return;
			}
		}
		else
		{
			indexBuffer = buffers.getIndexBuffer();
			indexType = buffers.getIndexType();
		}

		Matrix4fStack matrix4fStack = RenderSystem.getModelViewStack();

		matrix4fStack.pushMatrix();
		matrix4fStack.translate((float) (origin.getX() - cameraX), (float) (origin.getY() - cameraY), (float) (origin.getZ() - cameraZ));

		GpuBufferSlice gpuSlice = RenderSystem.getDynamicUniforms()
		                                      .writeTransform(
				                                      RenderSystem.getModelViewMatrixCopy(),
				                                      colorMod, modelOffset, texMatrix);

		// Attach Frame buffers
		try (RenderPass pass = RenderSystem.getDevice()
		                                   .createCommandEncoder()
		                                   .createRenderPass(() -> "litematica:drawOverlayInternal/schematic_" + type.name(),
		                                                     RenderPassLayouts.COLOR_DEPTH, texture1, texture2))
		{
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("DynamicTransforms", gpuSlice);
			pass.setVertexBuffer(0, buffers.getVertexBuffer().slice());
			pass.setIndexBuffer(indexBuffer, indexType);
			pass.drawIndexed(buffers.getIndexCount(), 1, 0, 0, 0);
		}

		matrix4fStack.popMatrix();
	}

	public record Entry(ChunkSectionLayer layer, RenderPipeline pipeline, ChunkRenderGpuBuffers buffers,
	                    BlockPos origin, boolean renderAsTranslucent,
	                    double cameraX, double cameraY, double cameraZ)
	{
	}

	public record OverlayEntry(OverlayRenderType type, RenderPipeline pipeline, ChunkRenderGpuBuffers buffers,
	                           BlockPos origin, boolean renderAsTranslucent,
	                           double cameraX, double cameraY, double cameraZ)
	{
	}
}
