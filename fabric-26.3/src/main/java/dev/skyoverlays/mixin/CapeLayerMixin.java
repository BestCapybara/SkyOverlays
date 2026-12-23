package dev.skyoverlays.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.skyoverlays.PlayerPaint;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.core.ClientAsset;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CapeLayer.class)
abstract class CapeLayerMixin {
    /** The painting is on only for the player's own cape, and only while that option is on. */
    @ModifyExpressionValue(method = "submit*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/PlayerSkin;cape()Lnet/minecraft/core/ClientAsset$Texture;"))
    private ClientAsset.@Nullable Texture skyoverlays$giveCape(ClientAsset.@Nullable Texture cape) {
        return cape == null && PlayerPaint.painting() ? PlayerPaint.PLAIN_CAPE : cape;
    }
}
