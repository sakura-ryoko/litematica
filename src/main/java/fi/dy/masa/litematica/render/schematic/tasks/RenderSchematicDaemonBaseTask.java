package fi.dy.masa.litematica.render.schematic.tasks;

import jdk.jfr.Experimental;

import net.minecraft.world.level.ChunkPos;

/**
 * "Daemon Thread" means that this task is safe to be run off-thread
 */
@Experimental
@Deprecated
public abstract class RenderSchematicDaemonBaseTask extends AbstractRenderSchematicTask
{
    protected RenderSchematicDaemonBaseTask(int chunkX, int chunkZ)
    {
        super(chunkX, chunkZ, false);
    }

    protected RenderSchematicDaemonBaseTask(ChunkPos chunkPos)
    {
        super(chunkPos, false);
    }

    protected RenderSchematicDaemonBaseTask(Long longPos)
    {
        super(longPos, false);
    }
}
