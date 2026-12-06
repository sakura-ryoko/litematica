package fi.dy.masa.litematica.render.schematic;

import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.NonNull;

import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.DataManager;

public class FluidModelRendererSchematic extends FluidRenderer
{
	private float offsetY;

	public FluidModelRendererSchematic(FluidStateModelSet fluidModels)
	{
		super(fluidModels);
		this.offsetY = 0.0f;
	}

	protected void setYOffset(float yOffset)
	{
		this.offsetY = yOffset;
	}

	private boolean shouldRenderTopFace(FluidState fluidState, BlockPos pos, FluidState fluidStateUp)
	{
		return (DataManager.getRenderLayerRange().isPositionAtRenderEdgeOnSide(pos, Direction.UP) ||
				Configs.Visuals.RENDER_BLOCKS_AS_TRANSLUCENT.getBooleanValue() &&
				(Configs.Visuals.RENDER_TRANSLUCENT_INNER_SIDES.getBooleanValue())) ||
				!isNeighborSameFluid(fluidState, fluidStateUp);
	}

	private boolean shouldRenderBottomFace(FluidState fluidState, BlockState blockState, BlockPos pos, FluidState fluidStateDown, BlockState blockStateDown)
	{
		return (DataManager.getRenderLayerRange().isPositionAtRenderEdgeOnSide(pos, Direction.DOWN) ||
				Configs.Visuals.RENDER_BLOCKS_AS_TRANSLUCENT.getBooleanValue() &&
				(Configs.Visuals.RENDER_TRANSLUCENT_INNER_SIDES.getBooleanValue())) ||
				(shouldRenderFace(fluidState, blockState, Direction.DOWN, fluidStateDown) &&
				 !isFaceOccludedByNeighbor(Direction.DOWN, 0.8888889F, blockStateDown));
	}

