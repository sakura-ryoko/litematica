package fi.dy.masa.litematica.mixin.render;

import org.jetbrains.annotations.ApiStatus;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.*;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.litematica.Reference;
import fi.dy.masa.litematica.compat.iris.IrisCompat;
import fi.dy.masa.litematica.render.LitematicaPipelines;

@ApiStatus.Internal
@Mixin(value = RenderPipelines.class, priority = 600)
public abstract class MixinRenderPipelines
{
	@Shadow
	@Final
	public static RenderPipeline.Snippet GLOBALS_SNIPPET;

	@Unique
	private static Identifier getId(String id)
	{
		return Identifier.fromNamespaceAndPath(Reference.MOD_ID, id);
	}

	@Inject(method = "<clinit>", at = @At("TAIL"))
	private static void litematica_onRegisterPipelines(CallbackInfo ci)
	{
		// todo LEGACY_TERRAIN Snippet
		LitematicaPipelines.LEGACY_TERRAIN_STAGE =
				RenderPipeline.builder()
				              .withVertexShader(getId("core/legacy_terrain"))
				              .withFragmentShader(getId("core/legacy_terrain"))
				              .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				              .withBindGroupLayout(BindGroupLayouts.PROJECTION)
				              .withBindGroupLayout(BindGroupLayouts.FOG)
				              .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
				              .withBindGroupLayout(LitematicaPipelines.LEGACY_TERRAIN_GROUP)
                              .withVertexBinding(0, DefaultVertexFormat.BLOCK)
                              .withColorTargetState(ColorTargetState.DEFAULT)
                              .withPrimitiveTopology(PrimitiveTopology.QUADS)
                              .buildSnippet();

		// todo LEGACY_TERRAIN
		LitematicaPipelines.LEGACY_SOLID_TERRAIN =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/solid"))
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				                       .build();

		LitematicaPipelines.LEGACY_WIREFRAME =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/wireframe"))
				                       .withPolygonMode(PolygonMode.WIREFRAME)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				                       .build();

		LitematicaPipelines.LEGACY_CUTOUT_TERRAIN =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/cutout"))
				                       .withShaderDefine("ALPHA_CUTOUT", 0.5F)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				                       .build();

		// todo LEGACY_TERRAIN_OFFSET --> PRE-REGISTER
		LitematicaPipelines.LEGACY_SOLID_TERRAIN_OFFSET =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/solid/masa/offset"))
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				                       .build();

		LitematicaPipelines.LEGACY_WIREFRAME_OFFSET =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/wireframe/offset"))
				                       .withPolygonMode(PolygonMode.WIREFRAME)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				                       .build();

		LitematicaPipelines.LEGACY_CUTOUT_TERRAIN_OFFSET =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_STAGE)
				                       .withLocation(getId("pipeline/legacy/cutout/offset"))
				                       .withShaderDefine("ALPHA_CUTOUT", 0.5F)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				                       .build();

		// todo LEGACY_TERRAIN_TRANSLUCENT Snippet
		LitematicaPipelines.LEGACY_TERRAIN_TRANSLUCENT_STAGE =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_STAGE)
				              .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
				              .buildSnippet();

		// todo LEGACY_TERRAIN_TRANSLUCENT
		LitematicaPipelines.LEGACY_TRANSLUCENT =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_TRANSLUCENT_STAGE)
				                       .withLocation(getId("pipeline/legacy/translucent"))
				                       .withShaderDefine("ALPHA_CUTOUT", 0.1F)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				                       .build();

		LitematicaPipelines.LEGACY_TRANSLUCENT_OFFSET =
				RenderPipeline.builder(LitematicaPipelines.LEGACY_TERRAIN_TRANSLUCENT_STAGE)
				                       .withLocation(getId("pipeline/legacy/translucent/offset"))
				                       .withShaderDefine("ALPHA_CUTOUT", 0.1F)
				                       .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				                       .build();

		// todo OVERRIDE_TERRAIN Snippet
		LitematicaPipelines.OVERRIDE_TERRAIN_STAGE =
				RenderPipeline.builder(GLOBALS_SNIPPET)
				              .withVertexShader(getId("core/int_terrain"))
				              .withFragmentShader(getId("core/int_terrain"))
				              .withBindGroupLayout(BindGroupLayouts.FOG)
				              .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
				              .withPrimitiveTopology(PrimitiveTopology.QUADS)
