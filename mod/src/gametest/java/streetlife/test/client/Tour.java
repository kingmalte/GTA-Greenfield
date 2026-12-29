package streetlife.test.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import streetlife.Streetlife;

/**
 * Plays a script in the client: start it with {@code -Dstreetlife.tour=<file>}. Each line is one step:
 * {@code wait 20}, {@code shot name}, {@code key key.forward down|up|press}, {@code look yaw pitch}, {@code close}, {@code quit},
 * or a command that starts with a slash, run by the player with an operator's rights.
 */
@EventBusSubscriber(modid = Streetlife.ID, value = Dist.CLIENT)
final class Tour {
    private static final String FILE = System.getProperty("streetlife.tour");
    private static List<String> steps;
    private static int at, wait = 60;

    private Tour() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        if (FILE == null || mc.player == null || mc.level == null || --wait > 0) return;
        if (steps == null) steps = Files.readAllLines(Path.of(FILE)).stream().map(String::strip).filter(s -> !s.isEmpty() && !s.startsWith("#")).toList();
        while (at < steps.size() && wait <= 0) {
            String s = steps.get(at++);
            Streetlife.LOG.info("tour: {}", s);
            String[] w = s.split(" ");
            if (s.startsWith("/")) {
                var server = mc.getSingleplayerServer();
                server.execute(() -> server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().getFirst().createCommandSourceStack().withPermission(4), s));
            }
            else switch (w[0]) {
                case "wait" -> wait = Integer.parseInt(w[1]);
                case "look" -> {
                    mc.player.setYRot(Float.parseFloat(w[1]));
                    mc.player.setXRot(Float.parseFloat(w[2]));
                }
                case "shot" -> Screenshot.grab(mc.gameDirectory, w[1] + ".png", mc.getMainRenderTarget(), c -> {});
                case "close" -> mc.setScreen(null);
                case "key" -> {
                    KeyMapping k = java.util.Arrays.stream(mc.options.keyMappings).filter(m -> m.getName().equals(w[1])).findFirst().orElseThrow();
                    if (w[2].equals("press")) KeyMapping.click(k.getKey());
                    else k.setDown(w[2].equals("down"));
                }
                case "quit" -> mc.stop();
                default -> throw new IllegalArgumentException(s);
            }
        }
    }
}
