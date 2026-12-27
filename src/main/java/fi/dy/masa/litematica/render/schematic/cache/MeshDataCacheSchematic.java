package fi.dy.masa.litematica.render.schematic.cache;

import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.render.schematic.overlay.OverlayRenderType;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;

public class MeshDataCacheSchematic implements AutoCloseable
{
    private final ConcurrentHashMap<ChunkSectionLayer, MeshDataSchematic> blockMeshData;
    private final ConcurrentHashMap<OverlayRenderType, MeshDataSchematic> overlayMeshData;

    public MeshDataCacheSchematic()
    {
	    this.blockMeshData = new ConcurrentHashMap<>(ByteBufferBuilderCacheSchematic.BLOCK_LAYERS.size(), 0.9f, 1);
	    this.overlayMeshData = new ConcurrentHashMap<>(ByteBufferBuilderCacheSchematic.TYPES.size(), 0.9f, 1);
    }

    public boolean hasMeshData(ChunkSectionLayer layer)
    {
        return this.blockMeshData.containsKey(layer);
    }

    public boolean hasMeshData(OverlayRenderType type)
    {
        return this.overlayMeshData.containsKey(type);
    }

    public void saveMeshData(ChunkSectionLayer layer, @Nonnull MeshDataSchematic newBuffer)
    {
        MeshDataSchematic remove = this.blockMeshData.put(layer, newBuffer);

        if (remove != null)
        {
            remove.close();
        }
    }

    public void saveMeshData(OverlayRenderType type, @Nonnull MeshDataSchematic newBuffer)
    {
        MeshDataSchematic remove = this.overlayMeshData.put(type, newBuffer);

        if (remove != null)
        {
            remove.close();
        }
    }

    @Nullable
    public MeshDataSchematic getMeshDataOrNull(ChunkSectionLayer layer)
    {
        return this.blockMeshData.get(layer);
    }

    @Nullable
    public MeshDataSchematic getMeshDataOrNull(OverlayRenderType type)
    {
        return this.overlayMeshData.get(type);
    }

    public void closeAll()
    {
        for (MeshDataSchematic mesh : this.blockMeshData.values())
        {
            try
            {
                mesh.close();
            }
            catch (Exception ignored) {}
        }
        this.blockMeshData.clear();

        for (MeshDataSchematic mesh : this.overlayMeshData.values())
        {
            try
            {
                mesh.close();
            }
            catch (Exception ignored) {}
        }
        this.overlayMeshData.clear();
    }

    @Override
    public void close() throws Exception
    {
        this.closeAll();
    }
}
