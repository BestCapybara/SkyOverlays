package dev.skyoverlays.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyoverlays.SkyConfig;
import dev.skyoverlays.SkyOverlays;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    /** Distant terrain fades to the fog color, so it has to match the sky behind it. Water, lava and blindness are left alone. */
    @WrapOperation(
        method = "computeFogColor",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/environment/FogEnvironment;getBaseColor(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/Camera;IF)Lorg/joml/Vector3fc;"))
    private Vector3fc skyoverlays$tintFog(FogEnvironment environment, ClientLevel level, Camera camera, int renderDistance,
                                          float partialTicks, Operation<Vector3fc> original) {
        Vector3fc vanilla = original.call(environment, level, camera, renderDistance, partialTicks);
        SkyConfig config = SkyOverlays.config();
        if (!config.tintFog || !(environment instanceof AtmosphericFogEnvironment) || !SkyOverlays.active(level.dimensionType().skybox())) {
            return vanilla;
        }
        float[] tint = config.tintFog(vanilla.x(), vanilla.y(), vanilla.z());
        return new Vector3f(tint[0], tint[1], tint[2]);
    }
}
