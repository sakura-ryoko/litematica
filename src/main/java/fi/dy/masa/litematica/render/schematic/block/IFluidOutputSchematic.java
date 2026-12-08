package fi.dy.masa.litematica.render.schematic.block;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;

@FunctionalInterface
public interface IFluidOutputSchematic
{
	BufferBuilderSchematic getBuilder(ChunkSectionLayer layer);
}
