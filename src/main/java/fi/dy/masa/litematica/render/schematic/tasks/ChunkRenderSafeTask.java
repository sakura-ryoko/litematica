package fi.dy.masa.litematica.render.schematic.tasks;

import jdk.jfr.Experimental;

import net.minecraft.world.level.ChunkPos;

/**
 * "Safe" mean that this task is safe to be run off-thread
 */
@Experimental
@Deprecated
public abstract class ChunkRenderSafeTask extends AbstractChunkRenderTask
{
    protected ChunkRenderSafeTask(int chunkX, int chunkZ)
    {
        super(chunkX, chunkZ, false);
    }

    protected ChunkRenderSafeTask(ChunkPos chunkPos)
    {
        super(chunkPos, false);
    }

    protected ChunkRenderSafeTask(Long longPos)
    {
        super(longPos, false);
    }
}
