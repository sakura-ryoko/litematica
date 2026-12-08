package fi.dy.masa.litematica.render.schematic.block;

import net.minecraft.client.resources.model.geometry.BakedQuad;

@FunctionalInterface
public interface IBlockOutputSchematic
{
	void put(float x, float y, float z, BakedQuad quad, SchematicQuadInstance instance);
}
