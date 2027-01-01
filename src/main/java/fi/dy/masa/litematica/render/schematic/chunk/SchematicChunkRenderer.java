package fi.dy.masa.litematica.render.schematic.chunk;

import jdk.jfr.Experimental;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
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
import fi.dy.masa.litematica.render.schematic.block.*;
import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;
import fi.dy.masa.litematica.render.schematic.cache.SchematicRendererBufferPack;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.render.schematic.layers.SchematicChunkLayers;

@Experimental
@Deprecated
public class SchematicChunkRenderer extends AbstractSchematicRenderer<SchematicChunkRendererSettings>
{
    public SchematicChunkRenderer(BlockPos origin, SchematicChunkRendererSettings settings)
    {
        super(origin, settings);
        this.prepareRenderer(origin);
    }

    @Override
    public BufferBuilderSchematic builder(SchematicRendererBufferPack pack, SchematicChunkLayers layer)
    {
        return pack.getBuilder(layer);
    }

    @Override
    public void renderBlocks(IWorldSchematicRenderer worldRenderer,
                             BlockModelRendererSchematic blockRenderer, FluidModelRendererSchematic fluidRenderer,
                             BlockPos pos, Vec3 offset,
                             BlockState stateSchematic, BlockState stateClient,
                             SchematicRendererEntry entry, SchematicRendererBufferPack pack,
                             SchematicChunkRenderData data, ProfilerFiller profiler)
    {
        profiler.push("render_blocks");
        IBlockOutputSchematic blockOutput = (bx, by, bz, quad, inst) ->
        {
            boolean translucent = this.settings.asTranslucent();
            ChunkSectionLayer layer = translucent ? ChunkSectionLayer.TRANSLUCENT : quad.materialInfo().layer();
            SchematicChunkLayers type = SchematicChunkLayers.ofVanilla(layer);

            if (type != null)
            {
//					LOGGER.error("blockOutput: layer: {}", layer.label());
                BufferBuilderSchematic builder = this.builder(pack, type);

                if (!data.isLayerStarted(type))
                {
                    data.setLayerStarted(type);
                }

                builder.putBlockBakedQuad(bx, by, bz, quad, inst);
            }
        };

        IFluidOutputSchematic fluidOutput = (fluidLayer) ->
        {
//					LOGGER.warn("fluidOutput: layer: {}", fluidLayer.label());
            SchematicChunkLayers type = SchematicChunkLayers.ofVanilla(fluidLayer);

            if (type != null)
            {
                BufferBuilderSchematic builder = this.builder(pack, type);

                if (!data.isLayerStarted(type))
                {
                    data.setLayerStarted(type);
                }

                // Already applied Offset
//					builder.add(x, y + offsetY, z, quad, color, brightness, lightCoords);
                return builder;
            }

            throw new IllegalArgumentException("Invalid layer type");
        };

        boolean clientHasAir = stateClient.isAir();
//        boolean schematicHasAir = stateSchematic.isAir();

        if (clientHasAir || (stateSchematic != stateClient && this.settings.offset()))
        {
            if (stateSchematic.hasBlockEntity() && this.settings.tileEntities())
            {
                this.addBlockEntity(worldRenderer, stateSchematic, pos, entry, data);
            }

            FluidState fluidState = stateSchematic.getFluidState();

            if (!fluidState.isEmpty() && this.settings.fluids())
            {
                profiler.popPush("render_build_fluids");
                final int offsetY = ((pos.getY() >> 4) << 4) - this.origin.getY();
                this.renderFluid(worldRenderer, fluidRenderer, entry.schematicWorldView(), stateSchematic, fluidState, pos, fluidOutput, offsetY, profiler);
            }

            if (stateSchematic.getRenderShape() == RenderShape.MODEL && this.settings.blocks())
            {
                profiler.popPush("render_build_blocks");
                this.renderBlock(worldRenderer, blockRenderer, entry.schematicWorldView(), stateSchematic, pos, offset, blockOutput, profiler);
            }
        }

        profiler.pop();
    }

