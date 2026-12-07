package fi.dy.masa.litematica.render.schematic;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

@FunctionalInterface
public interface IFluidOutputSchematic
{
	SchematicBufferBuilder getBuilder(ChunkSectionLayer layer);
}
