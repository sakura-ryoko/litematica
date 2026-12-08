package fi.dy.masa.litematica.render.renderpass;

import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.common.BaseGpuBuffer;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import com.mojang.renderpearl.frontend.FrontendRenderPass;

import fi.dy.masa.litematica.Litematica;

@Deprecated
public class SchematicRenderPassFrontend extends FrontendRenderPass implements SchematicRenderPass
{
	private boolean strict;

	public SchematicRenderPassFrontend(RenderPassBackend backend, FrontendGpuDevice device, RenderPassLayout layout, Runnable onFinish, @Nullable RenderArea renderArea, List<GpuTextureView> attachmentTextureViews)
	{
		super(backend, device, layout, onFinish, renderArea, attachmentTextureViews);
		this.strict = false;
	}

	@Override
	public void setStrict()
	{
		this.strict = true;
	}

	@Override
	public boolean isStrict()
	{
		return this.strict;
	}

	@Override
	public <T> void drawSchematic(Collection<SchematicDraw<T>> draws,
	                              @Nullable GpuBuffer defaultIndexBuffer, @Nullable IndexType defaultIndexType,
	                              Collection<String> dynamicUniforms,
	                              T uniformArgument)
	{
		if (this.isClosed)
		{
			throw new IllegalStateException("Can't use a closed render pass");
		}

		this.validateDraw(dynamicUniforms, true, false);
		GpuBuffer lastIndexBuffer = null;
		IndexType lastIndexType = null;

		for (SchematicRenderPass.SchematicDraw<T> draw : draws)
		{
			BiConsumer<T, UniformUploader> uniformUploaderConsumer = draw.uniformUploaderConsumer();
			if (uniformUploaderConsumer != null)
			{
				uniformUploaderConsumer.accept(uniformArgument, this);
			}

			IndexType indexType = draw.indexType() == null ? defaultIndexType : draw.indexType();
			GpuBuffer indexBuffer = draw.indexBuffer() == null ? defaultIndexBuffer : draw.indexBuffer();
			assert indexBuffer != null;
			assert indexType != null;
			this.setVertexBuffer(draw.slot(), draw.vertexBuffer().slice());

			if (this.isStrict())
			{
				if (indexBuffer == null)
				{
					throw new IllegalStateException("Missing index buffer");
				}

				((BaseGpuBuffer) indexBuffer).checkCanBeUsed();

				if (indexBuffer.isClosed())
				{
					throw new IllegalStateException("Index buffer has been closed!");
				}

				if (this.vertexBuffers[draw.slot()] != null)
				{
					((BaseGpuBuffer) this.vertexBuffers[draw.slot()].buffer()).checkCanBeUsed();
				}

				if (this.vertexBuffers[draw.slot()] == null)
				{
					throw new IllegalStateException("Missing vertex buffer at slot " + draw.slot());
				}

				if (this.vertexBuffers[draw.slot()].buffer().isClosed())
				{
					throw new IllegalStateException("Vertex buffer at slot " + draw.slot() + " has been closed!");
				}
			}

			if (indexBuffer != lastIndexBuffer || indexType != lastIndexType)
			{
				this.setIndexBuffer(indexBuffer, indexType);
				lastIndexBuffer = indexBuffer;
				lastIndexType = indexType;
			}

			if (this.boundPipeline.pushConstantSize() > 0 && !this.constantsPushed)
			{
				throw new IllegalStateException("Missing push constants");
			}

			this.backend.drawIndexed(draw.indexCount(), 1, draw.firstIndex(), draw.baseVertex(), 0);
		}
	}

	@Override
	public void endDraw()
	{
		this.close();
	}

	@Override
	public void close()
	{
		while (this.currentSubpassIndex < this.layout.subpasses().size() - 1)
		{
			this.nextSubpass();
			Litematica.LOGGER.warn(
					"[SchematicPass]] Subpass '{}' from RenderPassLayout '{}' skipped on renderpass close, this is likely a bug!",
					this.layout.subpass(this.currentSubpassIndex).name(), this.layout.name()
			);
		}

		if (this.layout().subpasses().size() != 1)
		{
			this.popDebugGroup();
		}

		if (!this.isClosed)
		{
			this.isClosed = true;
			if (this.pushedDebugGroups > 0)
			{
				throw new IllegalStateException("Render pass had debug groups left open!");
			}

			this.onFinish.run();
		}
	}
}
