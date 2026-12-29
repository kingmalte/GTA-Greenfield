package streetlife.story;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import streetlife.Streetlife;

/**
 * Tells Storybound what happened, through its public commands. Without Storybound the city works, only without a story.
 */
public final class StoryBridge {
    private StoryBridge() {}

    public static void fire(ServerPlayer player, String trigger) {
        run(player, "storybound debug trigger fire " + trigger + " " + player.getScoreboardName());
    }

    public static void setVar(ServerPlayer player, String key, int value) {
        run(player, "storybound var set " + player.getScoreboardName() + " " + key + " " + value + " player");
    }

    public static void setFlag(ServerPlayer player, String key, boolean value) {
        run(player, "storybound flag set " + player.getScoreboardName() + " " + key + " " + value + " player");
    }

    private static void run(ServerPlayer player, String command) {
        if (!ModList.get().isLoaded("storybound")) return;
        CommandSourceStack source = player.server.createCommandSourceStack().withSource(CommandSource.NULL).withSuppressedOutput().withPermission(4);
        Streetlife.LOG.debug("story: {}", command);
        player.server.getCommands().performPrefixedCommand(source, command);
    }
}
