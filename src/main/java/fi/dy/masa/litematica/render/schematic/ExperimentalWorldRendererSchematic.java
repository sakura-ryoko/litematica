package fi.dy.masa.litematica.render.schematic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.OptionalDouble;
import com.google.common.collect.ImmutableList;
import jdk.jfr.Experimental;
import org.apache.logging.log4j.Logger;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.debug.DebugValueAccess;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.malilib.gui.Message;
import fi.dy.masa.malilib.util.EntityUtils;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.position.Vec3d;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.compat.iris.IrisCompat;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.block.*;
import fi.dy.masa.litematica.render.schematic.draw.SchematicRenderBatchDraw;
import fi.dy.masa.litematica.render.schematic.entity.SchematicEntityDispatcher;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntryCache;
import fi.dy.masa.litematica.render.schematic.tasks.*;
import fi.dy.masa.litematica.render.schematic.upload.ChunkRenderGpuDispatcher;
import fi.dy.masa.litematica.render.schematic.upload.SchematicChunkGpuDispatcher;
import fi.dy.masa.litematica.render.schematic.upload.SchematicChunkGpuUploader;
import fi.dy.masa.litematica.render.uniform.LegacyTerrainFixUniform;
import fi.dy.masa.litematica.util.invoker.IEntityHitboxDebugRendererInvoker;
import fi.dy.masa.litematica.world.ChunkSchematicState;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class ExperimentalWorldRendererSchematic implements IWorldSchematicRenderer
{
    private static final Logger LOGGER = Litematica.LOGGER;
    private final Minecraft mc;
    private @Nullable WorldSchematic world;
    private ProfilerFiller profiler;
    private final SchematicRendererEntryCache entryCache;
    private final SchematicChunkGpuDispatcher gpuDispatcher;
    private final SchematicEntityDispatcher entityDispatcher;
    private final SchematicRenderBatchDraw batchDraw;
    private SchematicRenderState schematicRenderState;
    private CameraRenderState lastCameraState;
//    private GpuBufferSlice vanillaFogBuffer;
    private GpuSampler gpuSampler;
    private Vec3d lastCameraChunkUpdatePos;
    private Vec3d lastTranslucentSortPos;
    private int renderDistanceChunks;
    private boolean needsUpdate;

    public ExperimentalWorldRendererSchematic(Minecraft mc)
    {
        this.mc = mc;
        this.world = null;
        this.profiler = null;
        this.entryCache = new SchematicRendererEntryCache();
        this.gpuDispatcher = new SchematicChunkGpuDispatcher();
        this.entityDispatcher = new SchematicEntityDispatcher();
        this.batchDraw = new SchematicRenderBatchDraw();
        this.lastCameraState = null;
//        this.vanillaFogBuffer = null;
        this.gpuSampler = null;
        this.lastCameraChunkUpdatePos = Vec3d.ZERO;
        this.lastTranslucentSortPos = Vec3d.ZERO;
        this.renderDistanceChunks = -1;
        this.needsUpdate = false;
    }

    @Override
    public void markNeedsUpdate()
    {
        this.needsUpdate = true;
    }

    @Override
    public boolean hasWorld()
    {
        return this.world != null;
    }

    @Override
    public String getDebugInfoRenders()
    {
        final int cTotal = this.entryCache.size();
        final int cGpuTotal = this.gpuDispatcher.size();
        final int cRendered = this.entryCache.getCompiledAndUploadedChunks().size();

        return String.format("C: %02d/%02d gU: %02d, %sD: %02d, %s [Experimental]",
                             cRendered, cTotal, cGpuTotal,
                             this.mc.smartCull ? "(s) " : "",
                             this.renderDistanceChunks,
                             SchematicRenderDaemonHandler.INSTANCE.getDebugString()
        );
    }

    @Override
    public String getDebugInfoEntities()
    {
        return this.entityDispatcher.debugInfo();
    }

    @Override
    public ProfilerFiller getProfiler()
    {
        if (this.profiler == null)
        {
            this.profiler = Profiler.get();
            this.profiler.startTick();
        }

        return this.profiler;
    }

    @Override
    public ChunkRenderGpuDispatcher getChunkRendererGpuDispatcher()
    {
        throw new UnsupportedOperationException();
    }

    @Override
    public SchematicRendererEntryCache getRendererEntryCache()
    {
        return this.entryCache;
    }

    @Override
    public SchematicChunkGpuDispatcher getGpuDispatcher()
    {
        return this.gpuDispatcher;
    }

    @Override
    public SchematicEntityDispatcher getEntityDispatcher()
    {
        return this.entityDispatcher;
    }

    @Override
    public SchematicRenderBatchDraw getBatchDraw()
    {
        return this.batchDraw;
    }

    @Override
    public BlockEntityRenderDispatcher getBlockEntityRenderer()
    {
        return BlockModelCacheSchematic.INSTANCE.blockEntityRenderer();
    }

    @Override
    public EntityRenderDispatcher getEntityRenderer()
    {
        return BlockModelCacheSchematic.INSTANCE.entityRenderer();
    }

    @Override
    public FogRenderer getFogRenderer()
    {
        return BlockModelCacheSchematic.INSTANCE.fogRenderer();
    }

    @Override
    public SchematicRenderState getSchematicRenderState()
    {
        if (this.schematicRenderState == null)
        {
            this.schematicRenderState = new SchematicRenderState();
        }

        return this.schematicRenderState;
    }

    @Override
    public void setWorldAndLoadRenderers(@Nullable WorldSchematic worldSchematic)
    {
//        LOGGER.error("[WorldRenderer] setWorldAndLoadRenderers()");
        this.lastCameraChunkUpdatePos = Vec3d.ZERO;
        //this.renderManager.setWorld(worldClientIn);
        this.world = worldSchematic;

        if (worldSchematic == null)
        {
            this.stopChunkUpdates();
            this.gpuDispatcher.destroy();

            this.getSchematicRenderState().clearUniforms();
            this.closeGpuSampler();

            return;
        }

        this.loadRenderers(this.profiler);
    }

    protected void stopChunkUpdates()
    {
        SchematicRenderDaemonHandler.INSTANCE.clearAllTasks();
        this.entryCache.stopAllUpdates();
        this.batchDraw.reset();
        this.clearWorldRenderStates();
//        this.vanillaFogBuffer = null;
        this.profiler = null;
    }

    @Override
    public void loadRenderers(@Nullable ProfilerFiller profiler)
    {
        if (this.hasWorld())
        {
//            LOGGER.warn("[WorldRenderer] loadRenderers()");
            if (this.profiler == null && profiler != null)
            {
                this.profiler = profiler;
            }

            this.getProfiler().push("load_renderers");
            SchematicRenderDaemonHandler.INSTANCE.clearAllTasks();
            this.renderDistanceChunks = Configs.Generic.LOAD_ENTIRE_SCHEMATICS.getBooleanValue() ? 256 : this.mc.options.renderDistance().get() + 2;

            this.entryCache.destroy();
            this.gpuDispatcher.destroy();

            this.clearWorldRenderStates();
            BlockModelCacheSchematic.INSTANCE.onLoadRenderers();
            this.markNeedsUpdate();
            this.getProfiler().pop();
        }
    }

    @Override
    public void reloadBlockRenderManager()
    {
        BlockModelCacheSchematic.INSTANCE.onReloadResources();
    }

    @Override
    public void updateCameraState(Camera camera, float tickProgress, CameraRenderState cameraState)
    {
//        LOGGER.warn("[WorldRenderer] updateCameraState()");
        this.getSchematicRenderState().cameraState.initialized = cameraState.initialized;
        this.getSchematicRenderState().cameraState.blockPos = cameraState.blockPos;
        this.getSchematicRenderState().cameraState.pos = cameraState.pos;
        this.getSchematicRenderState().cameraState.xRot = cameraState.xRot;
        this.getSchematicRenderState().cameraState.yRot = cameraState.yRot;
        this.getSchematicRenderState().cameraState.orientation = cameraState.orientation;
        this.getSchematicRenderState().cameraState.isPanoramicMode = cameraState.isPanoramicMode;
        this.getSchematicRenderState().cameraState.cullFrustum = cameraState.cullFrustum;
        this.getSchematicRenderState().cameraState.fogType = cameraState.fogType;
        this.getSchematicRenderState().cameraState.fogData = cameraState.fogData;
        this.getSchematicRenderState().cameraState.hudFov = cameraState.hudFov;
        this.getSchematicRenderState().cameraState.depthFar = cameraState.depthFar;
        this.getSchematicRenderState().cameraState.projectionMatrix = cameraState.projectionMatrix;
        this.getSchematicRenderState().cameraState.viewRotationMatrix = cameraState.viewRotationMatrix;
        this.getSchematicRenderState().cameraState.entityRenderState = cameraState.entityRenderState;
//        this.lastCameraState = cameraState;
    }

    @Override
    public void setupTerrain(Camera camera, Frustum frustum, int frameCount, boolean playerSpectator, ProfilerFiller profiler)
    {
//        LOGGER.warn("[WorldRenderer] setupTerrain()");
        if (this.mc.player == null)
        {
            return;
        }
        this.profiler = profiler;

        profiler.push("setup_terrain");
        final boolean loadAll = Configs.Generic.LOAD_ENTIRE_SCHEMATICS.getBooleanValue();
        final int maxRange = loadAll ? 256 : this.mc.options.renderDistance().get() + 2;

        if (maxRange != this.renderDistanceChunks)
        {
            this.loadRenderers(profiler);
        }

        profiler.popPush("setup_camera");
        CameraRenderState vanillaState = this.mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        if (this.lastCameraState == null)
        {
            this.lastCameraState = vanillaState;
        }

        Entity entity = EntityUtils.getCameraEntity();

        if (entity == null)
        {
            entity = this.mc.player;
        }

        final Vec3d entityPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
        final Vec3d diff = entityPos.subtract(this.lastCameraChunkUpdatePos);

        if ((diff.x * diff.x) + (diff.y * diff.y) + (diff.z + diff.z) > 256.0d)
        {
            this.lastCameraChunkUpdatePos = entityPos;
            // remove out of range
        }

        final Vec3d cameraPos = Vec3d.of(camera.position());

        profiler.popPush("culling");
        BlockPos viewPos = BlockPos.containing(cameraPos.x, cameraPos.y + (double) entity.getEyeHeight(), cameraPos.z);
        final int renderDistance = loadAll ? maxRange : this.mc.options.renderDistance().get() + 2;
        ChunkPos viewChunk = ChunkPos.containing(viewPos);

        if (!this.needsUpdate)
        {
            this.needsUpdate = !this.entryCache.hasAnyUpdates() ||
                    entityPos.x != this.lastCameraState.pos.x ||
                    entityPos.y != this.lastCameraState.pos.y ||
                    entityPos.z != this.lastCameraState.pos.z ||
                    entity.getXRot() != this.lastCameraState.xRot ||
                    entity.getYRot() != this.lastCameraState.yRot;
        }

        this.lastCameraState.pos = cameraPos.toVanilla();
        this.lastCameraState.xRot = camera.xRot();
        this.lastCameraState.yRot = camera.yRot();

        profiler.popPush("update");
        if (this.needsUpdate)
        {
            SchematicRenderDaemonHandler.INSTANCE.addTask(
                    new SchematicDaemonRenderTaskSetupTerrain(() -> this.world, this, frustum, cameraPos, viewPos, viewChunk, renderDistance, profiler)
            );
            this.needsUpdate = false;
        }

        profiler.pop();
    }

    @Override
    public void updateChunks(long finishTimeNano, ProfilerFiller profiler)
    {
        this.profiler = profiler;
        Entity entity = EntityUtils.getCameraEntity();
        if (entity == null)
        {
            entity = this.mc.player;
        }

        if (entity == null)
        {
            return;
        }
        final Vec3d cameraPos = Vec3d.of(this.mc.gameRenderer.mainCamera().position());
        final BlockPos viewPos = BlockPos.containing(cameraPos.x, cameraPos.y + (double) entity.getEyeHeight(), cameraPos.z);
        final ChunkPos viewChunk = ChunkPos.containing(viewPos);

        profiler.push("run_chunk_uploads");
        if (this.entryCache.hasAnyUploads())
        {
            this.runChunkUploads(finishTimeNano, cameraPos);
        }

        profiler.popPush("check_updates");
        if (this.entryCache.hasAnyUpdates())
        {
            SchematicRenderDaemonHandler.INSTANCE.addTask(
                    new SchematicDaemonRenderTaskUpdateChunks(() -> this.world, this, cameraPos, viewChunk, finishTimeNano, profiler)
            );
        }

        profiler.pop();
    }

    private void runChunkUploads(long finishTimeNano, Vec3d cameraPos)
    {
        ImmutableList<Long> pending = this.entryCache.getPendingUploads();

        for (long id : pending)
        {
            boolean flag = (finishTimeNano - System.nanoTime()) < 0L;       // Deferr
            SchematicRendererEntry entry = this.entryCache.getOrNull(id);

            if (entry != null)
            {
                SchematicChunkGpuUploader uploader = this.gpuDispatcher.addOrGet(id);

                if (entry.needsImmediateUpload() && !flag)
                {
                    SchematicRenderDaemonHandler.INSTANCE.addTask(
                            new SchematicVanillaRenderTaskUpload(() -> this.world, entry, uploader, cameraPos)
                    );
                }
                else
                {
                    SchematicRenderDaemonHandler.INSTANCE.addDeferredTask(
                            new SchematicVanillaRenderTaskUpload(() -> this.world, entry, uploader, cameraPos)
                    );
                }
            }
        }
    }

    @Override
    public void capturePreMainValues(CameraRenderState camera, GpuBufferSlice fogBuffer, ProfilerFiller profiler)
    {
//        this.vanillaFogBuffer = fogBuffer;
        this.profiler = profiler;
    }

    @Override
    public int prepareBlockLayers(Matrix4fc matrix4fc, double cameraX, double cameraY, double cameraZ, ProfilerFiller profiler)
    {
        return this.batchDraw.extractLoadedChunks(this, matrix4fc, cameraX, cameraY, cameraZ);
    }

    @Override
    public <T extends Comparable<T>> BlockState getFallbackState(BlockState origState)
    {
        Collection<Property<?>> props = origState.getProperties();
        Block block = origState.getBlock();

        if (FallbackBlocks.BLOCK_TO_ID.containsKey(block))
        {
            Identifier id = FallbackBlocks.BLOCK_TO_ID.get(block);

            LOGGER.warn("getFallbackState: Invalid Block State/Block Model for block [{}]; but we found a matching Litematica fallback block state that you can use.  Perhaps you have the Fusion mod installed?", origState.getBlock().getName().getString());
            BlockState newState = FallbackBlocks.ID_TO_STATE_MANAGER.get(id).any();

            for (Property<?> entry : props)
            {
                @SuppressWarnings("unchecked")
                Property<T> p = (Property<T>) entry;

                if (newState.hasProperty(p))
                {
                    T value = origState.getValue(p);

                    if (!newState.getValue(p).equals(value))
                    {
                        newState = newState.setValue(p, value);
                    }
                }
            }

            Litematica.debugLog("Fallback Block State -- OLD: [{}] --> NEW: [{}]", origState.toString(), newState.toString());
            return newState;
        }

        return origState;
    }

    @Override
    public @Nullable BlockStateModel getModelForState(BlockState state)
    {
        return BlockModelCacheSchematic.INSTANCE.fetchBlockStateModel(state);
    }

    @Override
    public List<BlockStateModelPart> getModelParts(BlockPos pos, BlockState state, RandomSource rand)
    {
        List<BlockStateModelPart> parts = new ArrayList<>();
        BlockStateModel model = this.getModelForState(state);

        if (model != null)
        {
            model.collectParts(rand, parts);

            if (parts.isEmpty())
            {
                // Try Fallback Blocks first.
                model = this.getModelForState(this.getFallbackState(state));

                if (model != null)
                {
                    model.collectParts(rand, parts);
                }
            }

            if (parts.isEmpty())
            {
                model = this.getModelForState(state.getBlock().defaultBlockState());

                if (model != null)
                {
                    model.collectParts(rand, parts);
                }

                LOGGER.warn("getModelParts: Invalid Block Model for block at [{}] with state [{}]; Attempting to reset to default.", pos.toShortString(), state.toString());
            }
        }

        return parts;
    }

    @Override
    public boolean renderBlock(BlockModelRendererSchematic renderer, BlockAndTintGetter world, BlockState state, BlockPos pos, Vec3 offset, IBlockOutputSchematic output)
    {
        throw new UnsupportedOperationException("Method is only used by The Original World Renderer Schematic");
    }

    @Override
    public boolean renderFluid(FluidModelRendererSchematic renderer, BlockAndTintGetter world, BlockState blockState, FluidState fluidState, BlockPos pos, IFluidOutputSchematic output, float offsetY)
    {
        throw new UnsupportedOperationException("Method is only used by The Original World Renderer Schematic");
    }

    @Override
    public void drawBlockLayerGroup(LevelTargetBundle targets, ChunkSectionLayerGroup group)
    {
        if (IrisCompat.isShaderActive() && !IrisCompat.hasBeenWarned())
        {
            InfoUtils.showGuiOrInGameMessage(Message.MessageType.WARNING, "litematica.message.warn.shaders_on");
            IrisCompat.tickHasBeenWarned();
        }

        try
        {
            // If it works; it works.
            this.batchDraw.drainQueue(this, targets.main.get(), group);
        }
        catch (InterruptedException e)
        {
            Litematica.LOGGER.error("[WorldRenderer] drawBlockLayerGroup(): Exception: {}", e.getLocalizedMessage());
        }
    }

    @Override
    public void scheduleTranslucentSorting(Vec3 cameraPos, ProfilerFiller profiler)
    {
        this.profiler = profiler;
        Vec3d camPos = Vec3d.of(cameraPos);
        Vec3d diff = camPos.subtract(this.lastTranslucentSortPos);

        if ((diff.x * diff.x) + (diff.y * diff.y) + (diff.z * diff.z) > 1.0D)
        {
            this.lastTranslucentSortPos = camPos;
            int limit = 0;

            ImmutableList<Long> resorting = this.entryCache.getResortingChunks();

            for (long id : resorting)
            {
                SchematicRendererEntry entry = this.entryCache.getOrNull(id);

                if (entry != null && !entry.isInvalid() && entry.hasData() && entry.resorting() && limit++ < 15)
                {
                    SchematicChunkGpuUploader uploader = this.gpuDispatcher.addOrGet(id);

                    SchematicRenderDaemonHandler.INSTANCE.addTask(
                            new SchematicVanillaRenderTaskResorting(() -> this.world, entry, uploader, camPos)
                    );
                }
            }
        }
    }

    @Override
    public void prepareEntities(Camera camera, Frustum frustum, LevelRenderState renderStates, DeltaTracker tickCounter, ProfilerFiller profiler)
    {
        this.profiler = profiler;
        this.entityDispatcher.extractEntities(this, this.world, camera, frustum, tickCounter, profiler);
    }

    @Override
    public void renderEntities(Camera camera, Frustum frustum, PoseStack matrices, LevelRenderState renderStates, SubmitNodeCollector queue, ProfilerFiller profiler)
    {
        this.profiler = profiler;
        this.entityDispatcher.renderEntities(this, camera, matrices, queue, profiler);
    }

    @Override
    public void prepareBlockEntities(Camera camera, Frustum frustum, LevelRenderState renderStates, PoseStack matrices, float tickProgress, ProfilerFiller profiler)
    {
        this.profiler = profiler;
        this.entityDispatcher.extractBlockEntities(this, this.world, camera, matrices, tickProgress, profiler);
    }

    @Override
    public void renderBlockEntities(Camera camera, Frustum frustum, PoseStack matrices, LevelRenderState renderStates, SubmitNodeCollector queue, ProfilerFiller profiler)
    {
        this.profiler = profiler;
        this.entityDispatcher.renderBlockEntities(this, camera, matrices, queue, profiler);
    }

    @Override
    public void renderBlockOverlays(Camera camera, ProfilerFiller profiler)
    {
        this.profiler = profiler;
        this.batchDraw.drainOverlayQueue(this, this.mc.gameRenderer.mainRenderTarget());
    }

    @Override
    public void scheduleChunkRenders(int cx, int cz, boolean immediate)
    {
        // Used by "setBlockDirty()" typically; such as when a block is placed / broken
        if (Configs.Visuals.ENABLE_RENDERING.getBooleanValue() &&
            Configs.Visuals.ENABLE_SCHEMATIC_RENDERING.getBooleanValue())
        {
            Vec3d cameraPos = Vec3d.of(this.mc.gameRenderer.mainCamera().position());

            SchematicRenderDaemonHandler.INSTANCE.addTask(
                    new SchematicDaemonRenderTaskScheduleChunkRenders(() -> this.world, this, cameraPos, cx, cz, immediate, this.profiler)
            );
        }
    }

    @Override
    public ChunkSchematicState getChunkSchematicState(int chunkX, int chunkZ)
    {
        if (this.world != null)
        {
            return this.world.getChunkSource().getChunkState(chunkX, chunkZ);
        }

        return ChunkSchematicState.NO_WORLD_EXCEPTION;
    }

    @Override
    public void setChunkSchematicState(int chunkX, int chunkZ, ChunkSchematicState state)
    {
        if (this.world != null)
        {
            this.world.getChunkSource().setChunkState(chunkX, chunkZ, state);
        }
    }

    @Override
    public LegacyTerrainFixUniform getLegacyTerrainFixUniform()
    {
        return this.getSchematicRenderState().legacyTerrainFix;
    }

    @Override
    public GpuSampler getGpuSampler()
    {
        if (this.gpuSampler == null && RenderSystem.isOnRenderThread())
        {
            this.gpuSampler = RenderSystem.getDevice()
                                          .createSampler(AddressMode.CLAMP_TO_EDGE,
                                                         AddressMode.CLAMP_TO_EDGE,
                                                         FilterMode.LINEAR,
                                                         FilterMode.LINEAR,
                                                         1, OptionalDouble.empty()
                                          );
        }

        return this.gpuSampler;
    }

    @Override
    public void closeGpuSampler()
    {
        if (this.gpuSampler != null)
        {
            this.gpuSampler.close();
        }

        this.gpuSampler = null;
    }

    @Override
    public void clearUniforms()
    {
        this.getSchematicRenderState().clearUniforms();
    }

    @Override
    public void clearWorldRenderStates()
    {
        this.getSchematicRenderState().clear();
    }

    @Override
    public void renderEntityDebugHitboxes(IEntityHitboxDebugRendererInvoker invoker, double cameraX, double cameraY, double cameraZ, DebugValueAccess debugValueAccess, Frustum frustum, float ticks)
    {
        if (this.hasWorld())
        {
            this.entityDispatcher.renderEntityHitboxes(this.world, invoker, frustum, ticks);
        }
    }
}
