package dev.mod_fittedfacades.client;

import java.util.List;
import dev.mod_fittedfacades.Finish;

import appeng.api.parts.IPartModel;
import appeng.client.render.cablebus.CableBusRenderState;
import appeng.client.render.cablebus.FacadeBuilder;
import appeng.client.render.cablebus.FacadeRenderState;
import com.google.common.cache.LoadingCache;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/** A fitted face keeps the original block, tint and transparency in AE2's renderer. */
public final class FittedFace extends FacadeRenderState {
    private static final IPartModel OCCUPIED = new IPartModel() {};

    private final Finish finish;

    public FittedFace(FacadeRenderState original, Finish finish) {
        super(original.getSourceBlock(), original.isTransparent());
        this.finish = finish;
    }

    public static CableBusRenderState forFacadeMesh(CableBusRenderState state,
            LoadingCache<CableBusRenderState, List<BakedQuad>> cache) {
        CableBusRenderState view = null;
        for (var side : state.getFacades().keySet()) {
            var opening = opening(state, cache, side);
            if (opening == null) continue;

            if (view == null) {
                // Only FacadeBuilder sees this copy. Never mutate the cable cache key, attachments
                // used to bake the actual parts, or the collision and selection boxes in the world.
                view = new CableBusRenderState();
                view.setPos(state.getPos());
                view.getFacades().putAll(state.getFacades());
                view.getAttachments().putAll(state.getAttachments());
                view.getBoundingBoxes().addAll(state.getBoundingBoxes());
            }
            // AE2 adds anchor stilts on unoccupied faces. Those would plug a hollow glass cable.
            view.getAttachments().putIfAbsent(side, OCCUPIED);
            view.getBoundingBoxes().add(opening);
        }
        return view == null ? state : view;
    }

    public static void addBrackets(CableBusRenderState state, LoadingCache<CableBusRenderState, List<BakedQuad>> cache,
                                   CornerBrackets brackets, List<BakedQuad> output) {
        for (var side : state.getFacades().keySet()) {
            var opening = opening(state, cache, side);
            if (opening != null) {
                var face = (FittedFace) state.getFacades().get(side);
                output.addAll(brackets.mesh(side, opening, face.finish));
            }
        }
    }

    private static AABB opening(CableBusRenderState state, LoadingCache<CableBusRenderState, List<BakedQuad>> cache,
                                Direction side) {
        if (!(state.getFacades().get(side) instanceof FittedFace) || !state.getConnectionTypes().containsKey(side))
            return null;
        return crossSection(cache.getUnchecked(state), side);
    }

    // Sample the jacket where it actually meets the block edge. This follows narrower arms at
    // junctions, tiered cables and reducers without hardcoding widths or adding any clearance.
    private static AABB crossSection(List<BakedQuad> cable, Direction side) {
        var axis = side.getAxis();
        int normal = axis.ordinal();
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double[] min = {1, 1, 1};
        double[] max = {0, 0, 0};
        for (var quad : cable) {
            int[] vertices = quad.getVertices();
            for (int i = IQuadTransformer.POSITION; i < vertices.length; i += IQuadTransformer.STRIDE) {
                // Straight dense cable ends extend 0.01 model pixels beyond the block boundary.
                float end = Float.intBitsToFloat(vertices[i + normal]);
                if (positive ? end < 1 : end > 0) continue;
                for (int d = 0; d < 3; d++) {
                    float p = Float.intBitsToFloat(vertices[i + d]);
                    min[d] = Math.min(min[d], p);
                    max[d] = Math.max(max[d], p);
                }
            }
        }
        var slab = FacadeBuilder.THIN_FACADE_BOXES[side.ordinal()];
        min[normal] = slab.min(axis);
        max[normal] = slab.max(axis);
        for (int d = 0; d < 3; d++) {
            if (min[d] >= max[d]) return null;
        }
        return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]);
    }
}
