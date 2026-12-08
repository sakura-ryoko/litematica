package fi.dy.masa.litematica.render.schematic.buffers;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

public class MeshDataSchematic extends MeshData
{
	private final VertexFormat drawStateFormat;

	public MeshDataSchematic(ByteBufferBuilder.Result vertexBuffer, DrawState drawState, VertexFormat drawStateFormat)
	{
		super(vertexBuffer, drawState);
		this.drawStateFormat = drawStateFormat;
	}

	public VertexFormat getDrawStateFormat()
	{
		return this.drawStateFormat;
	}

	public MeshData.@Nullable SortState sortQuadsSchematic(final ByteBufferBuilder indexBufferTarget, final VertexSorting sorting)
	{
		if (this.drawState.primitiveTopology() != PrimitiveTopology.QUADS)
		{
			return null;
		}

		CompactVectorArray centroids = new CompactVectorArray(this.drawState.vertexCount() / 4);
		decodeQuadCentroids(this.vertexBuffer.byteBuffer(), this.drawState.vertexCount(), this.drawStateFormat, centroids, 0);
		MeshData.SortState sortState = new MeshData.SortState(centroids, this.drawState.indexType());
		this.indexBuffer = sortState.buildSortedIndexBuffer(indexBufferTarget, sorting);

		return sortState;
	}
}
