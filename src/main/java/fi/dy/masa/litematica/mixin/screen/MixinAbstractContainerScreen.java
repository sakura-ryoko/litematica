package fi.dy.masa.litematica.mixin.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.litematica.materials.MaterialListHudRenderer;

@Mixin(AbstractContainerScreen.class)
public abstract class MixinAbstractContainerScreen extends Screen
{
	protected MixinAbstractContainerScreen(Component title)
	{
		super(title);
	}

	@Inject(method = "extractSlots", at = @At(value = "TAIL")
    )
    private void litematica_renderSlotHighlightsPre(GuiGraphicsExtractor graphics, CallbackInfo ci)
    {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        MaterialListHudRenderer.renderLookedAtBlockInInventory(GuiContext.fromGuiGraphics(graphics), screen, this.minecraft);
    }
}
