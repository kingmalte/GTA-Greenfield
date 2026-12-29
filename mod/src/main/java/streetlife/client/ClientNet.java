package streetlife.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import streetlife.net.Net;

/** What the server told this client. */
public final class ClientNet {
    static final Net.Hud NONE = new Net.Hud(false, 0, 0, false, 0, "", 0);
    static Net.Hud hud = NONE;
    /** Money shown on the HUD; it runs towards the real amount. */
    static double shownMoney;
    static @Nullable Net.ShowBanner banner;
    static int bannerTicks;
    static @Nullable BlockPos gps;
    static String gpsName = "";

    private ClientNet() {}

    static void reset() {
        hud = NONE;
        banner = null;
        gps = null;
        shownMoney = 0;
    }

    public static void hud(Net.Hud h) {
        if (hud == NONE) shownMoney = h.money();
        hud = h;
    }

    public static void banner(Net.ShowBanner b) {
        banner = b;
        bannerTicks = 0;
        Minecraft.getInstance().setScreen(null);
    }

    public static void shop(Net.OpenShop s) {
        Minecraft.getInstance().setScreen(new ShopScreen(s));
    }

    public static void phone(Net.OpenPhone p) {
        Minecraft.getInstance().setScreen(new PhoneScreen(p));
    }
}
