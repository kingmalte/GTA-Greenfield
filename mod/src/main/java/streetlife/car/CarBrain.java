package streetlife.car;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.person.PersonEntity;
import streetlife.story.Missions;

/** Drives a car: along a route (traffic, getaways) or after a player (police). */
public final class CarBrain {
    private final @Nullable CityData.Route route;
    private final @Nullable UUID chase;
    private final double cruise;
    private int next;
    private int stuck;
    private int reverse;
    private int alarm;
    private int waited;

    private CarBrain(@Nullable CityData.Route route, int next, double cruise, @Nullable UUID chase) {
        this.route = route;
        this.next = next;
        this.cruise = cruise;
        this.chase = chase;
    }

    public static CarBrain route(CityData.Route route, int next, double speed) {
        return new CarBrain(route, next, speed, null);
    }

    public static CarBrain chase(ServerPlayer player) {
        return new CarBrain(null, 0, 1.25, player.getUUID());
    }

    /** Scared drivers drive faster and brake for nobody. */
    public void alarm(CarEntity car) {
        alarm = 200;
    }

    public void tick(CarEntity car) {
        if (alarm > 0) alarm--;
        if (chase != null) chase(car);
        else followRoute(car);
        unstick(car);
    }

    private void followRoute(CarEntity car) {
        if (next >= route.size() && !route.loop()) {
            car.throttle = car.measuredSpeed > 0.05 ? -1 : 0;
            car.steer = 0;
            Missions.routeDone((ServerLevel) car.level(), car);
            return;
        }
        Vec3 target = route.point(next);
        double dx = target.x - car.getX(), dz = target.z - car.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double speed = alarm > 0 ? Math.max(cruise, 0.9) : cruise;
        if (dist < 4 + speed * 5) {
            next++;
            return;
        }
        float off = steerTo(car, dx, dz);
        // Slow down before a corner.
        Vec3 after = route.point(next + 1);
        double bend = angle(dx, dz, after.x - target.x, after.z - target.z);
        double want = speed;
        if (dist < 26 && bend > 25) want = Math.min(want, 0.32 + dist * 0.012);
        if (Math.abs(off) > 35) want = Math.min(want, 0.3);
        if (alarm == 0 && blocked(car)) want = 0;
        pedals(car, want);
    }

    private void chase(CarEntity car) {
        ServerPlayer p = car.getServer().getPlayerList().getPlayer(chase);
        if (p == null || p.level() != car.level() || PlayerState.of(p).lastStars == 0) {
            car.siren(false);
            car.throttle = 0;
            if (car.measuredSpeed < 0.1) unload(car);
            return;
        }
        double dx = p.getX() + p.getDeltaMovement().x * 8 - car.getX(), dz = p.getZ() + p.getDeltaMovement().z * 8 - car.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        CarEntity theirs = p.getVehicle() instanceof CarEntity c ? c : null;
        if (theirs == null && dist < 13 || theirs != null && theirs.measuredSpeed < 0.06 && dist < 9) {
            car.steer = 0;
            car.throttle = car.measuredSpeed > 0.05 ? -1 : 0;
            if (car.measuredSpeed < 0.12) unload(car);
            return;
        }
        float off = steerTo(car, dx, dz);
        double want = Math.abs(off) > 60 ? 0.3 : Math.abs(off) > 25 ? 0.7 : cruise;
        if (theirs == null) want = Math.min(want, 0.25 + dist * 0.03);
        pedals(car, want);
        // Lost on the way: leave the car, the pursuit sends another one.
        if (dist > 150) car.discard();
    }

    /** Everybody out; the officers go on on foot. */
    private static void unload(CarEntity car) {
        for (Entity e : java.util.List.copyOf(car.getPassengers())) if (e instanceof PersonEntity) e.stopRiding();
        car.brain = null;
    }

    private static float steerTo(CarEntity car, double dx, double dz) {
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        float off = Mth.wrapDegrees(yaw - car.getYRot());
        car.steer = Mth.clamp(off / 18F, -1, 1);
        return off;
    }

    private static void pedals(CarEntity car, double want) {
        double v = car.measuredSpeed;
        car.throttle = v < want - 0.03 ? 1 : v > want + 0.06 ? -1 : want == 0 ? (v > 0.02 ? -1 : 0) : 0.25F;
        car.handbrake = false;
    }

    private static double angle(double ax, double az, double bx, double bz) {
        double la = Math.hypot(ax, az), lb = Math.hypot(bx, bz);
        if (la < 1e-3 || lb < 1e-3) return 0;
        return Math.toDegrees(Math.acos(Mth.clamp((ax * bx + az * bz) / (la * lb), -1, 1)));
    }

    private boolean blocked(CarEntity car) {
        Vec3 fwd = Vec3.directionFromRotation(0, car.getYRot());
        double reach = 4 + car.measuredSpeed * 12;
        AABB box = AABB.ofSize(car.position().add(fwd.scale(2.2 + reach / 2)).add(0, 1, 0), 2 + Math.abs(fwd.x) * reach, 2, 2 + Math.abs(fwd.z) * reach);
        for (Entity e : car.level().getEntities(car, box, e -> e instanceof CarEntity || e instanceof LivingEntity && e.getVehicle() == null)) {
            Vec3 d = e.position().subtract(car.position());
            double along = d.x * fwd.x + d.z * fwd.z, side = Math.abs(d.x * -fwd.z + d.z * fwd.x);
            if (along > 0 && side < (e instanceof CarEntity ? 1.9 : 1.4)) {
                // After ten seconds, drivers lose their patience with a parked car, not with people.
                if (++waited > 200 && e instanceof CarEntity) return waited % 60 > 30;
                return true;
            }
        }
        waited = 0;
        return false;
    }

    private void unstick(CarEntity car) {
        if (reverse > 0) {
            reverse--;
            car.throttle = -1;
            car.steer = -car.steer;
            return;
        }
        if (car.throttle > 0.5F && car.measuredSpeed < 0.03) {
            if (++stuck > 40) {
                stuck = 0;
                reverse = 25;
                if (chase != null && car.getRandom().nextBoolean()) unload(car);
            }
        } else stuck = Math.max(0, stuck - 2);
    }
}