	@Override
	public void tesselate(final BlockAndTintGetter level, final BlockPos pos,
	                      final FluidRenderer.@NonNull Output output,
	                      final @NonNull BlockState blockState, final @NonNull FluidState fluidState)
	{
		BlockState blockStateDown = level.getBlockState(pos.relative(Direction.DOWN));
		FluidState fluidStateDown = blockStateDown.getFluidState();
		BlockState blockStateUp = level.getBlockState(pos.relative(Direction.UP));
		FluidState fluidStateUp = blockStateUp.getFluidState();
		BlockState blockStateNorth = level.getBlockState(pos.relative(Direction.NORTH));
		FluidState fluidStateNorth = blockStateNorth.getFluidState();
		BlockState blockStateSouth = level.getBlockState(pos.relative(Direction.SOUTH));
		FluidState fluidStateSouth = blockStateSouth.getFluidState();
		BlockState blockStateWest = level.getBlockState(pos.relative(Direction.WEST));
		FluidState fluidStateWest = blockStateWest.getFluidState();
		BlockState blockStateEast = level.getBlockState(pos.relative(Direction.EAST));
		FluidState fluidStateEast = blockStateEast.getFluidState();
//		boolean renderUp = !isNeighborSameFluid(fluidState, fluidStateUp);
		boolean renderUp = shouldRenderTopFace(fluidState, pos, fluidStateUp);
//		boolean renderDown = shouldRenderFace(fluidState, blockState, Direction.DOWN, fluidStateDown) &&
//				!isFaceOccludedByNeighbor(Direction.DOWN, 0.8888889F, blockStateDown);
		boolean renderDown = shouldRenderBottomFace(fluidState, blockState, pos, fluidStateDown, blockStateDown);
		boolean renderNorth = shouldRenderFace(fluidState, blockState, Direction.NORTH, fluidStateNorth);
		boolean renderSouth = shouldRenderFace(fluidState, blockState, Direction.SOUTH, fluidStateSouth);
		boolean renderWest = shouldRenderFace(fluidState, blockState, Direction.WEST, fluidStateWest);
		boolean renderEast = shouldRenderFace(fluidState, blockState, Direction.EAST, fluidStateEast);
		if (renderUp || renderDown || renderEast || renderWest || renderNorth || renderSouth)
		{
			FluidModel model = this.fluidModels.get(fluidState);
			ChunkSectionLayer layer = model.layer();
			int tintColor = model.tintSource() != null ? model.tintSource().colorInWorld(blockState, level, pos) : -1;
			CardinalLighting cardinalLighting = level.cardinalLighting();
			Fluid type = fluidState.getType();
			float heightSelf = this.getHeight(level, type, pos, blockState, fluidState);
			float heightNorthEast;
			float heightNorthWest;
			float heightSouthEast;
			float heightSouthWest;
			if (heightSelf >= 1.0F)
			{
				heightNorthEast = 1.0F;
				heightNorthWest = 1.0F;
				heightSouthEast = 1.0F;
				heightSouthWest = 1.0F;
			}
			else
			{
				float heightNorth = this.getHeight(level, type, pos.north(), blockStateNorth, fluidStateNorth);
				float heightSouth = this.getHeight(level, type, pos.south(), blockStateSouth, fluidStateSouth);
				float heightEast = this.getHeight(level, type, pos.east(), blockStateEast, fluidStateEast);
				float heightWest = this.getHeight(level, type, pos.west(), blockStateWest, fluidStateWest);
				heightNorthEast = this.calculateAverageHeight(level, type, heightSelf, heightNorth, heightEast, pos.relative(Direction.NORTH).relative(Direction.EAST));
				heightNorthWest = this.calculateAverageHeight(level, type, heightSelf, heightNorth, heightWest, pos.relative(Direction.NORTH).relative(Direction.WEST));
				heightSouthEast = this.calculateAverageHeight(level, type, heightSelf, heightSouth, heightEast, pos.relative(Direction.SOUTH).relative(Direction.EAST));
				heightSouthWest = this.calculateAverageHeight(level, type, heightSelf, heightSouth, heightWest, pos.relative(Direction.SOUTH).relative(Direction.WEST));
			}

			float x = pos.getX() & 15;
			float y = pos.getY() & 15;
			float z = pos.getZ() & 15;
			float offs = 0.001F;
			float bottomOffs = renderDown ? 0.001F : 0.0F;
			if (renderUp
					&& !isFaceOccludedByNeighbor(Direction.UP, Math.min(Math.min(heightNorthWest, heightSouthWest), Math.min(heightSouthEast, heightNorthEast)), blockStateUp))
			{
				heightNorthWest -= 0.001F;
				heightSouthWest -= 0.001F;
				heightSouthEast -= 0.001F;
				heightNorthEast -= 0.001F;
				Vec3 flow = fluidState.getFlow(level, pos);
				float u00;
				float u01;
				float u10;
				float u11;
				float v00;
				float v01;
				float v10;
				float v11;
				if (flow.x == 0.0 && flow.z == 0.0)
				{
					TextureAtlasSprite stillSprite = model.stillMaterial().sprite();
					u00 = stillSprite.getU0();
					v00 = stillSprite.getV0();
					u01 = u00;
					v01 = stillSprite.getV1();
					u10 = stillSprite.getU1();
					v10 = v01;
					u11 = u10;
					v11 = v00;
				}
				else
				{
					float angle = (float) Mth.atan2(flow.z, flow.x) - (float) (Math.PI / 2);
					float s = Mth.sin(angle) * 0.25F;
					float c = Mth.cos(angle) * 0.25F;
					float cc = 0.5F;
					TextureAtlasSprite flowingSprite = model.flowingMaterial().sprite();
					u00 = flowingSprite.getU(0.5F + (-c - s));
					v00 = flowingSprite.getV(0.5F + (-c + s));
					u01 = flowingSprite.getU(0.5F + (-c + s));
					v01 = flowingSprite.getV(0.5F + (c + s));
					u10 = flowingSprite.getU(0.5F + (c + s));
					v10 = flowingSprite.getV(0.5F + (c - s));
					u11 = flowingSprite.getU(0.5F + (c - s));
					v11 = flowingSprite.getV(0.5F + (-c - s));
				}

				int brightness = Math.round(cardinalLighting.up() * 255.0F) & 0xFF;
				int topLightCoords = this.getLightCoords(level, pos);
				Vector3fc bakedPos0 = new Vector3f(0.0F, heightNorthWest, 0.0F);
				Vector3fc bakedPos1 = new Vector3f(0.0F, heightSouthWest, 1.0F);
				Vector3fc bakedPos2 = new Vector3f(1.0F, heightSouthEast, 1.0F);
				Vector3fc bakedPos3 = new Vector3f(1.0F, heightNorthEast, 0.0F);
				this.addFaceWithOffset(layer, output,
				                       x, y, z, bakedPos0,
				                       u00, v00, bakedPos1,
				                       u01, v01, bakedPos2,
				                       u10, v10, bakedPos3,
				                       u11, v11,
				                       tintColor, brightness,
				                       topLightCoords,
				                       Direction.UP,
				                       fluidState.shouldRenderBackwardUpFace(level, pos.above())
				);
			}

			if (renderDown)
			{
				TextureAtlasSprite stillSprite = model.stillMaterial().sprite();
				float u0 = stillSprite.getU0();
				float u1 = stillSprite.getU1();
				float v0 = stillSprite.getV0();
				float v1 = stillSprite.getV1();
				int brightness = Math.round(cardinalLighting.down() * 255.0F) & 0xFF;
				int belowLightCoords = this.getLightCoords(level, pos.below());
				Vector3fc bakedPos0 = new Vector3f(0.0F, bottomOffs, 0.0F);
				Vector3fc bakedPos1 = new Vector3f(1.0F, bottomOffs, 0.0F);
				Vector3fc bakedPos2 = new Vector3f(1.0F, bottomOffs, 1.0F);
				Vector3fc bakedPos3 = new Vector3f(0.0F, bottomOffs, 1.0F);
				this.addFaceWithOffset(layer, output,
						x, y, z, bakedPos0,
						u0, v0, bakedPos1,
						u1, v0, bakedPos2,
						u1, v1, bakedPos3,
						u0, v1,
						tintColor, brightness,
						belowLightCoords,
						Direction.DOWN, false
				);
			}

			int sideLightCoords = this.getLightCoords(level, pos);

			for (Direction faceDir : Direction.Plane.HORIZONTAL)
			{
				float hh0;
				float hh1;
				float x0;
				float z0;
				float x1;
				float z1;
				boolean renderCondition;
				BlockState faceState;
				switch (faceDir)
				{
					case NORTH:
						hh0 = heightNorthWest;
						hh1 = heightNorthEast;
						x0 = x;
						x1 = x + 1.0F;
						z0 = z + 0.001F;
						z1 = z + 0.001F;
						renderCondition = renderNorth;
						faceState = blockStateNorth;
						break;
					case SOUTH:
						hh0 = heightSouthEast;
						hh1 = heightSouthWest;
						x0 = x + 1.0F;
						x1 = x;
						z0 = z + 1.0F - 0.001F;
						z1 = z + 1.0F - 0.001F;
						renderCondition = renderSouth;
						faceState = blockStateSouth;
						break;
					case WEST:
						hh0 = heightSouthWest;
						hh1 = heightNorthWest;
						x0 = x + 0.001F;
						x1 = x + 0.001F;
						z0 = z + 1.0F;
						z1 = z;
						renderCondition = renderWest;
						faceState = blockStateWest;
						break;
					case EAST:
						hh0 = heightNorthEast;
						hh1 = heightSouthEast;
						x0 = x + 1.0F - 0.001F;
						x1 = x + 1.0F - 0.001F;
						z0 = z;
						z1 = z + 1.0F;
						renderCondition = renderEast;
						faceState = blockStateEast;
						break;
					default:
						throw new UnsupportedOperationException();
				}

				if (renderCondition && !isFaceOccludedByNeighbor(faceDir, Math.max(hh0, hh1), faceState))
				{
					TextureAtlasSprite sprite = model.flowingMaterial().sprite();
					boolean isOverlay = false;
					if (model.overlayMaterial() != null)
					{
						Block relativeBlock = faceState.getBlock();
						if (relativeBlock instanceof HalfTransparentBlock || relativeBlock instanceof LeavesBlock)
						{
							sprite = model.overlayMaterial().sprite();
							isOverlay = true;
						}
					}

					float u0 = sprite.getU(0.0F);
					float u1 = sprite.getU(0.5F);
					float v01 = sprite.getV((1.0F - hh0) * 0.5F);
					float v02 = sprite.getV((1.0F - hh1) * 0.5F);
					float v1 = sprite.getV(0.5F);
					float shadeSide = faceDir.getAxis() == Direction.Axis.Z ? cardinalLighting.north() : cardinalLighting.west();
					int brightness = Math.round(cardinalLighting.up() * shadeSide * 255.0F) & 0xFF;
					Vector3fc bakedPos0 = new Vector3f(x0 - x, hh0, z0 - z);
					Vector3fc bakedPos1 = new Vector3f(x1 - x, hh1, z1 - z);
					Vector3fc bakedPos2 = new Vector3f(x1 - x, bottomOffs, z1 - z);
					Vector3fc bakedPos3 = new Vector3f(x0 - x, bottomOffs, z0 - z);
					this.addFaceWithOffset(layer, output,
							x, y, z, bakedPos0,
							u0, v01, bakedPos1,
							u1, v02, bakedPos2,
							u1, v1, bakedPos3,
							u0, v1,
							tintColor, brightness,
							sideLightCoords,
							faceDir, !isOverlay
					);
				}
			}
		}
	}

