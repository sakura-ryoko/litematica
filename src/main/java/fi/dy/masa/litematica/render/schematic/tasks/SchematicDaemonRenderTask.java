package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.function.Supplier;
import jdk.jfr.Experimental;

import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.litematica.world.WorldSchematic;

/**
 * "Daemon Thread" means that this task is safe to be run off-thread
 */
@Experimental
@Deprecated
public abstract class SchematicDaemonRenderTask extends AbstractSchematicRenderTask
{
    protected SchematicDaemonRenderTask(Supplier<WorldSchematic> world, int chunkX, int chunkZ)
    {
        super(world, chunkX, chunkZ, false);
    }

    protected SchematicDaemonRenderTask(Supplier<WorldSchematic> world, ChunkPos chunkPos)
    {
        super(world, chunkPos, false);
    }

    protected SchematicDaemonRenderTask(Supplier<WorldSchematic> world, Long longPos)
    {
        super(world, longPos, false);
    }
}
