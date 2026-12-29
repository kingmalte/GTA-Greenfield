package streetlife.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import streetlife.car.CarType;
import streetlife.city.Shops;
import streetlife.data.CityData;
import streetlife.net.Net;

final class ShopScreen extends ListScreen {
    private final Net.OpenShop shop;
    private final List<ItemStack> icons = new ArrayList<>();

    ShopScreen(Net.OpenShop shop) {
        super(Component.translatableWithFallback(shop.name(), shop.name()));
        this.shop = shop;
        for (CityData.Offer o : shop.offers()) icons.add(Shops.stack(o, net.minecraft.client.Minecraft.getInstance().level.registryAccess()));
    }

    @Override
    protected void init() {
        layout(280, 226, 30);
    }

    @Override
    List<Row> rows() {
        List<Row> out = new ArrayList<>();
        for (int i = 0; i < shop.offers().size(); i++) {
            CityData.Offer o = shop.offers().get(i);
            int index = i;
            Component title, detail = Component.empty();
            int color = -1;
            switch (o.type()) {
                case "car" -> {
                    CarType t = CarType.byId(o.id());
                    title = Component.translatable("car.streetlife." + o.id());
                    detail = Component.translatable("streetlife.shop.car_detail", Math.round(t.speed * 72), t.seats, t.health);
                    color = 0x8C9196;
                }
                case "heal", "respray", "repair", "armor" -> {
                    title = Component.translatable("streetlife.offer." + o.type());
                    detail = Component.translatable("streetlife.offer." + o.type() + ".detail");
                }
                default -> title = icons.get(i).getHoverName().copy().append(o.count() > 1 ? " ×" + o.count() : "");
            }
            out.add(new Row(icons.get(i), color, title, detail, o.price() == 0 ? "$0" : Hud.money(o.price()), ClientNet.hud.money() >= o.price(),
                    () -> PacketDistributor.sendToServer(new Net.Buy(shop.shop(), shop.clerk(), index))));
        }
        return out;
    }

    @Override
    void header(GuiGraphics g, int mouseX, int mouseY) {
        g.pose().pushPose();
        g.pose().translate(left + 10, top + 9, 0);
        g.pose().scale(1.3F, 1.3F, 1);
        g.drawString(font, title, 0, 0, 0xF2B632, false);
        g.pose().popPose();
        String m = Hud.money(ClientNet.hud.money());
        g.drawString(font, m, left + panelW - 12 - font.width(m), top + 11, 0x7FD67A, false);
    }
}
