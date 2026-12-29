package fi.dy.masa.litematica.render.schematic.overlay;

import java.util.List;
import javax.annotation.Nonnull;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import fi.dy.masa.malilib.util.data.Color4f;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.RenderUtils;
import fi.dy.masa.litematica.render.schematic.AbstractSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.block.BlockModelCacheSchematic;
import fi.dy.masa.litematica.render.schematic.block.BlockModelRendererSchematic;
import fi.dy.masa.litematica.render.schematic.block.FluidModelRendererSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;
import fi.dy.masa.litematica.render.schematic.cache.SchematicRendererBufferPack;
import fi.dy.masa.litematica.render.schematic.layers.SchematicChunkLayers;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderData;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.util.OverlayType;
import fi.dy.masa.litematica.util.PositionUtils;

@Experimental
@Deprecated
public class SchematicOverlayRenderer extends AbstractSchematicRenderer<SchematicOverlayRendererSettings>
{
    public SchematicOverlayRenderer(BlockPos origin, SchematicOverlayRendererSettings settings)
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
    public void renderBlocks(IWorldSchematicRenderer worldRenderer, BlockModelRendererSchematic blockRenderer, FluidModelRendererSchematic fluidRenderer, BlockPos pos, Vec3 offset, BlockState stateSchematic, BlockState stateClient, SchematicRendererEntry entry, SchematicRendererBufferPack pack, SchematicChunkRenderData data, ProfilerFiller profiler)
    {
        // N/F
    }

    @Override
    public void renderOverlays(IWorldSchematicRenderer worldRenderer, BlockPos pos,
                               BlockState stateSchematic, BlockState stateClient, boolean missing,
                               SchematicRendererEntry entry, SchematicRendererBufferPack pack,
                               SchematicChunkRenderData data, ProfilerFiller profiler)
    {
        profiler.push("render_overlays");
        SchematicOverlayRendererSettings.Type type = this.settings.getAndSetTypeFor(stateSchematic, stateClient);

        if (type.enabled() && !type.color().equals(Color4f.ZERO))
        {
            if (this.shouldCullOverlayPos(pos, stateSchematic, stateClient, entry))
            {
                profiler.pop();
                return;
            }

            BlockPos.MutableBlockPos relPos = this.getChunkRelativePosition(pos);
            BlockModelCacheSchematic.INSTANCE.rand().setSeed(stateSchematic.getSeed(pos));
            List<BlockStateModelPart> modelParts = worldRenderer.getModelParts(relPos, stateSchematic, BlockModelCacheSchematic.INSTANCE.rand());
//        LOGGER.error("[VBO] renderOverlay: type: [{}] (bool: {}), relPos: [{}] // stateSchematic: [{}]", type.name(), missing, relPos.toShortString(), stateSchematic.toString());

            if (this.settings.sides())
            {
                this.renderOverlaySides(type, pos, relPos, stateSchematic, missing, modelParts, entry, pack, data, profiler);
            }

            if (this.settings.outlines())
            {
                this.renderOverlayOutlines(type, pos, relPos, stateSchematic, missing, modelParts, entry, pack, data, profiler);
            }
        }

        profiler.pop();
    }

    private boolean shouldCullOverlayPos(BlockPos posIn, BlockState stateSchematic, BlockState stateClient, @Nonnull SchematicRendererEntry entry)
    {
        if (stateSchematic.getFluidState().isEmpty() == false &&
            Configs.Visuals.ENABLE_SCHEMATIC_FLUIDS.getBooleanValue() == false)
        {
            return true;
        }

        if (Configs.Visuals.RENDER_BLOCKS_AS_TRANSLUCENT.getBooleanValue() &&
            Configs.Visuals.RENDER_TRANSLUCENT_INNER_SIDES.getBooleanValue())
        {
            return false;
        }

        // This helps cull the Overlay Rendering more thuroughly
        if (Configs.Visuals.ENABLE_SCHEMATIC_OVERLAY_CULLING.getBooleanValue() && stateClient.is(BlockTags.AIR))
        {
            // If Client World is AIR, then only check the Schematic
            int count = 0;

            for (Direction side : fi.dy.masa.malilib.util.position.PositionUtils.ALL_DIRECTIONS)
            {
                if (DataManager.getRenderLayerRange().isPositionAtRenderEdgeOnSide(posIn, side) ||
                    Block.shouldRenderFace(stateSchematic, entry.schematicWorldView().getBlockState(posIn.relative(side)), side))
                {
                    count++;
                }
            }

            if (count == 0)
            {
                return true;
            }
        }

        return false;
    }

