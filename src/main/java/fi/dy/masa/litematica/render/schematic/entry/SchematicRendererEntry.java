package fi.dy.masa.litematica.render.schematic.entry;

import jdk.jfr.Experimental;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.litematica.render.schematic.cache.ChunkCacheSchematic;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderData;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class SchematicRendererEntry implements AutoCloseable
{
    private final BlockPos origin;
    private SchematicChunkRenderData chunkRenderData;

    private ChunkCacheSchematic schematicWorldView;
    private ChunkCacheSchematic clientWorldView;

    private boolean invalid;
    private boolean needsRebuild;
    private boolean needsImmediateRebuild;

    private SchematicRendererEntry(BlockPos origin)
    {
        this.origin = origin;
        this.chunkRenderData = SchematicChunkRenderData.EMPTY;
        this.schematicWorldView = null;
        this.clientWorldView = null;
    }

    public static SchematicRendererEntry create(final BlockPos origin)
    {
        return new SchematicRendererEntry(origin);
    }

    public boolean hasData()
    {
        return !this.chunkRenderData.isEmpty();
    }

    public boolean isInvalid()
    {
        return this.invalid;
    }

    public void rebuildWorldView(WorldSchematic world) throws RuntimeException
    {
        ClientLevel level = Minecraft.getInstance().level;

        if (level == null || world == null)
        {
            throw new RuntimeException("World Schematic and/or Client World is missing");
        }

        this.schematicWorldView = new ChunkCacheSchematic(world, level, this.origin(), 2);
        this.clientWorldView = new ChunkCacheSchematic(level, level, this.origin(), 2);
    }

    public void setNeedsRebuild(boolean immediate)
    {
        this.needsImmediateRebuild = immediate;
        this.needsRebuild = true;
    }

    public boolean needsRebuild()
    {
        return this.needsRebuild;
    }

    public boolean needsImmediateRebuild()
    {
        return this.needsImmediateRebuild;
    }

    public void markComplete()
    {
        this.needsRebuild = false;
        this.needsImmediateRebuild = false;
    }

    public BlockPos origin()
    {
        return this.origin;
    }

    public ChunkPos cp()
    {
        return ChunkPos.containing(this.origin());
    }

    public ChunkCacheSchematic schematicWorldView()
    {
        return this.schematicWorldView;
    }

    public ChunkCacheSchematic clientWorldView()
    {
        return this.clientWorldView;
    }

    public SchematicChunkRenderData chunkRenderData()
    {
        return this.chunkRenderData;
    }

    public void setChunkRenderData(SchematicChunkRenderData data)
    {
        this.chunkRenderData = data;
    }

    public void markInvalid()
    {
        this.invalid = true;
        this.schematicWorldView = null;
        this.clientWorldView = null;
    }

    public void destroy()
    {
        this.chunkRenderData.destroy();
        this.markInvalid();
    }

    @Override
    public void close()
    {
        this.destroy();
    }
}
