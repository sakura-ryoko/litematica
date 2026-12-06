package fi.dy.masa.litematica.mixin.render;

import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SectionBufferBuilder.class)
public interface IMixinSectionBufferBuilder
{
	@Accessor("building")
	boolean litematica_isBuilding();
}
