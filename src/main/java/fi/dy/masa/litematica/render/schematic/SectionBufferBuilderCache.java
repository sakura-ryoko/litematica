package fi.dy.masa.litematica.render.schematic;

import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;

import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.malilib.mixin.render.IMixinBufferBuilder;
import fi.dy.masa.litematica.mixin.render.IMixinSectionBufferBuilder;

public class SectionBufferBuilderCache implements AutoCloseable
{
    private final ConcurrentHashMap<ChunkSectionLayer, SectionBufferBuilder> blockBufferBuilders;

    protected SectionBufferBuilderCache()
    {
		this.blockBufferBuilders = new ConcurrentHashMap<>(ByteBufferBuilderCache.BLOCK_LAYERS.size(), 0.9f, 1);
    }

    protected boolean hasBuilder(ChunkSectionLayer layer)
    {
        return this.blockBufferBuilders.containsKey(layer);
    }

    protected SectionBufferBuilder getBuilder(ChunkSectionLayer layer, @Nonnull ByteBufferBuilder alloc)
    {
        return this.blockBufferBuilders.computeIfAbsent(layer, (key) -> new SectionBufferBuilder(alloc, PrimitiveTopology.QUADS, layer));
    }

    protected void clearAll()
    {
        for (SectionBufferBuilder buffer : this.blockBufferBuilders.values())
        {
            if (((IMixinSectionBufferBuilder) buffer).litematica_isBuilding())
            {
                MeshData built = buffer.build();
                if (built != null) { built.close(); }
            }
        }
        this.blockBufferBuilders.clear();
    }

    @Override
    public void close() throws Exception
    {
        this.clearAll();
    }
}
