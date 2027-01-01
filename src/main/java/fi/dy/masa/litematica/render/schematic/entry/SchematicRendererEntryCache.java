package fi.dy.masa.litematica.render.schematic.entry;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.Nullable;
import com.google.common.collect.ImmutableList;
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
    public SchematicRendererEntry getOrNull(long packed)
    {
        return this.cache.getOrDefault(packed, null);
    }

    public SchematicRendererEntry destroyAndGetNew(long packed)
    {
        try (SchematicRendererEntry removed = this.cache.remove(packed))
        {
            if (removed != null)
            {
                removed.destroy();
            }
        }

        return this.store(SchematicRendererEntry.create(ChunkPos.unpack(packed)));
    }

    @Nullable
    public SchematicRendererEntry get(ChunkPos cp)
    {
        long packed = cp.pack();

        if (this.cache.containsKey(packed))
        {
            return this.cache.get(packed);
        }

        return this.store(SchematicRendererEntry.create(cp));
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

        return this.store(SchematicRendererEntry.create(cp));
    }

    public boolean hasAnyUpdates()
    {
        AtomicBoolean result = new AtomicBoolean(false);
        this.cache.forEach((l, entry) ->
                           {
                               if (!entry.isInvalid() && (entry.needsRebuild() || entry.needsImmediateRebuild()))
                               {
                                   result.set(true);
                               }
                           }
        );

        return result.get();
    }

    public boolean hasAnyUploads()
    {
        AtomicBoolean result = new AtomicBoolean(false);
        this.cache.forEach((l, entry) ->
                           {
                               if (!entry.isInvalid() && (entry.needsUpload() || entry.needsImmediateUpload()))
                               {
                                   result.set(true);
                               }
                           }
        );

        return result.get();
    }

    public ImmutableList<Long> getPendingRebuilds()
    {
        ImmutableList.Builder<Long> builder = new ImmutableList.Builder<>();

        this.cache.forEach((l, entry) ->
                           {
                               if (!entry.isInvalid() && (entry.needsRebuild() || entry.needsImmediateRebuild()))
                               {
                                   builder.add(l);
                               }
                           }
        );

        return builder.build();
    }

    public ImmutableList<Long> getPendingUploads()
    {
        ImmutableList.Builder<Long> builder = new ImmutableList.Builder<>();

        this.cache.forEach((l, entry) ->
                           {
                               if (!entry.isInvalid() && (entry.needsUpload() || entry.needsImmediateUpload()))
                               {
                                   builder.add(l);
                               }
                           }
        );

        return builder.build();
    }

    public ImmutableList<Long> getCompiledAndUploadedChunks()
    {
        ImmutableList.Builder<Long> builder = new ImmutableList.Builder<>();

        this.cache.forEach((l, entry) ->
                           {
                               if (!entry.isInvalid() && entry.hasData() && entry.compiled() && entry.uploaded())
                               {
                                   builder.add(l);
                               }
                           }
        );

        return builder.build();
    }

    public ImmutableList<Long> getResortingChunks()
    {
        ImmutableList.Builder<Long> builder = new ImmutableList.Builder<>();

        this.cache.forEach((l, entry) ->
                           {
                               if (!entry.isInvalid() && entry.hasData() && entry.compiled() && entry.resorting())
                               {
                                   builder.add(l);
                               }
                           }
        );

        return builder.build();
    }

    public void stopAllUpdates()
    {
        this.cache.forEach((l, entry) -> entry.markInvalid());
    }

    public int size()
    {
        return this.cache.size();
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
