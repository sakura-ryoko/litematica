package fi.dy.masa.litematica.render.schematic.entity;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import com.google.common.collect.ImmutableList;
import jdk.jfr.Experimental;
import org.apache.logging.log4j.Logger;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientMannequin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.fish.Cod;
import net.minecraft.world.entity.animal.fish.Salmon;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.malilib.util.MathUtils;
import fi.dy.masa.malilib.util.position.LayerRange;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderData;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.util.invoker.IAvatarInvoker;
import fi.dy.masa.litematica.util.invoker.IEntityHitboxDebugRendererInvoker;
import fi.dy.masa.litematica.util.invoker.IEntityInvoker;
import fi.dy.masa.litematica.util.invoker.IEntityRendererInvoker;
import fi.dy.masa.litematica.world.ChunkSchematic;
import fi.dy.masa.litematica.world.ChunkSchematicState;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class SchematicEntityDispatcher
{
    private static final Logger LOGGER = Litematica.LOGGER;
    private final Minecraft mc;
    private final ConcurrentHashMap<Vec3, UUID> renderedEntities;
    private final CopyOnWriteArrayList<BlockPos> renderedBlockEntities;
    private int countEntitiesTotal;
    private int countEntitiesRendered;
    //	private int countEntitiesHidden;
    private int countBlockEntitiesTotal;
    private int countBlockEntitiesRendered;
    private int countEntityHitboxesRendered;

    public SchematicEntityDispatcher()
    {
        this.mc = Minecraft.getInstance();
        this.renderedEntities = new ConcurrentHashMap<>(64, 0.9f, 1);
        this.renderedBlockEntities = new CopyOnWriteArrayList<>();
        this.countEntitiesTotal = 0;
        this.countEntitiesRendered = 0;
//		this.countEntitiesHidden = 0;
        this.countBlockEntitiesTotal = 0;
        this.countBlockEntitiesRendered = 0;
        this.countEntityHitboxesRendered = 0;
    }

    public int entitiesTotal()
    {
        return this.countEntitiesTotal;
    }

    public int entitiesRendered()
    {
        return this.countEntitiesRendered;
    }

    public int blockEntitiesTotal()
    {
        return this.countBlockEntitiesTotal;
    }

    public int blockEntitiesRendered()
    {
        return this.countBlockEntitiesRendered;
    }

    public int entityHitboxesRendered()
    {
        return this.countEntityHitboxesRendered;
    }

    public String debugInfo()
    {
        return String.format("E: %02d/%02d (H: %02d), B: %02d/%02d",
                             this.entitiesRendered(), this.entitiesTotal(),
                             this.entityHitboxesRendered(),
                             this.blockEntitiesRendered(), this.blockEntitiesTotal());
    }

    public int extractEntities(IWorldSchematicRenderer renderer, WorldSchematic world,
                               Camera camera, Frustum frustum, DeltaTracker tickCounter, ProfilerFiller profiler)
    {
        if (this.mc.player == null || this.mc.crosshairPickEntity == null)
        {
            return 0;
        }
        int count = 0;

        profiler.push("entities_prepare");
        final double cameraX = camera.position().x;
        final double cameraY = camera.position().y;
        final double cameraZ = camera.position().z;

        renderer.getEntityRenderer().prepare(camera, this.mc.crosshairPickEntity);
        this.countEntitiesTotal = 0;
        this.countEntitiesRendered = 0;
//		this.countEntitiesHidden = 0;
        this.countEntitiesTotal = world.getRegularEntityCount();
        this.renderedEntities.clear();
        renderer.getSchematicRenderState().entityStates.clear();

        ImmutableList<Long> chunks = renderer.getRendererEntryCache().getCompiledAndUploadedChunks();
        LayerRange layerRange = DataManager.getRenderLayerRange();

        profiler.popPush("entities_iterate");
        for (long id : chunks)
        {
            SchematicRendererEntry entry = renderer.getRendererEntryCache().getOrNull(id);

            if (entry != null && !entry.isInvalid() && entry.hasData() && entry.compiled() && entry.uploaded())
            {
                ChunkPos cp = entry.cp();
                final int cx = cp.x();
                final int cz = cp.z();
                ChunkSchematic chunk = world.getChunkSource().getChunkIfExists(cx, cz);

                if (chunk == null ||
                    !DataManager.getSchematicPlacementManager().checkIfChunkShouldRender(cx, cz))
                {
                    continue;
                }

                ImmutableList<Entity> list = world.getEntitiesByChunk(cx, cz, fi.dy.masa.litematica.util.EntityUtils.NOT_PLAYER);

                for (Entity entityTmp : list)
                {
//                    LOGGER.error("[WorldRenderer] prepareEntities/iterate: Chunk: {}, Entity [{}/{}], CHK-Pos: [X: {}, Y: {}, Z: {}]",
//                                            chunkPos.toString(),
//                                            entityTmp.getName().getString(), entityTmp.getStringUUID(),
//                                            entityTmp.getX(),
//                                            entityTmp.getY(),
//                                            entityTmp.getZ()
//                    );

                    if ((this.renderedEntities.containsKey(entityTmp.position()) && this.renderedEntities.get(entityTmp.position()).equals(entityTmp.getUUID())) ||
                        !layerRange.isPositionWithinRange(MathUtils.floor(entityTmp.getX()), MathUtils.floor(entityTmp.getY()), MathUtils.floor(entityTmp.getZ())))
                    {
//                        LOGGER.warn("[WorldRenderer] prepareEntities/iterate: Chunk: {}, Skipping POS {} / UUID [{}]", chunkPos.toString(), entityTmp.position(), entityTmp.getStringUUID());
                        continue;
                    }

                    float tickProgress = tickCounter.getGameTimeDeltaPartialTick(false);
                    boolean shouldRender;

                    if (entityTmp instanceof Avatar avatar)
                    {
                        if (avatar.getType().equals(EntityTypes.MANNEQUIN))
                        {
                            try
                            {
                                ClientMannequin cm = (ClientMannequin) avatar;
                                ((IAvatarInvoker) cm).litematica$tryUpdateSkin();
                                EntityRenderState state = ((IEntityRendererInvoker) renderer.getEntityRenderer()).litematica_getRenderStateNullSafe(cm, tickProgress);

                                if (state != null)
                                {
                                    shouldRender = ((IEntityRendererInvoker) renderer.getEntityRenderer()).litematica_shouldRender(cm, frustum, cameraX, cameraY, cameraZ);

                                    if (shouldRender)
                                    {
                                        renderer.getSchematicRenderState().entityStates.add(state);
                                        this.renderedEntities.put(cm.position(), cm.getUUID());
                                        ++this.countEntitiesRendered;
                                    }
                                }
                            }
                            catch (Exception ex)
                            {
                                LOGGER.error("Exception rendering Mannequin [{}]; {}", avatar.getClass().getName(), ex.getLocalizedMessage());
                            }
                        }
                        else if (avatar.getType().equals(EntityTypes.PLAYER))
                        {
                            try
                            {
                                AbstractClientPlayer acp = (AbstractClientPlayer) avatar;
                                EntityRenderState state = ((IEntityRendererInvoker) renderer.getEntityRenderer()).litematica_getRenderStateNullSafe(acp, tickProgress);

                                if (state != null)
                                {
                                    shouldRender = ((IEntityRendererInvoker) renderer.getEntityRenderer()).litematica_shouldRender(acp, frustum, cameraX, cameraY, cameraZ);

                                    if (shouldRender)
                                    {
                                        renderer.getSchematicRenderState().entityStates.add(state);
                                        this.renderedEntities.put(acp.position(), acp.getUUID());
                                        ++this.countEntitiesRendered;
                                    }
                                }
                            }
                            catch (Exception ex)
                            {
                                LOGGER.error("Exception rendering Player [{}]; {}", avatar.getClass().getName(), ex.getLocalizedMessage());
                            }
                        }

                        // Guess we can't (Or shouldn't) render Players
                        continue;
                    }
                    else if (entityTmp instanceof EnderDragon || entityTmp instanceof EnderDragonPart)
                    {
                        shouldRender = true;
                        // Still half broken.
                    }
                    else
                    {
                        shouldRender = ((IEntityRendererInvoker) renderer.getEntityRenderer()).litematica_shouldRender(entityTmp, frustum, cameraX, cameraY, cameraZ);
                    }

                    if (shouldRender)
                    {
//                        LOGGER.warn("[WorldRenderer] prepareEntities/shouldRender: Chunk: [{}], EntityPos [{}] // Adj. Pos: X [{}], Y [{}], Z [{}]",
//                                    pos.toShortString(), entityTmp.position().toString(),
//                                    entityTmp.getX(), entityTmp.getY(), entityTmp.getZ());

                        // Check for Salmon / Cod 'inWater' fix
                        // Because the entities might be following the ClientWorld State
                        if (entityTmp instanceof Salmon || entityTmp instanceof Cod ||
                            entityTmp instanceof Tadpole || entityTmp instanceof AbstractHorse ||
                            entityTmp instanceof TropicalFish || entityTmp instanceof AgeableWaterCreature)
                        {
                            BlockState state = world.getBlockState(entityTmp.blockPosition());
                            Fluid fluid = state.getFluidState().getType();

                            if (fluid == Fluids.WATER && !entityTmp.isInWater())
                            {
                                ((IEntityInvoker) entityTmp).litematica$toggleTouchingWater(true);
                            }
                        }

                        EntityRenderState state = renderer.getEntityRenderer().extractEntity(entityTmp, tickProgress);
                        renderer.getSchematicRenderState().entityStates.add(state);

                        this.renderedEntities.put(entityTmp.position(), entityTmp.getUUID());
                        ++this.countEntitiesRendered;
                    }
//                    else
//                    {
//                        LOGGER.warn("Skipping Entity at pos X: [{}], Y: [{}], Z: [{}] (Should Render = False)", entityTmp.getX(), entityTmp.getY(), entityTmp.getZ());
//                    }
                }
            }
        }

        profiler.pop();
        return count;
    }

    public int extractBlockEntities(IWorldSchematicRenderer renderer, WorldSchematic world,
                                    Camera camera, PoseStack matrices, float tickProgress, ProfilerFiller profiler)
    {
        if (this.mc.player == null)
        {
            return 0;
        }
        int count = 0;

        profiler.push("block_entities_prepare");
        final double cameraX = camera.position().x;
        final double cameraY = camera.position().y;
        final double cameraZ = camera.position().z;

        renderer.getBlockEntityRenderer().prepare(camera.position());
        renderer.getSchematicRenderState().blockEntityStates.clear();
        this.countBlockEntitiesTotal = 0;
        this.countBlockEntitiesRendered = 0;
        this.renderedBlockEntities.clear();

        profiler.popPush("block_entities_iterate");
        ImmutableList<Long> chunks = renderer.getRendererEntryCache().getCompiledAndUploadedChunks();
        LayerRange layerRange = DataManager.getRenderLayerRange();

        for (long id : chunks)
        {
            SchematicRendererEntry entry = renderer.getRendererEntryCache().getOrNull(id);

            if (entry != null && !entry.isInvalid() && entry.hasData() && entry.compiled() && entry.uploaded())
            {
                ChunkPos cp = entry.cp();
                final int cx = cp.x();
                final int cz = cp.z();
                ChunkSchematic chunk = world.getChunkSource().getChunkIfExists(cx, cz);

                if (chunk == null || chunk.isEmpty() || !DataManager.getSchematicPlacementManager().checkIfChunkShouldRender(cx, cz))
                {
                    continue;
                }

                SchematicChunkRenderData data = entry.chunkRenderData();

                if (chunk.getState().atLeast(ChunkSchematicState.LOADED) && data.timeBuilt() >= chunk.getTimeCreated())
                {
                    this.countBlockEntitiesTotal += chunk.getTileEntityCount();
                    ImmutableList<BlockEntity> tiles = data.blockEntities();
                    ImmutableList<BlockEntity> noCullTiles = data.noCullBlockEntities();

                    if (!tiles.isEmpty())
                    {
                        for (BlockEntity te : tiles)
                        {
                            BlockPos pos = te.getBlockPos();

                            if (!this.renderedBlockEntities.contains(pos) && !layerRange.isPositionWithinRange(pos.getX(), pos.getY(), pos.getZ()))
                            {
                                continue;
                            }

//                        LOGGER.warn("[WorldRenderer] prepareBlockEntities(): type: [{}], pos: [{}], level: [{}]", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(te.getType()).toString(), te.getBlockPos(), te.getLevel().dimension().identifier().toString());

                            try
                            {
                                matrices.pushPose();
                                matrices.translate(pos.getX() - cameraX, pos.getY() - cameraY, pos.getZ() - cameraZ);
                                BlockEntityRenderState state = renderer.getBlockEntityRenderer().tryExtractRenderState(te, tickProgress, null, false);
                                renderer.getSchematicRenderState().blockEntityStates.add(state);
                                // Ignore crumbling, because there is no point in the Schem World.
                                matrices.popPose();

                                this.renderedBlockEntities.add(pos);
                                ++this.countBlockEntitiesRendered;
                                count++;
                            }
                            catch (Exception err)
                            {
                                LOGGER.error("[Pass 1] Error rendering blockEntities; Exception: {}", err.getLocalizedMessage());
                            }
                        }
                    }

                    if (!noCullTiles.isEmpty())
                    {
                        for (BlockEntity te : noCullTiles)
                        {
                            BlockPos pos = te.getBlockPos();

                            if (!this.renderedBlockEntities.contains(pos) && !layerRange.isPositionWithinRange(pos.getX(), pos.getY(), pos.getZ()))
                            {
                                continue;
                            }

//                        LOGGER.warn("[WorldRenderer] prepareBlockEntities(): [NO-CULL] type: [{}], pos: [{}], level: [{}]", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(te.getType()).toString(), te.getBlockPos(), te.getLevel().dimension().identifier().toString());

                            try
                            {
                                matrices.pushPose();
                                matrices.translate(pos.getX() - cameraX, pos.getY() - cameraY, pos.getZ() - cameraZ);
                                BlockEntityRenderState state = renderer.getBlockEntityRenderer().tryExtractRenderState(te, tickProgress, null, true);
                                renderer.getSchematicRenderState().blockEntityStates.add(state);
                                // Ignore crumbling, because there is no point in the Schem World.
                                matrices.popPose();

                                this.renderedBlockEntities.add(pos);
                                ++this.countBlockEntitiesRendered;
                                count++;
                            }
                            catch (Exception err)
                            {
                                LOGGER.error("[Pass 2] Error rendering noCull blockEntities; Exception: {}", err.getLocalizedMessage());
                            }
                        }
                    }
                }
            }
        }

        profiler.pop();

        return count;
    }

    public void renderEntities(IWorldSchematicRenderer renderer,
                               Camera camera, PoseStack matrices, SubmitNodeCollector queue, ProfilerFiller profiler)
    {
        //        LOGGER.warn("[WorldRenderer] renderEntities()");
        if (renderer.getSchematicRenderState().entityStates.isEmpty())
        {
            return;
        }

        final Vec3 pos = camera.position();
        final double cameraX = pos.x();
        final double cameraY = pos.y();
        final double cameraZ = pos.z();

        profiler.push("render_entities");

        for (EntityRenderState state : renderer.getSchematicRenderState().entityStates)
        {
            if (state != null)      // This should never be NULL ... but Apparently can be
            {
                renderer.getEntityRenderer().submit(state, renderer.getSchematicRenderState().cameraState, state.x - cameraX, state.y - cameraY, state.z - cameraZ, matrices, queue);
            }
        }

        profiler.pop();
    }

    public void renderBlockEntities(IWorldSchematicRenderer renderer,
                                    Camera camera, PoseStack matrices, SubmitNodeCollector queue, ProfilerFiller profiler)
    {
        //        LOGGER.warn("[WorldRenderer] renderBlockEntities()");
        if (renderer.getSchematicRenderState().blockEntityStates.isEmpty())
        {
            return;
        }

        final Vec3 cameraPos = camera.position();
        final double cameraX = cameraPos.x();
        final double cameraY = cameraPos.y();
        final double cameraZ = cameraPos.z();

        profiler.push("render_block_entities");

        for (BlockEntityRenderState state : renderer.getSchematicRenderState().blockEntityStates)
        {
            if (state != null)      // This should never be NULL ... but Apparently can be
            {
                BlockPos pos = state.blockPos;
                matrices.pushPose();
                matrices.translate(pos.getX() - cameraX, pos.getY() - cameraY, pos.getZ() - cameraZ);
                renderer.getBlockEntityRenderer().submit(state, matrices, queue, renderer.getSchematicRenderState().cameraState);
                matrices.popPose();
            }
        }

        profiler.pop();
    }

    public int renderEntityHitboxes(WorldSchematic world, IEntityHitboxDebugRendererInvoker invoker,
                                    Frustum frustum, float ticks)
    {
        if (world == null)
        {
            return 0;
        }
        int count = 0;

        for (Entity e : world.getEntities().getAll())
        {
            if (!e.isInvisible() &&
                frustum.isVisible(e.getBoundingBox()) &&
                (e != this.mc.getCameraEntity() || this.mc.options.getCameraType() != CameraType.FIRST_PERSON))
            {
                float entityTicks = this.mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
                invoker.litematica$addEntityHitbox(e, entityTicks, true);
                ++this.countEntityHitboxesRendered;
                count++;

                // Shrug; because the schem world is basically the "server-side" also.
//				if (SharedConstants.DEBUG_SHOW_LOCAL_SERVER_ENTITY_HIT_BOXES)
//				{
//					invoker.litematica$addEntityHitbox(e, entityTicks, true);
//					count++;
//					++this.countEntityHitboxesRendered;
//				}
            }
        }

        return count;
    }
}
