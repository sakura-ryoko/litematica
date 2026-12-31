package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import jdk.jfr.Experimental;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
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
public class SchematicDaemonRenderTaskSetupTerrain extends SchematicDaemonRenderTask
{
    private final Runnable task;
    private final IWorldSchematicRenderer worldRenderer;
    private final Frustum frustum;
    private final Vec3d cameraPos;
    private final BlockPos viewPos;
    private final int renderDistance;
    private final ProfilerFiller profiler;

    public SchematicDaemonRenderTaskSetupTerrain(Supplier<WorldSchematic> worldSupplier,
                                                 IWorldSchematicRenderer worldRenderer,
                                                 Frustum frustum, Vec3d cameraPos,
                                                 BlockPos viewPos, ChunkPos viewChunk,
                                                 int renderDistance,
                                                 ProfilerFiller profiler)
    {
        super(worldSupplier, viewChunk);
        this.task = this.buildTask();
        this.worldRenderer = worldRenderer;
        this.cameraPos = cameraPos;
        this.frustum = frustum;
        this.viewPos = viewPos;
        this.renderDistance = renderDistance;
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
            List<ChunkPos> positions = DataManager.getSchematicPlacementManager().getAndUpdateVisibleChunks(this.pos());
            final int centerChunkX = (this.viewPos.getX() >> 4);
            final int centerChunkZ = (this.viewPos.getZ() >> 4);
            int count = 0;

            for (ChunkPos cp : positions)
            {
                final int cx = cp.x();
                final int cz = cp.z();

                if (Math.abs(cx - centerChunkX) <= this.renderDistance &&
                    Math.abs(cz - centerChunkZ) <= this.renderDistance &&
                    this.worldSupplier().get().getChunkSource().hasChunk(cx, cz))
                {
                    SchematicRendererEntry entry = this.worldRenderer.getRendererEntryCache().get(cp);

                    if (entry != null && !entry.isInvalid())
                    {
                        if (this.frustum.isVisible(entry.bb()))
                        {
                            if (entry.needsRebuild() && cp.equals(this.pos()))
                            {
                                entry.setNeedsRebuild(true);
                            }

                            this.scheduleRebuild(entry, cx, cz);
                            count++;
                        }
                    }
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
            BlockPos pos = entry.origin().offset(8, 8, 8);
            boolean isNear = pos.distSqr(this.viewPos) < 1024.0D;

            if (entry.needsWorldView())
            {
                entry.rebuildWorldView(this.worldSupplier().get());
            }

            if (!entry.needsRebuild() && !entry.needsImmediateRebuild())
            {
                entry.setNeedsRebuild(false);
            }

            if (!entry.needsImmediateRebuild() && !isNear)
            {
                // Put in Deferred Queue
                SchematicRenderDaemonHandler.INSTANCE.addDeferredTask(
                        new SchematicDaemonRenderTaskRebuild(this.worldSupplier(), this.worldRenderer, entry, this.cameraPos, boxes, this.profiler)
                );
            }
            else
            {
                SchematicRenderDaemonHandler.INSTANCE.addTask(
                        new SchematicDaemonRenderTaskRebuild(this.worldSupplier(), this.worldRenderer, entry, this.cameraPos, boxes, this.profiler)
                );
            }
        }
    }
}
