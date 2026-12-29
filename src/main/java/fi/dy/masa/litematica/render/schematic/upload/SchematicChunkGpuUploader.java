package fi.dy.masa.litematica.render.schematic.upload;

import java.util.function.Supplier;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuDevice;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.litematica.render.schematic.buffers.ChunkRenderGpuBuffers;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderData;
import fi.dy.masa.litematica.render.schematic.layers.SchematicChunkLayers;

@Experimental
@Deprecated
public class SchematicChunkGpuUploader implements AutoCloseable
{
    private final SchematicChunkGpuUploaderCache cache;

    public SchematicChunkGpuUploader()
    {
        this.cache = new SchematicChunkGpuUploaderCache();
    }

    public SchematicChunkGpuUploaderCache cache()
    {
        return this.cache;
    }

    public boolean uploadEach(SchematicChunkRenderData data, SchematicChunkLayers layer, boolean enableResorting)
    {
        if (!RenderSystem.isOnRenderThread())
        {
            throw new RuntimeException("Cannot Upload while not on Render Thread");
        }

        GpuDevice device = RenderSystem.getDevice();
        CommandEncoder encoder = device.createCommandEncoder();
        ChunkRenderGpuBuffers buffers = this.cache.getOrNull(layer);
        MeshDataSchematic meshData = data.mesh(layer);
        boolean resorted = false;

        if (meshData == null)
        {
            throw new RuntimeException("Cannot Upload a non-existent mesh");
        }

        if (buffers != null)
        {
            if (buffers.vertexBuffer != null)
            {
                buffers.vertexBuffer.close();
            }
            if (buffers.indexBuffer != null)
            {
                buffers.indexBuffer.close();
                buffers.indexBuffer = null;
            }

            if (buffers.vertexBuffer.size() < meshData.vertexBuffer().remaining())
            {
                buffers.vertexBuffer.close();
                buffers.setVertexBuffer(
                        device.createBuffer(
                                () -> "VertexBuffer: " + buffers.getName() + " Schematic Chunk: [" + ChunkPos.unpack(data.pos()).toString() + "]",
                                40,
                                meshData.vertexBuffer()
                        ));
            }
            else if (!buffers.vertexBuffer.isClosed())
            {
                encoder.writeToBuffer(buffers.vertexBuffer.slice(), meshData.vertexBuffer());
            }

            // Resorting (Index Upload)
            if (data.isLayerSorted(layer) && meshData.indexBuffer != null && enableResorting)
            {
                if (buffers.indexBuffer != null && buffers.indexBuffer.size() >= meshData.indexBuffer().remaining())
                {
                    if (!buffers.indexBuffer.isClosed())
                    {
                        encoder.writeToBuffer(buffers.indexBuffer.slice(), meshData.indexBuffer());
                        resorted = true;
                    }
                }
                else
                {
                    if (buffers.indexBuffer != null)
                    {
                        buffers.indexBuffer.close();
                    }

                    buffers.setIndexBuffer(
                            device.createBuffer(
                                    () -> "SortedBuffer: " + buffers.getName() + " Schematic Chunk: [" + ChunkPos.unpack(data.pos()).toString() + "]",
                                    72, meshData.indexBuffer()
                            ));

                    resorted = true;
                }
            }
            else if (buffers.indexBuffer != null)
            {
                buffers.indexBuffer.close();
                buffers.setIndexBuffer(null);
            }

            buffers.setIndexCount(meshData.drawState().indexCount());
            buffers.setIndexType(meshData.drawState().indexType());
            this.cache.save(layer, buffers);

            if (!data.isUploaded(layer))
            {
                data.setUploaded(layer);
            }
        }
        else
        {
            Supplier<String> name = layer::name;
            GpuBuffer vertexBuffer =
                    device.createBuffer(
                            () -> "VertexBuffer: " + name.get() + " Schematic Chunk: [" + ChunkPos.unpack(data.pos()).toString() + "]",
                            40, meshData.vertexBuffer()
                    );
            GpuBuffer indexBuffer =
                    meshData.indexBuffer() != null && enableResorting
                    ? device.createBuffer(
                            () -> "IndexBuffer: " + name.get() + " Schematic Chunk: [" + ChunkPos.unpack(data.pos()).toString() + "]",
                            72, meshData.indexBuffer()
                    ) : null;

            this.cache.save(layer,
                            new ChunkRenderGpuBuffers(name, vertexBuffer, indexBuffer,
                                                      meshData.drawState().indexCount(),
                                                      meshData.drawState().indexType()
                            )
            );

            if (indexBuffer != null)
            {
                resorted = true;
            }

            if (!data.isUploaded(layer))
            {
                data.setUploaded(layer);
            }
        }

        return resorted;
    }

    public void uploadEachResortingResultOnly(SchematicChunkRenderData data, SchematicChunkLayers layer, ByteBufferBuilder.Result result)
    {
        if (RenderSystem.isOnRenderThread())
        {
            if (result == null)
            {
                throw new RuntimeException("Cannot Upload a non-existent resorting result");
            }

            GpuDevice device = RenderSystem.getDevice();

            if (data.isLayerSorted(layer) && this.cache.has(layer))
            {
                ChunkRenderGpuBuffers buffers = this.cache.getOrNull(layer);

                if (buffers == null)
                {
                    throw new RuntimeException("Cannot Upload to a non-existent Buffer");
                }

                if (buffers.indexBuffer != null && !buffers.indexBuffer.isClosed())
                {
                    device.createCommandEncoder().writeToBuffer(buffers.indexBuffer.slice(), result.byteBuffer());
                }
                else
                {
                    buffers.setIndexBuffer(
                            device.createBuffer(
                                    () -> "IndexBuffer: " + buffers.getName() + " Schematic Chunk: [" + ChunkPos.unpack(data.pos()).toString() + "]",
                                    72, result.byteBuffer()
                            ));
                }

                if (!data.isUploaded(layer))
                {
                    data.setUploaded(layer);
                }
            }

            // Close
            result.close();
        }
        else
        {
            throw new IllegalStateException("Cannot Upload while not on Render Thread");
        }
    }

    public void destroy()
    {
        this.cache.destroy();
    }

    @Override
    public void close() throws Exception
    {
        this.destroy();
    }
}
