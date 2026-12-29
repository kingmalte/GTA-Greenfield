package streetlife.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import streetlife.car.CarType;
import streetlife.data.PlayerState;
import streetlife.net.Net;

final class PhoneScreen extends ListScreen {
    private enum App { MAP, TAXI, GARAGE, JOBS, LAWYER }

    private static App app = App.MAP;
    private final Net.OpenPhone data;

    PhoneScreen(Net.OpenPhone data) {
        super(Component.translatable("item.streetlife.phone"));
        this.data = data;
    }

    @Override
    protected void init() {
        layout(214, 250, 62);
    }

    @Override
    List<Row> rows() {
        List<Row> out = new ArrayList<>();
        var p = minecraft.player;
        switch (app) {
            case MAP -> {
                if (ClientNet.gps != null) out.add(new Row(ItemStack.EMPTY, -1, Component.translatable("streetlife.phone.map.stop"), Component.empty(), "×", true, () -> {
                    ClientNet.gps = null;
                    onClose();
                }));
                data.places().stream().sorted(Comparator.comparingDouble(d -> d.pos().distSqr(p.blockPosition()))).forEach(d -> out.add(new Row(ItemStack.EMPTY, -1,
                        name(d), Component.empty(), (int) Math.sqrt(d.pos().distSqr(p.blockPosition())) + " m", true, () -> {
                    ClientNet.gps = d.pos();
                    ClientNet.gpsName = d.name();
                    onClose();
                })));
            }
            case TAXI -> data.places().stream().filter(d -> d.fare() >= 0).sorted(Comparator.comparingLong(Net.Destination::fare)).forEach(d -> out.add(new Row(ItemStack.EMPTY, -1,
                    name(d), Component.empty(), Hud.money(d.fare()), ClientNet.hud.money() >= d.fare(), () -> call("taxi", d.id()))));
            case GARAGE -> {
                for (int i = 0; i < data.garage().size(); i++) {
                    PlayerState.Owned o = data.garage().get(i);
                    int index = i;
                    out.add(new Row(ItemStack.EMPTY, o.color(), Component.translatable("car.streetlife." + o.type()),
                            Component.literal(Math.round(CarType.byId(o.type()).speed * 72) + " km/h"), Hud.money(data.mechanic()), ClientNet.hud.money() >= data.mechanic(), () -> call("garage", Integer.toString(index))));
                }
                if (out.isEmpty()) out.add(new Row(ItemStack.EMPTY, -1, Component.translatable("streetlife.phone.garage.empty"), Component.translatable("streetlife.phone.garage.empty.detail"), "", false, () -> {}));
            }
            case JOBS -> out.add(new Row(ItemStack.EMPTY, -1, Component.translatable("streetlife.phone.jobs.call"), Component.translatable("streetlife.phone.jobs.detail"), "", true, () -> call("job", "")));
            case LAWYER -> out.add(new Row(ItemStack.EMPTY, -1, Component.translatable("streetlife.phone.lawyer.call"), Component.translatable("streetlife.phone.lawyer.detail"),
                    data.lawyer() < 0 ? "—" : Hud.money(data.lawyer()), ClientNet.hud.stars() > 0, () -> call("lawyer", "")));
        }
        return out;
    }

    private static Component name(Net.Destination d) {
        return Component.translatableWithFallback(d.name(), d.name());
    }

    private void call(String what, String arg) {
        PacketDistributor.sendToServer(new Net.PhoneCall(what, arg));
        onClose();
    }

    @Override
    void header(GuiGraphics g, int mouseX, int mouseY) {
        g.fill(left + panelW / 2 - 18, top + 4, left + panelW / 2 + 18, top + 7, 0xFF000000);
        long t = minecraft.level.getDayTime() + 6000;
        g.drawString(font, String.format("%02d:%02d", t / 1000 % 24, t % 1000 * 60 / 1000), left + 10, top + 9, 0xFFFFFF, false);
        String m = Hud.money(ClientNet.hud.money());
        g.drawString(font, m, left + panelW - 10 - font.width(m), top + 9, 0x7FD67A, false);
        for (App a : App.values()) {
            int x = tabX(a), w = tabW();
            boolean on = a == app;
            g.fill(x, top + 22, x + w, top + 56, on ? 0xFF2F6FD6 : mouseX >= x && mouseX < x + w && mouseY >= top + 22 && mouseY < top + 56 ? 0xFF3A3F47 : 0xFF282C33);
            g.renderItem(icon(a), x + w / 2 - 8, top + 25);
            Component c = Component.translatable("streetlife.phone." + a.name().toLowerCase(java.util.Locale.ROOT));
            g.drawCenteredString(font, c, x + w / 2, top + 45, 0xFFFFFF);
        }
    }

    private static ItemStack icon(App a) {
        return new ItemStack(switch (a) {
            case MAP -> net.minecraft.world.item.Items.FILLED_MAP;
            case TAXI -> net.minecraft.world.item.Items.YELLOW_CONCRETE;
            case GARAGE -> streetlife.Registry.CAR_KEY.get();
            case JOBS -> net.minecraft.world.item.Items.CLOCK;
            case LAWYER -> net.minecraft.world.item.Items.WRITABLE_BOOK;
        });
    }

    private int tabW() {
        return (panelW - 12 - 4 * 3) / 5;
    }

    private int tabX(App a) {
        return left + 6 + a.ordinal() * (tabW() + 3);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && my >= top + 22 && my < top + 56) for (App a : App.values()) {
            if (mx >= tabX(a) && mx < tabX(a) + tabW()) {
                app = a;
                toTop();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }
}
