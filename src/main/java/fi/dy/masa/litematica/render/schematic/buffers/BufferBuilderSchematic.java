package fi.dy.masa.litematica.render.schematic.buffers;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;

import fi.dy.masa.litematica.render.schematic.block.SchematicQuadInstance;

public class BufferBuilderSchematic extends BufferBuilder
{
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

	/** Appends vertices copied from a mesh previously built with the same format. */
	public void appendVertices(final byte[] source, final int firstVertex, int count)
	{
		this.ensureBuilding();
		this.endLastVertex();

		// For LINES, endLastVertex() writes the second copy of each vertex. Leave the last
		// copy for it, or the next vertex would duplicate it once more.
		if (this.primitiveTopology == PrimitiveTopology.LINES)
		{
			--count;
		}

		int length = Math.multiplyExact(count, this.vertexSize);
		long target = this.buffer.reserve(length);
		MemoryUtil.memByteBuffer(target, length).put(source, firstVertex * this.vertexSize, length);
		this.vertices += count;
		this.vertexPointer = -1L;
		this.elementsToFill = 0;
	}

	/** Vertices the finished mesh will hold up to this point. */
	public int vertexCount()
	{
		return this.primitiveTopology == PrimitiveTopology.LINES ? this.vertices + (this.vertices & 1) : this.vertices;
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