    private void renderOverlaySides(SchematicOverlayRendererSettings.Type type, BlockPos pos, BlockPos.MutableBlockPos relPos,
                                    BlockState stateSchematic, boolean missing,
                                    List<BlockStateModelPart> modelParts,
                                    @Nonnull SchematicRendererEntry entry,
                                    @Nonnull SchematicRendererBufferPack pack, SchematicChunkRenderData data,
                                    ProfilerFiller profiler)
    {
        profiler.push("overlay_sides");
        boolean useDefault = false;
        SchematicChunkLayers layer = SchematicChunkLayers.OVERLAY_QUADS;
        BufferBuilderSchematic bufferOverlayQuads = this.builder(pack, layer);

        if (!data.isLayerStarted(layer))
        {
            data.setLayerStarted(layer);
        }

        if (this.settings.reducedInnerSides())
        {
            profiler.popPush("cull_inner_sides");
            BlockPos.MutableBlockPos posMutable = new BlockPos.MutableBlockPos();

            if (RenderUtils.hasQuads(modelParts))
            {
                VoxelShape shape = stateSchematic.getCollisionShape(entry.schematicWorldView(), pos);

                for (int i = 0; i < 6; i++)
                {
                    Direction side = fi.dy.masa.malilib.util.position.PositionUtils.ALL_DIRECTIONS[i];
                    posMutable.set(pos.getX() + side.getStepX(), pos.getY() + side.getStepY(), pos.getZ() + side.getStepZ());
                    BlockState adjStateSchematic = entry.schematicWorldView().getBlockState(posMutable);
                    BlockState adjStateClient = entry.clientWorldView().getBlockState(posMutable);
                    OverlayType typeAdj = this.settings.getTypeFor(adjStateSchematic, adjStateClient).type();
                    boolean fullSquareSide = Block.isFaceFull(shape, side);

//                        LOGGER.warn("renderOverlay: Quad; side [{}], fullSquareSide: [{}]", side.name(), fullSquareSide);

                    // Only render the model-based outlines or sides for missing blocks
                    boolean priority = type.type().getRenderPriority() > typeAdj.getRenderPriority();

                    if (missing && this.settings.modelOverlaySides())
                    {
                        profiler.popPush("cull_render_model_sides");

                        if (priority || !fullSquareSide)
                        {
                            profiler.popPush("cull_render_model");

                            for (BlockStateModelPart part : modelParts)
                            {
//                                    LOGGER.warn("renderOverlay: Batched Block Model Side Quads [{}] -->", side.name());
                                RenderUtils.drawBlockModelQuadOverlayBatched(part, stateSchematic, relPos, side, this.settings.currentColor(), 0, bufferOverlayQuads);
                            }
                        }
                        else
                        {
                            useDefault = true;
                        }
                    }
                    else if (priority)
                    {
                        profiler.popPush("cull_render_default");
//                            LOGGER.warn("renderOverlay: Batched Block Side Quads [{}] -->", side.name());
                        RenderUtils.drawBlockBoxSideBatchedQuads(relPos, side, this.settings.currentColor(), 0, bufferOverlayQuads);
                    }
                    else
                    {
                        useDefault = true;
                    }
                }
            }
            else
            {
                useDefault = true;
            }
        }
        else
        {
            // Only render the model-based outlines or sides for missing blocks
            if (missing && this.settings.modelOverlaySides())
            {
                profiler.popPush("render_model_sides");

                if (RenderUtils.hasQuads(modelParts))
                {
//                    profiler.swap("render_model");
//                        LOGGER.warn("renderOverlay: Batched Block Model Quads -->");
                    RenderUtils.drawBlockModelQuadOverlayBatched(modelParts, stateSchematic, relPos, this.settings.currentColor(), 0, bufferOverlayQuads);
                }
                else
                {
                    useDefault = true;
                }
            }
            else
            {
                profiler.popPush("render_batched");
//                    LOGGER.warn("renderOverlay: Batched Default Quads A -->");
//                    fi.dy.masa.malilib.render.RenderUtils.drawBlockBoundingBoxSidesBatchedQuads(relPos, this.overlayColor, 0, bufferOverlayQuads);
                RenderUtils.drawBlockBoxBatchedQuads(relPos, this.settings.currentColor(), 0, bufferOverlayQuads);
            }
        }

        if (useDefault)
        {
            try
            {
                profiler.popPush("render_batched_default");
//                    LOGGER.warn("renderOverlay: Batched Default Quads B -->");
                RenderUtils.drawBlockBoxBatchedQuads(relPos, this.settings.currentColor(), 0, bufferOverlayQuads);
            }
            catch (Exception ignored)
            {
            }
        }

        profiler.pop();
    }

