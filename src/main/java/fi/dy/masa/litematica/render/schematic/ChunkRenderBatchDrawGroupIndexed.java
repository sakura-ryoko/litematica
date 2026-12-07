package fi.dy.masa.litematica.render.schematic;

import java.util.List;
import javax.annotation.Nullable;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import net.minecraft.client.renderer.DynamicGpuData;

public record ChunkRenderBatchDrawGroupIndexed(GpuBufferSlice vbo, @Nullable GpuBufferSlice ibo, @Nullable IndexType type, List<DynamicGpuData.IndexedDraw> draws)
{
}
