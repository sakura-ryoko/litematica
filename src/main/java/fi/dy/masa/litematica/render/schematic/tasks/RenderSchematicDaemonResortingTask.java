package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.function.Supplier;
import jdk.jfr.Experimental;

import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.litematica.render.schematic.ChunkRenderDispatcherBufferPack;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderer;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.render.schematic.overlay.SchematicOverlayRenderer;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class RenderSchematicDaemonResortingTask extends RenderSchematicDaemonTask
{
    private final Runnable task;
    private final Vec3 cameraPos;
    private final SchematicRendererEntry entry;
    private final ChunkRenderDispatcherBufferPack pack;
    private final ProfilerFiller profiler;

    protected RenderSchematicDaemonResortingTask(Supplier<WorldSchematic> worldSupplier,
                                                 SchematicRendererEntry entry,
                                                 ChunkRenderDispatcherBufferPack pack,
                                                 Vec3 cameraPos,
                                                 ProfilerFiller profiler)
    {
        super(worldSupplier, entry.cp());
        this.task = this.buildTask();
        this.entry = entry;
        this.pack = pack;
        this.cameraPos = cameraPos;
        this.profiler = profiler;
    }

    @Override
    public void run()
    {
        this.task.run();
    }

    @Override
    protected Runnable buildTask()
    {
        return () ->
        {
            final BlockPos origin = this.origin().immutable();
            if (this.entry.schematicWorldView().isEmpty()) { return; }

            final double x = this.cameraPos.x - origin.getX();
            final double y = this.cameraPos.y - origin.getY();
            final double z = this.cameraPos.z - origin.getZ();

            SchematicChunkRenderer chunkRenderer = new SchematicChunkRenderer(origin);
            SchematicOverlayRenderer overlayRenderer = new SchematicOverlayRenderer(origin);

            chunkRenderer.prepareRenderer(origin);
            overlayRenderer.prepareRenderer(origin);

            chunkRenderer.resort(x, y, z, this.entry, this.pack, this.profiler);
            overlayRenderer.resort(x, y, z, this.entry, this.pack, this.profiler);
        };
    }
}