    private void renderBlock(IWorldSchematicRenderer worldRenderer,
                             BlockModelRendererSchematic renderer, BlockAndTintGetter world, BlockState state,
                             BlockPos pos, Vec3 offset, IBlockOutputSchematic output,
                             ProfilerFiller profiler)
    {
        try
        {
            profiler.push("render_block");
            BlockStateModel model = worldRenderer.getModelForState(state);

            if (model != null)
            {
                renderer.tessellateBlock(world, state, pos, offset, model, state.getSeed(pos), output);
            }

            profiler.pop();
        }
        catch (Throwable e)
        {
            LOGGER.error("renderBlock(): Exception rendering block at pos {} [{}]; {}", pos.toShortString(), state.toString(), e.getLocalizedMessage());
        }
    }

    private void renderFluid(IWorldSchematicRenderer worldRenderer,
                             FluidModelRendererSchematic renderer, BlockAndTintGetter world, BlockState blockState, FluidState fluidState,
                             BlockPos pos, IFluidOutputSchematic output, float offsetY,
                             ProfilerFiller profiler)
    {
        try
        {
            profiler.push("render_fluid");
            FluidModel model = BlockModelCacheSchematic.INSTANCE.fetchFluidModel(fluidState);   // Pre-Fetch

            if (model != null)
            {
                renderer.setYOffset(offsetY);
                renderer.tesselateSchematic(world, pos, output, blockState, fluidState);
            }

            profiler.pop();
        }
        catch (Throwable e)
        {
            LOGGER.error("renderFluid(): Exception rendering fluid at pos {} [{}]; {}", pos.toShortString(), fluidState.toString(), e.getLocalizedMessage());
        }
    }

    private void addBlockEntity(IWorldSchematicRenderer worldRenderer, BlockState state, BlockPos pos, SchematicRendererEntry entry, SchematicChunkRenderData data)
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
                    data.addNoCullBlockEntity(te);
                }
                else
                {
                    data.addBlockEntity(te);
                }
            }
        }
    }

    @Override
    public void renderOverlays(IWorldSchematicRenderer worldRenderer, BlockPos pos, BlockState stateSchematic, BlockState stateClient, boolean missing, SchematicRendererEntry entry, SchematicRendererBufferPack pack, SchematicChunkRenderData data, ProfilerFiller profiler)
    {
        // N/F
    }

    @Override
    public void postRender(double x, double y, double z, SchematicRendererEntry entry, SchematicRendererBufferPack pack, SchematicChunkRenderData data, ProfilerFiller profiler)
    {
        profiler.push("post_render_blocks");

        //if (GuiBase.isCtrlDown()) System.out.printf("postRenderOverlays\n");
        for (SchematicChunkLayers layer : SchematicChunkLayers.LAYERS)
        {
            if (data.isLayerStarted(layer))
            {
                try
                {
                    this.postRenderEach(layer, x, y, z, entry, pack, data, profiler);
                }
                catch (Exception e)
                {
                    LOGGER.error("postRender() [VBO] failed to postRenderBlocks() for layer [{}] --> {}", layer.name(), e.toString());
                }
            }
        }

        profiler.pop();
    }

    @Override
    public void postRenderEach(SchematicChunkLayers layer, double x, double y, double z, SchematicRendererEntry entry, SchematicRendererBufferPack pack, SchematicChunkRenderData data, ProfilerFiller profiler)
            throws RuntimeException
    {
//        LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}]", layer.label());

        if (data.isLayerStarted(layer))
        {
            if (pack.hasBuilder(layer))
            {
                BufferBuilderSchematic builder = pack.getBuilder(layer);
                MeshDataSchematic meshData = builder.buildSchematicMesh();

                if (meshData != null)
                {
                    MeshDataSchematic.SortState sortingData = null;

                    if (layer.translucent() && this.settings.resorting())
                    {
                        ByteBufferBuilder allocator = pack.getAllocator(layer);
                        VertexSorting sorter = VertexSorting.byDistance((float) x, (float) y, (float) z);
                        sortingData = meshData.sortQuadsSchematic(allocator, sorter);   // , ChunkSectionLayer.TRANSLUCENT
                    }

//                    LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}] -- Save Mesh Data; VC: [{}]", layer.label(), meshData.drawState().vertexCount());
                    data.storeMeshData(layer, meshData, sortingData);
                }
            }
            else
            {
                LOGGER.error("[VBO] postRenderEach(): layer: [{}] -- Invalid/Missing Builder", layer.name());
            }
        }
        else
        {
            LOGGER.error("[VBO] postRenderEach(): layer: [{}] -- Layer not started!", layer.name());
        }

//        LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}] --> END", layer.label());
    }
}
