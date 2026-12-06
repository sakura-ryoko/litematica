package fi.dy.masa.litematica.mixin.entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import fi.dy.masa.litematica.util.invoker.IEntityInvoker;
import net.minecraft.world.entity.Entity;

@Mixin(Entity.class)
public abstract class MixinEntity implements IEntityInvoker
{
    @Unique
    private boolean wasTouchingWater;

    public MixinEntity()
    {
        super();
    }

    @Inject(method = "isInWater", at = @At("RETURN"), cancellable = true)
    private void litematica_fixInWater(CallbackInfoReturnable<Boolean> cir)
    {
        if (this.wasTouchingWater)
        {
            cir.setReturnValue(true);
        }
    }

    @Override
    public void litematica$toggleTouchingWater(boolean toggle)
    {
        if (toggle != this.wasTouchingWater)
        {
            this.wasTouchingWater = toggle;
        }
    }
}
