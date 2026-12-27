package fi.dy.masa.litematica.render.schematic;

import java.util.Set;
import jdk.jfr.Experimental;
import org.apache.logging.log4j.Logger;

import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.block.BlockModelRendererSchematic;
import fi.dy.masa.litematica.render.schematic.block.FluidModelRendererSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;

@Experimental
@Deprecated
public abstract class AbstractSchematicRenderer<State extends ISchematicRendererState<?, ?>, RenderType>
{
    protected static final Logger LOGGER = Litematica.LOGGER;
    protected State state;
    protected BlockPos origin;
    protected BlockPos.MutableBlockPos chunkRelativePos;

    public AbstractSchematicRenderer(BlockPos origin, State state)
    {
        this.state = state;
        this.state.initSettings();
        this.setOrigin(origin);
    }

    public void setOrigin(BlockPos origin)
    {
        this.chunkRelativePos = new BlockPos.MutableBlockPos();
        this.origin = origin;
    }

    protected BlockPos.MutableBlockPos getChunkRelativePosition(BlockPos pos)
    {
        return this.chunkRelativePos.set(pos.getX() & 0xF, pos.getY() - this.origin.getY(), pos.getZ() & 0xF);
    }

    public void prepareRenderer(BlockPos origin)
    {
        this.state.initSettings();
        this.clearUsed();
        this.setOrigin(origin.immutable());
    }

    public abstract BufferBuilderSchematic builder(ChunkRenderDispatcherBufferPack pack, RenderType type);

    public abstract void setUsed(RenderType type);

    public abstract void clearUsed();

    public abstract Set<RenderType> getUsed();

    public abstract void renderBlocks(IWorldSchematicRenderer worldRenderer,
                                      BlockModelRendererSchematic blockRenderer,
                                      FluidModelRendererSchematic fluidRenderer,
                                      BlockPos pos, Vec3 offset,
                                      BlockState stateSchematic, BlockState stateClient,
                                      SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler);

    public abstract void renderOverlays(IWorldSchematicRenderer worldRenderer, BlockPos pos,
                                        BlockState stateSchematic, BlockState stateClient, boolean missing,
                                        SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler);

    public abstract void postRender(double x, double y, double z,
                                    SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler);

    public abstract void postRenderEach(RenderType type, double x, double y, double z,
                                        SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler)
            throws RuntimeException;

    public abstract void resort(double x, double y, double z,
                                SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler);

    public abstract void resortEach(RenderType type, double x, double y, double z,
                                    SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler)
            throws InterruptedException;
}
