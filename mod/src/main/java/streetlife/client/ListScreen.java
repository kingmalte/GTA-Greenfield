package streetlife.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** A window with a scrolling list of rows to click. */
abstract class ListScreen extends Screen {
    /** One row. {@code color} paints a swatch when there is no icon; {@code -1} means none. */
    record Row(ItemStack icon, int color, Component title, Component detail, String right, boolean enabled, Runnable click) {}

    static final int ROW = 24;
    int left, top, panelW, panelH, listTop;
    private double scroll;

    ListScreen(Component title) {
        super(title);
    }

    abstract List<Row> rows();

    /** Everything above the list. */
    abstract void header(GuiGraphics g, int mouseX, int mouseY);

    void layout(int w, int h, int header) {
        panelW = Math.min(w, width - 10);
        panelH = Math.min(h, height - 10);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        listTop = top + header;
    }

    void toTop() {
        scroll = 0;
    }

    private int maxScroll() {
        return Math.max(0, rows().size() * ROW - (top + panelH - 6 - listTop));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float pt) {
        g.fill(left - 1, top - 1, left + panelW + 1, top + panelH + 1, 0xFF3A3F47);
        g.fillGradient(left, top, left + panelW, top + panelH, 0xF21A1D22, 0xF2101215);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        super.render(g, mouseX, mouseY, pt);
        header(g, mouseX, mouseY);
        List<Row> rows = rows();
        scroll = Mth.clamp(scroll, 0, maxScroll());
        int bottom = top + panelH - 6;
        g.enableScissor(left, listTop, left + panelW, bottom);
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = listTop + i * ROW - (int) scroll;
            if (y + ROW < listTop || y > bottom) continue;
            boolean over = r.enabled && at(mouseX, mouseY) == i;
            g.fill(left + 6, y, left + panelW - 6, y + ROW - 2, over ? 0x40FFFFFF : 0x18FFFFFF);
            int x = left + 10;
            if (!r.icon.isEmpty()) {
                g.renderItem(r.icon, x, y + 3);
                g.renderItemDecorations(font, r.icon, x, y + 3);
                if (mouseX >= x && mouseX < x + 16 && at(mouseX, mouseY) == i) hovered = r.icon;
                x += 22;
            } else if (r.color >= 0) {
                g.fill(x, y + 5, x + 14, y + 17, 0xFF000000);
                g.fill(x + 1, y + 6, x + 13, y + 16, 0xFF000000 | r.color);
                x += 22;
            }
            int color = r.enabled ? 0xFFFFFF : 0x808080;
            int room = left + panelW - 14 - font.width(r.right) - x - 4;
            boolean two = !r.detail.getString().isEmpty();
            line(g, r.title, x, two ? y + 2 : y + 7, room, color);
            if (two) line(g, r.detail, x, y + 12, room, 0x9AA0A8);
            g.drawString(font, r.right, left + panelW - 14 - font.width(r.right), y + 7, r.enabled ? 0x7FD67A : 0x9A5A55, false);
        }
        g.disableScissor();
        int max = maxScroll();
        if (max > 0) {
            int h = bottom - listTop, bar = Math.max(12, h * h / (rows.size() * ROW)), y = listTop + (int) ((h - bar) * scroll / max);
            g.fill(left + panelW - 4, y, left + panelW - 2, y + bar, 0x80FFFFFF);
        }
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mouseX, mouseY);
    }

    private void line(GuiGraphics g, Component text, int x, int y, int room, int color) {
        String s = text.getString();
        if (font.width(s) > room) s = font.plainSubstrByWidth(s, room - 6) + "…";
        g.drawString(font, s, x, y, color, false);
    }

    private int at(double mx, double my) {
        if (mx < left + 6 || mx >= left + panelW - 6 || my < listTop || my >= top + panelH - 6) return -1;
        return (int) ((my - listTop + scroll) / ROW);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = at(mx, my);
        List<Row> rows = rows();
        if (button == 0 && i >= 0 && i < rows.size() && rows.get(i).enabled) {
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.2F));
            rows.get(i).click.run();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Mth.clamp(scroll - sy * ROW, 0, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan) || ClientEvents.PHONE.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
