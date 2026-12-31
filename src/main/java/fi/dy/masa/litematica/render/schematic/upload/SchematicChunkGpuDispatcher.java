package fi.dy.masa.litematica.render.schematic.upload;

import java.util.concurrent.ConcurrentHashMap;
import jdk.jfr.Experimental;

@Experimental
@Deprecated
public class SchematicChunkGpuDispatcher implements AutoCloseable
{
    private final ConcurrentHashMap<Long, SchematicChunkGpuUploader> uploaders;

    public SchematicChunkGpuDispatcher()
    {
        this.uploaders = new ConcurrentHashMap<>(1024, 0.9f, 2);
    }

    public int size()
    {
        return this.uploaders.size();
    }

    public boolean isEmpty()
    {
        return this.uploaders.isEmpty();
    }

    public SchematicChunkGpuUploader addOrGet(final long pos)
    {
        return this.uploaders.computeIfAbsent(pos, k -> new SchematicChunkGpuUploader());
    }

    public void remove(final long pos)
    {
        try (SchematicChunkGpuUploader remove = this.uploaders.remove(pos))
        {
            if (remove != null)
            {
                remove.destroy();
            }
        }
        catch (Exception ignored)
        {
        }
    }

    public void destroy()
    {
        for (SchematicChunkGpuUploader uploader : this.uploaders.values())
        {
            if (uploader != null)
            {
                uploader.destroy();
            }
        }

        this.uploaders.clear();
    }

    @Override
    public void close() throws Exception
    {
        this.destroy();
    }
}
