package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import jdk.jfr.Experimental;

import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.malilib.util.position.Vec3d;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.Reference;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacementManager;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class SchematicDaemonRenderTaskUpdateChunks extends SchematicDaemonRenderTask
{
    private final Runnable task;
    private final IWorldSchematicRenderer worldRenderer;
    private final Vec3d cameraPos;
    private final ProfilerFiller profiler;
    private final long finishTimeNano;

    public SchematicDaemonRenderTaskUpdateChunks(Supplier<WorldSchematic> worldSupplier,
                                                 IWorldSchematicRenderer worldRenderer,
                                                 Vec3d cameraPos, ChunkPos viewChunk,
                                                 long finishTimeNano,
                                                 ProfilerFiller profiler)
    {
        super(worldSupplier, viewChunk);
        this.task = this.buildTask();
        this.worldRenderer = worldRenderer;
        this.cameraPos = cameraPos;
        this.finishTimeNano = finishTimeNano;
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
            List<Long> rebuilds = this.worldRenderer.getRendererEntryCache().getPendingRebuilds();
            int count = 0;

            for (long id : rebuilds)
            {
                if ((this.finishTimeNano - System.nanoTime()) < 0L)
                {
                    break;
                }

                SchematicRendererEntry entry = this.worldRenderer.getRendererEntryCache().destroyAndGetNew(id);

                if (entry != null)
                {
                    this.scheduleRebuild(entry, entry.cp().x(), entry.cp().z());
                }
            }

            if (Reference.DEBUG_MODE && count != 0)
            {
                Litematica.debugLog("SchematicDaemonRenderTaskSetupTerrain: Scheduled: [{}] chunks", count);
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

            if (!entry.needsRebuild() && !entry.needsImmediateRebuild())
            {
                entry.setNeedsRebuild(false);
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
