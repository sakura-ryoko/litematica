package fi.dy.masa.litematica.mixin.network;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import fi.dy.masa.litematica.data.DataManager;

@Pseudo
@Mixin(targets = "carpet.network.ClientNetworkHandler", remap = false)
public abstract class MixinCarpetClientNetworkHandler
{
    @Inject(method = "onServerData(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/client/player/LocalPlayer;)V",
            at = @At("HEAD"), require = 0)
    private static void litematica_onCarpetRules(CompoundTag data, LocalPlayer player, CallbackInfo ci)
    {
        // Carpet sends both a full rule list on join and individual rule updates.
        if (data.get("Rules") instanceof CompoundTag rules &&
            rules.get("accurateBlockPlacement") instanceof CompoundTag rule)
        {
            boolean enabled = "true".equals(rule.getString("Value").orElse("false"));
            DataManager.getInstance().setCarpetAccuratePlacement(enabled);
        }
    }
}
