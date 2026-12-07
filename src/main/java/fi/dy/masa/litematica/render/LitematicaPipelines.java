package fi.dy.masa.litematica.render;

import org.jetbrains.annotations.ApiStatus;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;

@ApiStatus.Internal
public class LitematicaPipelines
{
	// todo UNIFORMS
	public static BindGroupLayout LEGACY_TERRAIN_GROUP;
	public static BindGroupLayout COLOR_MODULATOR_GROUP;

	// todo LEGACY_TERRAIN Snippet
	public static RenderPipeline.Snippet LEGACY_TERRAIN_STAGE;
	public static RenderPipeline.Snippet LEGACY_TERRAIN_TRANSLUCENT_STAGE;

	// LEGACY_TERRAIN
	public static RenderPipeline LEGACY_SOLID_TERRAIN;
	public static RenderPipeline LEGACY_WIREFRAME;
	public static RenderPipeline LEGACY_CUTOUT_TERRAIN;

	// LEGACY_TERRAIN_OFFSET
	public static RenderPipeline LEGACY_SOLID_TERRAIN_OFFSET;
	public static RenderPipeline LEGACY_WIREFRAME_OFFSET;
	public static RenderPipeline LEGACY_CUTOUT_TERRAIN_OFFSET;

	// LEGACY_TERRAIN_TRANSLUCENT
	public static RenderPipeline LEGACY_TRANSLUCENT;
	public static RenderPipeline LEGACY_TRANSLUCENT_OFFSET;

	// todo OVERRIDE_TERRAIN Snippet
	public static RenderPipeline.Snippet OVERRIDE_TERRAIN_STAGE;
	public static RenderPipeline.Snippet OVERRIDE_TERRAIN_TRANSLUCENT_STAGE;

	// OVERRIDE_TERRAIN
	public static RenderPipeline OVERRIDE_SOLID_TERRAIN;
	public static RenderPipeline OVERRIDE_WIREFRAME;
	public static RenderPipeline OVERRIDE_CUTOUT_TERRAIN;

	// OVERRIDE_TERRAIN_OFFSET
	public static RenderPipeline OVERRIDE_SOLID_TERRAIN_OFFSET;
	public static RenderPipeline OVERRIDE_WIREFRAME_OFFSET;
	public static RenderPipeline OVERRIDE_CUTOUT_TERRAIN_OFFSET;

	// OVERRIDE_TERRAIN_TRANSLUCENT
	public static RenderPipeline OVERRIDE_TRANSLUCENT;
	public static RenderPipeline OVERRIDE_TRANSLUCENT_OFFSET;
}
