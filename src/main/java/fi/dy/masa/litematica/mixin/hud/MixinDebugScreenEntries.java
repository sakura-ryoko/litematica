package fi.dy.masa.litematica.mixin.hud;

import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.litematica.render.LitematicaDebugHud;

@Mixin(DebugScreenEntries.class)
public class MixinDebugScreenEntries
{
	@Inject(method = "bootstrap", at = @At("RETURN"))
	private static void litematica_bootstrapDebugHud(WritableRegistry<DebugScreenEntry> registry, CallbackInfo ci)
	{
		Registry.register(registry, LitematicaDebugHud.LITEMATICA_KEY, LitematicaDebugHud.INSTANCE);
	}
}
