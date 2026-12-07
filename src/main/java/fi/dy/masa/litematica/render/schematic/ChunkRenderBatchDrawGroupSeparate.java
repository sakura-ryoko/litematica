package fi.dy.masa.litematica.render.schematic;

import java.util.List;
import javax.annotation.Nullable;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;

public record ChunkRenderBatchDrawGroupSeparate(GpuBufferSlice vbo, @Nullable GpuBufferSlice ibo, @Nullable IndexType type, List<RenderPass.Draw<GpuBufferSlice[]>> draws)
{
}
