package fi.dy.masa.litematica.render.schematic.buffers;

import java.util.BitSet;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.dimension.DimensionType;

import fi.dy.masa.litematica.render.schematic.block.SchematicQuadInstance;
import fi.dy.masa.malilib.util.data.Color4f;

public class BufferBuilderSchematic extends BufferBuilder
{
	// One builder owns a single mesh. Only model outlines need the bit set.
	private @Nullable BitSet outlineEdges;
	private int outlineVertices;
	private int outlineBaseY;
	private float outlineRed, outlineGreen, outlineBlue, outlineWidth;

	public BufferBuilderSchematic(ByteBufferBuilder buffer, PrimitiveTopology primitiveTopology, VertexFormat format)
	{
		super(buffer, primitiveTopology, format);
	}

	public ByteBufferBuilder getBuffer()
	{
		return this.buffer;
	}

	public boolean isBuilding()
	{
		return this.building;
	}

	private static boolean isCorner(Vector3fc point)
	{
		return (point.x() == 0 || point.x() == 1) &&
		       (point.y() == 0 || point.y() == 1) &&
		       (point.z() == 0 || point.z() == 1);
	}

	private boolean isRepeatedOutline(int x, int y, int z, int direction, Color4f color, float width)
	{
		if (this.outlineEdges == null)
		{
			this.outlineEdges = new BitSet();
		}

		// Keep draw order across colour/width changes or intervening non-model lines.
		if (this.vertices != this.outlineVertices || y < this.outlineBaseY || width != this.outlineWidth ||
		    color.r != this.outlineRed || color.g != this.outlineGreen || color.b != this.outlineBlue)
		{
			this.outlineEdges.clear();
			// A build high above the world floor need not allocate all the empty layers below.
			this.outlineBaseY = Math.max(0, y - 1);
			this.outlineRed = color.r;
			this.outlineGreen = color.g;
			this.outlineBlue = color.b;
			this.outlineWidth = width;
		}

		// 17 corner positions per horizontal axis. The normal depends on direction.
		int bit = (((y - this.outlineBaseY) * 17 + z) * 17 + x) * 6 + direction;
		if (this.outlineEdges.get(bit))
		{
			return true;
		}

		this.outlineEdges.set(bit);
		return false;
	}

	public void addModelOutline(BlockPos pos, Vector3fc start, Vector3fc end, Color4f color, float lineWidth)
	{
		// Compute direction in model space before adding the block position.
		final float dx = end.x() - start.x();
		final float dy = end.y() - start.y();
		final float dz = end.z() - start.z();
		final float lenSq = dx * dx + dy * dy + dz * dz;

		if (lenSq < 1.0E-8F)
		{
			return;
		}

		int x = pos.getX(), y = pos.getY(), z = pos.getZ();
		boolean unit = this.primitiveTopology == PrimitiveTopology.LINES && color.a == 1f &&
		               x >= 0 && x < 16 && z >= 0 && z < 16 && y >= 0 && y < DimensionType.Y_SIZE &&
		               lenSq == 1f && isCorner(start) && isCorner(end);
		if (unit)
		{
			int direction;
			if (dx != 0) { direction = dx > 0 ? 0 : 1; }
			else if (dy != 0) { direction = dy > 0 ? 2 : 3; }
			else { direction = dz > 0 ? 4 : 5; }

			if (this.isRepeatedOutline(x + (int) start.x(), y + (int) start.y(), z + (int) start.z(), direction, color, lineWidth))
			{
				return;
			}
		}

		final float invLen = org.joml.Math.invsqrt(lenSq);
		final float nx = dx * invLen;
		final float ny = dy * invLen;
		final float nz = dz * invLen;
		this.addVertex(x + start.x(), y + start.y(), z + start.z()).setColor(color.r, color.g, color.b, color.a).setNormal(nx, ny, nz).setLineWidth(lineWidth);
		this.addVertex(x + end.x(), y + end.y(), z + end.z()).setColor(color.r, color.g, color.b, color.a).setNormal(nx, ny, nz).setLineWidth(lineWidth);

		if (unit)
		{
			this.outlineVertices = this.vertices;
		}
	}

	public void putBlockBakedQuad(final float x, final float y, final float z, final BakedQuad quad, final SchematicQuadInstance instance)
	{
		Vector3fc normal = quad.direction().getUnitVec3f();
		int lightEmission = quad.materialInfo().lightEmission();

		for (int vertex = 0; vertex < 4; vertex++)
		{
			Vector3fc pos = quad.position(vertex);
			long packedUv = quad.packedUV(vertex);
			int vertexColor = instance.getColor(vertex);
			int light = instance.getLightCoordsWithEmission(vertex, lightEmission);
			float u = UVPair.unpackU(packedUv);
			float v = UVPair.unpackV(packedUv);
			this.addSchematicVertex(pos.x() + x, pos.y() + y, pos.z() + z, vertexColor, u, v, instance.overlayCoords(), light, normal.x(), normal.y(), normal.z());
		}
	}

	public void putBakedQuad(final PoseStack.Pose pose, final BakedQuad quad, final SchematicQuadInstance instance)
	{
		Vector3fc normalVec = quad.direction().getUnitVec3f();
		Matrix4f matrix = pose.pose();
		Vector3f normal = pose.transformNormal(normalVec, new Vector3f());
		int lightEmission = quad.materialInfo().lightEmission();

		for (int vertex = 0; vertex < 4; vertex++)
		{
			Vector3fc position = quad.position(vertex);
			long packedUv = quad.packedUV(vertex);
			int vertexColor = instance.getColor(vertex);
			int light = instance.getLightCoordsWithEmission(vertex, lightEmission);
			Vector3f pos = matrix.transformPosition(position, new Vector3f());
			float u = UVPair.unpackU(packedUv);
			float v = UVPair.unpackV(packedUv);
			this.addSchematicVertex(pos.x(), pos.y(), pos.z(), vertexColor, u, v, instance.overlayCoords(), light, normal.x(), normal.y(), normal.z());
		}
	}

	public void addSchematicVertex(
			final float x, final float y, final float z,
			final int color,
			final float u, final float v,
			final int overlayCoords, final int lightCoords,
			final float nx, final float ny, final float nz
	)
	{
		this.addVertex(x, y, z);
		this.setColor(color);
		this.setUv(u, v);
		this.setOverlay(overlayCoords);
		this.setLight(lightCoords);
		this.setNormal(nx, ny, nz);
	}

	public @Nullable MeshDataSchematic buildSchematicMesh()
	{
		this.ensureBuilding();
		this.endLastVertex();

		MeshDataSchematic mesh = this.storeSchematicMesh();

		this.building = false;
		this.vertexPointer = -1L;

		return mesh;
	}

	public @NonNull MeshDataSchematic buildSchematicMeshOrThrow()
	{
		MeshDataSchematic buffer = this.buildSchematicMesh();

		if (buffer == null)
		{
			throw new IllegalStateException("BufferBuilder was empty");
		}
		else
		{
			return buffer;
		}
	}

	private @Nullable MeshDataSchematic storeSchematicMesh()
	{
		if (this.vertices == 0) { return null; }
		ByteBufferBuilder.Result vertexBuffer = this.buffer.build();
		if (vertexBuffer == null) { return null; }

		PrimitiveTopology topology = this.primitiveTopology;
		int indices = topology.indexCount(this.vertices);
		IndexType indexType = IndexType.least(this.vertices);
		return new MeshDataSchematic(vertexBuffer,
		                             new MeshData.DrawState(this.vertices, indices,
		                                                    topology, indexType),
		                             this.format
		);
	}
}
