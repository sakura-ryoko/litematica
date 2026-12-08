package fi.dy.masa.litematica.render.schematic.buffers;

import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.IndexType;

public class ChunkRenderGpuBuffers implements AutoCloseable
{
    private final Supplier<String> name;
    public volatile GpuBuffer vertexBuffer;
    @Nullable
    public volatile GpuBuffer indexBuffer;
    private volatile int indexCount;
    private volatile IndexType indexType;

    public ChunkRenderGpuBuffers(Supplier<String> name,
                                    GpuBuffer vertexBuffer,
                                    @Nullable GpuBuffer indexBuffer,
                                    int indexCount, IndexType indexType)
    {
        this.name = name;
        this.vertexBuffer = vertexBuffer;
        this.indexBuffer = indexBuffer;
        this.indexCount = indexCount;
        this.indexType = indexType;
    }

    public String getName()
    {
        return this.name.get();
    }

    public GpuBuffer getVertexBuffer()
    {
        return this.vertexBuffer;
    }

    @Nullable
    public GpuBuffer getIndexBuffer()
    {
        return this.indexBuffer;
    }

    public void setIndexBuffer(@Nullable GpuBuffer indexBuffer)
    {
        this.indexBuffer = indexBuffer;
    }

    public int getIndexCount()
    {
        return this.indexCount;
    }

    public IndexType getIndexType()
    {
        return this.indexType;
    }

    public void setIndexType(IndexType indexType)
    {
        this.indexType = indexType;
    }

    public void setIndexCount(int indexCount)
    {
        this.indexCount = indexCount;
    }

    public void setVertexBuffer(GpuBuffer vertexBuffer)
    {
        this.vertexBuffer = vertexBuffer;
    }

    public boolean isClosed()
    {
        if (this.vertexBuffer.isClosed()) { return true; }
        GpuBuffer localIndexBuffer = this.indexBuffer;

        return localIndexBuffer != null && localIndexBuffer.isClosed();
    }

    @Override
    public void close() throws Exception
    {
        this.vertexBuffer.close();
        GpuBuffer localIndexBuffer = this.indexBuffer;

        if (localIndexBuffer != null)
        {
            localIndexBuffer.close();
        }
    }
}
