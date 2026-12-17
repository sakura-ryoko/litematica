package fi.dy.masa.litematica.render.schematic.tasks;

import jdk.jfr.Experimental;

import net.minecraft.world.level.ChunkPos;

/**
 * "Unsafe" means this task Requires to be run on the Main "Render Thread" of Minecraft
 */
@Experimental
@Deprecated
public abstract class ChunkRenderUnsafeTask extends AbstractChunkRenderTask
{
    protected ChunkRenderUnsafeTask(int chunkX, int chunkZ)
    {
        super(chunkX, chunkZ, true);
    }

    protected ChunkRenderUnsafeTask(ChunkPos chunkPos)
    {
        super(chunkPos, true);
    }

    protected ChunkRenderUnsafeTask(Long longPos)
    {
        super(longPos, true);
    }
}
