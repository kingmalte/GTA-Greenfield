package streetlife.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/**
 * Something a mission wants at a place. It appears when a player comes near, and comes back after a restart
 * until it is done, so a story can order it while the place is still far away.
 *
 * @param kind   squad, car, hold or timer
 * @param what   squad: gangster, cop, swat or civilian; car: the car type; hold and timer: the text on the HUD
 * @param skin   squad: skins to pick from, separated by commas
 * @param gun    squad and crew: the gun, "-" for none
 * @param left   squad: people still alive; hold and timer: seconds
 * @param size   squad: spread in blocks; hold and goal: radius
 * @param health squad: health of each, 0 for the usual
 * @param route  car: the route its crew drives
 * @param goal   car: where it has to be delivered
 */
public record SpawnOrder(String kind, String what, String skin, String gun, int left, Vec3 pos, float yaw, double size,
                         double health, Optional<String> route, Optional<Vec3> goal) {
    private static final Codec<Vec3> POS = Codec.DOUBLE.listOf(3, 3).xmap(l -> new Vec3(l.get(0), l.get(1), l.get(2)), v -> List.of(v.x, v.y, v.z));
    public static final Codec<SpawnOrder> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("kind").forGetter(SpawnOrder::kind),
            Codec.STRING.fieldOf("what").forGetter(SpawnOrder::what),
            Codec.STRING.fieldOf("skin").forGetter(SpawnOrder::skin),
            Codec.STRING.fieldOf("gun").forGetter(SpawnOrder::gun),
            Codec.INT.fieldOf("left").forGetter(SpawnOrder::left),
            POS.fieldOf("pos").forGetter(SpawnOrder::pos),
            Codec.FLOAT.fieldOf("yaw").forGetter(SpawnOrder::yaw),
            Codec.DOUBLE.fieldOf("size").forGetter(SpawnOrder::size),
            Codec.DOUBLE.fieldOf("health").forGetter(SpawnOrder::health),
            Codec.STRING.optionalFieldOf("route").forGetter(SpawnOrder::route),
            POS.optionalFieldOf("goal").forGetter(SpawnOrder::goal)).apply(i, SpawnOrder::new));

    public static SpawnOrder squad(String who, String skin, String gun, int count, Vec3 pos, double spread, double health) {
        return new SpawnOrder("squad", who, skin, gun, count, pos, 0, spread, health, Optional.empty(), Optional.empty());
    }

    public static SpawnOrder car(String type, Vec3 pos, float yaw, Optional<String> route, String gun) {
        return new SpawnOrder("car", type, "gang_1,gang_2", gun, 1, pos, yaw, 0, 0, route, Optional.empty());
    }

    public static SpawnOrder hold(String label, Vec3 pos, double radius, int seconds) {
        return new SpawnOrder("hold", label, "", "-", seconds, pos, 0, radius, 0, Optional.empty(), Optional.empty());
    }

    public static SpawnOrder timer(String label, int seconds) {
        return new SpawnOrder("timer", label, "", "-", seconds, Vec3.ZERO, 0, 0, 0, Optional.empty(), Optional.empty());
    }

    public SpawnOrder withLeft(int n) {
        return new SpawnOrder(kind, what, skin, gun, n, pos, yaw, size, health, route, goal);
    }

    public SpawnOrder withGoal(Vec3 to, double radius) {
        return new SpawnOrder(kind, what, skin, gun, left, pos, yaw, radius, health, route, Optional.of(to));
    }
}