    private void renderOverlayOutlines(SchematicOverlayRendererSettings.Type type, BlockPos pos, BlockPos.MutableBlockPos relPos,
                                       BlockState stateSchematic, boolean missing,
                                       List<BlockStateModelPart> modelParts,
                                       @Nonnull SchematicRendererEntry entry,
                                       @Nonnull SchematicRendererBufferPack pack, SchematicChunkRenderData data,
                                       ProfilerFiller profiler)
    {
        profiler.push("overlay_outlines");
        boolean useDefault = false;
        SchematicChunkLayers layer = SchematicChunkLayers.OVERLAY_OUTLINES;
        BufferBuilderSchematic bufferOverlayOutlines = this.builder(pack, layer);

        if (!data.isLayerStarted(layer))
        {
            data.setLayerStarted(layer);
        }

        Color4f overlayColor = new Color4f(this.settings.currentColor().r, this.settings.currentColor().g, this.settings.currentColor().b, 1f);
//        final boolean renderThrough = Configs.Visuals.SCHEMATIC_OVERLAY_RENDER_THROUGH.getBooleanValue() || Hotkeys.RENDER_OVERLAY_THROUGH_BLOCKS.getKeybind().isKeybindHeld();
        final float lineWidth = this.settings.outlinesWidth();


        profiler.popPush("cull_inner_sides");
        if (this.settings.reducedInnerSides())
        {
            OverlayType[][][] adjTypes = new OverlayType[3][3][3];
            BlockPos.MutableBlockPos posMutable = new BlockPos.MutableBlockPos();

            for (int y = 0; y <= 2; ++y)
            {
                for (int z = 0; z <= 2; ++z)
                {
                    for (int x = 0; x <= 2; ++x)
                    {
                        if (x != 1 || y != 1 || z != 1)
                        {
                            posMutable.set(pos.getX() + x - 1, pos.getY() + y - 1, pos.getZ() + z - 1);
                            BlockState adjStateSchematic = entry.schematicWorldView().getBlockState(posMutable);
                            BlockState adjStateClient = entry.clientWorldView().getBlockState(posMutable);
                            adjTypes[x][y][z] = this.settings.getTypeFor(adjStateSchematic, adjStateClient).type();
                        }
                        else
                        {
                            adjTypes[x][y][z] = type.type();
                        }
                    }
                }
            }

            //profiler.swap("cull");
                /*
                for (int i = 0; i < 6; ++i)
                {
                    Direction side = fi.dy.masa.malilib.util.position.PositionUtils.ALL_DIRECTIONS[i];
                    posMutable.set(pos.getX() + side.getOffsetX(), pos.getY() + side.getOffsetY(), pos.getZ() + side.getOffsetZ());
                    BlockState adjStateSchematic = this.schematicWorldView.getBlockState(posMutable);
                    BlockState adjStateClient = this.clientWorldView.getBlockState(posMutable);
                    OverlayType typeAdj = this.getOverlayType(adjStateSchematic, adjStateClient);
                 */

            // FIXME --> this is quite broken / laggy (Why?)
            // Only render the model-based outlines or sides for missing blocks
            if (missing && this.settings.modelOverlayOutlines())
            {
                // FIXME: how to implement this correctly here... >_>
                if (stateSchematic.canOcclude())
                {
                    useDefault = true;
                }
                else
                {
//                        profiler.swap("model");
                        /*
                        if (type.getRenderPriority() > typeAdj.getRenderPriority())
                        {
                         */

                    profiler.popPush("render_model_batched");

                    if (RenderUtils.hasQuads(modelParts))
                    {
                        //RenderUtils.renderModelQuadOutlines(bakedModel, stateSchematic, relPos, side, overlayColor, 0, bufferOverlayOutlines);
                        RenderUtils.drawDebugBlockModelFakeOutlinesBatched(modelParts, stateSchematic, relPos, overlayColor, 0, lineWidth, bufferOverlayOutlines);
                    }
                    else
                    {
                        useDefault = true;
                    }
                }
            }
            else
            {
                profiler.popPush("render_reduced_edges");
                this.renderOverlayReducedEdges(pos, adjTypes, type, lineWidth, bufferOverlayOutlines, profiler);
                //RenderUtils.drawBlockBoundingBoxOutlinesBatchedLines(pos, relPos, overlayColor, 0, bufferOverlayOutlines);
            }
        }
        else
        {
            profiler.popPush("render_fallback");
            // Only render the model-based outlines or sides for missing blocks
            if (missing && this.settings.modelOverlayOutlines())
            {
                profiler.popPush("render_model_batched");

                if (RenderUtils.hasQuads(modelParts))
                {
                    RenderUtils.drawDebugBlockModelFakeOutlinesBatched(modelParts, stateSchematic, relPos, overlayColor, 0, lineWidth, bufferOverlayOutlines);
                }
                else
                {
                    useDefault = true;
                }
            }
            else
            {
                useDefault = true;
            }
        }

        if (useDefault)
        {
            try
            {
                profiler.popPush("render_batched_box");
//                    LOGGER.warn("renderOverlay: Batched Default Box Outlines -->");
//                    fi.dy.masa.malilib.render.RenderUtils.drawBlockBoundingBoxOutlinesBatchedLines(relPos, overlayColor, 0, bufferOverlayOutlines, matrices.peek());
                fi.dy.masa.malilib.render.RenderUtils.drawBlockBoundingBoxOutlinesBatchedFakeLines(relPos, overlayColor, 0, lineWidth, bufferOverlayOutlines);
            }

            catch (Exception ignored)
            {
            }
        }

        profiler.pop();
    }

