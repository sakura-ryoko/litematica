package fi.dy.masa.litematica.render.schematic.cache;

import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;

import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.mixin.render.IMixinSectionBufferBuilder;

public class SectionBufferBuilderCacheSchematic implements AutoCloseable
{
    private final ConcurrentHashMap<ChunkSectionLayer, SectionBufferBuilder> blockBufferBuilders;

    public SectionBufferBuilderCacheSchematic()
    {
        this.blockBufferBuilders = new ConcurrentHashMap<>(ByteBufferBuilderCacheSchematic.BLOCK_LAYERS.size(), 0.9f, 1);
    }

    public boolean hasBuilder(ChunkSectionLayer layer)
    {
        return this.blockBufferBuilders.containsKey(layer);
    }

    public SectionBufferBuilder getBuilder(ChunkSectionLayer layer, @Nonnull ByteBufferBuilder alloc)
    {
        return this.blockBufferBuilders.computeIfAbsent(layer, (key) -> new SectionBufferBuilder(alloc, PrimitiveTopology.QUADS, layer));
    }

    public void clearAll()
    {
        for (SectionBufferBuilder buffer : this.blockBufferBuilders.values())
        {
            if (((IMixinSectionBufferBuilder) buffer).litematica_isBuilding())
            {
                MeshData built = buffer.build();
                if (built != null)
                {
                    built.close();
                }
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
