package fi.dy.masa.litematica.render.schematic.cache;

import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.render.schematic.overlay.OverlayRenderType;
import fi.dy.masa.litematica.render.schematic.buffers.ChunkRenderGpuBuffers;

public class GpuBufferCacheSchematic implements AutoCloseable
{
    private final ConcurrentHashMap<ChunkSectionLayer, ChunkRenderGpuBuffers> blockBuffers;
    private final ConcurrentHashMap<OverlayRenderType, ChunkRenderGpuBuffers> overlayBuffers;

    public GpuBufferCacheSchematic()
    {
	    this.blockBuffers = new ConcurrentHashMap<>(ByteBufferBuilderCacheSchematic.BLOCK_LAYERS.size(), 0.9f, 1);
	    this.overlayBuffers = new ConcurrentHashMap<>(ByteBufferBuilderCacheSchematic.TYPES.size(), 0.9f, 1);
    }

    public boolean hasBuffers(ChunkSectionLayer layer)
    {
        return this.blockBuffers.containsKey(layer);
    }

    public boolean hasBuffers(OverlayRenderType type)
    {
        return this.overlayBuffers.containsKey(type);
    }

    public void saveBuffers(ChunkSectionLayer layer, @Nonnull ChunkRenderGpuBuffers newBuffer)
    {
        ChunkRenderGpuBuffers remove = this.blockBuffers.put(layer, newBuffer);

        if (remove != null)
        {
            try
            {
                remove.close();
            }
            catch (Exception err)
            {
                throw new RuntimeException("Exception closing Block Layer " + layer.label() + " Buffers; " + err.getMessage());
            }
        }
    }

    public void saveBuffers(OverlayRenderType type, @Nonnull ChunkRenderGpuBuffers newBuffer)
    {
        ChunkRenderGpuBuffers remove = this.overlayBuffers.put(type, newBuffer);

        if (remove != null)
        {
            try
            {
                remove.close();
            }
            catch (Exception err)
            {
                throw new RuntimeException("Exception closing Overlay Type "+type.name()+" Buffers; "+ err.getMessage());
            }
        }
    }

    @Nullable
    public ChunkRenderGpuBuffers getBuffersOrNull(ChunkSectionLayer layer)
    {
        return this.blockBuffers.getOrDefault(layer, null);
    }

    @Nullable
    public ChunkRenderGpuBuffers getBuffersOrNull(OverlayRenderType type)
    {
        return this.overlayBuffers.getOrDefault(type, null);
    }

    public void clearAll()
    {
//        Litematica.LOGGER.warn("GpuBufferCache clearAll()");
        this.blockBuffers.forEach(
                (layer, buffers) ->
                {
                    try
                    {
                        buffers.close();
                    }
                    catch (Exception err)
                    {
                        throw new RuntimeException("Exception closing Block Layer "+layer.label()+" Buffers; "+ err.getMessage());
                    }
                }
        );
        this.blockBuffers.clear();

        this.overlayBuffers.forEach(
                (type, buffers) ->
                {
                    try
                    {
                        buffers.close();
                    }
                    catch (Exception err)
                    {
                        throw new RuntimeException("Exception closing Overlay Type "+type.name()+" Buffers; "+ err.getMessage());
                    }
                }
        );
        this.overlayBuffers.clear();
    }

    public boolean isEmpty()
    {
        return this.blockBuffers.isEmpty() && this.overlayBuffers.isEmpty();
    }

    @Override
    public void close() throws Exception
    {
        this.clearAll();
    }
}
