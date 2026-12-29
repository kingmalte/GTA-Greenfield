package streetlife.police;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import streetlife.Config;
import streetlife.Registry;
import streetlife.car.CarBrain;
import streetlife.car.CarEntity;
import streetlife.car.CarType;
import streetlife.city.City;
import streetlife.data.PlayerState;
import streetlife.net.Net;
import streetlife.person.PersonEntity;
import streetlife.story.Missions;
import streetlife.story.StoryBridge;

/** Crimes add heat, heat makes stars, stars bring police. */
public final class Wanted {
    /** Heat needed for one to five stars. */
    private static final int[] STARS = {10, 40, 90, 170, 280};
    private static final int WITNESS_RANGE = 36;

    public enum Crime {
        //              heat  loud (heard without line of sight)
        GUNFIRE(        4,  true),
        HURT_CIVILIAN(  6,  false),
        KILL_CIVILIAN(  22, false),
        KILL_GANGSTER(  5,  false),
        HURT_COP(       14, true),
        KILL_COP(       42, true),
        STEAL_CAR(      12, false),
        STEAL_POLICE_CAR(42, true),
        ROBBERY(        45, true);

        final int heat;
        final boolean loud;

        Crime(int heat, boolean loud) {
            this.heat = heat;
            this.loud = loud;
        }
    }

    private Wanted() {}

    public static int stars(int heat) {
        int n = 0;
        for (int s : STARS) if (heat >= s) n++;
        return n;
    }

    public static int heatFor(int stars) {
        return stars <= 0 ? 0 : STARS[Math.min(stars, 5) - 1];
    }

    /** Reports a crime. Without a witness nothing happens; police and loud crimes need no line of sight. */
    public static void crime(ServerPlayer player, Crime crime, Vec3 where) {
        if (!City.active(player.server) || player.isCreative() || player.isSpectator()) return;
        PlayerState s = PlayerState.of(player);
        if (s.graceTicks > 0) return;
        if (crime == Crime.GUNFIRE) {
            if (s.gunfireCooldown > 0) return;
            s.gunfireCooldown = 30;
            // A fight that belongs to a mission is between the player and the gang.
            if (!player.serverLevel().getEntitiesOfClass(PersonEntity.class, player.getBoundingBox().inflate(64, 32, 64), p -> p.isAlive() && p.isGangster() && Missions.isMissionEntity(p)).isEmpty()) return;
        }
        boolean cop = crime == Crime.KILL_COP || crime == Crime.HURT_COP || crime == Crime.ROBBERY || crime == Crime.STEAL_POLICE_CAR;
        if (!cop && !witnessed(player, crime, where)) return;
        add(player, crime.heat);
    }

    private static boolean witnessed(ServerPlayer player, Crime crime, Vec3 where) {
        var box = net.minecraft.world.phys.AABB.ofSize(where, WITNESS_RANGE * 2, 24, WITNESS_RANGE * 2);
        for (PersonEntity p : player.serverLevel().getEntitiesOfClass(PersonEntity.class, box, p -> p.isAlive() && (p.isCivilian() || p.isCop()))) {
            if (crime.loud || p.hasLineOfSight(player)) return true;
        }
        return false;
    }

    public static void add(ServerPlayer player, int heat) {
        PlayerState s = PlayerState.of(player);
        s.heat = Mth.clamp(s.heat + heat, 0, STARS[4] + 60);
        s.unseen = 0;
        update(player, s);
    }

    public static void set(ServerPlayer player, int stars) {
        PlayerState s = PlayerState.of(player);
        s.heat = heatFor(stars);
        s.unseen = 0;
        update(player, s);
    }

    private static void update(ServerPlayer player, PlayerState s) {
        int stars = stars(s.heat);
        if (stars == s.lastStars) return;
        player.playNotifySound(stars > s.lastStars ? Registry.STAR.get() : Registry.CLEAR.get(), SoundSource.PLAYERS, 0.8F, 1);
        s.lastStars = stars;
        s.bustTicks = 0;
        StoryBridge.setVar(player, "streetlife:stars", stars);
        if (stars == 0) StoryBridge.fire(player, "streetlife:wanted_cleared");
    }