//				              .withDepthStencilState(DepthStencilState.DEFAULT)
				              .withBindGroupLayout(BindGroupLayouts.PROJECTION)
				              .withBindGroupLayout(BindGroupLayouts.TERRAIN_INFO)
//				              .withVertexBinding(0, DefaultVertexFormat.CHUNK_DATA_INSTANCED).withShaderDefine("MULTIDRAW_TERRAIN")
				              .withBindGroupLayout(BindGroupLayouts.CHUNK_SECTION)
				              .withBindGroupLayout(LitematicaPipelines.COLOR_MODULATOR_GROUP)
				              .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
				              .withShaderDefine("PER_FACE_INCREMENT", 32 / BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize())
				              .withShaderDefine("PER_BAKED_FACE_INCREMENT", 128 / BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize())
				              .withShaderDefine("PER_BAKED_FACE_VERTEX_INCREMENT", 128 / 4 / BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize())
				              .buildSnippet();

		// todo OVERRIDE_SOLID
		LitematicaPipelines.OVERRIDE_SOLID_TERRAIN =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_STAGE)
				              .withLocation(getId("pipeline/override/solid"))
				              .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				              .build();

		LitematicaPipelines.OVERRIDE_WIREFRAME =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_STAGE)
				              .withLocation(getId("pipeline/override/wireframe"))
				              .withPolygonMode(PolygonMode.WIREFRAME)
				              .withColorTargetState(ColorTargetState.DEFAULT)
				              .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				              .build();

		LitematicaPipelines.OVERRIDE_CUTOUT_TERRAIN =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_STAGE)
				              .withLocation(getId("pipeline/override/cutout"))
				              .withShaderDefine("ALPHA_CUTOUT", 0.5F)
				              .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				              .build();

		// todo OVERRIDE_SOLID_OFFSET
		LitematicaPipelines.OVERRIDE_SOLID_TERRAIN_OFFSET =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_STAGE)
				              .withLocation(getId("pipeline/override/solid/offset"))
				              .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				              .build();

		LitematicaPipelines.OVERRIDE_WIREFRAME_OFFSET =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_STAGE)
				              .withLocation(getId("pipeline/override/wireframe/offset"))
				              .withPolygonMode(PolygonMode.WIREFRAME)
				              .withColorTargetState(ColorTargetState.DEFAULT)
				              .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				              .build();

		LitematicaPipelines.OVERRIDE_CUTOUT_TERRAIN_OFFSET =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_STAGE)
				              .withLocation(getId("pipeline/override/cutout/offset"))
				              .withShaderDefine("ALPHA_CUTOUT", 0.5F)
				              .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				              .build();

		// todo OVERRIDE_TERRAIN_TRANSLUCENT Snippet
		LitematicaPipelines.OVERRIDE_TERRAIN_TRANSLUCENT_STAGE =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_STAGE)
				              .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
				              .withShaderDefine("CHECK_WATER_MASK").withBindGroupLayout(BindGroupLayouts.WATER_MASK_SAMPLER)
				              .withShaderDefine("ALPHA_CUTOUT", 0.1F)
				              .buildSnippet();

		// todo OVERRIDE_TERRAIN_TRANSLUCENT
		LitematicaPipelines.OVERRIDE_TRANSLUCENT =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_TRANSLUCENT_STAGE)
				              .withLocation(getId("pipeline/override/translucent"))
				              .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
				              .build();

		LitematicaPipelines.OVERRIDE_TRANSLUCENT_OFFSET =
				RenderPipeline.builder(LitematicaPipelines.OVERRIDE_TERRAIN_TRANSLUCENT_STAGE)
				              .withLocation(getId("pipeline/override/translucent/offset"))
				              .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 0.3f, 0.6f))
				              .build();

		// todo -- Try registering with Iris.
		IrisCompat.registerPipelines();
	}
}
