package fi.dy.masa.litematica.render.schematic;

import java.util.concurrent.CopyOnWriteArrayList;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

import fi.dy.masa.litematica.render.uniform.LegacyTerrainFixUniform;

public class SchematicRenderState
{
	protected CameraRenderState cameraState;
	protected final CopyOnWriteArrayList<BlockEntityRenderState> blockEntityStates;
	protected final CopyOnWriteArrayList<EntityRenderState> entityStates;
	protected LegacyTerrainFixUniform legacyTerrainFix;

	protected SchematicRenderState()
	{
		this.cameraState = new CameraRenderState();
		this.blockEntityStates = new CopyOnWriteArrayList<>();
		this.entityStates = new CopyOnWriteArrayList<>();
		this.legacyTerrainFix = new LegacyTerrainFixUniform();
	}

	protected void clear()
	{
		this.blockEntityStates.clear();
		this.entityStates.clear();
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
	}
}
