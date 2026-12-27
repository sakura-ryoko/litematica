package fi.dy.masa.litematica.render.schematic.chunk;

import java.util.HashSet;
import java.util.Set;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.AbstractSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.ChunkRenderDispatcherBufferPack;
import fi.dy.masa.litematica.render.schematic.block.BlockModelRendererSchematic;
import fi.dy.masa.litematica.render.schematic.block.FluidModelRendererSchematic;
import fi.dy.masa.litematica.render.schematic.block.IBlockOutputSchematic;
import fi.dy.masa.litematica.render.schematic.block.IFluidOutputSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;

@Experimental
@Deprecated
public class SchematicChunkRenderer extends AbstractSchematicRenderer<SchematicChunkRendererState, ChunkSectionLayer>
{
    private final Set<ChunkSectionLayer> layersUsed;
    public SchematicChunkRenderer(BlockPos origin)
    {
        super(origin, new SchematicChunkRendererState());
        this.layersUsed = new HashSet<>();
        this.prepareRenderer(origin);
    }

    @Override
    public BufferBuilderSchematic builder(ChunkRenderDispatcherBufferPack pack, ChunkSectionLayer layer)
    {
        this.setUsed(layer);
        return pack.getSchematicBuilder(layer);
    }

    @Override
    public void setUsed(ChunkSectionLayer layer)
    {
        this.layersUsed.add(layer);
    }

    @Override
    public void clearUsed()
    {
        this.layersUsed.clear();
    }

    @Override
    public Set<ChunkSectionLayer> getUsed()
    {
        return this.layersUsed;
    }

    @Override
    public void renderBlocks(IWorldSchematicRenderer worldRenderer,
                             BlockModelRendererSchematic blockRenderer, FluidModelRendererSchematic fluidRenderer,
                             BlockPos pos, Vec3 offset,
                             BlockState stateSchematic, BlockState stateClient,
                             SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler)
    {
        profiler.push("render_blocks");
        IBlockOutputSchematic blockOutput = (bx, by, bz, quad, inst) ->
        {
            boolean translucent = this.state.asTranslucent();
            ChunkSectionLayer layer = translucent ? ChunkSectionLayer.TRANSLUCENT : quad.materialInfo().layer();
//					LOGGER.error("blockOutput: layer: {}", layer.label());
            BufferBuilderSchematic builder = this.builder(pack, layer);

            if (!entry.chunkRenderData().isBlockLayerStarted(layer))
            {
                entry.chunkRenderData().setBlockLayerStarted(layer);
            }

            builder.putBlockBakedQuad(bx, by, bz, quad, inst);
        };

        IFluidOutputSchematic fluidOutput = (fluidLayer) ->
        {
//					LOGGER.warn("fluidOutput: layer: {}", fluidLayer.label());
            BufferBuilderSchematic builder = this.builder(pack, fluidLayer);

            if (!entry.chunkRenderData().isBlockLayerStarted(fluidLayer))
            {
                entry.chunkRenderData().setBlockLayerStarted(fluidLayer);
            }

            // Already applied Offset
//					builder.add(x, y + offsetY, z, quad, color, brightness, lightCoords);
            return builder;
        };

        boolean clientHasAir = stateClient.isAir();
//        boolean schematicHasAir = stateSchematic.isAir();

        if (clientHasAir || (stateSchematic != stateClient && this.state.offset()))
        {
            if (stateSchematic.hasBlockEntity())
            {
                this.addBlockEntity(worldRenderer, stateSchematic, pos, entry);
            }

            FluidState fluidState = stateSchematic.getFluidState();

            if (!fluidState.isEmpty() && this.state.fluids())
            {
                profiler.popPush("render_build_fluids");
                final int offsetY = ((pos.getY() >> 4) << 4) - this.origin.getY();
                worldRenderer.renderFluid(fluidRenderer, entry.schematicWorldView(), stateSchematic, fluidState, pos, fluidOutput, offsetY);
            }

            if (stateSchematic.getRenderShape() == RenderShape.MODEL)
            {
                profiler.popPush("render_build_blocks");
                worldRenderer.renderBlock(blockRenderer, entry.schematicWorldView(), stateSchematic, pos, offset, blockOutput);
            }
        }

        profiler.pop();
    }

    private void addBlockEntity(IWorldSchematicRenderer worldRenderer, BlockState state, BlockPos pos, SchematicRendererEntry entry)
    {
        BlockEntity te = entry.schematicWorldView().getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);

        if (te == null)
        {
            te = ((EntityBlock) state.getBlock()).newBlockEntity(pos, state);

            if (te != null)
            {
                entry.schematicWorldView().world.getChunkAt(pos).addAndRegisterBlockEntity(te);
                entry.schematicWorldView().addBlockEntity(pos, te);
            }
        }

