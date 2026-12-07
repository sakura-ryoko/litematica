package fi.dy.masa.litematica.render.schematic;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

public class ChunkRenderDispatcherBuffers
{
	private final ByteBufferBuilderCache allocatorCache;
	private final SectionBufferBuilderCache sectionBuilderCache;
	private final BufferBuilderCache builderCache;

	protected ChunkRenderDispatcherBuffers()
	{
		this.allocatorCache = new ByteBufferBuilderCache();
		this.sectionBuilderCache = new SectionBufferBuilderCache();
		this.builderCache = new BufferBuilderCache();
	}

	protected ByteBufferBuilderCache allocatorCache()
	{
		return this.allocatorCache;
	}

	protected SectionBufferBuilderCache sectionBuilderCache()
	{
		return this.sectionBuilderCache;
	}

	protected BufferBuilderCache builderCache()
	{
		return this.builderCache;
	}

	protected SchematicBufferBuilder getSchematicBuilder(ChunkSectionLayer layer)
	{
		return this.builderCache().getBuilder(layer, this.allocatorCache.getAllocator(layer));
	}

	protected SectionBufferBuilder getSectionBuilder(ChunkSectionLayer layer)
	{
		return this.sectionBuilderCache().getBuilder(layer, this.allocatorCache.getAllocator(layer));
	}

	protected BufferBuilder getBuilder(OverlayRenderType type)
	{
		return this.builderCache().getBuilder(type, this.allocatorCache.getAllocator(type));
	}

	protected void reset()
	{
		if (!this.allocatorCache.isClear())
		{
			this.allocatorCache.resetAll();
		}

		this.sectionBuilderCache.clearAll();
		this.builderCache.clearAll();
	}
}