    private void renderOverlayReducedEdges(BlockPos pos,
                                             OverlayType[][][] adjTypes,
                                             SchematicOverlayRendererSettings.Type typeSelf,
                                             float lineWidth, BufferBuilderSchematic bufferOverlayOutlines,
                                             ProfilerFiller profiler)
    {
        OverlayType[] neighborTypes = new OverlayType[4];
        Vec3i[] neighborPositions = new Vec3i[4];
        int lines = 0;

        profiler.push("overlay_reduced_edges");
        for (Direction.Axis axis : PositionUtils.AXES_ALL)
        {
            for (int corner = 0; corner < 4; ++corner)
            {
                Vec3i[] offsets = PositionUtils.getEdgeNeighborOffsets(axis, corner);
                int index = -1;
                boolean hasCurrent = false;

                if (offsets == null)
                {
                    continue;
                }
                // Find the position(s) around a given edge line that have the shared greatest rendering priority
                for (int i = 0; i < 4; ++i)
                {
                    Vec3i offset = offsets[i];
                    OverlayType type = adjTypes[offset.getX() + 1][offset.getY() + 1][offset.getZ() + 1];

                    // type NONE
                    if (type == OverlayType.NONE)
                    {
                        continue;
                    }

                    // First entry, or sharing at least the current highest found priority
                    if (index == -1 || type.getRenderPriority() >= neighborTypes[index - 1].getRenderPriority())
                    {
                        // Actually a new highest priority, add it as the first entry and rewind the index
                        if (index < 0 || type.getRenderPriority() > neighborTypes[index - 1].getRenderPriority())
                        {
                            index = 0;
                        }
                        // else: Same priority as a previous entry, append this position

                        //System.out.printf("plop 0 axis: %s, corner: %d, i: %d, index: %d, type: %s\n", axis, corner, i, index, type);
                        neighborPositions[index] = new Vec3i(pos.getX() + offset.getX(), pos.getY() + offset.getY(), pos.getZ() + offset.getZ());
                        neighborTypes[index] = type;
                        // The self position is the first (offset = [0, 0, 0]) in the arrays
                        hasCurrent |= (i == 0);
                        ++index;
                    }
                }

                profiler.popPush("edges_plop");
                //System.out.printf("plop 1 index: %d, pos: %s\n", index, pos);
                // Found something to render, and the current block is among the highest priority for this edge
                if (index > 0 && hasCurrent)
                {
                    Vec3i posTmp = new Vec3i(pos.getX(), pos.getY(), pos.getZ());
                    int ind = -1;

                    for (int i = 0; i < index; ++i)
                    {
                        Vec3i tmp = neighborPositions[i];
                        //System.out.printf("posTmp: %s, tmp: %s\n", posTmp, tmp);

                        // Just prioritize the position to render a shared highest priority edge by the coordinates
                        if (tmp.getX() <= posTmp.getX() && tmp.getY() <= posTmp.getY() && tmp.getZ() <= posTmp.getZ())
                        {
                            posTmp = tmp;
                            ind = i;
                        }
                    }

                    // The current position is the one that should render this edge
                    if (posTmp.getX() == pos.getX() && posTmp.getY() == pos.getY() && posTmp.getZ() == pos.getZ())
                    {
                        //System.out.printf("plop 2 index: %d, ind: %d, pos: %s, off: %s\n", index, ind, pos, posTmp);
                        try
                        {
                            profiler.popPush("render_batched");
                            RenderUtils.drawBlockBoxEdgeBatchedFakeLines(this.getChunkRelativePosition(pos), axis, corner, this.settings.currentColor(), lineWidth, bufferOverlayOutlines);
                        }
                        catch (IllegalStateException ignored)
                        {
                            profiler.pop();
                            return;
                        }

                        lines++;
                    }
                }
            }
        }

        profiler.pop();
        //System.out.printf("typeSelf: %s, pos: %s, lines: %d\n", typeSelf, pos, lines);
    }

