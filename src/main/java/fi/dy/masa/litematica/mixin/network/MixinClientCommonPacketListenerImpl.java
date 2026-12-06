package fi.dy.masa.litematica.mixin.network;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import fi.dy.masa.litematica.Litematica;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.data.EntityDataManager;

import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;

/**
 * They keep moving where the effective CustomPayload handling is... keeping them both
 */
@Mixin(ClientCommonPacketListenerImpl.class)
public class MixinClientCommonPacketListenerImpl
{
    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;)V", at = @At("HEAD"))
    private void litematica_onCustomPayload(ClientboundCustomPayloadPacket packet, CallbackInfo ci)
    {
        if (packet.payload().type().id().equals(DataManager.CARPET_HELLO))
        {
            Litematica.debugLog("ClientCommonNetworkHandler#litematica_onCustomPayload(): received carpet hello packet");
            DataManager.getInstance().setIsCarpetServer(true);
        }
        else if (packet.payload().type().id().getNamespace().equals("servux"))
        {
            DataManager.getInstance().setHasServuxServer(true);
        }
    }

    @Inject(method = "handleCommands", at = @At("RETURN"))
    private void litematica_onCommandTree(CallbackInfo ci)
    {
        if (Configs.Generic.ENTITY_DATA_SYNC_BACKUP.getBooleanValue())
        {
            // when the player becomes OP, the server sends the command tree to the client
            EntityDataManager.getInstance().resetOpCheck();
        }
    }
}