        if (te != null)
        {
            BlockEntityRenderer<BlockEntity, BlockEntityRenderState> tesr = worldRenderer.getBlockEntityRenderer().getRenderer(te);

            if (tesr != null)
            {
                if (tesr.shouldRenderOffScreen())
                {
                    // Beacons, Structure Blocks?
                    entry.chunkRenderData().getMeshDataCache().addNoCullBlockEntity(te);
                }
                else
                {
                    entry.chunkRenderData().getMeshDataCache().addBlockEntity(te);
                }
            }
        }
    }

    @Override
    public void renderOverlays(IWorldSchematicRenderer worldRenderer, BlockPos pos, BlockState stateSchematic, BlockState stateClient, boolean missing, SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler)
    {
        // N/F
    }

    @Override
    public void postRender(double x, double y, double z, SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler)
    {
        profiler.push("post_render_blocks");

        //if (GuiBase.isCtrlDown()) System.out.printf("postRenderOverlays\n");
        for (ChunkSectionLayer layer : ChunkRenderLayers.BLOCK_RENDER_LAYERS)
        {
            if (entry.chunkRenderData().isBlockLayerStarted(layer))
            {
                try
                {
                    entry.chunkRenderData().setBlockLayerUsed(layer);
                    this.postRenderEach(layer, x, y, z, entry, pack, profiler);
                }
                catch (Exception e)
                {
                    LOGGER.error("postRender() [VBO] failed to postRenderBlocks() for layer [{}] --> {}", layer.label(), e.toString());
                }
            }
        }

        profiler.pop();
    }

    @Override
    public void postRenderEach(ChunkSectionLayer layer, double x, double y, double z, SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler)
            throws RuntimeException
    {
//        LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}]", layer.label());

        if (!entry.chunkRenderData().isBlockLayerEmpty(layer))
        {
            MeshDataSchematic meshData;

            if (entry.chunkRenderData().getMeshDataCache().hasMeshData(layer))
            {
                MeshDataSchematic oldMesh = entry.chunkRenderData().getMeshDataCache().getMeshDataOrNull(layer);

                if (oldMesh != null)
                {
                    oldMesh.close();
                }
            }

            if (pack.builderCache().hasBuilder(layer))
            {
                BufferBuilderSchematic builder = pack.getSchematicBuilder(layer);
                meshData = builder.buildSchematicMesh();

                if (meshData == null)
                {
                    LOGGER.error("[VBO] postRenderEach(): layer: [{}] -- Mesh is null!", layer.label());
                    entry.chunkRenderData().setBlockLayerUnused(layer);
                    return;
                }
                else
                {
//                    LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}] -- Save Mesh Data; VC: [{}]", layer.label(), meshData.drawState().vertexCount());
                    entry.chunkRenderData().getMeshDataCache().saveMeshData(layer, meshData);
                }
            }
            else
            {
                LOGGER.error("[VBO] postRenderEach(): layer: [{}] -- Invalid Builder", layer.label());
                entry.chunkRenderData().setBlockLayerUnused(layer);
                return;
            }

            boolean resortBlocks = this.state.resorting();

            if (layer.translucent() && resortBlocks)
            {
                try
                {
//                    LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}] --> RESORT", layer.label());
                    this.resortEach(layer, x, y, z, entry, pack, profiler);
                }
                catch (Exception e)
                {
                    LOGGER.error("[VBO] postRenderEach(): layer: [{}] -- resortRenderBlocks() Exception: {}", layer.label(), e.getLocalizedMessage());
                    throw new RuntimeException(e.toString());
                }
            }
        }
        else
        {
            LOGGER.error("[VBO] postRenderEach(): layer: [{}] -- Layer not started!", layer.label());
        }

//        LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}] --> END", layer.label());
    }

    @Override
    public void resort(double x, double y, double z, SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler)
    {
        if (this.state.resorting())
        {
            for (ChunkSectionLayer layer : ChunkRenderLayers.BLOCK_RENDER_LAYERS)
            {
                if (layer.translucent() &&
                    !entry.chunkRenderData().isBlockLayerEmpty(layer) &&
                    entry.chunkRenderData().getMeshDataCache().hasMeshData(layer))
                {
                    try
                    {
                        this.resortEach(layer, x, y, z, entry, pack, profiler);

                        // TODO - Save mesh?
                    }
                    catch (Exception e)
                    {
                        throw new RuntimeException(e.toString());
                    }
                }
            }
        }
    }

    @Override
    public void resortEach(ChunkSectionLayer layer, double x, double y, double z, SchematicRendererEntry entry, ChunkRenderDispatcherBufferPack pack, ProfilerFiller profiler)
            throws InterruptedException
    {
//        LOGGER.warn("[VBO] resortRenderBlocks() layer [{}]", layer.label());

        if (!entry.chunkRenderData().isBlockLayerEmpty(layer))
        {
            ByteBufferBuilder allocator = pack.allocatorCache().getAllocator(layer);
            MeshDataSchematic meshData;

            if (allocator == null)
            {
                entry.chunkRenderData().setBlockLayerUnused(layer);
                return;
            }
            if (!entry.chunkRenderData().getMeshDataCache().hasMeshData(layer))
            {
                entry.chunkRenderData().setBlockLayerUnused(layer);
                return;
            }

            meshData = entry.chunkRenderData().getMeshDataCache().getMeshDataOrNull(layer);

            if (meshData == null)
            {
                entry.chunkRenderData().setBlockLayerUnused(layer);
                return;
            }

            boolean resortBlocks = this.state.resorting();

            if (layer.translucent() && resortBlocks)
            {
                MeshData.SortState sortingData;
                VertexSorting sorter = VertexSorting.byDistance((float) x, (float) y, (float) z);

                if (!entry.chunkRenderData().getMeshDataCache().hasTransparentSortingDataForBlockLayer(layer))
                {
                    sortingData = meshData.sortQuadsSchematic(allocator, sorter);   // , layer

                    if (sortingData == null)
                    {
                        throw new InterruptedException("Sort State failure");
                    }

                    entry.chunkRenderData().getMeshDataCache().setTransparentSortingDataForBlockLayer(layer, sortingData);
                }
                else
                {
                    sortingData = entry.chunkRenderData().getMeshDataCache().getTransparentSortingDataForBlockLayer(layer);
                }

                if (sortingData == null)
                {
                    throw new InterruptedException("Sorting Data failure");
                }
            }
        }
    }
}
