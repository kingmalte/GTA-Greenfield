package streetlife.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import streetlife.Config;
import streetlife.Registry;

/** What the city remembers about one player. Only the first block is saved. */
public final class PlayerState {
    /** A car in the player's garage. */
    public record Owned(String type, int color) {
        public static final Codec<Owned> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("type").forGetter(Owned::type), Codec.INT.fieldOf("color").forGetter(Owned::color)).apply(i, Owned::new));
    }

    public static final Codec<PlayerState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("money").forGetter(s -> s.money),
            Codec.INT.optionalFieldOf("heat", 0).forGetter(s -> s.heat),
            Codec.BOOL.optionalFieldOf("arrived", false).forGetter(s -> s.arrived),
            Codec.INT.optionalFieldOf("wasted", 0).forGetter(s -> s.wasted),
            Codec.INT.optionalFieldOf("busted", 0).forGetter(s -> s.busted),
            Owned.CODEC.listOf().optionalFieldOf("garage", List.of()).forGetter(s -> s.garage)).apply(i, PlayerState::new));

    public long money;
    public int heat;
    public boolean arrived;
    public int wasted;
    public int busted;
    public final List<Owned> garage;

    // --- runtime only ---
    /** Ticks since an officer last saw the player. */
    public int unseen;
    public int bustTicks;
    public int lastStars;
    public int peaceTicks;
    public int gunfireCooldown;
    public @Nullable UUID activeCar;
    /** Set while the player is being moved to a hospital or a police station. */
    public int graceTicks;
    /** The HUD the client knows. */
    public @Nullable Object sentHud;

    public PlayerState() {
        this(Config.SPEC.isLoaded() ? Config.START_MONEY.get() : 250, 0, false, 0, 0, List.of());
    }

    private PlayerState(long money, int heat, boolean arrived, int wasted, int busted, List<Owned> garage) {
        this.money = money;
        this.heat = heat;
        this.arrived = arrived;
        this.wasted = wasted;
        this.busted = busted;
        this.garage = new ArrayList<>(garage);
    }

    public static PlayerState of(Player player) {
        return player.getData(Registry.PLAYER.get());
    }

    /** Takes the price if the player can pay it. */
    public boolean pay(long price) {
        if (money < price) return false;
        money -= price;
        return true;
    }

    public void earn(ServerPlayer player, long amount) {
        money = Math.max(0, money + amount);
        if (amount > 0) player.playNotifySound(Registry.CASH.get(), net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 1);
    }
}
