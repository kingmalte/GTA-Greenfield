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
 * {@code click <x from the middle> <y>}, {@code drop <file>} onto the open window,
 * or a command that starts with a slash, run by the player with an operator's rights. With Storybound installed:
 * {@code expect <quest> <stage or state>} waits for it and gives up after 25 seconds, {@code enter <tag>} gets into a car,
 * {@code dialogue [answers...]} talks to the end and picks the first answer unless told otherwise.
 * With {@code -Dstreetlife.tour.title=true} it begins on the title screen instead of in the world.
 */
@EventBusSubscriber(modid = Streetlife.ID, value = Dist.CLIENT)
final class Tour {
    private static final String FILE = System.getProperty("streetlife.tour");
    private static final boolean TITLE = Boolean.getBoolean("streetlife.tour.title");
    private static List<String> steps;
    private static int at, wait = 60, patience, choice;
    private static boolean talked;
    private static String aim = "/say nobody to look at";

    private Tour() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        if (FILE == null || (TITLE ? mc.screen == null && mc.player == null || mc.getOverlay() != null : mc.player == null || mc.level == null) || --wait > 0) return;
        if (steps == null) steps = Files.readAllLines(Path.of(FILE)).stream().map(String::strip).filter(s -> !s.isEmpty() && !s.startsWith("#")).toList();
        while (at < steps.size() && wait <= 0) {
            String s = steps.get(at++);
            if (patience == 0 && !talked) Streetlife.LOG.info("tour: {}", s);
            String[] w = s.split(" ");
            if (s.startsWith("/")) {
                if (s.contains(" facing entity ")) aim = s;
                command(mc, s);
            }
            else switch (w[0]) {
                case "wait" -> wait = Integer.parseInt(w[1]);
                case "look" -> {
                    mc.player.setYRot(Float.parseFloat(w[1]));
                    mc.player.setXRot(Float.parseFloat(w[2]));
                }
                case "shot" -> Screenshot.grab(mc.gameDirectory, w[1] + ".png", mc.getMainRenderTarget(), c -> {});
                case "click" -> mc.screen.mouseClicked(mc.screen.width / 2.0 + Double.parseDouble(w[1]), Double.parseDouble(w[2]), 0);
                case "drop" -> mc.screen.onFilesDrop(List.of(Path.of(w[1])));
                case "close" -> mc.setScreen(null);
                case "key" -> {
                    KeyMapping k = java.util.Arrays.stream(mc.options.keyMappings).filter(m -> m.getName().equals(w[1])).findFirst().orElseThrow();
                    if (w[2].equals("press")) KeyMapping.click(k.getKey());
                    else k.setDown(w[2].equals("down"));
                }
                case "expect" -> {
                    String is = quest(mc, w[1]);
                    if (is.equals(w[2])) {
                        Streetlife.LOG.info("tour: OK {} {}", w[1], w[2]);
                        patience = 0;
                    } else if (++patience > 100) {
                        Streetlife.LOG.error("tour: FAILED {} should be {} but is {}", w[1], w[2], is);
                        Screenshot.grab(mc.gameDirectory, "failed.png", mc.getMainRenderTarget(), c -> {});
                        mc.stop();
                    } else {
                        at--;
                        wait = 5;
                    }
                }
                case "enter" -> {
                    var server = mc.getSingleplayerServer();
                    server.execute(() -> {
                        var p = server.getPlayerList().getPlayers().getFirst();
                        for (var x : server.overworld().getAllEntities())
                            if (x instanceof streetlife.car.CarEntity car && car.getTags().contains(w[1])) {
                                p.teleportTo(car.getX() + 1.5, car.getY(), car.getZ());
                                Streetlife.LOG.info("tour: enter {} {}", w[1], car.enter(p));
                                return;
                            }
                        Streetlife.LOG.error("tour: no car {}", w[1]);
                    });
                }
                case "dialogue" -> {
                    boolean open = mc.screen != null && mc.screen.getClass().getSimpleName().equals("DialogueScreen");
                    if (!open && (talked || ++patience > 40)) {
                        if (!talked) Streetlife.LOG.error("tour: nobody talks");
                        talked = false;
                        patience = choice = 0;
                    } else {
                        // Whoever it is may have come only now: turn to them once more.
                        if (!open && !talked && patience % 8 == 0) command(mc, aim);
                        if (!open && !talked && patience % 8 == 3)
                            java.util.Arrays.stream(mc.options.keyMappings).filter(m -> m.getName().equals("key.storybound.talk")).findFirst().ifPresent(m -> KeyMapping.click(m.getKey()));
                        if (open) {
                            talked = true;
                            Class<?> d = Class.forName("dev.dzenthai.storybound.client.dialogue.ClientDialogue");
                            if (d.getMethod("choices").invoke(null) == null) d.getMethod("advance").invoke(null);
                            else {
                                d.getMethod("choose", int.class).invoke(null, w.length > choice + 1 ? Integer.parseInt(w[choice + 1]) : 0);
                                choice++;
                                wait = 10;
                            }
                        }
                        at--;
                        wait = 8;
                    }
                }
                case "quit" -> mc.stop();
                default -> throw new IllegalArgumentException(s);
            }
        }
    }

    private static void command(Minecraft mc, String line) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().getFirst().createCommandSourceStack().withPermission(4), line));
    }

    /** The quest's stage while it is active, else its state. */
    private static String quest(Minecraft mc, String id) throws Exception {
        var server = mc.getSingleplayerServer();
        Class<?> quests = Class.forName("dev.dzenthai.storybound.module.quest.Quests");
        var p = server.getPlayerList().getPlayers().getFirst();
        var progress = (java.util.Optional<?>) quests.getMethod("progress", net.minecraft.server.level.ServerPlayer.class, net.minecraft.resources.ResourceLocation.class)
                .invoke(null, p, net.minecraft.resources.ResourceLocation.parse(id));
        if (progress.isEmpty()) return "unknown";
        Object o = progress.get();
        String state = o.getClass().getMethod("status").invoke(o).toString().toLowerCase(java.util.Locale.ROOT);
        return state.equals("active") ? ((java.util.Optional<?>) o.getClass().getMethod("stage").invoke(o)).map(Object::toString).orElse("-") : state;
    }
}
