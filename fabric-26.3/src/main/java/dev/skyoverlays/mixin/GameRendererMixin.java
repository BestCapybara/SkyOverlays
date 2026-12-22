package dev.skyoverlays.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.skyoverlays.SkyOverlays;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @ModifyExpressionValue(
        method = "extractOptions",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getCloudStatus()Lnet/minecraft/client/CloudStatus;"))
    private CloudStatus skyoverlays$hideClouds(CloudStatus status) {
        return !SkyOverlays.config().clouds && SkyOverlays.activeInLevel() ? CloudStatus.OFF : status;
    }
}
