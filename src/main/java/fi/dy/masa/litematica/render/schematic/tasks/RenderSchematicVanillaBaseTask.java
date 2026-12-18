package fi.dy.masa.litematica.render.schematic.tasks;

import jdk.jfr.Experimental;

import net.minecraft.world.level.ChunkPos;

/**
 * "Render Thread" means this task Requires to be run on the Main "Render Thread" of Minecraft
 */
@Experimental
@Deprecated
public abstract class RenderSchematicVanillaBaseTask extends AbstractRenderSchematicTask
{
    protected RenderSchematicVanillaBaseTask(int chunkX, int chunkZ)
    {
        super(chunkX, chunkZ, true);
    }

    protected RenderSchematicVanillaBaseTask(ChunkPos chunkPos)
    {
        super(chunkPos, true);
    }

    protected RenderSchematicVanillaBaseTask(Long longPos)
    {
        super(longPos, true);
    }
}
