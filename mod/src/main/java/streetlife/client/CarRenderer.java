package streetlife.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import streetlife.Streetlife;
import streetlife.car.CarEntity;

final class CarRenderer extends EntityRenderer<CarEntity> {
    private static final ResourceLocation BODY = Streetlife.id("textures/entity/car/body.png");
    private static final ResourceLocation DECALS = Streetlife.id("textures/entity/car/decals.png");
    private static final int SPOKES = 12;

    CarRenderer(EntityRendererProvider.Context c) {
        super(c);
        shadowRadius = 1.2F;
        shadowStrength = 0.8F;
    }

    @Override
    public ResourceLocation getTextureLocation(CarEntity e) {
        return BODY;
    }

    @Override
    public void render(CarEntity car, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        CarMesh mesh = CarMesh.of(car.type());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, car.yRotO, car.getYRot())));
        float t = car.tickCount + pt;
        if (car.isVehicle()) pose.translate(0, Mth.sin(t * 1.9F) * 0.006F, 0);
        PoseStack.Pose p = pose.last();
        boolean night = car.isVehicle() && car.level().getSkyDarken() > 3;
        boolean siren = car.siren();
        int flash = (int) (t / 3) % 4;
        int paint = 0xFF000000 | car.color();
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(BODY));
        for (CarMesh.Face f : mesh.faces) {
            switch (f.look()) {
                case PAINT -> put(solid, p, f, paint, light);
                case PLAIN -> put(solid, p, f, f.color(), light);
                case HEADLIGHT, TAILLIGHT -> put(solid, p, f, f.color(), night ? LightTexture.FULL_BRIGHT : light);
                case RED_FLASH -> put(solid, p, f, siren && flash < 2 ? 0xFFFF5A50 : f.color(), siren && flash < 2 ? LightTexture.FULL_BRIGHT : light);
                case BLUE_FLASH -> put(solid, p, f, siren && flash >= 2 ? 0xFF6E95FF : f.color(), siren && flash >= 2 ? LightTexture.FULL_BRIGHT : light);
                default -> {}
            }
        }
        wheels(car, mesh, pose, solid, pt, light);
        VertexConsumer decals = null;
        for (CarMesh.Face f : mesh.faces) if (f.look() == CarMesh.Look.DECAL) {
            if (decals == null) decals = buffers.getBuffer(RenderType.entityCutoutNoCull(DECALS));
            put(decals, p, f, -1, light);
        }
        VertexConsumer glass = buffers.getBuffer(RenderType.entityTranslucent(BODY));
        for (CarMesh.Face f : mesh.faces) if (f.look() == CarMesh.Look.GLASS) put(glass, p, f, 0x9A1A242E, light);
        pose.popPose();
        super.render(car, yaw, pt, pose, buffers, light);
    }

    private static void wheels(CarEntity car, CarMesh mesh, PoseStack pose, VertexConsumer out, float pt, int light) {
        float roll = Mth.lerp(pt, car.wheelRotO, car.wheelRot), turn = Mth.lerp(pt, car.steerShownO, car.steerShown) * -28;
        for (int front = 0; front < 2; front++) for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * mesh.track, CarMesh.WHEEL, front == 1 ? -mesh.axle : mesh.axle);
            if (front == 1) pose.mulPose(Axis.YP.rotationDegrees(turn));
            pose.mulPose(Axis.XP.rotation(-roll));
            wheel(pose.last(), out, side, light);
            pose.popPose();
        }
    }

    private static void wheel(PoseStack.Pose p, VertexConsumer out, int side, int light) {
        float r = CarMesh.WHEEL, rim = r * 0.6F, x0 = -0.13F, x1 = 0.13F, face = side * 0.135F;
        for (int i = 0; i < SPOKES; i++) {
            double a = Math.PI * 2 * i / SPOKES, b = Math.PI * 2 * (i + 1) / SPOKES;
            Vec3 na = new Vec3(0, Math.cos(a), Math.sin(a)), nb = new Vec3(0, Math.cos(b), Math.sin(b));
            Vec3 n = na.add(nb).normalize();
            put(out, p, new CarMesh.Face(na.scale(r).add(x0, 0, 0), na.scale(r).add(x1, 0, 0), nb.scale(r).add(x1, 0, 0), nb.scale(r).add(x0, 0, 0), n, CarMesh.Look.PLAIN, 0, null), 0xFF1B1C1E, light);
            Vec3 o = new Vec3(side, 0, 0);
            for (int s = -1; s <= 1; s += 2) {
                float f = s == side ? face : -face;
                put(out, p, new CarMesh.Face(na.scale(r).add(f, 0, 0), nb.scale(r).add(f, 0, 0), nb.scale(rim).add(f, 0, 0), na.scale(rim).add(f, 0, 0), o.scale(s * side), CarMesh.Look.PLAIN, 0, null), 0xFF1B1C1E, light);
            }
            Vec3 hub = new Vec3(face, 0, 0);
            put(out, p, new CarMesh.Face(na.scale(rim).add(face, 0, 0), nb.scale(rim).add(face, 0, 0), hub, hub, o, CarMesh.Look.PLAIN, 0, null), i % 2 == 0 ? 0xFFB9BEC4 : 0xFF5A5F66, light);
        }
    }

    private static void put(VertexConsumer out, PoseStack.Pose p, CarMesh.Face f, int color, int light) {
        Vec3 n = f.normal();
        Vec3[] v = {f.a(), f.b(), f.c(), f.d()};
        float[] uv = f.uv();
        for (int i = 0; i < 4; i++) {
            float u, w;
            if (uv != null) {
                u = (i == 0 || i == 3 ? uv[0] : uv[2]) / 128;
                w = (i < 2 ? uv[1] : uv[3]) / 32;
            } else if (Math.abs(n.y) > 0.7) {
                u = (float) v[i].x;
                w = (float) v[i].z;
            } else {
                u = (float) (Math.abs(n.x) > Math.abs(n.z) ? v[i].z : v[i].x);
                w = (float) -v[i].y;
            }
            out.addVertex(p, (float) v[i].x, (float) v[i].y, (float) v[i].z).setColor(color).setUv(u, w)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, (float) n.x, (float) n.y, (float) n.z);
        }
    }
}
