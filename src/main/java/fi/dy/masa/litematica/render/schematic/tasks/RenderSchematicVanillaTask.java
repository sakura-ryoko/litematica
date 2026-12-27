package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.function.Supplier;
import jdk.jfr.Experimental;

import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.litematica.world.WorldSchematic;

/**
 * "Render Thread" means this task Requires to be run on the Main "Render Thread" of Minecraft
 */
@Experimental
@Deprecated
public abstract class RenderSchematicVanillaTask extends AbstractRenderSchematicTask
{
    protected RenderSchematicVanillaTask(Supplier<WorldSchematic> world, int chunkX, int chunkZ)
    {
        super(world, chunkX, chunkZ, true);
    }

    protected RenderSchematicVanillaTask(Supplier<WorldSchematic> world, ChunkPos chunkPos)
    {
        super(world, chunkPos, true);
    }

    protected RenderSchematicVanillaTask(Supplier<WorldSchematic> world, Long longPos)
    {
        super(world, longPos, true);
    }
}
