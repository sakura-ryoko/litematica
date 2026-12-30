package fi.dy.masa.litematica.render.schematic;

import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import fi.dy.masa.malilib.config.IConfigBase;
import fi.dy.masa.malilib.config.IConfigBoolean;
import fi.dy.masa.malilib.config.IConfigStringList;
import fi.dy.masa.malilib.config.IConfigValue;
import fi.dy.masa.litematica.render.schematic.cache.ColumnMeshCache;
import fi.dy.masa.litematica.render.schematic.cache.SectionSnapshot;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.apache.logging.log4j.Logger;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import fi.dy.masa.malilib.util.EntityUtils;
import fi.dy.masa.malilib.util.data.Color4f;
import fi.dy.masa.malilib.util.game.BlockUtils;
import fi.dy.masa.malilib.util.position.IntBoundingBox;
import fi.dy.masa.malilib.util.position.LayerRange;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.config.Hotkeys;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.RenderUtils;
import fi.dy.masa.litematica.render.schematic.block.*;
import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import fi.dy.masa.litematica.render.schematic.block.BlockModelCacheSchematic;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;
import fi.dy.masa.litematica.render.schematic.cache.ChunkCacheSchematic;
import fi.dy.masa.litematica.render.schematic.chunk.ChunkRenderLayers;
import fi.dy.masa.litematica.render.schematic.overlay.OverlayRenderType;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacementManager.PlacementPart;
import fi.dy.masa.litematica.util.IgnoreBlockRegistry;
import fi.dy.masa.litematica.util.OverlayType;
import fi.dy.masa.litematica.util.PositionUtils;
import fi.dy.masa.litematica.world.ChunkSchematicState;
import fi.dy.masa.litematica.world.WorldSchematic;

public class ChunkRendererSchematicVbo implements AutoCloseable
{
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final Logger LOGGER = Litematica.LOGGER;
	protected static int schematicRenderChunksUpdated;

	protected volatile WorldSchematic world;
	protected final IWorldSchematicRenderer worldRenderer;
	private final RandomSource rand;
	protected final ReentrantLock chunkRenderLock;
	protected final ReentrantLock chunkRenderDataLock;
	protected ProfilerFiller profiler;
	protected final BlockPos.MutableBlockPos position;
	protected final BlockPos.MutableBlockPos chunkRelativePos;
	protected ChunkPos chunkPosition;

	protected final List<IntBoundingBox> boxes;
	protected final EnumSet<OverlayRenderType> existingOverlays;

	private AABB boundingBox;
	protected Color4f overlayColor;
	protected boolean hasOverlay;
	private boolean ignoreClientWorldFluids;
	private boolean ignoreCropAge;
	private IgnoreBlockRegistry ignoreBlockRegistry;

	protected ChunkCacheSchematic schematicWorldView;
	protected ChunkCacheSchematic clientWorldView;

	protected volatile ChunkRenderTaskSchematic compileTask;
	protected volatile ChunkRenderDataSchematic chunkRenderData;

	private boolean needsUpdate;
	private boolean needsImmediateUpdate;

	// Incremental rebuilds. fullGeneration counts requests that were not plain client
	// block changes; a cached mesh is only reused while it stays the same.
	private final AtomicInteger fullGeneration = new AtomicInteger();
	private volatile boolean clientBlocksChanged;
	private volatile ColumnMeshCache.Inputs buildInputs;
	private ColumnMeshCache recording;
	private int recordingRow;
	private ColumnMeshCache reusedFrom;

	protected ChunkRendererSchematicVbo(WorldSchematic world, IWorldSchematicRenderer worldRenderer)
	{
		this.world = world;
		this.worldRenderer = worldRenderer;
		this.rand = RandomSource.create();
		this.chunkRenderData = new ChunkRenderDataSchematic();
		this.chunkRenderLock = new ReentrantLock();
		this.chunkRenderDataLock = new ReentrantLock();
		this.position = new BlockPos.MutableBlockPos();
		this.chunkRelativePos = new BlockPos.MutableBlockPos();
		this.boxes = new ArrayList<>();
		this.existingOverlays = EnumSet.noneOf(OverlayRenderType.class);
		this.hasOverlay = false;
	}

	public boolean hasOverlay()
	{
		return this.hasOverlay;
	}

	public boolean isEmpty()
	{
		return this.boxes.isEmpty() && this.getPartsCount() == 0;
	}

	protected ProfilerFiller getProfiler()
	{
		if (this.profiler == null)
		{
			this.profiler = this.worldRenderer.getProfiler();
		}

		return this.profiler;
	}

	public EnumSet<OverlayRenderType> getOverlayTypes()
	{
		return this.existingOverlays;
	}

	public ChunkRenderDataSchematic getChunkRenderData()
	{
		return this.chunkRenderData;
	}

	protected void updateChunkRenderData(ChunkRenderDataSchematic data)
	{
//        LOGGER.warn("[VBO] updateChunkRenderData()");
		this.chunkRenderDataLock.lock();

		try
		{
			if (this.chunkRenderData != null && !this.chunkRenderData.isEmpty())
			{
				final int comparator = ChunkRenderDataSchematic.COMPARATOR.compare(this.chunkRenderData, data);
				ChunkMeshDataSchematic oldMeshDataCache = this.chunkRenderData.getMeshDataCache();
//                LOGGER.error("[VBO] updateChunkRenderData() compare: [{}] // oldData DUMP -->", comparator);
//                this.chunkRenderData.dumpRenderDataDebug();

				if (comparator > 0)
				{
//                    LOGGER.error("[VBO] updateChunkRenderData() oldData CLEAR");
					this.chunkRenderData.clearAll();
					this.chunkRenderData = data;
				}
//                else
//                {
//                    // Don't update
//                    LOGGER.error("[VBO] updateChunkRenderData() oldData SAVE");
//                }

				// Check if Mesh needs saving
				if (!oldMeshDataCache.isEmpty())
				{
					ChunkMeshDataSchematic oldData = this.chunkRenderData.updateMeshDataCache(oldMeshDataCache);

					if (oldData != null)
					{
						oldData.clearAll();
					}
				}
			}
			else
			{
//                LOGGER.error("[VBO] updateChunkRenderData() oldData EMPTY/NULL --> newData");
				this.chunkRenderData = data;
			}
		}
		finally
		{
			this.chunkRenderDataLock.unlock();
		}

//        LOGGER.error("[VBO] updateChunkRenderData() // newData DUMP -->");
//        this.chunkRenderData.dumpRenderDataDebug();
	}

	public BlockPos getOrigin()
	{
		return this.position;
	}

	public ChunkPos getChunkPos()
	{
		if (this.chunkPosition == null)
		{
			this.chunkPosition = ChunkPos.containing(this.position.immutable());
		}

		return this.chunkPosition;
	}

	public AABB getBoundingBox()
	{
		if (this.boundingBox == null)
		{
			int x = this.position.getX();
			int y = this.position.getY();
			int z = this.position.getZ();
			this.boundingBox = new AABB(x, y, z, x + 16, y + this.world.getHeight(), z + 16);
		}

		return this.boundingBox;
	}

	protected void setPosition(int x, int y, int z)
	{
		if (x != this.position.getX() ||
			y != this.position.getY() ||
			z != this.position.getZ())
		{
			this.clear();
			this.boundingBox = null;
			this.chunkPosition = null;
			this.position.set(x, y, z);
		}
	}

	protected void setChunkPosition(int chunkX, int chunkZ)
	{
		this.chunkPosition = new ChunkPos(chunkX, chunkZ);
	}

	protected double getDistanceSq()
	{
		Entity entity = EntityUtils.getCameraEntity();

		if (entity == null)
		{
			return 0;
		}

		double x = this.position.getX() + 8.0D - entity.getX();
		double z = this.position.getZ() + 8.0D - entity.getZ();

		return x * x + z * z;
	}

	protected void deleteGlResources()
	{
		this.clear();
		//this.world = null;
	}

