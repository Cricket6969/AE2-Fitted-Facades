package appeng.client.render.cablebus;

import appeng.api.util.AEColor;
import appeng.api.util.AEAxisAlignedBB;
import appeng.api.util.AECableType;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import dev.mod_fittedfacades.client.CornerBrackets;
import dev.mod_fittedfacades.client.FittedFace;
import dev.mod_fittedfacades.Finish;
import java.util.ArrayList;
import java.util.List;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/** Exercise AE2's actual cable builders, our fitting logic and AE2's slab subdivision offline. */
public final class MeshPreview {
    static class Sprite extends TextureAtlasSprite {
        Sprite(ResourceLocation id, NativeImage blank) {
            super(id, new SpriteContents(id, new FrameSize(16, 16), blank, ResourceMetadata.EMPTY), 16, 16, 0, 0);
        }
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        var split = FacadeBuilder.class.getDeclaredMethod("getBoxes", AABB.class, AEAxisAlignedBB.class, Direction.Axis.class);
        split.setAccessible(true);
        try (var blank = new NativeImage(16, 16, true)) {
            var builder = new CableBuilder(material -> new Sprite(material.texture(), blank));
            var bank = new SoftwareView("widths", blank);
            var brackets = new CornerBrackets(id -> new Sprite(id, blank));
            for (var side : Direction.values()) for (int width : new int[]{4, 6, 10, 15}) {
                var quads = new ArrayList<BakedQuad>();
                switch (width) {
                    case 4 -> builder.addStraightGlassConnection(side, AEColor.TRANSPARENT, quads);
                    case 6 -> builder.addStraightCoveredConnection(side, AEColor.CYAN, quads);
                    case 10 -> builder.addStraightDenseCoveredConnection(side, AEColor.WHITE, quads);
                    case 15 -> {
                        // Stress the half-pixel margin with a widened, synthetic dense jacket.
                        builder.addStraightDenseCoveredConnection(side, AEColor.BLUE, quads);
                        for (var q : quads) {
                            int[] v = q.getVertices();
                            for (int i = IQuadTransformer.POSITION; i < v.length; i += IQuadTransformer.STRIDE)
                                for (int a = 0; a < 3; a++) if (a != side.getAxis().ordinal())
                                    v[i+a] = Float.floatToIntBits(.5f + 1.5f * (Float.intBitsToFloat(v[i+a]) - .5f));
                        }
                    }
                }
                var state = new CableBusRenderState();
                var cache = CacheBuilder.newBuilder().build(new CacheLoader<CableBusRenderState,List<BakedQuad>>() {
                    public List<BakedQuad> load(CableBusRenderState key) { return quads; }
                });
                var normal = new FacadeRenderState(null, false);
                state.getFacades().put(side, new FittedFace(normal, Finish.IRON));
                if (FittedFace.forFacadeMesh(state, cache) != state) throw new AssertionError("Disconnected opening");
                var trim = new ArrayList<BakedQuad>();
                FittedFace.addBrackets(state, cache, brackets, trim);
                if (!trim.isEmpty()) throw new AssertionError("Disconnected brackets");
                state.getFacades().put(side.getOpposite(), normal);
                state.getConnectionTypes().put(side, AECableType.GLASS);
                state.getConnectionTypes().put(side.getOpposite(), AECableType.GLASS);
                var viewState = FittedFace.forFacadeMesh(state, cache);
                if (viewState.getBoundingBoxes().size() != 1 || !viewState.getAttachments().containsKey(side)
                        || viewState.getAttachments().containsKey(side.getOpposite()) || !state.getBoundingBoxes().isEmpty())
                    throw new AssertionError("Mixed sides affected each other");
                var hole = viewState.getBoundingBoxes().getFirst();
                FittedFace.addBrackets(state, cache, brackets, trim);
                verifyBrackets(trim, side, width);
                var slab = FacadeBuilder.THIN_FACADE_BOXES[side.ordinal()];
                var pieces = (List<AABB>) split.invoke(null, slab, AEAxisAlignedBB.fromBounds(hole), side.getAxis());
                for (var axis : Direction.Axis.values()) {
                    if (axis != side.getAxis() && (hole.min(axis) != .5 - width / 32. || hole.max(axis) != .5 + width / 32.))
                        throw new AssertionError(side + " / " + width + " opening " + hole);
                }
                double volume = pieces.stream().mapToDouble(b -> b.getXsize()*b.getYsize()*b.getZsize()).sum();
                if (Math.abs(volume / FacadeBuilder.THIN_THICKNESS * 256 - (256 - width*width)) > .0001)
                    throw new AssertionError("Unexpected facade area " + volume);
                if (side == Direction.UP && width == 15) {
                    var wide = new SoftwareView("wide", blank);
                    for (int y = -1; y <= 2; y++) wide.draw(quads, 0, y, 0);
                    for (var box : pieces) wide.box("polished_deepslate", box, 0, 0, 0);
                    wide.draw(trim, 0, 0, 0);
                    wide.finish("wide");
                } else if (side == Direction.UP) {
                    int x = width == 4 ? 1 : width == 6 ? 0 : -1;
                    for (int y = -1; y <= 2; y++) bank.draw(quads, x, y, 0);
                    for (var box : pieces) bank.box("polished_deepslate", box, x, 0, 0);
                    bank.draw(trim, x, 0, 0);
                    String type = width == 4 ? "glass" : width == 6 ? "covered" : "dense-covered";
                    closeup(blank, type, width, quads, pieces, trim);
                    if (width != 4) {
                        var smart = new ArrayList<BakedQuad>();
                        if (width == 6) builder.addStraightSmartConnection(side, AEColor.CYAN, 1, smart);
                        else builder.addStraightDenseSmartConnection(side, AEColor.WHITE, 1, smart);
                        closeup(blank, width == 6 ? "smart" : "dense-smart", width, smart, pieces, trim);
                    }
                }
                if (side == Direction.UP && width == 4) {
                    var elbow = new ArrayList<BakedQuad>();
                    builder.addCableCore(AECableType.GLASS, AEColor.TRANSPARENT, elbow);
                    for (var exit : List.of(Direction.DOWN, Direction.EAST))
                        builder.addGlassConnection(exit, AEColor.TRANSPARENT, AECableType.GLASS, true, elbow);
                    for (var view : List.of("regular", "fitted", "through", "detail", "regular-detail")) {
                        var scene = new SoftwareView(view, blank);
                        scene.draw(quads, 0, 0, 0);
                        scene.draw(quads, 0, -1, 0);
                        scene.draw(elbow, 0, 1, 0);
                        for (var box : view.startsWith("regular") ? List.of(slab) : pieces)
                            scene.box("polished_deepslate", box, 0, 0, 0);
                        if (!view.startsWith("regular")) scene.draw(trim, 0, 0, 0);
                        scene.finish(view);
                    }
                }
            }
            bank.finish("widths");
            System.out.println("Verified 24 flush openings and bolted brackets across all six sides.");
        }
    }

