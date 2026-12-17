package fi.dy.masa.litematica.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.thread.ReentrantBlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.render.schematic.block.BlockModelCacheSchematic;
import fi.dy.masa.litematica.render.schematic.tasks.ChunkRenderDaemonHandler;
import fi.dy.masa.litematica.schematic.placement.PlacementManagerDaemonHandler;

@Mixin(value = Minecraft.class)
public abstract class MixinMinecraft extends ReentrantBlockableEventLoop<Runnable>
{
    public MixinMinecraft(String name, boolean propagatesCrashes)
    {
        super(name, propagatesCrashes);
    }

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void litematica_onRunTickStart(CallbackInfo ci)
    {
        DataManager.getInstance().onClientTickStart();
    }

    @Inject(method = "onResourceLoadFinished", at = @At("TAIL"))
    private void litematica_onResourceLoadFinished(CallbackInfo ci)
    {
        BlockModelCacheSchematic.INSTANCE.onReloadResources();
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void litematica_onRunStop(CallbackInfo ci)
    {
        PlacementManagerDaemonHandler.INSTANCE.endAll();
//        ChunkRenderDaemonHandler.INSTANCE.endAll();
    }
}
