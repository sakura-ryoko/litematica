package fi.dy.masa.litematica.render.schematic.entry;

import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import jdk.jfr.Experimental;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.litematica.world.SchematicWorldHandler;

@Experimental
public class SchematicRendererEntryCache implements AutoCloseable
{
    private final ConcurrentHashMap<Long, SchematicRendererEntry> cache;

    public SchematicRendererEntryCache()
    {
        this.cache = new ConcurrentHashMap<>(1024, 0.9f, 2);
    }

    public void store(final SchematicRendererEntry entry)
    {
        ChunkPos cp = entry.cp();
        long packed = cp.pack();

        SchematicRendererEntry oldEntry = this.cache.put(packed, entry);

        if (oldEntry != null)
        {
            oldEntry.close();
        }
    }

    @Nullable
    public SchematicRendererEntry getOrNull(BlockPos origin)
    {
        ChunkPos cp = ChunkPos.containing(origin);
        long packed = cp.pack();

        if (this.cache.containsKey(packed))
        {
            return this.cache.get(packed);
        }

        SchematicRendererEntry result = SchematicRendererEntry.create(origin, SchematicWorldHandler.getSchematicWorld());

        if (result != null)
        {
            SchematicRendererEntry oldEntry = this.cache.put(packed, result);

            if (oldEntry != null)
            {
                oldEntry.close();
            }

            return result;
        }

        return null;
    }

    @Nullable
    public SchematicRendererEntry markForRebuildOrNull(BlockPos origin, boolean immediate)
    {
        SchematicRendererEntry result = this.getOrNull(origin);

        if (result != null)
        {
            result.setNeedsRebuild(immediate);
        }

        return result;
    }

    public void destroy()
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
        this.destroy();
    }
}
