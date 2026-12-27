package fi.dy.masa.litematica.render.schematic;

import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import fi.dy.masa.litematica.render.schematic.cache.BufferBuilderCache;
import fi.dy.masa.litematica.render.schematic.cache.ByteBufferBuilderCacheSchematic;
import fi.dy.masa.litematica.render.schematic.cache.SectionBufferBuilderCacheSchematic;
import fi.dy.masa.litematica.render.schematic.overlay.OverlayRenderType;

public class ChunkRenderDispatcherBufferPack
{
	private final ByteBufferBuilderCacheSchematic allocatorCache;
	private final SectionBufferBuilderCacheSchematic sectionBuilderCache;
	private final BufferBuilderCache builderCache;

	protected ChunkRenderDispatcherBufferPack()
	{
		this.allocatorCache = new ByteBufferBuilderCacheSchematic();
		this.sectionBuilderCache = new SectionBufferBuilderCacheSchematic();
		this.builderCache = new BufferBuilderCache();
	}

	public ByteBufferBuilderCacheSchematic allocatorCache()
	{
		return this.allocatorCache;
	}

	protected SectionBufferBuilderCacheSchematic sectionBuilderCache()
	{
		return this.sectionBuilderCache;
	}

	public BufferBuilderCache builderCache()
	{
		return this.builderCache;
	}

	public BufferBuilderSchematic getSchematicBuilder(ChunkSectionLayer layer)
	{
		return this.builderCache().getBuilder(layer, this.allocatorCache.getAllocator(layer));
	}

	protected SectionBufferBuilder getSectionBuilder(ChunkSectionLayer layer)
	{
		return this.sectionBuilderCache().getBuilder(layer, this.allocatorCache.getAllocator(layer));
	}

	public BufferBuilderSchematic getBuilder(OverlayRenderType type)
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
