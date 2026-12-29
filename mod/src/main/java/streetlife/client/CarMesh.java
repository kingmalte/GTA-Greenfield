package streetlife.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import streetlife.car.CarType;

/** Builds the body of each car type from its measures. The front is at negative z, the ground at y = 0. */
final class CarMesh {
    /** How a face is drawn. */
    enum Look { PAINT, PLAIN, GLASS, HEADLIGHT, TAILLIGHT, RED_FLASH, BLUE_FLASH, DECAL }

    /** Four corners; {@code uv} only for decals (u0, v0, u1, v1 in pixels of a 128x32 sheet). */
    record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, Look look, int color, float[] uv) {}

    static final float WHEEL = 0.36F;
    private static final Map<CarType, CarMesh> ALL = new EnumMap<>(CarType.class);

    final List<Face> faces = new ArrayList<>();
    final float axle, track;
    private Vec3 middle = Vec3.ZERO;

    static CarMesh of(CarType t) {
        return ALL.computeIfAbsent(t, CarMesh::new);
    }

    private CarMesh(CarType t) {
        float l = t.length / 2, w = t.width / 2, g = t.ground, h = t.hood, r = t.roof;
        axle = l * 0.63F;
        track = w - 0.13F;
        boolean pickup = t == CarType.PICKUP, box = t == CarType.VAN || t == CarType.SWAT;
        middle = new Vec3(0, (g + h) / 2, 0);

        // Lower body: cross sections from the front to the rear {z, bottom, top, half width}.
        float deck = pickup ? g + 0.34F : h;
        float end = pickup ? t.cabinTo + 0.02F : t.cabinTo;
        float[][] s = {
                {-l, g + 0.14F, h - 0.26F, w - 0.14F}, {-l + 0.16F, g + 0.02F, h - 0.13F, w - 0.02F}, {-l + 0.6F, g, h - 0.06F, w},
                {t.cabinFrom, g, h, w}, {end, g, h, w}, {end + 0.01F, g, deck, w},
                {l - 0.18F, g + 0.02F, pickup ? deck : h - 0.03F, w - 0.01F}, {l, g + 0.14F, pickup ? deck : h - 0.1F, w - 0.1F}};
        for (int i = 0; i + 1 < s.length; i++) loft(s[i], s[i + 1]);
        cap(s[0]);
        cap(s[s.length - 1]);
        if (pickup) {
            float b = end + 0.02F;
            box(-w + 0.01F, deck, b, -w + 0.12F, h, l - 0.04F, Look.PAINT, 0);
            box(w - 0.12F, deck, b, w - 0.01F, h, l - 0.04F, Look.PAINT, 0);
            box(-w + 0.1F, deck, l - 0.13F, w - 0.1F, h, l - 0.03F, Look.PAINT, 0);
            plate(-w + 0.12F, deck + 0.01F, b, w - 0.12F, l - 0.13F, 0xFF26282B);
        }

        // Cabin: a box that gets narrower towards the roof.
        float rakeF = box ? 0.34F : t == CarType.SPORTS ? 0.75F : t == CarType.MUSCLE ? 0.6F : 0.52F;
        float rakeR = box ? 0.05F : pickup ? 0.12F : t == CarType.SUV ? 0.2F : t == CarType.COMPACT ? 0.3F : t == CarType.SPORTS || t == CarType.MUSCLE ? 0.8F : 0.5F;
        float in = box ? 0.08F : 0.2F, base = 0.05F;
        float zf = t.cabinFrom, zr = t.cabinTo;
        middle = new Vec3(0, h, (zf + zr) / 2);
        Vec3 fl = new Vec3(-w + base, h, zf), fr = new Vec3(w - base, h, zf), rl = new Vec3(-w + base, h, zr), rr = new Vec3(w - base, h, zr);
        Vec3 tfl = new Vec3(-w + base + in, r, zf + rakeF), tfr = new Vec3(w - base - in, r, zf + rakeF), trl = new Vec3(-w + base + in, r, zr - rakeR), trr = new Vec3(w - base - in, r, zr - rakeR);
        quad(tfl, tfr, trr, trl, Look.PAINT, 0);
        window(fl, fr, tfr, tfl, 0.07F, 0.1F, new float[][] {{0, 1}});
        float len = zr - zf;
        float[][] side = box ? new float[][] {{0, 0.3F}} : pickup || t == CarType.SPORTS || t == CarType.MUSCLE ? new float[][] {{0, 0.62F}, {0.68F, 1}}
                : t == CarType.LIMO ? new float[][] {{0, 0.28F}, {0.32F, 0.5F}, {0.54F, 0.72F}, {0.76F, 1}} : len > 2.7F ? new float[][] {{0, 0.36F}, {0.41F, 0.7F}, {0.75F, 1}} : new float[][] {{0, 0.48F}, {0.54F, 1}};
        window(fl, rl, trl, tfl, 0.05F, 0.1F, side);
        window(fr, rr, trr, tfr, 0.05F, 0.1F, side);
        if (t == CarType.SWAT) quad(rl, rr, trr, trl, Look.PAINT, 0);
        else window(rl, rr, trr, trl, 0.1F, 0.14F, box ? new float[][] {{0, 0.47F}, {0.53F, 1}} : new float[][] {{0, 1}});

        middle = new Vec3(0, h * 0.7, 0);
        details(t, l, w, g, h, r, pickup, box);
    }

    private void details(CarType t, float l, float w, float g, float h, float r, boolean pickup, boolean box) {
        int dark = 0xFF1E2023, chrome = 0xFFB9BEC4;
        // Bumpers, grille, plates, lights.
        box(-w + 0.06F, g + 0.06F, -l - 0.06F, w - 0.06F, g + 0.22F, -l + 0.12F, Look.PLAIN, pickup || box ? chrome : dark);
        box(-w + 0.06F, g + 0.06F, l - 0.12F, w - 0.06F, g + 0.22F, l + 0.06F, Look.PLAIN, pickup || box ? chrome : dark);
        float lampY = h - 0.42F;
        front(-w * 0.45F, lampY - 0.02F, w * 0.45F, h - 0.28F, -l - 0.005F, Look.PLAIN, dark);
        front(-w + 0.17F, lampY, -w * 0.48F, h - 0.28F, -l - 0.008F, Look.HEADLIGHT, 0xFFFFF6D8);
        front(w * 0.48F, lampY, w - 0.17F, h - 0.28F, -l - 0.008F, Look.HEADLIGHT, 0xFFFFF6D8);
        float tail = pickup ? l - 0.025F : l + 0.008F, tailTop = pickup ? h - 0.08F : h - 0.14F;
        front(-w + 0.13F, tailTop - 0.17F, -w * 0.55F, tailTop, tail, Look.TAILLIGHT, 0xFFB3201C);
        front(w * 0.55F, tailTop - 0.17F, w - 0.13F, tailTop, tail, Look.TAILLIGHT, 0xFFB3201C);
        front(-0.24F, g + 0.09F, 0.24F, g + 0.2F, -l - 0.065F, Look.PLAIN, 0xFFE9E9E4);
        front(-0.24F, g + 0.09F, 0.24F, g + 0.2F, l + 0.065F, Look.PLAIN, 0xFFE9E9E4);
        for (int side = -1; side <= 1; side += 2) {
            float x = side * (w + 0.006F);
            // Wheel arches.
            for (int e = -1; e <= 1; e += 2) arch(x, e * axle, g, h);
            // Sills, door gaps and handles.
            sideFace(x, g + 0.01F, -axle + 0.5F, g + 0.1F, axle - 0.5F, dark);
            float from = t.cabinFrom + 0.3F, to = Math.min(t.cabinTo - 0.1F, axle - 0.45F);
            int doors = t.seats > 2 ? 2 : 1;
            float step = Math.min(1.25F, (to - from) / doors);
            for (int i = 0; i <= doors; i++) sideFace(x, g + 0.1F, from + i * step - 0.01F, h - 0.03F, from + i * step + 0.01F, 0xFF33363A);
            for (int i = 0; i < doors; i++) sideFace(side * (w + 0.012F), h - 0.17F, from + (i + 1) * step - 0.24F, h - 0.13F, from + (i + 1) * step - 0.08F, chrome);
            // Mirrors.
            float mx = side * (w + 0.1F);
            box(Math.min(side * (w - 0.05F), mx + side * 0.06F), h + 0.03F, t.cabinFrom + 0.32F, Math.max(side * (w - 0.05F), mx + side * 0.06F), h + 0.17F, t.cabinFrom + 0.42F, Look.PAINT, 0);
        }
        if (t.police()) {
            float z = t == CarType.SWAT ? t.cabinFrom + 0.75F : (t.cabinFrom + t.cabinTo) / 2;
            box(-0.62F, r, z - 0.12F, 0.62F, r + 0.05F, z + 0.12F, Look.PLAIN, dark);
            box(-0.6F, r + 0.05F, z - 0.1F, -0.08F, r + 0.17F, z + 0.1F, Look.RED_FLASH, 0xFFE0261F);
            box(0.08F, r + 0.05F, z - 0.1F, 0.6F, r + 0.17F, z + 0.1F, Look.BLUE_FLASH, 0xFF2457E6);
            for (int side = -1; side <= 1; side += 2) {
                float x = side * (w + 0.009F);
                if (t == CarType.POLICE) {
                    sideFace(x, g + 0.12F, -axle + 0.48F, h - 0.22F, axle - 0.48F, 0xFF1F3568);
                    decal(side, w + 0.015F, 0.1F, g + 0.16F, 1.24F, 0.3F, 0, 0, 44, 11);
                } else decal(side, w + 0.0F, 0.9F, h + 0.35F, 1.5F, 0.42F, 0, 11, 44, 22);
            }
        }
        if (t == CarType.TAXI) {
            box(-0.3F, r, 0.02F, 0.3F, r + 0.2F, 0.22F, Look.HEADLIGHT, 0xFFFFF0B0);
            for (int side = -1; side <= 1; side += 2) decal(side, w + 0.012F, 0, g + 0.2F, 2.0F, 0.16F, 44, 0, 128, 7);
            Vec3 a = new Vec3(0.27, r + 0.18, 0.015), b = new Vec3(-0.27, r + 0.18, 0.015), c = new Vec3(-0.27, r + 0.02, 0.015), d = new Vec3(0.27, r + 0.02, 0.015);
            faces.add(new Face(a, b, c, d, new Vec3(0, 0, -1), Look.DECAL, -1, new float[] {44, 11, 72, 22}));
        }
        if (t == CarType.MUSCLE) for (int i = -1; i <= 1; i += 2) stripe(i * 0.22F, 0.13F, l, h, t);
        if (t == CarType.SPORTS) {
            box(-w + 0.15F, h + 0.16F, l - 0.3F, w - 0.15F, h + 0.2F, l - 0.04F, Look.PAINT, 0);
            box(-w + 0.3F, h - 0.05F, l - 0.2F, -w + 0.36F, h + 0.17F, l - 0.12F, Look.PLAIN, dark);
            box(w - 0.36F, h - 0.05F, l - 0.2F, w - 0.3F, h + 0.17F, l - 0.12F, Look.PLAIN, dark);
        }
    }

    /** A racing stripe over the bonnet and the roof. */
    private void stripe(float x, float width, float l, float h, CarType t) {
        float a = x - width / 2, b = x + width / 2, e = 0.006F;
        quad(new Vec3(a, h - 0.06 + e, -l + 0.6), new Vec3(b, h - 0.06 + e, -l + 0.6), new Vec3(b, h + e, t.cabinFrom), new Vec3(a, h + e, t.cabinFrom), Look.PLAIN, 0xFFE8E8E6);
        quad(new Vec3(a, t.roof + e, t.cabinFrom + 0.6), new Vec3(b, t.roof + e, t.cabinFrom + 0.6), new Vec3(b, t.roof + e, t.cabinTo - 0.8), new Vec3(a, t.roof + e, t.cabinTo - 0.8), Look.PLAIN, 0xFFE8E8E6);
    }

    private void loft(float[] a, float[] b) {
        Vec3 alb = new Vec3(-a[3], a[1], a[0]), arb = new Vec3(a[3], a[1], a[0]), alt = new Vec3(-a[3], a[2], a[0]), art = new Vec3(a[3], a[2], a[0]);
        Vec3 blb = new Vec3(-b[3], b[1], b[0]), brb = new Vec3(b[3], b[1], b[0]), blt = new Vec3(-b[3], b[2], b[0]), brt = new Vec3(b[3], b[2], b[0]);
        quad(alt, art, brt, blt, Look.PAINT, 0);
        quad(alb, alt, blt, blb, Look.PAINT, 0);
        quad(arb, art, brt, brb, Look.PAINT, 0);
        quad(alb, arb, brb, blb, Look.PLAIN, 0xFF1A1B1D);
    }

    private void cap(float[] a) {
        quad(new Vec3(-a[3], a[1], a[0]), new Vec3(a[3], a[1], a[0]), new Vec3(a[3], a[2], a[0]), new Vec3(-a[3], a[2], a[0]), Look.PAINT, 0);
    }

    /** One side of the cabin: painted frame, glass in the given parts of its width. */
    private void window(Vec3 a, Vec3 b, Vec3 topB, Vec3 topA, float frame, float top, float[][] panes) {
        float y0 = 0.04F, y1 = 1 - top;
        patch(a, b, topB, topA, 0, 1, 0, y0, Look.PAINT);
        patch(a, b, topB, topA, 0, 1, y1, 1, Look.PAINT);
        float at = 0;
        for (float[] p : panes) {
            float u0 = p[0] == 0 ? frame : p[0], u1 = p[1] == 1 ? 1 - frame : p[1];
            if (u0 > at) patch(a, b, topB, topA, at, u0, y0, y1, Look.PAINT);
            patch(a, b, topB, topA, u0, u1, y0, y1, Look.GLASS);
            at = u1;
        }
        if (at < 1) patch(a, b, topB, topA, at, 1, y0, y1, Look.PAINT);
    }

    private void patch(Vec3 a, Vec3 b, Vec3 topB, Vec3 topA, float u0, float u1, float v0, float v1, Look look) {
        quad(at(a, b, topB, topA, u0, v0), at(a, b, topB, topA, u1, v0), at(a, b, topB, topA, u1, v1), at(a, b, topB, topA, u0, v1), look, 0xFF10161C);
    }

    private static Vec3 at(Vec3 a, Vec3 b, Vec3 topB, Vec3 topA, float u, float v) {
        return a.lerp(b, u).lerp(topA.lerp(topB, u), v);
    }

    private void arch(float x, float z, float g, float h) {
        float r = WHEEL + 0.09F;
        int n = 6;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * i / n, b = Math.PI * (i + 1) / n;
            float ya = (float) Math.min(h - 0.08, WHEEL + Math.sin(a) * r), yb = (float) Math.min(h - 0.08, WHEEL + Math.sin(b) * r);
            Vec3 p = new Vec3(x, ya, z + Math.cos(a) * r), q = new Vec3(x, yb, z + Math.cos(b) * r);
            quad(p, q, new Vec3(x, g - 0.01, q.z), new Vec3(x, g - 0.01, p.z), Look.PLAIN, 0xFF121314);
        }
    }

    private void sideFace(float x, float y0, float z0, float y1, float z1, int color) {
        quad(new Vec3(x, y0, z0), new Vec3(x, y1, z0), new Vec3(x, y1, z1), new Vec3(x, y0, z1), Look.PLAIN, color);
    }

    private void front(float x0, float y0, float x1, float y1, float z, Look look, int color) {
        quad(new Vec3(x0, y0, z), new Vec3(x1, y0, z), new Vec3(x1, y1, z), new Vec3(x0, y1, z), look, color);
    }

    private void plate(float x0, float y, float z0, float x1, float z1, int color) {
        faces.add(new Face(new Vec3(x0, y, z0), new Vec3(x1, y, z0), new Vec3(x1, y, z1), new Vec3(x0, y, z1), new Vec3(0, 1, 0), Look.PLAIN, color, null));
    }

    /** Lettering on a side, centred at z; reads correctly on both sides. */
    private void decal(int side, float x, float z, float y, float width, float height, int u0, int v0, int u1, int v1) {
        double z0 = z + side * width / 2, z1 = z - side * width / 2, px = side * x;
        faces.add(new Face(new Vec3(px, y + height, z0), new Vec3(px, y + height, z1), new Vec3(px, y, z1), new Vec3(px, y, z0), new Vec3(side, 0, 0), Look.DECAL, -1, new float[] {u0, v0, u1, v1}));
    }

    private void box(float x0, float y0, float z0, float x1, float y1, float z1, Look look, int color) {
        Vec3 old = middle;
        middle = new Vec3((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2);
        Vec3[] p = new Vec3[8];
        for (int i = 0; i < 8; i++) p[i] = new Vec3((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1);
        int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}, {2, 3, 7, 6}, {0, 1, 5, 4}};
        for (int[] q : f) quad(p[q[0]], p[q[1]], p[q[2]], p[q[3]], look, color);
        middle = old;
    }

    /** Adds a face whose normal points away from the middle of the part it belongs to. */
    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Look look, int color) {
        Vec3 n = c.subtract(a).cross(d.subtract(b));
        if (n.lengthSqr() < 1e-9) return;
        n = n.normalize();
        if (n.dot(a.add(c).scale(0.5).subtract(middle)) < 0) n = n.reverse();
        faces.add(new Face(a, b, c, d, n, look, color, null));
    }
}
