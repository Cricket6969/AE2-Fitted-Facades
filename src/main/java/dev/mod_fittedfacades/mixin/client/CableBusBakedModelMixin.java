package dev.mod_fittedfacades.mixin.client;

import java.util.List;

import appeng.api.parts.PartHelper;
import appeng.client.render.cablebus.CableBusBakedModel;
import appeng.client.render.cablebus.CableBusRenderState;
import com.google.common.cache.LoadingCache;
import dev.mod_fittedfacades.client.CornerBrackets;
import dev.mod_fittedfacades.client.FittedFace;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CableBusBakedModel.class, remap = false)
abstract class CableBusBakedModelMixin {
    @Shadow @Final private LoadingCache<CableBusRenderState, List<BakedQuad>> cableModelCache;
    @Unique private final CornerBrackets fittedfacades$brackets = CornerBrackets.forBlockAtlas();

    @Inject(method = "getQuads", at = @At("RETURN"))
    private void fittedfacades$trim(BlockState block, Direction side, RandomSource random, ModelData data,
                                   RenderType layer, CallbackInfoReturnable<List<BakedQuad>> result) {
        if (side != null || (layer != null && layer != RenderType.cutout())) return;
        var state = data.get(CableBusRenderState.PROPERTY);
        if (state == null || state.getFacades().isEmpty() || PartHelper.getCableRenderMode().transparentFacades) return;
        // AE2 assembles a fresh list for this pass. Its cached cable geometry stays untouched.
        FittedFace.addBrackets(state, cableModelCache, fittedfacades$brackets, result.getReturnValue());
    }

    @ModifyArg(method = "getQuads", index = 0, at = @At(value = "INVOKE",
            target = "Lappeng/client/render/cablebus/FacadeBuilder;getFacadeMesh("
                    + "Lappeng/client/render/cablebus/CableBusRenderState;Ljava/util/function/Supplier;"
                    + "Lnet/minecraft/world/level/BlockAndTintGetter;Ljava/util/EnumMap;"
                    + "Lnet/minecraft/client/renderer/RenderType;)Lappeng/thirdparty/fabric/Mesh;"))
    private CableBusRenderState fittedfacades$open(CableBusRenderState state) {
        return FittedFace.forFacadeMesh(state, cableModelCache);
    }
}
