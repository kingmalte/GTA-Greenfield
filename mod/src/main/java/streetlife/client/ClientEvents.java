package streetlife.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import streetlife.Registry;
import streetlife.Streetlife;
import streetlife.car.CarEntity;
import streetlife.net.Net;

@EventBusSubscriber(modid = Streetlife.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static final String CATEGORY = "key.categories.streetlife";
    static final KeyMapping CAR = new KeyMapping("key.streetlife.car", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, CATEGORY);
    static final KeyMapping HORN = new KeyMapping("key.streetlife.horn", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY);
    static final KeyMapping PHONE = new KeyMapping("key.streetlife.phone", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY);

    private static final Map<CarEntity, CarSound> ENGINES = new WeakHashMap<>();
    private static final Map<CarEntity, CarSound> SIRENS = new WeakHashMap<>();
    private static CameraType before = CameraType.FIRST_PERSON;
    private static boolean driving;
    private static float lookedYaw;
    private static int lookIdle;
    private static int skid;

    private ClientEvents() {}

    @EventBusSubscriber(modid = Streetlife.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {}

        @SubscribeEvent
        static void keys(RegisterKeyMappingsEvent e) {
            e.register(CAR);
            e.register(HORN);
            e.register(PHONE);
        }

        @SubscribeEvent
        static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(Registry.CAR.get(), CarRenderer::new);
            for (var t : java.util.List.of(Registry.CIVILIAN, Registry.COP, Registry.SWAT, Registry.GANGSTER, Registry.NPC)) e.registerEntityRenderer(t.get(), PersonRenderer::new);
        }

        @SubscribeEvent
        static void layers(RegisterGuiLayersEvent e) {
            e.registerAbove(VanillaGuiLayers.HOTBAR, Streetlife.id("hud"), Hud::render);
        }
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientNet.reset();
        driving = false;
    }

    /** Hunger and experience mean nothing in the city. */
    @SubscribeEvent
    static void layer(RenderGuiLayerEvent.Pre e) {
        if (!ClientNet.hud.city()) return;
        var n = e.getName();
        if (n.equals(VanillaGuiLayers.FOOD_LEVEL) || n.equals(VanillaGuiLayers.EXPERIENCE_BAR) || n.equals(VanillaGuiLayers.EXPERIENCE_LEVEL)) e.setCanceled(true);
    }

    @SubscribeEvent
    static void camera(CalculateDetachedCameraDistanceEvent e) {
        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() instanceof CarEntity car) e.setDistance(car.type().length * 0.8F + 3.6F);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.isPaused()) return;
        Hud.tick();
        while (CAR.consumeClick()) send(Net.Press.CAR);
        while (HORN.consumeClick()) send(Net.Press.HORN);
        while (PHONE.consumeClick()) send(Net.Press.PHONE);
        CarEntity car = p.getVehicle() instanceof CarEntity c ? c : null;
        view(mc, car);
        if (car != null && car.getControllingPassenger() == p) steer(mc, p, car);
        if (p.tickCount % 5 == 0) sounds(mc, p);
    }

    private static void send(Net.Press key) {
        PacketDistributor.sendToServer(new Net.KeyPress(key.ordinal()));
    }

    /** Behind the car while riding, then back to the view from before. */
    private static void view(Minecraft mc, CarEntity car) {
        if ((car != null) == driving) return;
        driving = car != null;
        if (driving) {
            before = mc.options.getCameraType();
            if (before.isFirstPerson()) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setYRot(car.getYRot());
            mc.player.setXRot(14);
        } else mc.options.setCameraType(before);
    }

    private static void steer(Minecraft mc, LocalPlayer p, CarEntity car) {
        boolean free = mc.screen == null;
        car.throttle = free ? (p.input.up ? 1 : 0) - (p.input.down ? 1 : 0) : 0;
        car.steer = free ? (p.input.right ? 1 : 0) - (p.input.left ? 1 : 0) : 0;
        car.handbrake = free && p.input.jumping;
        // The camera swings back behind the car when the mouse rests.
        float off = Mth.wrapDegrees(p.getYRot() - car.getYRot());
        lookIdle = Math.abs(Mth.wrapDegrees(off - lookedYaw)) > 0.6F ? 0 : lookIdle + 1;
        if (lookIdle > 25 && car.measuredSpeed > 0.2) p.setYRot(p.getYRot() - off * 0.12F);
        lookedYaw = Mth.wrapDegrees(p.getYRot() - car.getYRot());
        if (skid > 0) skid--;
        if (car.handbrake && car.measuredSpeed > 0.45 && Math.abs(car.steer) > 0 && skid == 0) {
            skid = 14;
            mc.level.playLocalSound(car.getX(), car.getY(), car.getZ(), Registry.SKID.get(), SoundSource.NEUTRAL, 0.6F, 0.9F + car.getRandom().nextFloat() * 0.2F, false);
        }
    }

    private static void sounds(Minecraft mc, LocalPlayer p) {
        for (CarEntity c : mc.level.getEntitiesOfClass(CarEntity.class, p.getBoundingBox().inflate(48))) {
            if (c.isVehicle()) play(mc, ENGINES, c, false);
            if (c.siren()) play(mc, SIRENS, c, true);
        }
    }

    private static void play(Minecraft mc, Map<CarEntity, CarSound> map, CarEntity c, boolean siren) {
        CarSound s = map.get(c);
        if (s != null && mc.getSoundManager().isActive(s)) return;
        s = new CarSound(c, siren);
        map.put(c, s);
        mc.getSoundManager().play(s);
    }
}
