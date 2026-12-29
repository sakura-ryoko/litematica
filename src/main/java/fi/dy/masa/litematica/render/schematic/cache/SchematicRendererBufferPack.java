package fi.dy.masa.litematica.render.schematic.cache;

import jdk.jfr.Experimental;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;

import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;
import fi.dy.masa.litematica.render.schematic.layers.SchematicChunkLayers;

@Experimental
@Deprecated
public class SchematicRendererBufferPack implements AutoCloseable
{
    private ByteBufferBuilder[] allocators;
    private BufferBuilderSchematic[] builders;
    private boolean allocCleared;

    private SchematicRendererBufferPack()
    {
        int count = SchematicChunkLayers.size();
        this.allocators = new ByteBufferBuilder[count];
        this.builders = new BufferBuilderSchematic[count];
        this.allocCleared = true;
    }

    public static SchematicRendererBufferPack create()
    {
        return new SchematicRendererBufferPack();
    }

    public ByteBufferBuilder getAllocator(SchematicChunkLayers layer)
    {
        int index = layer.index();
        this.allocCleared = false;

        if (this.allocators[index] == null)
        {
            final int size = layer.layer().expectedBufferSize();
            this.allocators[layer.index()] = new ByteBufferBuilder(size);
        }

        return this.allocators[index];
    }

    public boolean hasBuilder(SchematicChunkLayers layer)
    {
        return this.builders[layer.index()] != null;
    }

    public BufferBuilderSchematic getBuilder(SchematicChunkLayers layer)
    {
        int index = layer.index();

        if (this.builders[index] == null)
        {
            this.builders[index] = new BufferBuilderSchematic(this.getAllocator(layer), layer.layer().topology(), layer.layer().vertexFormat());
        }

        return this.builders[index];
    }

    public boolean isAllocCleared()
    {
        return this.allocCleared;
    }

    public void reset()
    {
        if (!this.allocCleared)
        {
            this.resetAlloc();
        }

        this.clearBuilders();
    }

    private void clearBuilders()
    {
        for (BufferBuilderSchematic buffer : this.builders)
        {
            if (buffer != null && buffer.isBuilding())
            {
                MeshDataSchematic built = buffer.buildSchematicMesh();
                if (built != null) { built.close(); }
            }
        }

        this.builders = new BufferBuilderSchematic[SchematicChunkLayers.size()];
    }

    private void resetAlloc()
    {
        try
        {
            for (ByteBufferBuilder alloc : this.allocators)
            {
                if (alloc != null)
                {
                    alloc.discard();
                }
            }
        }
        catch (Exception ignored) { }

        this.allocCleared = true;
    }

    public void destroy()
    {
        for (ByteBufferBuilder alloc : this.allocators)
        {
            if (alloc != null)
            {
                try
                {
                    alloc.close();
                }
                catch (Exception ignored) {}
            }
        }

        this.allocators = new ByteBufferBuilder[SchematicChunkLayers.size()];
        this.allocCleared = true;
        this.clearBuilders();
    }

    @Override
    public void close() throws Exception
    {
        this.destroy();
    }
}