	protected void resortTransparency(ChunkRenderTaskSchematic task, ChunkRenderDispatcherBufferPack pack)
	{
		this.getProfiler().push("resort_task");
		ChunkRenderDataSchematic data = task.getChunkRenderData();
		Vec3 cameraPos = task.getCameraPosSupplier().get();
		ChunkSectionLayer layerTranslucent = ChunkSectionLayer.TRANSLUCENT;
		ChunkMeshDataSchematic chunkMeshData = data.getMeshDataCache();

		float x = (float) cameraPos.x - this.position.getX();
		float y = (float) cameraPos.y - this.position.getY();
		float z = (float) cameraPos.z - this.position.getZ();

		boolean resortBlocks = Configs.Visuals.RENDER_ENABLE_TRANSLUCENT_RESORTING.getBooleanValue();

		if (!data.isBlockLayerEmpty(layerTranslucent) && resortBlocks)
		{
			this.getProfiler().popPush("resort_blocks");

			if (chunkMeshData.hasMeshData(layerTranslucent))
			{
				try
				{
					this.resortRenderBlocks(layerTranslucent, x, y, z, data, chunkMeshData, pack);

					ChunkMeshDataSchematic oldData = data.updateMeshDataCache(chunkMeshData);

					if (oldData != null)
					{
						oldData.clearAll();
					}
				}
				catch (Exception e)
				{
					LOGGER.error("resortTransparency() [VBO] caught exception for layer [{}] // {}", layerTranslucent.label(), e.getLocalizedMessage());
				}
			}
		}

		//if (GuiBase.isCtrlDown()) System.out.printf("resortTransparency\n");
		// Configs.Visuals.SCHEMATIC_OVERLAY_ENABLE_RESORTING.getBooleanValue()
		boolean resortOverlay = Configs.Visuals.ENABLE_SCHEMATIC_OVERLAY.getBooleanValue() && false;

        if (resortOverlay)
        {
            this.getProfiler().popPush("resort_overlay");
            OverlayRenderType type = OverlayRenderType.QUAD;

            if (!data.isOverlayTypeEmpty(type))
            {
                if (chunkMeshData.hasMeshData(type))
                {
                    try
                    {
                        this.resortRenderOverlay(type, x, y, z, data, chunkMeshData, pack);

						ChunkMeshDataSchematic oldData = data.updateMeshDataCache(chunkMeshData);

	                    if (oldData != null)
	                    {
		                    oldData.clearAll();
	                    }
                    }
                    catch (Exception e)
                    {
                        LOGGER.error("resortTransparency() [VBO] caught exception for overlay type [{}] // {}", type.name(), e.getLocalizedMessage());
                    }
                }
            }
        }

		this.getProfiler().pop();
		this.profiler = null;
	}

	protected void rebuildChunk(ChunkRenderTaskSchematic task, ChunkRenderDispatcherBufferPack pack)
	{
//        LOGGER.warn("[VBO] rebuildChunk() pos [{}]", this.position.toShortString());
//        this.profiler = profiler;
		this.getProfiler().push("rebuild_chunk");
		ChunkRenderDataSchematic data = new ChunkRenderDataSchematic();
		task.getLock().lock();

		try
		{
			if (task.getStatus() != ChunkRenderTaskSchematic.Status.COMPILING)
			{
				return;
			}

			if (task.getChunkRenderData() != null)
			{
				task.getChunkRenderData().clearAll();
			}

			task.updateChunkRenderData(data);
		}
		finally
		{
			task.getLock().unlock();
		}

		pack.builderCache().clearAll();
		pack.sectionBuilderCache().clearAll();

		BlockPos posChunk = this.position;
		LayerRange range = DataManager.getRenderLayerRange();
		ChunkMeshDataSchematic chunkMeshData = new ChunkMeshDataSchematic();

		if (!pack.allocatorCache().isClear())
		{
			// Using 'reset' will not warn us about 'unused buffers'
			pack.allocatorCache().resetAll();
		}

		chunkMeshData.clearTileCache();

		this.existingOverlays.clear();
		this.hasOverlay = false;
		this.getProfiler().popPush("rebuild_chunk_start");

		synchronized (this.boxes)
		{
			int minX = posChunk.getX();
			int minY = posChunk.getY();
			int minZ = posChunk.getZ();
			int maxX = minX + 15;
			int maxY = minY + this.world.getHeight();
			int maxZ = minZ + 15;

			if (!this.boxes.isEmpty() &&
				(!this.schematicWorldView.isEmpty() || !this.clientWorldView.isEmpty()) &&
				range.intersectsBox(minX, minY, minZ, maxX, maxY, maxZ))
			{
				++schematicRenderChunksUpdated;

				Vec3 cameraPos = task.getCameraPosSupplier().get();
				float x = (float) cameraPos.x - this.position.getX();
				float y = (float) cameraPos.y - this.position.getY();
				float z = (float) cameraPos.z - this.position.getZ();

				this.getProfiler().popPush("rebuild_chunk_boxes");
				IBlockOutputSchematic blockOutput = (bx, by, bz, quad, inst) ->
				{
					boolean translucent = Configs.Visuals.RENDER_BLOCKS_AS_TRANSLUCENT.getBooleanValue();
					ChunkSectionLayer layer = translucent ? ChunkSectionLayer.TRANSLUCENT : quad.materialInfo().layer();
//					LOGGER.error("blockOutput: layer: {}", layer.label());
					BufferBuilderSchematic builder = this.preRenderBlocks(pack, layer);

					if (!data.isBlockLayerStarted(layer))
					{
						data.setBlockLayerStarted(layer);
					}

					builder.putBlockBakedQuad(bx, by, bz, quad, inst);
				};

				VisGraph visGraph = new VisGraph();
				BlockModelRendererSchematic blockRenderer = new BlockModelRendererSchematic();
				FluidModelRendererSchematic fluidRenderer = new FluidModelRendererSchematic(BlockModelCacheSchematic.INSTANCE.fluidStateModelSet());

				blockRenderer.toggleAO(true);
				blockRenderer.toggleCulling(true);
				blockRenderer.reload();
				blockRenderer.enableCache();

				// One row per (box, z, y), in draw order
				List<IntBoundingBox> rowBoxes = new ArrayList<>();
				IntArrayList zs = new IntArrayList();
				IntArrayList ys = new IntArrayList();

				for (IntBoundingBox box : this.boxes)
				{
					box = range.getClampedRenderBoundingBox(box);

					// The rendered layer(s) don't intersect this sub-volume
					if (box == null)
					{
						continue;
					}

					for (int bz = box.minZ(); bz <= box.maxZ(); ++bz)
					{
						for (int by = box.minY(); by <= box.maxY(); ++by)
						{
							rowBoxes.add(box);
							zs.add(bz);
							ys.add(by);
						}
					}
				}

				int rows = rowBoxes.size();
				int[] rowZ = zs.toIntArray();
				int[] rowY = ys.toIntArray();
				ColumnMeshCache.Inputs inputs = this.buildInputs;
				ColumnMeshCache previous = inputs != null ? ColumnMeshCache.get(this) : null;
				Set<Long> dirty = previous != null && previous.rows() == rows ? this.findDirtyRows(previous, inputs) : null;
				this.recording = inputs != null ? new ColumnMeshCache(inputs, rows) : null;
				this.recordingRow = -1;
				this.reusedFrom = dirty != null ? previous : null;


				// Keep betweenClosed's X-fastest, Y-then-Z order. Changing draw order
				// can affect blended overlays and translucent blocks.
				BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
				IntBoundingBox currentBox = null;
				LevelChunkSection schematicSection = null;
				LevelChunkSection clientSection = null;
				boolean readSections = false;
				int sectionY = Integer.MIN_VALUE;
				int sectionZ = Integer.MIN_VALUE;
				int reuseFrom = 0;

				for (int row = 0; row < rows; ++row)
				{
					int by = rowY[row];
					int bz = rowZ[row];

					if (dirty != null)
					{
						if (!dirty.contains(rowKey(by, bz)))
						{
							continue;
						}

						this.reuseRows(previous, reuseFrom, row, rowY, data, chunkMeshData, pack, visGraph, rowBoxes, rowZ);
						reuseFrom = row + 1;

						if (this.recording != null)
						{
							this.recording.changed[row / ColumnMeshCache.GROUP] = true;
						}
					}

					IntBoundingBox box = rowBoxes.get(row);
					int minChunkX = box.minX() >> 4;
					int minChunkZ = box.minZ() >> 4;

					if (box != currentBox || (by >> 4) != sectionY || (bz >> 4) != sectionZ)
					{
						currentBox = box;
						sectionY = by >> 4;
						sectionZ = bz >> 4;
						readSections = (box.maxX() >> 4) == minChunkX && (box.maxZ() >> 4) == minChunkZ &&
						               this.schematicWorldView.canReadSections(minChunkX, minChunkZ) &&
						               this.clientWorldView.canReadSections(minChunkX, minChunkZ);

						if (readSections)
						{
							schematicSection = this.schematicWorldView.getNonEmptySection(minChunkX, by, minChunkZ);
							clientSection = this.clientWorldView.getNonEmptySection(minChunkX, by, minChunkZ);
						}
					}

					if (this.recording != null)
					{
						this.recordingRow = row;

						for (int buffer = 0; buffer < ColumnMeshCache.BUFFERS; ++buffer)
						{
							BufferBuilderSchematic builder = this.existingBuilder(pack, buffer);
							this.recording.rowStart[buffer][row] = builder != null ? builder.vertexCount() : 0;
						}
					}

					// A client-only block is an EXTRA mismatch. Only skip if both
					// worlds are air, as renderBlocksAndOverlay would at each position.
					if (readSections && schematicSection == null && clientSection == null)
					{
						continue;
					}

					for (int bx = box.minX(); bx <= box.maxX(); ++bx)
					{
						if (readSections)
						{
							// Same early exit as renderBlocksAndOverlay, without
							// resolving the chunk and section again for each block.
							BlockState stateSchematic = schematicSection != null ? schematicSection.getBlockState(bx & 15, by & 15, bz & 15) : AIR;
							BlockState stateClient = clientSection != null ? clientSection.getBlockState(bx & 15, by & 15, bz & 15) : AIR;

							if (stateSchematic == stateClient || (stateSchematic.isAir() && stateClient.isAir()))
							{
								continue;
							}
						}

						pos.set(bx, by, bz);
						this.renderBlocksAndOverlay(blockRenderer, fluidRenderer, pos, data, chunkMeshData, pack, blockOutput, visGraph);
					}
				}

				if (dirty != null)
				{
					this.reuseRows(previous, reuseFrom, rows, rowY, data, chunkMeshData, pack, visGraph, rowBoxes, rowZ);
				}

				if (this.recording != null)
				{
					for (int buffer = 0; buffer < ColumnMeshCache.BUFFERS; ++buffer)
					{
						BufferBuilderSchematic builder = this.existingBuilder(pack, buffer);
						this.recording.rowStart[buffer][rows] = builder != null ? builder.vertexCount() : 0;
					}
				}

				blockRenderer.disableCache();
				Set<ChunkSectionLayer> usedBlockLayers = new HashSet<>();

				this.getProfiler().popPush("rebuild_chunk_layers");
				for (ChunkSectionLayer layerTmp : ChunkRenderLayers.BLOCK_RENDER_LAYERS)
				{
					if (data.isBlockLayerStarted(layerTmp))
					{
						try
						{
							data.setBlockLayerUsed(layerTmp);
							usedBlockLayers.add(layerTmp);
							this.postRenderBlocks(layerTmp, x, y, z, data, chunkMeshData, pack);
						}
						catch (Exception e)
						{
							LOGGER.error("rebuildChunk() [VBO] failed to postRenderBlocks() for layer [{}] --> {}", layerTmp.label(), e.toString());
						}
					}
				}

				if (this.hasOverlay)
				{
					this.getProfiler().popPush("rebuild_chunk_overlays");
					//if (GuiBase.isCtrlDown()) System.out.printf("postRenderOverlays\n");
					for (OverlayRenderType type : this.existingOverlays)
					{
						if (data.isOverlayTypeStarted(type))
						{
							try
							{
								data.setOverlayTypeUsed(type);
								this.postRenderOverlay(type, x, y, z, data, chunkMeshData, pack);
							}
							catch (Exception e)
							{
								LOGGER.error("rebuildChunk() [VBO] failed to postRenderOverlay() for overlay type [{}] --> {}", type.name(), e.toString());
							}
						}
					}
				}


				if (this.recording != null)
				{
					this.storeRecording(this.recording, this.reusedFrom, chunkMeshData);
					this.reusedFrom = null;
					this.recording = null;
				}

				chunkMeshData.updateVisibility(visGraph);
				chunkMeshData.compileLayerDrawStates(usedBlockLayers);
				chunkMeshData.compileOverlayDrawStates(this.existingOverlays);
			}
		}

		this.getProfiler().pop();
		this.profiler = null;

		this.chunkRenderDataLock.lock();

		try
		{
			chunkMeshData.setTimeBuilt(this.world.getGameTime());
			data.setTimeBuilt(this.world.getGameTime());
			data.setPos(this.getChunkPos());
			data.setOrigin(this.getOrigin());

			if (!chunkMeshData.isEmpty())
			{
				ChunkMeshDataSchematic oldData = data.updateMeshDataCache(chunkMeshData);

				if (oldData != null)
				{
					oldData.clearAll();
				}
			}
		}
		finally
		{
			this.updateChunkRenderData(data);
			this.chunkRenderDataLock.unlock();
		}

		if (this.worldRenderer.getChunkSchematicState(this.chunkPosition.x(), this.chunkPosition.z()).atLeast(ChunkSchematicState.RENDERED))
		{
			this.worldRenderer.setChunkSchematicState(this.chunkPosition.x(), this.chunkPosition.z(), ChunkSchematicState.RENDERED);
		}
	}

