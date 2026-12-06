package fi.dy.masa.litematica.mixin.hud;

import java.util.Collection;
import java.util.List;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.litematica.render.LitematicaDebugHud;
import fi.dy.masa.litematica.util.DebugHudMode;

// Original method (Works)
@Mixin(DebugScreenOverlay.class)
public abstract class MixinDebugScreenOverlay
{
	@Shadow @Final private Minecraft minecraft;
	@Shadow @Final private DebugColumn leftColumn;
	@Shadow @Final private Font font;

	@WrapOperation(method = "extractRenderState",
	               at = @At(value = "INVOKE",
					   target = "Ljava/util/Collection;isEmpty()Z",
					   ordinal = 0
	               )
	)
	private boolean litematica_fixF3WhenAllDisabled(Collection<Identifier> instance, Operation<Boolean> original)
	{
		if (LitematicaDebugHud.INSTANCE.getMode() == DebugHudMode.DEFAULT)
		{
			return false;
		}

		return original.call(instance);
	}

	@Inject(method = "extractRenderState",
//	        at = @At(value = "INVOKE",
//	                 target = "Lnet/minecraft/client/gui/components/debug/DebugScreenDisplayer;addToGroup(Lnet/minecraft/client/gui/components/debug/DebugGroup;Ljava/util/Collection;)V",
//	                 ordinal = 0,
//	                 shift = At.Shift.AFTER
//	        )
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;nextStratum()V",
                     ordinal = 1,
                     shift = At.Shift.BEFORE
            )
	)
	private void litematica_addDebugLines_Left(GuiGraphicsExtractor graphics, CallbackInfo ci,
//	                                           @Local(name = "displayer") DebugScreenDisplayer displayer,
//	                                           @Local(name = "leftPriority") DebugGroupContents leftPriority,
                                               @Local(name = "scaledScreenWidth") int scaledScreenWidth)
	{
		// Always display only when F3 is open, whenever Default mode is ON.
		if (this.minecraft.debugEntries.isOverlayVisible())
		{
			if (LitematicaDebugHud.INSTANCE.getMode() == DebugHudMode.DEFAULT)
			{
				List<String> list = LitematicaDebugHud.INSTANCE.getDebugLines();

				if (!list.isEmpty())
				{
//					displayer.addToGroup(LitematicaDebugHud.LITEMATICA_GROUP, list);
					DebugGroupContents content = new DebugGroupContents(LitematicaDebugHud.LITEMATICA_GROUP);

					content.lines().addAll(list);
					this.leftColumn.add(content, graphics, this.font, scaledScreenWidth);

//					int size = leftPriority.lines().size();
//
//					if (size > 3)
//					{
//						size -= 3;
//					}
//					else
//					{
//						size = 0;
//						// Insert mode, but do not go beyond '0'
//					}
//
//					for (String entry : list)
//					{
//						leftPriority.lines().add(size++, entry);
//					}
				}
			}
		}
	}
}
