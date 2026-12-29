package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.List;
import java.util.function.Supplier;
import jdk.jfr.Experimental;

import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.cache.SchematicRendererBufferPack;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class RenderSchematicVanillaUploadTask extends RenderSchematicVanillaTask
{
    private final Runnable task;
    private final IWorldSchematicRenderer worldRenderer;
    private final Vec3 cameraPos;
    private final SchematicRendererEntry entry;
    private final SchematicRendererBufferPack pack;
    private final ProfilerFiller profiler;

    protected RenderSchematicVanillaUploadTask(Supplier<WorldSchematic> worldSupplier,
                                               IWorldSchematicRenderer worldRenderer,
                                               SchematicRendererEntry entry,
                                               Vec3 cameraPos, List<IntBoundingBox> boxes,
                                               ProfilerFiller profiler)
    {
        super(worldSupplier, entry.cp());
        this.task = this.buildTask();
        this.worldRenderer = worldRenderer;
        this.entry = entry;
        this.pack = SchematicRendererBufferPack.create();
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
        return () -> {};
    }
}
