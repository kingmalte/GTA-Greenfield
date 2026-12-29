package streetlife.client;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import streetlife.Streetlife;

/** Helps with the map: where to get it, and unpacking the downloaded file. */
@EventBusSubscriber(modid = Streetlife.ID, value = Dist.CLIENT)
public final class MapScreen extends Screen {
    private static final String SITE = "https://www.greenfieldmc.net/project";

    private final Screen parent;
    private @Nullable MapInstall running;
    private @Nullable Component message;
    private Button choose;

    private MapScreen(Screen parent) {
        super(Component.translatable("streetlife.map.title"));
        this.parent = parent;
    }

    /** On the title screen: play the story, or get the map first. */
    @SubscribeEvent
    static void title(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof TitleScreen s)) return;
        Minecraft mc = Minecraft.getInstance();
        String world = MapInstall.installed(mc.gameDirectory.toPath());
        Component text = Component.translatable(world == null ? "streetlife.map.get" : "streetlife.map.play");
        int top = e.getListenersList().stream().filter(w -> w instanceof Button b && b.getWidth() >= 190).mapToInt(w -> ((Button) w).getY()).min().orElse(s.height / 4 + 48);
        e.addListener(Button.builder(text, b -> {
            if (world == null) mc.setScreen(new MapScreen(s));
            else mc.createWorldOpenFlows().openWorld(world, () -> mc.setScreen(s));
        }).bounds(s.width / 2 - 100, top - 24, 200, 20).build());
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 + 14;
        addRenderableWidget(Button.builder(Component.translatable("streetlife.map.site"), b -> Util.getPlatform().openUri(URI.create(SITE))).bounds(x, y, 200, 20).build());
        choose = addRenderableWidget(Button.builder(Component.translatable("streetlife.map.choose"), b -> choose()).bounds(x, y + 24, 200, 20).build());
        choose.active = running == null;
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(x, y + 48, 200, 20).build());
    }

    private void choose() {
        String f = TinyFileDialogs.tinyfd_openFileDialog("Greenfield", System.getProperty("user.home") + java.io.File.separator, null, null, false);
        if (f != null) install(Path.of(f));
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (!files.isEmpty()) install(files.getFirst());
    }

    void install(Path file) {
        if (running != null) return;
        if (!Files.isRegularFile(file) || !file.toString().toLowerCase(Locale.ROOT).endsWith(".zip")) {
            message = Component.translatable("streetlife.map.problem.not_zip");
            return;
        }
        MapInstall job = running = new MapInstall(minecraft.gameDirectory.toPath());
        message = null;
        choose.active = false;
        Thread t = new Thread(() -> {
            MapInstall.Result r = null;
            Component problem = null;
            try {
                r = job.unpack(file);
            } catch (MapInstall.Problem e) {
                problem = Component.translatable(e.key);
            } catch (ZipException e) {
                problem = Component.translatable("streetlife.map.problem.broken");
            } catch (Exception e) {
                Streetlife.LOG.error("Could not unpack {}", file, e);
                problem = Component.translatable("streetlife.map.problem.other", String.valueOf(e.getMessage()));
            }
            MapInstall.Result result = r;
            Component said = problem;
            minecraft.execute(() -> finish(result, said));
        }, "Greenfield map");
        t.setDaemon(true);
        t.start();
    }

    private void finish(MapInstall.@Nullable Result r, @Nullable Component problem) {
        running = null;
        choose.active = true;
        message = problem;
        if (r == null) return;
        Streetlife.LOG.info("Installed the map as '{}' with the resource packs {}", r.world(), r.packs());
        if (!r.packs().isEmpty()) {
            var repo = minecraft.getResourcePackRepository();
            repo.reload();
            for (String p : r.packs()) repo.addPack("file/" + p);
            minecraft.options.updateResourcePacks(repo);
        }
        minecraft.setScreen(parent);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return running == null;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        super.render(g, mouseX, mouseY, pt);
        g.drawCenteredString(font, title, width / 2, height / 2 - 92, 0xF2B632);
        int y = height / 2 - 74;
        for (FormattedCharSequence line : font.split(Component.translatable("streetlife.map.text"), Math.min(330, width - 20))) {
            g.drawCenteredString(font, line, width / 2, y, 0xE0E0E0);
            y += 11;
        }
        MapInstall job = running;
        int below = height / 2 + 92;
        if (job != null) {
            float f = job.total == 0 ? 0 : Math.min(1, job.done / (float) job.total);
            g.fill(width / 2 - 101, below - 1, width / 2 + 101, below + 9, 0xFF000000);
            g.fill(width / 2 - 100, below, width / 2 - 100 + (int) (200 * f), below + 8, 0xFFF2B632);
        } else if (message != null) {
            for (FormattedCharSequence line : font.split(message, Math.min(330, width - 20))) {
                g.drawCenteredString(font, line, width / 2, below, 0xFF7A6A);
                below += 11;
            }
        }
    }
}
