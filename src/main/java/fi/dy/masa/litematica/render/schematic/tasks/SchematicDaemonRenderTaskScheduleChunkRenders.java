package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import jdk.jfr.Experimental;

import net.minecraft.util.profiling.ProfilerFiller;

import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.malilib.util.position.Vec3d;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacementManager;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class SchematicDaemonRenderTaskScheduleChunkRenders extends SchematicDaemonRenderTask
{
    private final Runnable task;
    private final IWorldSchematicRenderer worldRenderer;
    private final Vec3d cameraPos;
    private final boolean immediate;
    private final ProfilerFiller profiler;

    public SchematicDaemonRenderTaskScheduleChunkRenders(Supplier<WorldSchematic> worldSupplier,
                                                         IWorldSchematicRenderer worldRenderer,
                                                         Vec3d cameraPos,
                                                         int chunkX, int chunkZ, boolean immediate,
                                                         ProfilerFiller profiler)
    {
        super(worldSupplier, chunkX, chunkZ);
        this.task = this.buildTask();
        this.worldRenderer = worldRenderer;
        this.cameraPos = cameraPos;
        this.immediate = immediate;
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
            this.worldRenderer.getBatchDraw().resetMatching(this.cx(), this.cz());
//            this.worldRenderer.getChunkRendererGpuDispatcher().removeUploader(this.cx(), this.cz());

            SchematicRendererEntry entry = this.worldRenderer.getRendererEntryCache().destroyAndGetNew(this.asLong());

            if (entry != null)
            {
                entry.setNeedsRebuild(this.immediate);
                this.scheduleRebuild(entry, this.cx(), this.cz());
            }
        };
    }

    private void scheduleRebuild(SchematicRendererEntry entry, final int cx, final int cz)
    {

        if (SchematicRenderDaemonHandler.INSTANCE.hasAnyTasksFor(cx, cz))
        {
            SchematicRenderDaemonHandler.INSTANCE.removeAllTasksFor(cx, cz);
        }

        List<IntBoundingBox> boxes = new ArrayList<>();

        for (SchematicPlacementManager.PlacementPart part : DataManager.getSchematicPlacementManager().getPlacementPartsInChunk(cx, cz))
        {
            boxes.add(part.bb);
        }

        if (!boxes.isEmpty())
        {
            if (entry.needsWorldView())
            {
                entry.rebuildWorldView(this.worldSupplier().get());
            }

            if (entry.needsImmediateRebuild())
            {
                SchematicRenderDaemonHandler.INSTANCE.addTask(
                        new SchematicDaemonRenderTaskRebuild(this.worldSupplier(), this.worldRenderer, entry, this.cameraPos, boxes, this.profiler)
                );
            }
            else
            {
                // Put in Deferred Queue
                SchematicRenderDaemonHandler.INSTANCE.addDeferredTask(
                        new SchematicDaemonRenderTaskRebuild(this.worldSupplier(), this.worldRenderer, entry, this.cameraPos, boxes, this.profiler)
                );
            }
        }
    }
}
