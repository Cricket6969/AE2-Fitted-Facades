package appeng.client.render.cablebus;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/** Offline model preview only. Rasterize baked vertices and UVs with simple directional lighting. */
final class SoftwareView {
    private static final int W = 1440, H = 960;
    private final BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
    private final double[] depth = new double[W*H];
    private final Map<String, BufferedImage> textures = new HashMap<>();
    private final NativeImage blank;
    private final Vec3 eye, right, forward, up;
    private final double scale;

    SoftwareView(String view, NativeImage blank) throws IOException {
        this(view, blank, 0);
    }

    SoftwareView(String view, NativeImage blank, int cableWidth) throws IOException {
        this.blank = blank;
        boolean close = cableWidth > 0;
        double size = (cableWidth + 1) / 16.0;
        double focus = 1 + .22 * size;
        boolean top = view.equals("through"), detail = view.endsWith("detail");
        boolean bank = view.equals("widths"), wide = view.equals("wide");
        eye = close ? new Vec3(.5 - 1.32 * size, focus + 2.03 * size, .5 - 2.05 * size) :
                wide ? new Vec3(-1.22, 3.28, -2.62) : bank ? new Vec3(.47, 3.55, -2.54) : top ? new Vec3(.5, 2.52, .47) :
                detail ? new Vec3(.43, 2.03, .04) : new Vec3(-.72, 2.56, -1.05);
        var target = close ? new Vec3(.5, focus, .5) : wide ? new Vec3(.5, 1.13, .5) : bank ? new Vec3(.5, 1.32, .5) :
                top || detail ? new Vec3(.5, 1.105, .5) : new Vec3(.62, 1.28, .5);
        forward = target.subtract(eye).normalize();
        right = forward.cross(new Vec3(0, 1, 0)).normalize();
        up = right.cross(forward);
        scale = close ? H / (2 * Math.tan(Math.toRadians(15))) :
                wide ? 3080 : bank ? 1620 : top ? 1580 : detail ? 1710 : 1920;
        var full = new AABB(0,0,0,1,1,1);
        for (int x = -4; x <= 4; x++) for (int z = -3; z <= 8; z++) {
            if (Math.abs(x) > (bank ? 1 : 0) || z != 0) box("polished_deepslate", full, x, 0, z);
            box("sea_lantern", full, x, -2, z);
        }
        if (bank || wide || close) return;
        box("cut_copper", full, 1, 1, 0);
        box("iron_block", new AABB(.875,.19,.19,1,.81,.81), 0, 1, 0);
        box("gray_concrete", new AABB(.84,.24,.24,.875,.76,.76), 0, 1, 0);
        box("iron_block", new AABB(.8,.32,.32,.84,.68,.68), 0, 1, 0);
    }

    void box(String name, AABB b, int x, int y, int z) throws IOException {
        var mesh = new CubeBuilder();
        mesh.setTexture(new MeshPreview.Sprite(ResourceLocation.withDefaultNamespace("block/" + name), blank));
        mesh.addCube((float)b.minX*16,(float)b.minY*16,(float)b.minZ*16,
                (float)b.maxX*16,(float)b.maxY*16,(float)b.maxZ*16);
        draw(mesh.getOutput(), x,y,z);
    }

    private record Point(double x, double y, double inv, double u, double v) {}

    void draw(List<BakedQuad> quads, int x, int y, int z) throws IOException {
        for (var q : quads) {
            var id = q.getSprite().contents().name();
            String path = "/assets/" + id.getNamespace() + "/textures/" + id.getPath() + ".png";
            if (!textures.containsKey(path)) {
                try (var stream = SoftwareView.class.getResourceAsStream(path)) {
                    if (stream == null) throw new IOException("Missing " + path);
                    textures.put(path, ImageIO.read(stream));
                }
            }
            var tex = textures.get(path);
            var vertices = q.getVertices();
            var pts = new Point[4];
            for (int i=0; i<4; i++) {
                int offset = i*IQuadTransformer.STRIDE;
                int p = offset + IQuadTransformer.POSITION, uv = offset + IQuadTransformer.UV0;
                var delta = new Vec3(x + Float.intBitsToFloat(vertices[p]), y + Float.intBitsToFloat(vertices[p+1]),
                        z + Float.intBitsToFloat(vertices[p+2])).subtract(eye);
                double inv = 1 / delta.dot(forward);
                if (inv <= 0) break;
                pts[i] = new Point(W*.5 + scale * delta.dot(right)*inv, H*.5 - scale * delta.dot(up)*inv,
                        inv, inv*Float.intBitsToFloat(vertices[uv]), inv*Float.intBitsToFloat(vertices[uv+1]));
            }
            if (pts[3] == null) continue;
            double light = switch (q.getDirection()) {
                case UP -> 1.05; case DOWN -> .56; case NORTH, SOUTH -> .88; default -> .74;
            };
            if (y <= 0 && id.getNamespace().equals("ae2")) light *= .76;
            int tint = vertices[IQuadTransformer.COLOR];
            triangle(pts[0],pts[1],pts[2],tex,light,tint);
            triangle(pts[0],pts[2],pts[3],tex,light,tint);
        }
    }

    private void triangle(Point a, Point b, Point c, BufferedImage tex, double light, int tint) {
        double den = (b.y-c.y)*(a.x-c.x) + (c.x-b.x)*(a.y-c.y);
        if (den >= 0) return;
        int x0 = (int)Math.max(0,Math.min(a.x,Math.min(b.x,c.x))), x1 = (int)Math.min(W-1,Math.max(a.x,Math.max(b.x,c.x)));
        int y0 = (int)Math.max(0,Math.min(a.y,Math.min(b.y,c.y))), y1 = (int)Math.min(H-1,Math.max(a.y,Math.max(b.y,c.y)));
        int size = tex.getWidth();
        for (int y=y0; y<=y1; y++) for (int x=x0; x<=x1; x++) {
            double u = ((b.y-c.y)*(x+.5-c.x)+(c.x-b.x)*(y+.5-c.y))/den;
            double v = ((c.y-a.y)*(x+.5-c.x)+(a.x-c.x)*(y+.5-c.y))/den;
            double w = 1-u-v;
            if (Math.min(u,Math.min(v,w)) < -1e-8) continue;
            double inv = u*a.inv + v*b.inv + w*c.inv;
            // Smart channel lights are tinted overlays on the same plane as the jacket.
            if (inv < depth[x+y*W] - 1e-10) continue;
            int s = Math.clamp((int)(size*(u*a.u+v*b.u+w*c.u)/inv),0,size-1);
            int t = Math.clamp((int)(size*(u*a.v+v*b.v+w*c.v)/inv),0,size-1);
            int rgb = tex.getRGB(s,t);
            if ((rgb>>>24)<128) continue;
            depth[x+y*W] = inv;
            int color = 0;
            for (int channel=0; channel<24; channel+=8)
                color |= (int)Math.min(255, ((rgb>>channel)&255)*light*((tint>>(16-channel))&255)/255.) << channel;
            image.setRGB(x,y,color);
        }
    }

    void finish(String view) throws IOException {
        File dir = new File("offline");
        dir.mkdirs();
        ImageIO.write(image, "png", new File(dir,view + ".png"));
    }
}