	protected void renderBlocksAndOverlay(BlockModelRendererSchematic blockRenderer,
	                                      FluidModelRendererSchematic fluidRenderer,
	                                      BlockPos pos,
	                                      @Nonnull ChunkRenderDataSchematic data,
	                                      @Nonnull ChunkMeshDataSchematic chunkMeshData,
	                                      ChunkRenderDispatcherBufferPack pack,
	                                      IBlockOutputSchematic blockOutput,
	                                      VisGraph visGraph)
	{
		BlockState stateSchematic = this.schematicWorldView.getBlockState(pos);
		BlockState stateClient = this.clientWorldView.getBlockState(pos);
		boolean clientHasAir = stateClient.isAir();
		boolean schematicHasAir = stateSchematic.isAir();
		boolean missing = false;

		if (stateSchematic == stateClient || (clientHasAir && schematicHasAir))
		{
			return;
		}
//        LOGGER.warn("[VBO] renderBlocksAndOverlay() pos [{}], stateSchematic: [{}]", pos.toShortString(), stateSchematic.toString());
		this.getProfiler().push("render_build");
		this.overlayColor = null;

		// Schematic has a block, client has air
		if (clientHasAir || (stateSchematic != stateClient && Configs.Visuals.RENDER_COLLIDING_SCHEMATIC_BLOCKS.getBooleanValue()))
		{
			final boolean hasTE = stateSchematic.hasBlockEntity();

			if (stateSchematic.isSolidRender())
			{
				visGraph.setOpaque(pos);

				if (this.recording != null)
				{
					this.recording.opaque[this.recordingRow] |= (char) (1 << (pos.getX() & 15));
				}
			}

			if (hasTE)
			{
//                LOGGER.warn("[VBO] Chunk: {} // addBlockEntity - state [{}]", this.chunkPosition.toString(), stateSchematic.toString());
				this.addBlockEntity(stateSchematic, pos, chunkMeshData);

				if (this.recording != null)
				{
					this.recording.addBlockEntity(this.recordingRow, pos);
				}
			}

			FluidState fluidState = stateSchematic.getFluidState();

			if (!fluidState.isEmpty() && Configs.Visuals.ENABLE_SCHEMATIC_FLUIDS.getBooleanValue())
			{
				this.getProfiler().popPush("render_build_fluids");
				int offsetY = ((pos.getY() >> 4) << 4) - this.position.getY();
				IFluidOutputSchematic fluidOutput = (fluidLayer) ->
				{
//					LOGGER.warn("fluidOutput: layer: {}", fluidLayer.label());
					BufferBuilderSchematic builder = this.preRenderBlocks(pack, fluidLayer);

					if (!data.isBlockLayerStarted(fluidLayer))
					{
						data.setBlockLayerStarted(fluidLayer);
					}

					// Already applied Offset
//					builder.add(x, y + offsetY, z, quad, color, brightness, lightCoords);
					return builder;
				};

				this.worldRenderer.renderFluid(fluidRenderer, this.schematicWorldView, stateSchematic, fluidState, pos, fluidOutput, offsetY);
			}

			if (stateSchematic.getRenderShape() == RenderShape.MODEL)
			{
				this.getProfiler().popPush("render_build_blocks");
				Vec3 offset = new Vec3(pos.getX() & 15, pos.getY() - this.position.getY(), pos.getZ() & 15);
				this.worldRenderer.renderBlock(blockRenderer, this.schematicWorldView, stateSchematic, pos, offset, blockOutput);

				if (clientHasAir)
				{
					missing = true;
				}
			}
		}

		if (Configs.Visuals.ENABLE_SCHEMATIC_OVERLAY.getBooleanValue())
		{
			this.getProfiler().popPush("render_build_overlays");
			OverlayType type = this.getOverlayType(stateSchematic, stateClient);

			this.overlayColor = getOverlayColor(type);

			if (this.overlayColor != null)
			{
				if (this.shouldCullOverlayPos(pos, stateSchematic, stateClient))
				{
					this.getProfiler().pop();
					return;
				}

				this.renderOverlay(type, pos, stateSchematic, missing, data, chunkMeshData, pack);
			}
		}

		this.getProfiler().pop();
	}

