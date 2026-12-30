package dev.mod_fittedfacades.client;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Function;

import appeng.client.render.cablebus.CubeBuilder;
import dev.mod_fittedfacades.Finish;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** One cache per baked model, so a resource reload also replaces the atlas references. */
public final class CornerBrackets {
    private record Profile(Direction face, AABB opening, Finish finish) {}
    private final Cache<Profile, List<BakedQuad>> cache = CacheBuilder.newBuilder().maximumSize(256).build();
    private final Function<ResourceLocation, TextureAtlasSprite> sprites;

    public CornerBrackets(Function<ResourceLocation, TextureAtlasSprite> sprites) {
        this.sprites = sprites;
    }

    public static CornerBrackets forBlockAtlas() {
        return new CornerBrackets(id -> Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id));
    }

    public List<BakedQuad> mesh(Direction face, AABB opening, Finish finish) {
        return cache.asMap().computeIfAbsent(new Profile(face, opening, finish), this::bake);
    }

    private TextureAtlasSprite sprite(String name) {
        return sprites.apply(ResourceLocation.fromNamespaceAndPath("fittedfacades", "block/bracket_" + name));
    }

    private List<BakedQuad> bake(Profile profile) {
        var face = profile.face();
        var hole = profile.opening();
        var result = new ArrayList<BakedQuad>();
        var mesh = new CubeBuilder(result);
        // Projecting UVs from positions outside the block would sample neighboring sprites.
        for (var dir : Direction.values()) mesh.setCustomUv(dir, .25f, .25f, .75f, .75f);
        String prefix = profile.finish() == Finish.IRON ? "" : profile.finish().getSerializedName() + "_";
        var base = sprite(prefix + "base");
        var steel = sprite(prefix + "steel");
        var metal = sprite(prefix + "iron");
        var edge = sprite(prefix + "edge");
        // All dimensions below are in sixteenths of a block. Each rail owns its starting
        // corner. The next one owns the other end, even on an asymmetric cable jacket.
        var u = face.getAxis() == Axis.X ? Axis.Y : Axis.X;
        var v = face.getAxis() == Axis.Z ? Axis.Y : Axis.Z;
        for (int i = 0; i < 4; i++) {
            var along = direction(i % 2 == 0 ? u : v, i < 2);
            var outward = direction(i % 2 == 0 ? v : u, i == 1 || i == 2);
            float left = min(hole, along), right = max(hole, along), wall = max(hole, outward);
            float start = Math.max(0, left - .5f), outside = Math.min(16, wall + .5f);
            if (outside <= wall) continue;
            float leg = Math.min(1.75f, (right - left) * .23f);
            var rail = new Rail(mesh, face, along, outward, wall, outside);
            rail.strip(base, start, right, 0, .29f, false, true, false);
            rail.strip(steel, start, right, .29f, .39f, true, true, false);
            rail.strip(metal, start, left + leg, .39f, .86f, false, true, true);
            rail.strip(metal, right - leg, right, .39f, .86f, false, true, false);
            rail.strip(edge, start, left + leg, .86f, .958f, true, true, true);
            rail.strip(edge, right - leg, right, .86f, .958f, true, true, false);
            if (left - start >= .38f && outside - wall >= .38f) {
                new Rail(mesh, face, along, outward, wall + .12f, wall + .38f)
                        .strip(base, left - .38f, left - .12f, .958f, 1, true, true, true);
            }
        }
        return List.copyOf(result);
    }

    private static Direction direction(Axis axis, boolean positive) {
        return Direction.fromAxisAndDirection(axis, positive ? AxisDirection.POSITIVE : AxisDirection.NEGATIVE);
    }

    private static float min(AABB box, Direction dir) {
        return 16 - max(box, dir.getOpposite());
    }

    private static float max(AABB box, Direction dir) {
        return (float) (16 * (dir.getAxisDirection() == AxisDirection.POSITIVE
                ? box.max(dir.getAxis()) : 1 - box.min(dir.getAxis())));
    }

    private record Rail(CubeBuilder mesh, Direction face, Direction along, Direction outward,
                        float inner, float outer) {
        void strip(TextureAtlasSprite sprite, float start, float end, float bottom, float top,
                   boolean cap, boolean startCap, boolean endCap) {
            var faces = EnumSet.of(outward, outward.getOpposite());
            if (cap) faces.add(face);
            if (startCap) faces.add(along.getOpposite());
            if (endCap) faces.add(along);
            float[] low = new float[3], high = new float[3];
            bounds(low, high, face, 16 + bottom, 16 + top);
            bounds(low, high, along, start, end);
            bounds(low, high, outward, inner, outer);
            mesh.setTexture(sprite);
            mesh.setDrawFaces(faces);
            mesh.addCube(low[0], low[1], low[2], high[0], high[1], high[2]);
        }

        private static void bounds(float[] low, float[] high, Direction dir, float from, float to) {
            int axis = dir.getAxis().ordinal();
            boolean positive = dir.getAxisDirection() == AxisDirection.POSITIVE;
            low[axis] = positive ? from : 16 - to;
            high[axis] = positive ? to : 16 - from;
        }
    }
}