    private static void closeup(NativeImage blank, String type, int width, List<BakedQuad> quads,
                                List<AABB> pieces, List<BakedQuad> trim) throws java.io.IOException {
        var scene = new SoftwareView("close", blank, width);
        for (int y = -1; y <= 2; y++) scene.draw(quads, 0, y, 0);
        for (var box : pieces) scene.box("polished_deepslate", box, 0, 0, 0);
        scene.draw(trim, 0, 0, 0);
        scene.finish("close-" + type);
    }

    private static void verifyBrackets(List<BakedQuad> trim, Direction side, int width) {
        int bolts = 0;
        int normal = side.getAxis().ordinal();
        int u = (normal + 1) % 3, v = (normal + 2) % 3;
        for (var quad : trim) {
            var vertices = quad.getVertices();
            boolean bolt = quad.getDirection() == side;
            float[] lo = {16, 16, 16}, hi = {0, 0, 0};
            for (int i = 0; i < vertices.length; i += IQuadTransformer.STRIDE) {
                for (int a = 0; a < 2; a++) {
                    float uv = Float.intBitsToFloat(vertices[i + IQuadTransformer.UV0 + a]);
                    if (!(uv >= 0 && uv <= 1)) throw new AssertionError("UV outside bracket sprite " + uv);
                }
                for (int a = 0; a < 3; a++) {
                    float p = 16 * Float.intBitsToFloat(vertices[i + IQuadTransformer.POSITION + a]);
                    if (a == normal) {
                        float h = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? p - 16 : -p;
                        if (!(h >= 0 && h <= 1)) throw new AssertionError("Bracket height " + h);
                        bolt &= h == 1;
                    } else {
                        if (Math.abs(p - 8) > (width + 1) / 2f) throw new AssertionError("Bracket too wide");
                        lo[a] = Math.min(lo[a], p);
                        hi[a] = Math.max(hi[a], p);
                    }
                }
            }
            float min = 8 - width / 2f, max = 8 + width / 2f;
            if (lo[u] < max && hi[u] > min && lo[v] < max && hi[v] > min)
                throw new AssertionError("Bracket crossed cable on " + side);
            if (bolt) bolts++;
        }
        if (bolts != 4) throw new AssertionError("Expected 4 bolts on " + side + ", found " + bolts);
    }
}