	private boolean shouldCullOverlayPos(BlockPos posIn, BlockState stateSchematic, BlockState stateClient)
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
			// Any visible face is sufficient; the caller does not need a face count.
			LayerRange range = DataManager.getRenderLayerRange();

			for (Direction side : fi.dy.masa.malilib.util.position.PositionUtils.ALL_DIRECTIONS)
			{
				if (range.isPositionAtRenderEdgeOnSide(posIn, side) ||
					Block.shouldRenderFace(stateSchematic, this.schematicWorldView.getBlockState(posIn.relative(side)), side))
				{
					return false;
				}
			}

			return true;
		}

		return false;
	}

	protected void renderOverlay(OverlayType type, BlockPos pos, BlockState stateSchematic, boolean missing,
	                             @Nonnull ChunkRenderDataSchematic data,
	                             @Nonnull ChunkMeshDataSchematic chunkMeshData,
	                             ChunkRenderDispatcherBufferPack pack)
	{
		this.getProfiler().push("render_overlay");
		boolean useDefault = false;
		BlockPos.MutableBlockPos relPos = this.getChunkRelativePosition(pos);
		OverlayRenderType overlayType;
//        LOGGER.error("[VBO] renderOverlay: type: [{}] (bool: {}), relPos: [{}] // stateSchematic: [{}]", type.name(), missing, relPos.toShortString(), stateSchematic.toString());

		if (Configs.Visuals.SCHEMATIC_OVERLAY_ENABLE_SIDES.getBooleanValue())
		{
			this.getProfiler().push("overlay_sides");
			overlayType = OverlayRenderType.QUAD;
			BufferBuilderSchematic bufferOverlayQuads = this.preRenderOverlay(pack, overlayType);

			if (!data.isOverlayTypeStarted(overlayType))
			{
				data.setOverlayTypeStarted(overlayType);
			}

			if (Configs.Visuals.OVERLAY_REDUCED_INNER_SIDES.getBooleanValue())
			{
				this.getProfiler().popPush("cull_inner_sides");
				BlockPos.MutableBlockPos posMutable = new BlockPos.MutableBlockPos();
				List<BlockStateModelPart> modelParts = this.worldRenderer.getModelParts(relPos, stateSchematic, this.rand);

				if (RenderUtils.hasQuads(modelParts))
				{
					VoxelShape shape = stateSchematic.getCollisionShape(this.schematicWorldView, pos);

					for (int i = 0; i < 6; i++)
					{
						Direction side = fi.dy.masa.malilib.util.position.PositionUtils.ALL_DIRECTIONS[i];
						posMutable.set(pos.getX() + side.getStepX(), pos.getY() + side.getStepY(), pos.getZ() + side.getStepZ());
						BlockState adjStateSchematic = this.schematicWorldView.getBlockState(posMutable);
						BlockState adjStateClient = this.clientWorldView.getBlockState(posMutable);
						OverlayType typeAdj = getOverlayType(adjStateSchematic, adjStateClient);
						boolean fullSquareSide = Block.isFaceFull(shape, side);

//                        LOGGER.warn("renderOverlay: Quad; side [{}], fullSquareSide: [{}]", side.name(), fullSquareSide);

						// Only render the model-based outlines or sides for missing blocks
						if (missing && Configs.Visuals.SCHEMATIC_OVERLAY_MODEL_SIDES.getBooleanValue())
						{
							this.getProfiler().popPush("cull_render_model_sides");

							if (type.getRenderPriority() > typeAdj.getRenderPriority() ||
									!fullSquareSide)
							{
								this.getProfiler().popPush("cull_render_model");

								for (BlockStateModelPart part : modelParts)
								{
//                                    LOGGER.warn("renderOverlay: Batched Block Model Side Quads [{}] -->", side.name());
									RenderUtils.drawBlockModelQuadOverlayBatched(part, stateSchematic, relPos, side, this.overlayColor, 0, bufferOverlayQuads);
								}
							}
							else
							{
								useDefault = true;
							}
						}
						else if (type.getRenderPriority() > typeAdj.getRenderPriority())
						{
							this.getProfiler().popPush("cull_render_default");
//                            LOGGER.warn("renderOverlay: Batched Block Side Quads [{}] -->", side.name());
							RenderUtils.drawBlockBoxSideBatchedQuads(relPos, side, this.overlayColor, 0, bufferOverlayQuads);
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
				if (missing && Configs.Visuals.SCHEMATIC_OVERLAY_MODEL_SIDES.getBooleanValue())
				{
					this.getProfiler().popPush("render_model_sides");
					List<BlockStateModelPart> modelParts = this.worldRenderer.getModelParts(relPos, stateSchematic, this.rand);

					if (RenderUtils.hasQuads(modelParts))
					{
//                    this.getProfiler().swap("render_model");
//                        LOGGER.warn("renderOverlay: Batched Block Model Quads -->");
						RenderUtils.drawBlockModelQuadOverlayBatched(modelParts, stateSchematic, relPos, this.overlayColor, 0, bufferOverlayQuads);
					}
					else
					{
						useDefault = true;
					}
				}
				else
				{
					this.getProfiler().popPush("render_batched");
//                    LOGGER.warn("renderOverlay: Batched Default Quads A -->");
//                    fi.dy.masa.malilib.render.RenderUtils.drawBlockBoundingBoxSidesBatchedQuads(relPos, this.overlayColor, 0, bufferOverlayQuads);
					RenderUtils.drawBlockBoxBatchedQuads(relPos, this.overlayColor, 0, bufferOverlayQuads);
				}
			}

			if (useDefault)
			{
				try
				{
					this.getProfiler().popPush("render_batched_default");
//                    LOGGER.warn("renderOverlay: Batched Default Quads B -->");
					RenderUtils.drawBlockBoxBatchedQuads(relPos, this.overlayColor, 0, bufferOverlayQuads);
				}
				catch (Exception ignored)
				{
				}
			}

			this.getProfiler().pop();
		}

		if (Configs.Visuals.SCHEMATIC_OVERLAY_ENABLE_OUTLINES.getBooleanValue())
		{
			this.getProfiler().push("overlay_outlines");
			useDefault = false;
//			overlayType = useFakeOutlines ? OverlayRenderType.FAKE_OUTLINE : OverlayRenderType.OUTLINE;
			overlayType = OverlayRenderType.FAKE_OUTLINE;
			BufferBuilderSchematic bufferOverlayOutlines = this.preRenderOverlay(pack, overlayType);

			if (!data.isOverlayTypeStarted(overlayType))
			{
				data.setOverlayTypeStarted(overlayType);
			}

			Color4f overlayColor = new Color4f(this.overlayColor.r, this.overlayColor.g, this.overlayColor.b, 1f);
			final boolean renderThrough = Configs.Visuals.SCHEMATIC_OVERLAY_RENDER_THROUGH.getBooleanValue() || Hotkeys.RENDER_OVERLAY_THROUGH_BLOCKS.getKeybind().isKeybindHeld();
			final float lineWidth = (renderThrough ? Configs.Visuals.SCHEMATIC_OVERLAY_OUTLINE_WIDTH_THROUGH.getFloatValue() : Configs.Visuals.SCHEMATIC_OVERLAY_OUTLINE_WIDTH.getFloatValue());

			this.getProfiler().popPush("cull_inner_sides");
			if (Configs.Visuals.OVERLAY_REDUCED_INNER_SIDES.getBooleanValue())
			{

				// FIXME --> this is quite broken / laggy (Why?)
				// Only render the model-based outlines or sides for missing blocks
				if (missing && Configs.Visuals.SCHEMATIC_OVERLAY_MODEL_OUTLINE.getBooleanValue())
				{
					// FIXME: how to implement this correctly here... >_>
					if (stateSchematic.canOcclude())
					{
						useDefault = true;
					}
					else
					{
//                        this.getProfiler().swap("model");
                        /*
                        if (type.getRenderPriority() > typeAdj.getRenderPriority())
                        {
                         */

						this.getProfiler().popPush("render_model_batched");
						List<BlockStateModelPart> modelParts = this.worldRenderer.getModelParts(relPos, stateSchematic, this.rand);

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
					this.getProfiler().popPush("render_reduced_edges");
					this.renderOverlayReducedEdges(pos, this.getEdgeNeighborTypes(pos, type), lineWidth, bufferOverlayOutlines);
					//RenderUtils.drawBlockBoundingBoxOutlinesBatchedLines(pos, relPos, overlayColor, 0, bufferOverlayOutlines);
				}
			}
			else
			{
				this.getProfiler().popPush("render_fallback");
				// Only render the model-based outlines or sides for missing blocks
				if (missing && Configs.Visuals.SCHEMATIC_OVERLAY_MODEL_OUTLINE.getBooleanValue())
				{
					this.getProfiler().popPush("render_model_batched");
					List<BlockStateModelPart> modelParts = this.worldRenderer.getModelParts(relPos, stateSchematic, this.rand);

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
					this.getProfiler().popPush("render_batched_box");
//                    LOGGER.warn("renderOverlay: Batched Default Box Outlines -->");
//                    fi.dy.masa.malilib.render.RenderUtils.drawBlockBoundingBoxOutlinesBatchedLines(relPos, overlayColor, 0, bufferOverlayOutlines, matrices.peek());
					fi.dy.masa.malilib.render.RenderUtils.drawBlockBoundingBoxOutlinesBatchedFakeLines(relPos, overlayColor, 0, lineWidth, bufferOverlayOutlines);
				}

				catch (Exception ignored)
				{
				}
			}

			this.getProfiler().pop();
		}

		this.getProfiler().pop();
	}

	protected BlockPos.MutableBlockPos getChunkRelativePosition(BlockPos pos)
	{
		return this.chunkRelativePos.set(pos.getX() & 0xF, pos.getY() - this.position.getY(), pos.getZ() & 0xF);
	}

	private OverlayType[] getEdgeNeighborTypes(BlockPos pos, OverlayType self)
	{
		OverlayType[] types = new OverlayType[27];
		BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
		types[13] = self;

		for (int dy = -1; dy <= 1; ++dy)
		{
			for (int dz = -1; dz <= 1; ++dz)
			{
				for (int dx = -1; dx <= 1; ++dx)
				{
					// Every neighbor of a block edge shares its coordinate on that axis.
					if ((dx == 0 || dy == 0 || dz == 0) && (dx != 0 || dy != 0 || dz != 0))
					{
						neighbor.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
						types[edgeNeighborIndex(dx, dy, dz)] = this.getOverlayType(this.schematicWorldView.getBlockState(neighbor), this.clientWorldView.getBlockState(neighbor));
					}
				}
			}
		}

		return types;
	}

	private static int edgeNeighborIndex(int dx, int dy, int dz)
	{
		return 13 + dx + 3 * dz + 9 * dy;
	}

	protected void renderOverlayReducedEdges(BlockPos pos, OverlayType[] adjTypes, float lineWidth, BufferBuilderSchematic bufferOverlayOutlines)
	{
		OverlayType[] neighborTypes = new OverlayType[4];
		Vec3i[] neighborPositions = new Vec3i[4];
		int lines = 0;

		this.getProfiler().push("overlay_reduced_edges");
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
					OverlayType type = adjTypes[edgeNeighborIndex(offset.getX(), offset.getY(), offset.getZ())];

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

				this.getProfiler().popPush("edges_plop");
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
							this.getProfiler().popPush("render_batched");
							RenderUtils.drawBlockBoxEdgeBatchedFakeLines(this.getChunkRelativePosition(pos), axis, corner, this.overlayColor, lineWidth, bufferOverlayOutlines);
						}
						catch (IllegalStateException ignored)
						{
							this.getProfiler().pop();
							return;
						}

						lines++;
					}
				}
			}
		}

		this.getProfiler().pop();
		//System.out.printf("typeSelf: %s, pos: %s, lines: %d\n", typeSelf, pos, lines);
	}

	@SuppressWarnings("deprecation")
	protected OverlayType getOverlayType(BlockState stateSchematic, BlockState stateClient)
	{
		if (stateSchematic == stateClient)
		{
			return OverlayType.NONE;
		}
		else
		{
			boolean clientHasAir = stateClient.isAir();
			boolean schematicHasAir = stateSchematic.isAir();

			// TODO --> Maybe someday Mojang will add something to replace isLiquid(), and isSolid()
			if (schematicHasAir)
			{
				if (clientHasAir)
				{
					return OverlayType.NONE;
				}
				else if (this.ignoreClientWorldFluids && stateClient.liquid())
				{
					return OverlayType.NONE;
				}
				else if (this.ignoreBlockRegistry.hasBlock(stateClient.getBlock()))
				{
					return OverlayType.NONE;
				}
				else
				{
					return OverlayType.EXTRA;
				}
			}
			else
			{
				if (clientHasAir || (this.ignoreClientWorldFluids && stateClient.liquid()))
				{
					return OverlayType.MISSING;
				}
				// Wrong block
				else if (stateSchematic.getBlock() != stateClient.getBlock())
				{
					if (Configs.Generic.ENABLE_DIFFERENT_BLOCKS.getBooleanValue() &&
							BlockUtils.isInSameGroup(stateSchematic, stateClient))
					{
						if (BlockUtils.matchPropertiesOnly(stateSchematic, stateClient))
						{
							// Different block of a common BlockTags Group, and same state
							return OverlayType.DIFF_BLOCK;
						}
						else
						{
							return OverlayType.WRONG_STATE;
						}
					}

					return OverlayType.WRONG_BLOCK;
				}
				// Same block, but states differ
				else if (this.ignoreCropAge && fi.dy.masa.litematica.util.BlockUtils.areStatesEqualIgnoringAge(stateSchematic, stateClient))
				{
					return OverlayType.NONE;
				}
				// Wrong state
				else
				{
					return OverlayType.WRONG_STATE;
				}
			}
		}
	}

	@Nullable
	protected static Color4f getOverlayColor(OverlayType overlayType)
	{
		Color4f overlayColor = null;

		switch (overlayType)
		{
			case MISSING:
				if (Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_MISSING.getBooleanValue())
				{
					overlayColor = Configs.Colors.SCHEMATIC_OVERLAY_COLOR_MISSING.getColor();
				}
				break;
			case EXTRA:
				if (Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_EXTRA.getBooleanValue())
				{
					overlayColor = Configs.Colors.SCHEMATIC_OVERLAY_COLOR_EXTRA.getColor();
				}
				break;
			case WRONG_BLOCK:
				if (Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_WRONG_BLOCK.getBooleanValue())
				{
					overlayColor = Configs.Colors.SCHEMATIC_OVERLAY_COLOR_WRONG_BLOCK.getColor();
				}
				break;
			case WRONG_STATE:
				if (Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_WRONG_STATE.getBooleanValue())
				{
					overlayColor = Configs.Colors.SCHEMATIC_OVERLAY_COLOR_WRONG_STATE.getColor();
				}
				break;
			case DIFF_BLOCK:
				if (Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_DIFF_BLOCK.getBooleanValue())
				{
					overlayColor = Configs.Colors.SCHEMATIC_OVERLAY_COLOR_DIFF_BLOCK.getColor();
				}
				break;
			default:
		}

		return overlayColor;
	}

	private <T extends BlockEntity> void addBlockEntity(BlockState state, BlockPos pos, ChunkMeshDataSchematic chunkMeshData)
	{
		BlockEntity te = this.schematicWorldView.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);

		if (te == null)
		{
			te = ((EntityBlock) state.getBlock()).newBlockEntity(pos, state);

			if (te != null)
			{
				this.schematicWorldView.world.getChunkAt(pos).addAndRegisterBlockEntity(te);
				this.schematicWorldView.addBlockEntity(pos, te);
			}
		}

		if (te != null)
		{
			BlockEntityRenderer<BlockEntity, BlockEntityRenderState> tesr = this.worldRenderer.getBlockEntityRenderer().getRenderer(te);

			if (tesr != null)
			{
				if (tesr.shouldRenderOffScreen())
				{
					// Beacons, Structure Blocks?
					chunkMeshData.addNoCullBlockEntity(te);
				}
				else
				{
					chunkMeshData.addBlockEntity(te);
				}
			}
		}
