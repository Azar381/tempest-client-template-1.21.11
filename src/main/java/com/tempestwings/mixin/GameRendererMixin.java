package com.tempestwings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tempestwings.Zoom;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;

/** Zoom: divides the field of view while the zoom key is active. Does nothing otherwise. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov(Lnet/minecraft/client/render/Camera;FZ)F", at = @At("RETURN"), cancellable = true)
    private void tempest$zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        float f = Zoom.factor(tickProgress);
        if (f > 1.001f) {
            cir.setReturnValue(cir.getReturnValue() / f);
        }
    }
}
