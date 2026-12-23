package dev.skyoverlays.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyoverlays.PlayerPaint;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SubmitNodeCollection.class)
abstract class SubmitNodeCollectionMixin {
    /** Every model ends up here, also those that other mods add to the armor or the cape. */
    @WrapMethod(method = "submitModel")
    private void skyoverlays$paint(Model<?> model, Object state, PoseStack pose, RenderType type, int light, int overlay, int tint,
                                   UvMapping uv, int outline, Operation<Void> original) {
        // Armor trims bring their own mapping and stay as they are, on top.
        RenderType painted = PlayerPaint.painting() && uv == null ? PlayerPaint.painted(type) : null;
        if (painted == null) {
            original.call(model, state, pose, type, light, overlay, tint, uv, outline);
        } else {
            original.call(model, state, pose, painted, light, overlay, PlayerPaint.mapping().tint(), PlayerPaint.mapping(), PlayerPaint.outline());
        }
    }
}
