package fi.dy.masa.litematica.render.schematic.entry;

import javax.annotation.Nullable;
import jdk.jfr.Experimental;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.litematica.render.schematic.ChunkRenderDataSchematic;
import fi.dy.masa.litematica.render.schematic.cache.ChunkCacheSchematic;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
public class SchematicRendererEntry implements AutoCloseable
{
    private final BlockPos origin;
    private final ChunkRenderDataSchematic chunkRenderData;

    private ChunkCacheSchematic schematicWorldView;
    private ChunkCacheSchematic clientWorldView;

    private boolean needsRebuild;
    private boolean needsImmediateRebuild;

    private SchematicRendererEntry(BlockPos origin)
    {
        this.origin = origin;
        this.chunkRenderData = new ChunkRenderDataSchematic();
        this.schematicWorldView = null;
        this.clientWorldView = null;
    }

    @Nullable
    public static SchematicRendererEntry create(final BlockPos origin, WorldSchematic world)
    {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || world == null) { return null; }

        SchematicRendererEntry result = new SchematicRendererEntry(origin);

        result.rebuildWorldView(world);

        return result;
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

    public ChunkRenderDataSchematic chunkRenderData()
    {
        return this.chunkRenderData;
    }

    @Override
    public void close()
    {
        this.chunkRenderData.clearAll();
        this.schematicWorldView = null;
        this.clientWorldView = null;
    }
}
