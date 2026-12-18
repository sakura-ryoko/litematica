package fi.dy.masa.litematica.render.schematic.tasks;

import jdk.jfr.Experimental;

import net.minecraft.world.level.ChunkPos;

/**
 * "Render Thread" means this task Requires to be run on the Main "Render Thread" of Minecraft
 */
@Experimental
@Deprecated
public abstract class RenderSchematicVanillaTask extends AbstractRenderSchematicTask
{
    protected RenderSchematicVanillaTask(int chunkX, int chunkZ)
    {
        super(chunkX, chunkZ, true);
    }

    protected RenderSchematicVanillaTask(ChunkPos chunkPos)
    {
        super(chunkPos, true);
    }

    protected RenderSchematicVanillaTask(Long longPos)
    {
        super(longPos, true);
    }
}
