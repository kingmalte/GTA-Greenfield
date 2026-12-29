package streetlife.client;

import com.mojang.math.Axis;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import streetlife.Streetlife;
import streetlife.car.CarEntity;
import streetlife.net.Net;

/** Money and stars at the top right, the speedometer at the bottom right, the way to the GPS target at the bottom left. */
final class Hud {
    private static final ResourceLocation STAR = Streetlife.id("textures/gui/star.png");
    private static final ResourceLocation STAR_OFF = Streetlife.id("textures/gui/star_off.png");
    private static final int BANNER_TICKS = 90;

    private Hud() {}

    static void tick() {
        double d = ClientNet.hud.money() - ClientNet.shownMoney;
        ClientNet.shownMoney = Math.abs(d) < 1 ? ClientNet.hud.money() : ClientNet.shownMoney + d * 0.2;
        if (ClientNet.banner != null && ++ClientNet.bannerTicks > BANNER_TICKS) ClientNet.banner = null;
        var p = Minecraft.getInstance().player;
        if (ClientNet.gps != null && p.blockPosition().distManhattan(ClientNet.gps.atY(p.getBlockY())) < 14) ClientNet.gps = null;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientNet.hud.city() || mc.player == null) return;
        Net.Hud h = ClientNet.hud;
        int w = g.guiWidth(), height = g.guiHeight();
        Font f = mc.font;

        big(g, f, money((long) ClientNet.shownMoney), w - 8, 8, 1.6F, 0x7FD67A);
        for (int i = 0; i < 5; i++) {
            boolean on = i < h.stars() && !(h.searching() && mc.player.tickCount / 8 % 2 == 0);
            if (h.stars() > 0) g.blit(on ? STAR : STAR_OFF, w - 8 - (i + 1) * 17, 25, 0, 0, 16, 16, 16, 16);
        }
        if (h.bust() > 0) bar(g, f, w - 93, 45, 85, Component.translatable("streetlife.hud.arrest"), h.bust(), 0xFF4C7DFF);
        if (!h.label().isEmpty()) bar(g, f, w / 2 - 70, height - 84, 140, label(h.label()), h.progress(), 0xFFF2B632);
        if (mc.player.getVehicle() instanceof CarEntity car) speedo(g, f, car, w, height);
        if (ClientNet.gps != null) gps(g, f, mc, height, delta.getGameTimeDeltaPartialTick(true));
        if (ClientNet.banner != null) banner(g, f, w, height, delta.getGameTimeDeltaPartialTick(true));
    }

    /** A text, or a text and what goes into it: {@code key|value}. */
    private static Component label(String s) {
        int cut = s.indexOf('|');
        return cut < 0 ? Component.translatableWithFallback(s, s) : Component.translatable(s.substring(0, cut), s.substring(cut + 1));
    }

    static String money(long n) {
        return "$" + String.format(java.util.Locale.US, "%,d", n);
    }

    private static void big(GuiGraphics g, Font f, String text, int right, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(right - f.width(text) * scale, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(f, text, 0, 0, color, true);
        g.pose().popPose();
    }

    private static void bar(GuiGraphics g, Font f, int x, int y, int w, Component label, float value, int color) {
        g.drawCenteredString(f, label, x + w / 2, y, 0xFFFFFF);
        g.fill(x, y + 11, x + w, y + 16, 0xA0000000);
        g.fill(x + 1, y + 12, x + 1 + (int) ((w - 2) * Mth.clamp(value, 0, 1)), y + 15, color);
    }

    private static void speedo(GuiGraphics g, Font f, CarEntity car, int w, int height) {
        int kmh = (int) Math.round(car.measuredSpeed * 72);
        int y = height - 46;
        big(g, f, Integer.toString(kmh), w - 34, y, 2.4F, 0xFFFFFF);
        g.drawString(f, "km/h", w - 30, y + 11, 0xB8B8B8, true);
        float health = Mth.clamp(car.health() / car.type().health, 0, 1);
        int color = health > 0.5F ? 0xFF7FD67A : health > 0.25F ? 0xFFF2B632 : 0xFFE0473C;
        g.fill(w - 94, y + 24, w - 8, y + 28, 0xA0000000);
        g.fill(w - 93, y + 25, w - 93 + (int) (84 * health), y + 27, color);
        g.drawString(f, Component.translatable("car.streetlife." + car.type().id()), w - 94, y + 31, 0xD8D8D8, true);
    }

    private static void gps(GuiGraphics g, Font f, Minecraft mc, int height, float pt) {
        double dx = ClientNet.gps.getX() + 0.5 - mc.player.getX(), dz = ClientNet.gps.getZ() + 0.5 - mc.player.getZ();
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG) - mc.gameRenderer.getMainCamera().getYRot();
        int x = 18, y = height - 26;
        g.fill(6, y - 12, 30, y + 12, 0x90000000);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(yaw));
        for (int i = 0; i < 8; i++) g.fill(-i / 2 - 1, -8 + i * 2, i / 2 + 1, -6 + i * 2, 0xFFB26BE8);
        g.pose().popPose();
        g.drawString(f, Component.translatableWithFallback(ClientNet.gpsName, ClientNet.gpsName), 35, y - 9, 0xFFFFFF, true);
        g.drawString(f, (int) Math.sqrt(dx * dx + dz * dz) + " m", 35, y + 2, 0xC79BEA, true);
    }

    private static void banner(GuiGraphics g, Font f, int w, int h, float pt) {
        float t = ClientNet.bannerTicks + pt;
        float a = Mth.clamp(Math.min(t / 8, (BANNER_TICKS - t) / 20), 0, 1);
        int alpha = (int) (a * 255);
        if (alpha < 8) return;
        boolean wasted = ClientNet.banner.kind() == Net.Banner.WASTED.ordinal();
        g.fill(0, 0, w, h, (int) (a * 0x70) << 24);
        g.fill(0, h / 2 - 30, w, h / 2 + 34, (int) (a * 0x90) << 24);
        Component text = Component.translatable(wasted ? "streetlife.wasted" : "streetlife.busted");
        float s = 4.4F - Mth.clamp(t / 40, 0, 1) * 0.6F;
        g.pose().pushPose();
        g.pose().translate(w / 2F, h / 2F - 4 * s - 2, 10);
        g.pose().scale(s, s, 1);
        g.drawString(f, text, -f.width(text) / 2, 0, alpha << 24 | (wasted ? 0xC8302A : 0x3F78E0), true);
        g.pose().popPose();
        if (ClientNet.banner.cost() > 0) g.drawCenteredString(f, Component.translatable(wasted ? "streetlife.wasted.cost" : "streetlife.busted.cost", money(ClientNet.banner.cost())), w / 2, h / 2 + 19, alpha << 24 | 0xE0E0E0);
    }
}