//		else
//		{
//			LOGGER.error("[VBO] addBlockEntity: Block Entity not found at {}", pos.toShortString());
//		}
	}

	private BufferBuilderSchematic preRenderBlocks(ChunkRenderDispatcherBufferPack pack, ChunkSectionLayer layer)
	{
		this.markRow(layer.ordinal());
		return pack.getSchematicBuilder(layer);
	}

	public BufferBuilderSchematic preRenderOverlay(ChunkRenderDispatcherBufferPack pack, OverlayRenderType type)
	{
		this.existingOverlays.add(type);
		this.hasOverlay = true;
		this.markRow(ColumnMeshCache.LAYERS + type.ordinal());
		return pack.getBuilder(type);
	}

	private void postRenderBlocks(ChunkSectionLayer layer, float x, float y, float z,
	                              @Nonnull ChunkRenderDataSchematic chunkRenderData,
	                              @Nonnull ChunkMeshDataSchematic chunkMeshData,
	                              ChunkRenderDispatcherBufferPack pack)
			throws RuntimeException
	{
//        LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}]", layer.label());

		if (!chunkRenderData.isBlockLayerEmpty(layer))
		{
			MeshDataSchematic meshData;

			if (chunkMeshData.hasMeshData(layer))
			{
				MeshDataSchematic oldMesh = chunkMeshData.getMeshDataOrNull(layer);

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
					LOGGER.error("[VBO] postRenderBlocks(): layer: [{}] -- Mesh is null!", layer.label());
					chunkRenderData.setBlockLayerUnused(layer);
					return;
				}
				else
				{
//                    LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}] -- Save Mesh Data; VC: [{}]", layer.label(), meshData.drawState().vertexCount());
					chunkMeshData.saveMeshData(layer, meshData);
				}
			}
			else
			{
				LOGGER.error("[VBO] postRenderBlocks(): layer: [{}] -- Invalid Builder", layer.label());
				chunkRenderData.setBlockLayerUnused(layer);
				return;
			}

			boolean resortBlocks = Configs.Visuals.RENDER_ENABLE_TRANSLUCENT_RESORTING.getBooleanValue();

			if (layer == ChunkSectionLayer.TRANSLUCENT && resortBlocks)
			{
				try
				{
//                    LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}] --> RESORT", layer.label());
					this.resortRenderBlocks(layer, x, y, z, chunkRenderData, chunkMeshData, pack);
				}
				catch (Exception e)
				{
					LOGGER.error("[VBO] postRenderBlocks(): layer: [{}] -- resortRenderBlocks() Exception: {}", layer.label(), e.getLocalizedMessage());
					throw new RuntimeException(e.toString());
				}
			}
		}
		else
		{
			LOGGER.error("[VBO] postRenderBlocks(): layer: [{}] -- Layer not started!", layer.label());
		}

