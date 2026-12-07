package fi.dy.masa.litematica.render.schematic;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;

import fi.dy.masa.malilib.mixin.render.IMixinBufferBuilder;

public class SchematicBufferBuilder extends BufferBuilder
{
	public SchematicBufferBuilder(ByteBufferBuilder buffer, PrimitiveTopology primitiveTopology, VertexFormat format)
	{
		super(buffer, primitiveTopology, format);
	}

	public ByteBufferBuilder getBuffer()
	{
		return ((IMixinBufferBuilder) this).malilib_getBuffer();
	}

	public boolean isBuilding()
	{
		return ((IMixinBufferBuilder) this).malilib_isBuilding();
	}

	public void putBlockBakedQuad(final float x, final float y, final float z, final BakedQuad quad, final SchematicQuadInstance instance)
	{
		Vector3fc normal = quad.direction().getUnitVec3f();
		int lightEmission = quad.materialInfo().lightEmission();

		for (int vertex = 0; vertex < 4; vertex++)
		{
			Vector3fc pos = quad.position(vertex);
			long packedUv = quad.packedUV(vertex);
			int vertexColor = instance.getBrightness(vertex);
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
			int vertexColor = instance.getBrightness(vertex);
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
}
