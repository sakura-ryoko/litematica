package fi.dy.masa.litematica.render.uniform;

import java.nio.ByteBuffer;
import javax.annotation.Nonnull;
import jdk.jfr.Experimental;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.MappableRingBuffer;

import fi.dy.masa.litematica.Reference;

@Experimental
public class ColorModulationUniform implements AutoCloseable
{
	private static final int UBO_SIZE = new Std140SizeCalculator().putIVec4().get();
	private final MappableRingBuffer ubo;

	public ColorModulationUniform()
	{
		this.ubo = new MappableRingBuffer(() -> Reference.MOD_NAME + " ColorModulation UBO", 130, UBO_SIZE);

		try (MemoryStack stack = MemoryStack.stackPush())
		{
			ByteBuffer buffer = stack.malloc(UBO_SIZE);
			this.fillBuffer(buffer, 0, new Vector4f());
		}
	}

	/**
	 * Update the UBO Buffer
	 *
	 * @param color ()
	 */
	public void updateBuffer(Vector4f color)
			throws IllegalArgumentException
	{
		try (GpuBufferSlice.MappedView mappedView = this.ubo.currentBuffer().map(false, true))
		{
			this.fillBuffer(mappedView.data(), 0, color);
		}
	}

	public void fillBuffer(final ByteBuffer buffer, final int offset, Vector4f color)
	{
		buffer.position(offset);
		Std140Builder.intoBuffer(buffer).putVec4(color);
	}

	/**
	 * Draw the UBO buffer to a render pass
	 *
	 * @param pass ()
	 */
	public void drawPass(@Nonnull RenderPass pass)
	{
		pass.setUniform("ColorModulation", this.getCurrentBufferSlice());
	}

	/**
	 * Get the 'currentBuffer' from the Ring Buffer.
	 *
	 * @return ()
	 */
	public GpuBufferSlice getCurrentBufferSlice()
	{
		return this.ubo.currentBuffer().slice(0L, UBO_SIZE);
	}

	/**
	 * Call at the end if the Frame Pass {@link RenderSystem} flipFrame()
	 */
	public void endFrame()
	{
		this.ubo.rotate();
	}

	@Override
	public void close() throws Exception
	{
		this.ubo.close();
	}
}
