package fi.dy.masa.litematica.render.renderpass;

import java.util.Collection;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;

@Deprecated
public interface SchematicRenderPass extends RenderPass
{
	boolean isStrict();

	void setStrict();

	<T> void drawSchematic(
			Collection<SchematicDraw<T>> draws,
			@Nullable GpuBuffer defaultIndexBuffer, @Nullable IndexType defaultIndexType,
			Collection<String> dynamicUniforms, T uniformArgument
	);

	void endDraw();

	record SchematicDraw<T>(
			int slot, GpuBuffer vertexBuffer,
			@Nullable GpuBuffer indexBuffer, @Nullable IndexType indexType,
			int firstIndex, int indexCount, int baseVertex,
			@Nullable BiConsumer<T, UniformUploader> uniformUploaderConsumer)
	{
		public SchematicDraw(final int slot, final GpuBuffer vertexBuffer,
		                     final GpuBuffer indexBuffer, final IndexType indexType,
		                     final int firstIndex, final int indexCount, final int baseVertex)
		{
			this(slot, vertexBuffer, indexBuffer, indexType, firstIndex, indexCount, baseVertex, null);
		}
	}
}
