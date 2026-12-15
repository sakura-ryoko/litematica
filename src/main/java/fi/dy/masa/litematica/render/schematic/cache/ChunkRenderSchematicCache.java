package fi.dy.masa.litematica.render.schematic.cache;

import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import jdk.jfr.Experimental;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.litematica.render.schematic.ChunkRenderSchematicEntry;
import fi.dy.masa.litematica.world.SchematicWorldHandler;

@Experimental
public class ChunkRenderSchematicCache implements AutoCloseable
{
    private final ConcurrentHashMap<Long, ChunkRenderSchematicEntry> cache;

    public ChunkRenderSchematicCache()
    {
        this.cache = new ConcurrentHashMap<>(1024, 0.9f, 2);
    }

    public void store(final ChunkRenderSchematicEntry entry)
    {
        ChunkPos cp = entry.cp();
        long packed = cp.pack();

        ChunkRenderSchematicEntry oldEntry = this.cache.put(packed, entry);

        if (oldEntry != null)
        {
            oldEntry.close();
        }
    }

    @Nullable
    public ChunkRenderSchematicEntry getOrNull(BlockPos origin)
    {
        ChunkPos cp = ChunkPos.containing(origin);
        long packed = cp.pack();

        if (this.cache.containsKey(packed))
        {
            return this.cache.get(packed);
        }

        ChunkRenderSchematicEntry result = ChunkRenderSchematicEntry.create(origin, SchematicWorldHandler.getSchematicWorld());

        if (result != null)
        {
            ChunkRenderSchematicEntry oldEntry = this.cache.put(packed, result);

            if (oldEntry != null)
            {
                oldEntry.close();
            }

            return result;
        }

        return null;
    }

    @Nullable
    public ChunkRenderSchematicEntry markForRebuildOrNull(BlockPos origin, boolean immediate)
    {
        ChunkRenderSchematicEntry result = this.getOrNull(origin);

        if (result != null)
        {
            result.setNeedsRebuild(immediate);
        }

        return result;
    }

    public void clearAll()
    {
        this.cache.forEach(
                (key, entry) ->
                        entry.close()
        );

        this.cache.clear();
    }

    @Override
    public void close() throws Exception
    {
        this.clearAll();
    }
}
