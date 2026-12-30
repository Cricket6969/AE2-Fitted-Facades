package dev.mod_fittedfacades.mixin.client;

import appeng.api.parts.IFacadeContainer;
import appeng.client.render.cablebus.FacadeRenderState;
import appeng.parts.CableBusContainer;
import dev.mod_fittedfacades.Fitted;
import dev.mod_fittedfacades.client.FittedFace;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CableBusContainer.class, remap = false)
abstract class CableBusContainerMixin {
    @Shadow public abstract IFacadeContainer getFacadeContainer();

    // Capture the per-face flag with AE2's model data. Chunk workers never need a live block entity.
    @Inject(method = "getFacadeRenderState", at = @At("RETURN"), cancellable = true)
    private void fittedfacades$mark(Direction side, CallbackInfoReturnable<FacadeRenderState> cir) {
        var face = cir.getReturnValue();
        if (face != null && getFacadeContainer().getFacade(side) instanceof Fitted fitted) {
            cir.setReturnValue(new FittedFace(face, fitted.finish));
        }
    }
}
