package fi.dy.masa.litematica.render.schematic.cache;

import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.render.schematic.overlay.OverlayRenderType;
import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;

public class BufferBuilderCache implements AutoCloseable
{
    private final ConcurrentHashMap<ChunkSectionLayer, BufferBuilderSchematic> blockBufferBuilders;
    private final ConcurrentHashMap<OverlayRenderType, BufferBuilderSchematic> overlayBufferBuilders;

    public BufferBuilderCache()
    {
		this.blockBufferBuilders = new ConcurrentHashMap<>(ByteBufferBuilderCacheSchematic.BLOCK_LAYERS.size(), 0.9f, 1);
		this.overlayBufferBuilders = new ConcurrentHashMap<>(ByteBufferBuilderCacheSchematic.TYPES.size(), 0.9f, 1);
    }

    public boolean hasBuilder(ChunkSectionLayer layer)
    {
        return this.blockBufferBuilders.containsKey(layer);
    }

    public boolean hasBuilder(OverlayRenderType type)
    {
        return this.overlayBufferBuilders.containsKey(type);
    }

    public BufferBuilderSchematic getBuilder(ChunkSectionLayer layer, @Nonnull ByteBufferBuilder alloc)
    {
        return this.blockBufferBuilders.computeIfAbsent(layer, (key) -> new BufferBuilderSchematic(alloc, PrimitiveTopology.QUADS, DefaultVertexFormat.BLOCK));
    }

    public BufferBuilderSchematic getBuilder(OverlayRenderType type, @Nonnull ByteBufferBuilder alloc)
    {
        return this.overlayBufferBuilders.computeIfAbsent(type, (key) -> new BufferBuilderSchematic(alloc, key.topology(), key.vertexFormat()));
    }

    public void clearAll()
    {
        for (BufferBuilderSchematic buffer : this.blockBufferBuilders.values())
        {
            if (buffer.isBuilding())
            {
                MeshDataSchematic built = buffer.buildSchematicMesh();
                if (built != null) { built.close(); }
            }
        }
        this.blockBufferBuilders.clear();

        for (BufferBuilderSchematic buffer : this.overlayBufferBuilders.values())
        {
            if (buffer.isBuilding())
            {
                MeshDataSchematic built = buffer.buildSchematicMesh();
                if (built != null) { built.close(); }
            }
        }
        this.overlayBufferBuilders.clear();
    }

    @Override
    public void close() throws Exception
    {
        this.clearAll();
    }
}