    @Override
    public void postRender(double x, double y, double z,
                           @Nonnull SchematicRendererEntry entry,
                           @Nonnull SchematicRendererBufferPack pack, SchematicChunkRenderData data,
                           ProfilerFiller profiler)
    {
        profiler.push("post_render_overlays");

        //if (GuiBase.isCtrlDown()) System.out.printf("postRenderOverlays\n");
        for (SchematicChunkLayers type : SchematicChunkLayers.OVERLAYS)
        {
            if (data.isLayerStarted(type))
            {
                try
                {
                    this.postRenderEach(type, x, y, z, entry, pack, data, profiler);
                }
                catch (Exception e)
                {
                    LOGGER.error("postRender() [VBO] failed to postRenderOverlay() for overlay type [{}] --> {}", type.name(), e.toString());
                }
            }
        }

        profiler.pop();
    }

    @Override
    public void postRenderEach(SchematicChunkLayers type, double x, double y, double z,
                               SchematicRendererEntry entry,
                               SchematicRendererBufferPack pack, SchematicChunkRenderData data,
                               ProfilerFiller profiler)
            throws RuntimeException
    {
//        LOGGER.warn("[VBO] postRenderOverlay(): overlay type: [{}]", type.name());

        if (data.isLayerStarted(type))
        {
            if (pack.hasBuilder(type))
            {
                BufferBuilderSchematic builder = pack.getBuilder(type);
                MeshDataSchematic meshData = builder.buildSchematicMesh();

                if (meshData != null)
                {
                    MeshDataSchematic.SortState sortingData = null;

                    if (type.layer().translucent() && this.settings.resorting())
                    {
                        ByteBufferBuilder allocator = pack.getAllocator(type);
                        VertexSorting sorter = VertexSorting.byDistance((float) x, (float) y, (float) z);
                        sortingData = meshData.sortQuadsSchematic(allocator, sorter);   // , ChunkSectionLayer.TRANSLUCENT
                    }

//                    LOGGER.warn("[VBO] postRenderOverlay(): type: [{}] -- Save Mesh Data; VC: [{}]", type.name(), meshData.drawState().vertexCount());
                    data.storeMeshData(type, meshData, sortingData);
                }
            }
            else
            {
                LOGGER.error("[VBO] postRenderOverlay(): type: [{}] -- Invalid/Missing Builder", type.name());
            }
        }
        else
        {
            LOGGER.error("[VBO] postRenderOverlay(): type: [{}] -- Layer not started!", type.name());
        }

//        LOGGER.warn("[VBO] postRenderOverlay(): type: [{}] --> END", type.name());
    }
}
