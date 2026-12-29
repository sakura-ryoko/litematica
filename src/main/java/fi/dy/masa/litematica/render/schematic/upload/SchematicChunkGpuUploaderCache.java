package fi.dy.masa.litematica.render.schematic.upload;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import jdk.jfr.Experimental;

import fi.dy.masa.litematica.render.schematic.buffers.ChunkRenderGpuBuffers;
import fi.dy.masa.litematica.render.schematic.layers.SchematicChunkLayers;

@Experimental
@Deprecated
public class SchematicChunkGpuUploaderCache implements AutoCloseable
{
    private ChunkRenderGpuBuffers[] cache;
    private int saved;

    public SchematicChunkGpuUploaderCache()
    {
	    this.cache = new ChunkRenderGpuBuffers[SchematicChunkLayers.size()];
        this.saved = 0;
    }

    public boolean has(SchematicChunkLayers layer)
    {
        return (this.saved & layer.bitmask()) != 0;
    }

    public void save(SchematicChunkLayers layer, @Nonnull ChunkRenderGpuBuffers newBuffer)
    {
        ChunkRenderGpuBuffers remove = this.cache[layer.index()];

        if (remove != null && !remove.isClosed())
        {
            try
            {
                remove.close();
            }
            catch (Exception err)
            {
                throw new RuntimeException("Exception closing Block Layer " + layer.name() + " Buffers; " + err.getMessage());
            }
        }

        this.cache[layer.index()] = newBuffer;
        this.saved |= layer.bitmask();
    }

    @Nullable
    public ChunkRenderGpuBuffers getOrNull(SchematicChunkLayers layer)
    {
        if (this.has(layer))
        {
            return this.cache[layer.index()];
        }

        return null;
    }

    public void destroy()
    {
//        Litematica.LOGGER.warn("GpuBufferCache clearAll()");
        for (SchematicChunkLayers layer : SchematicChunkLayers.VALUES)
        {
            if (this.has(layer))
            {
                ChunkRenderGpuBuffers entry = this.cache[layer.index()];

                if (entry != null && !entry.isClosed())
                {
                    try
                    {
                        entry.close();
                    }
                    catch (Exception ignored) {}
                }
            }
        }

        this.cache = new ChunkRenderGpuBuffers[SchematicChunkLayers.size()];
        this.saved = 0;
    }

    public boolean isEmpty()
    {
        return this.saved == 0;
    }

    @Override
    public void close() throws Exception
    {
        this.destroy();
    }
}
