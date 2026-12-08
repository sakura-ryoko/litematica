package fi.dy.masa.litematica.render.schematic;

import java.util.concurrent.CopyOnWriteArrayList;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

import fi.dy.masa.litematica.render.uniform.ColorModulationUniform;
import fi.dy.masa.litematica.render.uniform.LegacyTerrainFixUniform;

public class SchematicRenderState
{
	protected CameraRenderState cameraState;
	protected final CopyOnWriteArrayList<BlockEntityRenderState> blockEntityStates;
	protected final CopyOnWriteArrayList<EntityRenderState> entityStates;
	@Deprecated
	protected ChunkRenderBatchDrawLegacy batchDraw;
	protected LegacyTerrainFixUniform legacyTerrainFix;
	protected ColorModulationUniform colorModulation;

	protected SchematicRenderState()
	{
		this.cameraState = new CameraRenderState();
		this.blockEntityStates = new CopyOnWriteArrayList<>();
		this.entityStates = new CopyOnWriteArrayList<>();
		this.batchDraw = null;
		this.legacyTerrainFix = new LegacyTerrainFixUniform();
		this.colorModulation = new ColorModulationUniform();
	}

	@Deprecated
	protected boolean hasBatchDraw()
	{
		return this.batchDraw != null;
	}

	@Deprecated
	protected ChunkRenderBatchDrawLegacy getBatchDrawLegacy()
	{
		return this.batchDraw;
	}

	protected void clear()
	{
		this.blockEntityStates.clear();
		this.entityStates.clear();
		this.batchDraw = null;
	}

	// Performed under `endFrame()`
	protected void clearUniforms()
	{
		try
		{
			this.legacyTerrainFix.close();
		}
		catch (Exception _) {}
		this.legacyTerrainFix = new LegacyTerrainFixUniform();

		try
		{
			this.colorModulation.close();
		}
		catch (Exception _) {}
		this.colorModulation = new ColorModulationUniform();
	}
}
