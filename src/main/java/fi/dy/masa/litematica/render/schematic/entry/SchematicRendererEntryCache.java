package fi.dy.masa.litematica.render.schematic.entry;

import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import jdk.jfr.Experimental;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

@Experimental
@Deprecated
public class SchematicRendererEntryCache implements AutoCloseable
{
    private final ConcurrentHashMap<Long, SchematicRendererEntry> cache;

    public SchematicRendererEntryCache()
    {
        this.cache = new ConcurrentHashMap<>(1024, 0.9f, 2);
    }

    public SchematicRendererEntry store(final SchematicRendererEntry entry)
    {
        ChunkPos cp = entry.cp();
        long packed = cp.pack();

        SchematicRendererEntry oldEntry = this.cache.put(packed, entry);

        if (oldEntry != null)
        {
            oldEntry.markInvalid();
            oldEntry.destroy();
        }

        return entry;
    }

    @Nullable
    public SchematicRendererEntry get(BlockPos origin)
    {
        ChunkPos cp = ChunkPos.containing(origin);
        long packed = cp.pack();

        if (this.cache.containsKey(packed))
        {
            return this.cache.get(packed);
        }

        return this.store(SchematicRendererEntry.create(origin));
    }

    @Nullable
    public SchematicRendererEntry markForRebuild(BlockPos origin, boolean immediate)
    {
        SchematicRendererEntry result = this.get(origin);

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
                        entry.destroy()
        );

        this.cache.clear();
    }

    @Override
    public void close() throws Exception
    {
        this.destroy();
    }
}