	private void addFaceWithOffset(final ChunkSectionLayer layer,
	                               final FluidRenderer.Output output,
	                               final float fx, final float fy, final float fz,
	                               final Vector3fc x0,
	                               final float u0, final float v0,
	                               final Vector3fc x1,
	                               final float u1, final float v1,
	                               final Vector3fc x2,
	                               final float u2, final float v2,
	                               final Vector3fc x3,
	                               final float u3, final float v3,
	                               final int color,
	                               final int brightness, final int lightCoords,
	                               final Direction face, final boolean addBackFace)
	{
		long packedUV0 = UVPair.pack(u0, v0);
		long packedUV1 = UVPair.pack(u1, v1);
		long packedUV2 = UVPair.pack(u2, v2);
		long packedUV3 = UVPair.pack(u3, v3);

		BakedQuad bakedQuad = new BakedQuad(x0, x1, x2, x3, packedUV0, packedUV1, packedUV2, packedUV3, face, null);
		// Apply Section offset
		output.put(layer, fx, (fy + this.offsetY), fz, bakedQuad, color, brightness, lightCoords);

		if (addBackFace)
		{
			BakedQuad backFaceBakedQuad = new BakedQuad(x0, x3, x2, x1, packedUV0, packedUV3, packedUV2, packedUV1, face.getOpposite(), null);
			// Apply Section offset
			output.put(layer, fx, (fy + this.offsetY), fz, backFaceBakedQuad, color, brightness, lightCoords);
		}
	}
}
