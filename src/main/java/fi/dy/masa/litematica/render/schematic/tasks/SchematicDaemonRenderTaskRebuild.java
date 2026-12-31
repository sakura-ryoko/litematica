package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.List;
import java.util.function.Supplier;
import jdk.jfr.Experimental;

import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.malilib.util.position.LayerRange;
import fi.dy.masa.malilib.util.position.Vec3d;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.cache.SchematicRendererBufferPack;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderData;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.render.schematic.block.BlockModelCacheSchematic;
import fi.dy.masa.litematica.render.schematic.block.BlockModelRendererSchematic;
import fi.dy.masa.litematica.render.schematic.block.FluidModelRendererSchematic;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderer;
import fi.dy.masa.litematica.render.schematic.overlay.SchematicOverlayRenderer;
import fi.dy.masa.litematica.world.ChunkSchematicState;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class SchematicDaemonRenderTaskRebuild extends SchematicDaemonRenderTask
{
    private final Runnable task;
    private final IWorldSchematicRenderer worldRenderer;
    private final Vec3d cameraPos;
    private final List<IntBoundingBox> boxes;
    private final SchematicRendererEntry entry;
    private final SchematicRendererBufferPack pack;
    private final ProfilerFiller profiler;

    public SchematicDaemonRenderTaskRebuild(Supplier<WorldSchematic> worldSupplier,
                                            IWorldSchematicRenderer worldRenderer,
                                            SchematicRendererEntry entry,
                                            Vec3d cameraPos, List<IntBoundingBox> boxes,
                                            ProfilerFiller profiler)
    {
        super(worldSupplier, entry.cp());
        this.task = this.buildTask();
        this.worldRenderer = worldRenderer;
        this.entry = entry;
        this.pack = SchematicRendererBufferPack.create();
        this.cameraPos = cameraPos;
        this.boxes = boxes;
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
            if (this.boxes.isEmpty() || this.entry.isInvalid()) { return; }
            if (this.entry.needsRebuild() || this.entry.needsImmediateRebuild())
            {
                this.entry.rebuildWorldView(SchematicWorldHandler.getSchematicWorld());

                if (this.entry.schematicWorldView().isEmpty() || this.entry.clientWorldView().isEmpty())
                {
                    return;
                }

                final LayerRange range = DataManager.getRenderLayerRange();
                final BlockPos origin = this.origin().immutable();

                final int minX = origin.getX();
                final int minY = origin.getY();
                final int minZ = origin.getZ();
                final int maxX = minX + 15;
                final int maxY = minY + this.worldSupplier().get().getHeight();
                final int maxZ = minZ + 15;

                if (range.intersectsBox(minX, minY, minZ, maxX, maxY, maxZ))
                {
                    final double x = this.cameraPos.x - origin.getX();
                    final double y = this.cameraPos.y - origin.getY();
                    final double z = this.cameraPos.z - origin.getZ();
                    final int bottomY = origin.getY();
                    boolean isImmediate = this.entry.needsImmediateRebuild();

                    this.initSettings();
                    this.entry.markCompiling();

                    SchematicChunkRenderData data = SchematicChunkRenderData.create(this.pos().pack());
                    SchematicChunkRenderer chunkRenderer = new SchematicChunkRenderer(origin, this.layerSettings());
                    SchematicOverlayRenderer overlayRenderer = new SchematicOverlayRenderer(origin, this.overlaySettings());
                    BlockModelRendererSchematic blockRenderer = new BlockModelRendererSchematic();
                    FluidModelRendererSchematic fluidRenderer = new FluidModelRendererSchematic(BlockModelCacheSchematic.INSTANCE.fluidStateModelSet());

                    blockRenderer.toggleAO(true);
                    blockRenderer.toggleCulling(true);
                    blockRenderer.reload();
                    blockRenderer.enableCache();
                    chunkRenderer.prepareRenderer(origin);
                    overlayRenderer.prepareRenderer(origin);

                    for (IntBoundingBox box : this.boxes)
                    {
                        box = range.getClampedRenderBoundingBox(box);

                        // The rendered layer(s) don't intersect this sub-volume
                        if (box == null)
                        {
                            continue;
                        }

                        BlockPos posFrom = new BlockPos(box.minX(), box.minY(), box.minZ());
                        BlockPos posTo = new BlockPos(box.maxX(), box.maxY(), box.maxZ());

                        for (BlockPos posMutable : BlockPos.MutableBlockPos.betweenClosed(posFrom, posTo))
                        {
                            // Fluid models and the overlay use the VertexConsumer#vertex(x, y, z) method.
                            // Fluid rendering and the overlay do not use the MatrixStack.
                            // Block models use the VertexConsumer#quad() method, and they use the MatrixStack.
                            Vec3 offset = new Vec3(posMutable.getX() & 0xF, posMutable.getY() - bottomY, posMutable.getZ() & 0xF);
                            BlockPos blockPos = posMutable.immutable();

                            final BlockState stateSchematic = this.entry.schematicWorldView().getBlockState(blockPos);
                            final BlockState stateClient = this.entry.clientWorldView().getBlockState(blockPos);
                            final boolean clientHasAir = stateClient.isAir();
                            final boolean schematicHasAir = stateSchematic.isAir();
                            final boolean missing = clientHasAir && !schematicHasAir && (stateSchematic.getRenderShape() == RenderShape.MODEL);

                            if (schematicHasAir && clientHasAir)
                            {
                                continue;
                            }

                            chunkRenderer.renderBlocks(this.worldRenderer, blockRenderer, fluidRenderer, blockPos, offset, stateSchematic, stateClient, this.entry, this.pack, data, this.profiler);
                            overlayRenderer.renderOverlays(this.worldRenderer, blockPos, stateSchematic, stateClient, missing, this.entry, this.pack, data, this.profiler);
                        }
                    }

                    blockRenderer.disableCache();

                    chunkRenderer.postRender(x, y, z, this.entry, this.pack, data, this.profiler);
                    overlayRenderer.postRender(x, y, z, this.entry, this.pack, data, this.profiler);

                    data.setTimeBuilt(this.worldSupplier().get().getGameTime());
                    this.entry.setChunkRenderData(data.lock());
                    this.entry.markCompiled();
                    this.entry.setNeedsUpload(isImmediate);

                    if (this.worldRenderer.getChunkSchematicState(this.cx(), this.cz()).atLeast(ChunkSchematicState.RENDERED))
                    {
                        this.worldRenderer.setChunkSchematicState(this.cx(), this.cz(), ChunkSchematicState.RENDERED);
                    }
                }
                else
                {
                    // Render Data is already "empty" and locked.
                    this.entry.markEmpty();
                }

                // TODO - Store Entry in cache?
            }
        };
    }
}