//        LOGGER.warn("[VBO] postRenderBlocks(): layer: [{}] --> END", layer.label());
	}

	private void postRenderOverlay(OverlayRenderType type, float x, float y, float z,
	                               @Nonnull ChunkRenderDataSchematic chunkRenderData,
	                               @Nonnull ChunkMeshDataSchematic chunkMeshData,
	                               ChunkRenderDispatcherBufferPack pack)
			throws RuntimeException
	{
//        LOGGER.warn("[VBO] postRenderOverlay(): overlay type: [{}]", type.name());

		if (!chunkRenderData.isOverlayTypeEmpty(type))
		{
			MeshDataSchematic meshData;

			if (chunkMeshData.hasMeshData(type))
			{
				MeshDataSchematic oldMesh = chunkMeshData.getMeshDataOrNull(type);

				if (oldMesh != null)
				{
					oldMesh.close();
				}
			}

			if (pack.builderCache().hasBuilder(type))
			{
				BufferBuilderSchematic builder = pack.getBuilder(type);
				meshData = builder.buildSchematicMesh();

				if (meshData == null)
				{
					chunkRenderData.setOverlayTypeUnused(type);
					return;
				}
				else
				{
//                    LOGGER.warn("[VBO] postRenderBlocks(): type: [{}] -- Save Mesh Data; VC: [{}]", type.name(), meshData.drawState().vertexCount());
					chunkMeshData.saveMeshData(type, meshData);
				}
			}
			else
			{
				chunkRenderData.setOverlayTypeUnused(type);
				return;
			}

			boolean resortOverlays = false;

            if (type.translucent() && resortOverlays)
            {
                try
                {
                    this.resortRenderOverlay(type, x, y, z, chunkRenderData, chunkMeshData, pack);
                }
                catch (Exception e)
                {
                    throw new RuntimeException(e.toString());
                }
            }
		}

//        LOGGER.warn("[VBO] postRenderBlocks(): type: [{}] --> END", type.name());
	}

	private void resortRenderBlocks(ChunkSectionLayer layer, float x, float y, float z,
	                                @Nonnull ChunkRenderDataSchematic chunkRenderData,
	                                @Nonnull ChunkMeshDataSchematic chunkMeshData,
	                                ChunkRenderDispatcherBufferPack pack)
			throws InterruptedException
	{
//        LOGGER.warn("[VBO] resortRenderBlocks() layer [{}]", layer.label());

		if (!chunkRenderData.isBlockLayerEmpty(layer))
		{
			ByteBufferBuilder allocator = pack.allocatorCache().getAllocator(layer);
			MeshDataSchematic meshData;

			if (allocator == null)
			{
				chunkRenderData.setBlockLayerUnused(layer);
				return;
			}
			if (!chunkMeshData.hasMeshData(layer))
			{
				chunkRenderData.setBlockLayerUnused(layer);
				return;
			}

			meshData = chunkMeshData.getMeshDataOrNull(layer);

			if (meshData == null)
			{
				chunkRenderData.setBlockLayerUnused(layer);
				return;
			}

			boolean resortBlocks = Configs.Visuals.RENDER_ENABLE_TRANSLUCENT_RESORTING.getBooleanValue();

			if (layer == ChunkSectionLayer.TRANSLUCENT && resortBlocks)
			{
				MeshData.SortState sortingData;
				VertexSorting sorter = VertexSorting.byDistance(x, y, z);

				if (!chunkMeshData.hasTransparentSortingDataForBlockLayer(layer))
				{
					sortingData = meshData.sortQuadsSchematic(allocator, sorter);   // , layer

					if (sortingData == null)
					{
						throw new InterruptedException("Sort State failure");
					}

					chunkMeshData.setTransparentSortingDataForBlockLayer(layer, sortingData);
				}
				else
				{
					sortingData = chunkMeshData.getTransparentSortingDataForBlockLayer(layer);
				}

				if (sortingData == null)
				{
					throw new InterruptedException("Sorting Data failure");
				}
			}
		}
	}

	@Deprecated
	private void resortRenderOverlay(OverlayRenderType type, float x, float y, float z,
	                                 @Nonnull ChunkRenderDataSchematic chunkRenderData,
	                                 @Nonnull ChunkMeshDataSchematic chunkMeshData,
	                                 ChunkRenderDispatcherBufferPack pack)
            throws InterruptedException
	{
//        LOGGER.warn("[VBO] resortRenderOverlay() overlay type [{}]", type.name());

		if (!chunkRenderData.isOverlayTypeEmpty(type))
		{
			ByteBufferBuilder allocator = pack.allocatorCache().getAllocator(type);
			MeshDataSchematic meshData;

			if (allocator == null)
			{
				chunkRenderData.setOverlayTypeUnused(type);
				return;
			}
			if (!chunkMeshData.hasMeshData(type))
			{
				chunkRenderData.setOverlayTypeUnused(type);
				return;
			}

			meshData = chunkMeshData.getMeshDataOrNull(type);

			if (meshData == null)
			{
				chunkRenderData.setOverlayTypeUnused(type);
				return;
			}

			boolean resortOverlays = false;

            if (type.translucent() && resortOverlays)
            {
	            MeshData.SortState sortingData;
	            VertexSorting sorter = VertexSorting.byDistance(x, y, z);

                if (!chunkMeshData.hasTransparentSortingDataForOverlay(type))
                {
                    sortingData = meshData.sortQuadsSchematic(allocator, sorter);   // , ChunkSectionLayer.TRANSLUCENT

                    if (sortingData == null)
                    {
                        throw new InterruptedException("Sort State failure");
                    }

	                chunkMeshData.setTransparentSortingDataForOverlay(type, sortingData);
                }
                else
                {
                    sortingData = chunkMeshData.getTransparentSortingDataForOverlay(type);
                }

                if (sortingData == null)
                {
                    throw new InterruptedException("Sorting Data failure");
                }
            }
		}
	}

	protected ChunkRenderTaskSchematic makeCompileTaskChunkSchematic(Supplier<Vec3> cameraPosSupplier)
	{
//        LOGGER.warn("[VBO] makeCompileTaskChunkSchematic()");
		this.chunkRenderLock.lock();
		ChunkRenderTaskSchematic generator;

		try
		{
			//if (GuiBase.isCtrlDown()) System.out.printf("makeCompileTaskChunk()\n");
			this.finishCompileTask();
			this.rebuildWorldView();
			this.captureBuildInputs();
			this.compileTask = new ChunkRenderTaskSchematic(this, ChunkRenderTaskSchematic.Type.REBUILD_CHUNK, cameraPosSupplier, this.getDistanceSq());
			generator = this.compileTask;
		}
		finally
		{
			this.chunkRenderLock.unlock();
		}

		return generator;
	}

	@Nullable
	protected ChunkRenderTaskSchematic makeCompileTaskTransparencySchematic(Supplier<Vec3> cameraPosSupplier)
	{
//        LOGGER.warn("[VBO] makeCompileTaskTransparencySchematic()");
		this.chunkRenderLock.lock();

		try
		{
			if (this.compileTask == null || this.compileTask.getStatus() != ChunkRenderTaskSchematic.Status.PENDING)
			{
				if (this.compileTask != null && this.compileTask.getStatus() != ChunkRenderTaskSchematic.Status.DONE)
				{
					this.compileTask.finish();
				}

				if (!this.chunkRenderData.isEmpty())
				{
					this.compileTask = new ChunkRenderTaskSchematic(this, ChunkRenderTaskSchematic.Type.RESORT_TRANSPARENCY, cameraPosSupplier, this.getDistanceSq());
					this.compileTask.updateChunkRenderData(this.chunkRenderData);

					return this.compileTask;
				}
//                else
//                {
//                    LOGGER.error("[VBO] makeCompileTaskTransparencySchematic() -- RENDER DATA IS EMPTY");
//                }
			}
		}
		finally
		{
			this.chunkRenderLock.unlock();
		}

		return null;
	}

	protected void finishCompileTask()
	{
		this.chunkRenderLock.lock();

		try
		{
			if (this.compileTask != null && this.compileTask.getStatus() != ChunkRenderTaskSchematic.Status.DONE)
			{
				this.compileTask.finish();
				this.compileTask = null;
			}
		}
		finally
		{
			this.chunkRenderLock.unlock();
		}
	}

	protected ReentrantLock getLockCompileTask()
	{
		return this.chunkRenderLock;
	}

	protected void clear()
	{
		this.chunkRenderLock.lock();

		try
		{
			this.finishCompileTask();
			ColumnMeshCache.remove(this);
			this.buildInputs = null;
		}
		finally
		{
			//LOGGER.warn("[VBO] clear() pos [{}]", this.position.toShortString());
			this.chunkRenderDataLock.lock();

			try
			{
				if (this.chunkRenderData != null)
				{
					this.chunkRenderData.clearAll();
				}

				this.chunkRenderData = new ChunkRenderDataSchematic();
			}
			finally
			{
				this.chunkRenderDataLock.unlock();
			}

			this.existingOverlays.clear();
			this.hasOverlay = false;

			this.chunkRenderLock.unlock();
		}
	}

	protected void requireFullRebuild()
	{
		this.fullGeneration.incrementAndGet();
	}

	protected void onClientBlocksChanged()
	{
		this.clientBlocksChanged = true;
	}

	/**
	 * True when the client block now at pos would give the same mesh as the one the last
	 * scheduled build read, so there is nothing to rebuild.
	 */
	protected boolean isUnaffectedBy(BlockPos pos)
	{
		ColumnMeshCache.Inputs inputs = this.buildInputs;
		ClientLevel client = Minecraft.getInstance().level;

		if (inputs == null || client == null || this.needsUpdate ||
			inputs.generation() != this.fullGeneration.get() ||
			ColumnMeshCache.get(this) == null)
		{
			return false;
		}

		int column = inputs.client().column(pos.getX(), pos.getZ());

		if (column < 0 || inputs.settings() != this.recentSettingsFingerprint())
		{
			return false;
		}

		BlockState before = inputs.client().get(column, pos);
		BlockState after = client.getBlockState(pos);

		if (before == after)
		{
			return true;
		}

		for (IntBoundingBox box : inputs.boxes())
		{
			// A mesh reads client blocks at most one block outside the schematic's volume
			if (pos.getX() >= box.minX() - 1 && pos.getX() <= box.maxX() + 1 &&
				pos.getY() >= box.minY() - 1 && pos.getY() <= box.maxY() + 1 &&
				pos.getZ() >= box.minZ() - 1 && pos.getZ() <= box.maxZ() + 1)
			{
				return this.looksTheSame(inputs.schematic().get(column, pos), before, after);
			}
		}

		return true;
	}

	// The only three properties of a client block that the mesh depends on
	private boolean looksTheSame(BlockState schematic, BlockState before, BlockState after)
	{
		return before.isAir() == after.isAir() && (before == schematic) == (after == schematic) &&
		       this.getOverlayType(schematic, before) == this.getOverlayType(schematic, after);
	}

	private static long recentSettings;
	private static long recentSettingsAt;

	// Block updates can arrive thousands of times a second. Client thread only.
	private long recentSettingsFingerprint()
	{
		long now = System.nanoTime();

		if (recentSettingsAt == 0 || now - recentSettingsAt > 50_000_000L)
		{
			recentSettings = this.settingsFingerprint();
			recentSettingsAt = now;
		}

		return recentSettings;
	}

	private long settingsFingerprint()
	{
		long hash = 1;

		for (List<? extends IConfigBase> options : List.of(Configs.Visuals.OPTIONS, Configs.Colors.OPTIONS, Configs.Generic.OPTIONS))
		{
			for (IConfigBase option : options)
			{
				Object value = null;

				if (option instanceof IConfigBoolean b) value = b.getBooleanValue();
				else if (option instanceof IConfigStringList list) value = list.getStrings();
				else if (option instanceof IConfigValue v) value = v.getStringValue();

				hash = hash * 31 + Objects.hashCode(value);
			}
		}

		LayerRange range = DataManager.getRenderLayerRange();
		hash = hash * 31 + range.toJson().hashCode();
		hash = hash * 31 + Boolean.hashCode(Hotkeys.RENDER_OVERLAY_THROUGH_BLOCKS.getKeybind().isKeybindHeld());

		return hash;
	}

	private void captureBuildInputs()
	{
		this.buildInputs = null;
		ClientLevel client = Minecraft.getInstance().level;

		// Only columns that have seen a client block change pay for the bookkeeping
		if (client == null || !this.clientBlocksChanged || Boolean.getBoolean("litematica.fullRebuilds"))
		{
			return;
		}

		int chunkX = this.position.getX() >> 4;
		int chunkZ = this.position.getZ() >> 4;
		SectionSnapshot schematic = SectionSnapshot.capture(this.world, chunkX, chunkZ);
		SectionSnapshot clientCopy = SectionSnapshot.capture(client, chunkX, chunkZ);

		if (schematic != null && clientCopy != null)
		{
			this.clientWorldView.setSnapshot(clientCopy);
			this.buildInputs = new ColumnMeshCache.Inputs(this.fullGeneration.get(), this.settingsFingerprint(),
			                                              List.copyOf(this.boxes), schematic, clientCopy);
		}
	}

	/**
	 * Rows (by world y and z) that must be rebuilt, or null when the previous mesh
	 * can't be reused at all.
	 */
	private @Nullable Set<Long> findDirtyRows(ColumnMeshCache previous, ColumnMeshCache.Inputs now)
	{
		ColumnMeshCache.Inputs old = previous.inputs;

		if (old.generation() != now.generation() || old.settings() != now.settings() ||
			!old.boxes().equals(now.boxes()) ||
			old.client().sectionCount() != now.client().sectionCount())
		{
			return null;
		}

		for (int column = 0; column < 9; ++column)
		{
			for (int i = 0; i < now.schematic().sectionCount(); ++i)
			{
				if (!SectionSnapshot.sameStates(old.schematic().section(column, i), now.schematic().section(column, i)))
				{
					return null;
				}
			}
		}

		Set<Long> dirty = new HashSet<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int startX = this.position.getX();
		int startZ = this.position.getZ();

		for (int column = 0; column < 9; ++column)
		{
			for (int i = 0; i < now.client().sectionCount(); ++i)
			{
				if (SectionSnapshot.sameStates(old.client().section(column, i), now.client().section(column, i)))
				{
					continue;
				}

				int baseX = (now.client().chunkX + column / 3 - 1) << 4;
				int baseY = (now.client().minSectionY + i) << 4;
				int baseZ = (now.client().chunkZ + column % 3 - 1) << 4;

				for (int y = 0; y < 16; ++y)
				{
					for (int z = 0; z < 16; ++z)
					{
						for (int x = 0; x < 16; ++x)
						{
							pos.set(baseX + x, baseY + y, baseZ + z);

							// Only this column and the one block around it is ever read
							if (pos.getX() < startX - 1 || pos.getX() > startX + 16 ||
								pos.getZ() < startZ - 1 || pos.getZ() > startZ + 16)
							{
								continue;
							}

							BlockState before = old.client().get(column, pos);
							BlockState after = now.client().get(column, pos);

							if (before == after)
							{
								continue;
							}

							BlockState schematic = now.schematic().get(column, pos);

							if (this.looksTheSame(schematic, before, after))
							{
								continue;
							}

							for (int dy = -1; dy <= 1; ++dy)
							{
								for (int dz = -1; dz <= 1; ++dz)
								{
									dirty.add(rowKey(pos.getY() + dy, pos.getZ() + dz));
								}
							}
						}
					}
				}
			}
		}

		return dirty;
	}

	private static long rowKey(int y, int z)
	{
		return ((long) y << 32) | (z & 0xFFFFFFFFL);
	}

	private @Nullable BufferBuilderSchematic existingBuilder(ChunkRenderDispatcherBufferPack pack, int buffer)
	{
		if (buffer < ColumnMeshCache.LAYERS)
		{
			ChunkSectionLayer layer = ChunkSectionLayer.values()[buffer];
			return pack.builderCache().hasBuilder(layer) ? pack.getSchematicBuilder(layer) : null;
		}

		OverlayRenderType type = OverlayRenderType.values()[buffer - ColumnMeshCache.LAYERS];
		return pack.builderCache().hasBuilder(type) ? pack.getBuilder(type) : null;
	}

	// Copy a run of unchanged rows [from, to) out of the previous mesh
	private void reuseRows(ColumnMeshCache previous, int from, int to, int[] rowY, ChunkRenderDataSchematic data,
	                       ChunkMeshDataSchematic chunkMeshData, ChunkRenderDispatcherBufferPack pack,
	                       VisGraph visGraph, List<IntBoundingBox> rowBoxes, int[] rowZ)
	{
		if (from >= to)
		{
			return;
		}

		ColumnMeshCache next = this.recording;
		BlockPos.MutableBlockPos opaquePos = new BlockPos.MutableBlockPos();
		this.recordingRow = -1;    // copied rows bring their own flags
		int started = 0;

		for (int row = from; row < to; ++row)
		{
			started |= previous.started[row];
		}

		for (int buffer = 0; buffer < ColumnMeshCache.BUFFERS; ++buffer)
		{
			int[] oldStart = previous.rowStart[buffer];
			BufferBuilderSchematic builder = this.existingBuilder(pack, buffer);
			int base = builder != null ? builder.vertexCount() : 0;

			for (int row = from; row < to; ++row)
			{
				next.rowStart[buffer][row] = base + oldStart[row] - oldStart[from];
			}

			if ((started & (1 << buffer)) == 0)
			{
				continue;
			}

			if (buffer < ColumnMeshCache.LAYERS)
			{
				ChunkSectionLayer layer = ChunkSectionLayer.values()[buffer];
				builder = this.preRenderBlocks(pack, layer);

				if (!data.isBlockLayerStarted(layer))
				{
					data.setBlockLayerStarted(layer);
				}
			}
			else
			{
				OverlayRenderType type = OverlayRenderType.values()[buffer - ColumnMeshCache.LAYERS];
				builder = this.preRenderOverlay(pack, type);

				if (!data.isOverlayTypeStarted(type))
				{
					data.setOverlayTypeStarted(type);
				}
			}

			int count = oldStart[to] - oldStart[from];

			if (count > 0)
			{
				for (int row = from, end; row < to; row = end)
				{
					int group = row / ColumnMeshCache.GROUP;
					end = Math.min(to, (group + 1) * ColumnMeshCache.GROUP);
					int length = oldStart[end] - oldStart[row];

					if (length > 0)
					{
						builder.appendVertices(previous.vertices[buffer][group], oldStart[row] - oldStart[group * ColumnMeshCache.GROUP], length);
					}
				}
			}
		}

		for (int row = from; row < to; ++row)
		{
			next.started[row] = previous.started[row];
			next.opaque[row] = previous.opaque[row];
			next.blockEntities[row] = previous.blockEntities[row];
			IntBoundingBox box = rowBoxes.get(row);

			for (int mask = previous.opaque[row]; mask != 0; mask &= mask - 1)
			{
				int x = Integer.numberOfTrailingZeros(mask);
				visGraph.setOpaque(opaquePos.set(this.position.getX() + x, rowY[row], rowZ[row]));
			}

			if (previous.blockEntities[row] != null)
			{
				for (BlockPos pos : previous.blockEntities[row])
				{
					this.addBlockEntity(this.schematicWorldView.getBlockState(pos), pos, chunkMeshData);
				}
			}
		}
	}

	private void markRow(int buffer)
	{
		if (this.recording != null && this.recordingRow >= 0)
		{
			this.recording.started[this.recordingRow] |= 1 << buffer;
		}
	}

	private void storeRecording(ColumnMeshCache cache, @Nullable ColumnMeshCache previous,
	                            ChunkMeshDataSchematic chunkMeshData)
	{
		int rows = cache.rows();

		for (int buffer = 0; buffer < ColumnMeshCache.BUFFERS; ++buffer)
		{
			MeshDataSchematic mesh = buffer < ColumnMeshCache.LAYERS ?
					chunkMeshData.getMeshDataOrNull(ChunkSectionLayer.values()[buffer]) :
					chunkMeshData.getMeshDataOrNull(OverlayRenderType.values()[buffer - ColumnMeshCache.LAYERS]);
			int[] start = cache.rowStart[buffer];
			int total = start[rows];

			if (total == 0)
			{
				continue;
			}

			if (mesh == null || mesh.drawState().vertexCount() != total)
			{
				LOGGER.warn("storeRecording() vertex count mismatch in buffer {}, not reusing this column", buffer);
				ColumnMeshCache.remove(this);
				return;
			}

			ByteBuffer source = mesh.vertexBuffer();
			int size = mesh.getDrawStateFormat().getVertexSize();

			for (int group = 0; group < cache.changed.length; ++group)
			{
				int first = start[group * ColumnMeshCache.GROUP];
				int last = start[Math.min(rows, (group + 1) * ColumnMeshCache.GROUP)];

				if (previous != null && !cache.changed[group])
				{
					cache.vertices[buffer][group] = previous.vertices[buffer][group];
				}
				else if (last > first)
				{
					byte[] copy = new byte[(last - first) * size];
					source.get(source.position() + first * size, copy);
					cache.vertices[buffer][group] = copy;
				}
			}
		}

		ColumnMeshCache.put(this, cache);
	}

	protected void setNeedsUpdate(boolean immediate)
	{
		if (this.needsUpdate)
		{
			immediate |= this.needsImmediateUpdate;
		}

		this.needsUpdate = true;
		this.needsImmediateUpdate = immediate;
	}

	protected void clearNeedsUpdate()
	{
		this.needsUpdate = false;
		this.needsImmediateUpdate = false;
	}

	protected boolean needsUpdate()
	{
		return this.needsUpdate;
	}

	protected boolean needsImmediateUpdate()
	{
		return this.needsUpdate && this.needsImmediateUpdate;
	}

	protected int getPartsCount()
	{
		int chunkX = this.position.getX() / 16;
		int chunkZ = this.position.getZ() / 16;

		return DataManager.getSchematicPlacementManager().getPlacementPartsInChunkCount(chunkX, chunkZ);
	}

	private void rebuildWorldView()
	{
		synchronized (this.boxes)
		{
			this.ignoreClientWorldFluids = Configs.Visuals.IGNORE_EXISTING_FLUIDS.getBooleanValue();
			this.ignoreCropAge = Configs.Visuals.IGNORE_CROP_AGE.getBooleanValue();
			this.ignoreBlockRegistry = new IgnoreBlockRegistry();
			ClientLevel worldClient = Minecraft.getInstance().level;
			assert worldClient != null;
			this.schematicWorldView = new ChunkCacheSchematic(this.world, worldClient, this.position, 2);
			this.clientWorldView = new ChunkCacheSchematic(worldClient, worldClient, this.position, 2);
			this.boxes.clear();

			int chunkX = this.position.getX() / 16;
			int chunkZ = this.position.getZ() / 16;

			for (PlacementPart part : DataManager.getSchematicPlacementManager().getPlacementPartsInChunk(chunkX, chunkZ))
			{
				this.boxes.add(part.bb);
			}
		}
	}

	@Override
	public void close() throws Exception
	{
		this.deleteGlResources();
	}
}