    /** Runs every tick for every player in the city. */
    public static void tick(ServerPlayer player, PlayerState s) {
        if (s.gunfireCooldown > 0) s.gunfireCooldown--;
        if (s.graceTicks > 0) s.graceTicks--;
        if (s.lastStars != stars(s.heat)) update(player, s);
        if (s.lastStars == 0) {
            // Small offences are forgotten.
            if (s.heat > 0 && ++s.peaceTicks % 100 == 0) s.heat--;
            return;
        }
        ServerLevel level = player.serverLevel();
        List<PersonEntity> cops = level.getEntitiesOfClass(PersonEntity.class, player.getBoundingBox().inflate(72, 40, 72),
                p -> p.isCop() && p.isAlive() && player.getUUID().equals(p.wantedPlayer));
        if (player.tickCount % 5 == 0) {
            boolean seen = false;
            for (PersonEntity c : cops) if (c.distanceTo(player) < 48 && c.hasLineOfSight(player)) {
                seen = true;
                break;
            }
            s.unseen = seen ? 0 : s.unseen + 5;
        }
        // Out of sight long enough: the search is called off.
        if (s.unseen > escapeTicks(s.lastStars)) {
            s.heat = 0;
            update(player, s);
            return;
        }
        arrest(player, s, cops);
        if (player.tickCount % 40 == 0 && s.graceTicks <= 0) reinforce(player, s, level, cops.size());
    }

    public static int escapeTicks(int stars) {
        return 20 * (14 + stars * 7);
    }

    private static void arrest(ServerPlayer player, PlayerState s, List<PersonEntity> cops) {
        CarEntity car = player.getVehicle() instanceof CarEntity c ? c : null;
        boolean catchable = s.lastStars <= 3 && player.isAlive() && s.graceTicks <= 0 && (car == null || car.measuredSpeed < 0.05);
        boolean close = false;
        double reach = car == null ? 2.6 : 3.4;
        if (catchable) for (PersonEntity c : cops) if (!c.isPassenger() && c.distanceToSqr(player) < reach * reach) close = true;
        // Nobody is arrested in the middle of a conversation.
        if (close && !player.serverLevel().getEntitiesOfClass(PersonEntity.class, player.getBoundingBox().inflate(8), p -> p.isStoryNpc() && StoryBridge.talking(p)).isEmpty()) return;
        s.bustTicks = close ? s.bustTicks + 1 : Math.max(0, s.bustTicks - 3);
        if (s.bustTicks >= Config.BUST_SECONDS.get() * 20) City.busted(player);
    }

    private static void reinforce(ServerPlayer player, PlayerState s, ServerLevel level, int present) {
        int stars = s.lastStars;
        int want = Math.min(Config.MAX_COPS.get(), 1 + stars * 2);
        if (present >= want) return;
        boolean byCar = stars >= 2 && level.random.nextInt(3) > 0;
        if (byCar && patrolCar(player, level, stars)) return;
        Vec3 at = City.spotNear(level, player, 22, 42, false);
        if (at == null) return;
        for (int i = 0; i < 2 && present + i < want; i++) level.addFreshEntity(officer(level, player.getUUID(), at.add(i * 0.8, 0, 0), stars));
    }

    private static PersonEntity officer(ServerLevel level, UUID player, Vec3 at, int stars) {
        boolean swat = stars >= 4 || stars == 3 && level.random.nextInt(4) == 0;
        EntityType<PersonEntity> type = swat ? Registry.SWAT.get() : Registry.COP.get();
        String gun = swat ? (level.random.nextInt(3) == 0 ? "hk_mp5a5" : stars == 5 ? "hk416d" : "m4a1")
                : stars >= 3 && level.random.nextBoolean() ? "m870" : "glock_17";
        String skin = swat ? "swat" : level.random.nextBoolean() ? "cop_1" : "cop_2";
        PersonEntity p = PersonEntity.create(type, level, at, level.random.nextFloat() * 360, skin, gun);
        p.wantedPlayer = player;
        return p;
    }

    private static boolean patrolCar(ServerPlayer player, ServerLevel level, int stars) {
        int cars = level.getEntitiesOfClass(CarEntity.class, player.getBoundingBox().inflate(100, 40, 100), c -> c.type().police() && c.brain != null).size();
        if (cars >= 1 + stars / 2) return false;
        City.Lane lane = City.laneNear(level, player, 45, 95);
        Vec3 at = lane != null ? lane.pos() : City.spotNear(level, player, 40, 60, true);
        if (at == null || !level.noCollision(Registry.CAR.get().getSpawnAABB(at.x, at.y + 0.1, at.z).inflate(0.4, 0, 0.4))) return false;
        float yaw = (float) (Mth.atan2(at.x - player.getX(), player.getZ() - at.z) * Mth.RAD_TO_DEG);
        CarEntity car = CarEntity.spawn(level, stars >= 4 && level.random.nextInt(3) == 0 ? CarType.SWAT : CarType.POLICE, null, at, yaw, List.of("streetlife_police"));
        for (int i = 0; i < 2; i++) {
            PersonEntity cop = officer(level, player.getUUID(), at, stars);
            level.addFreshEntity(cop);
            cop.startRiding(car, true);
        }
        car.brain = CarBrain.chase(player);
        car.siren(true);
        return true;
    }
}
