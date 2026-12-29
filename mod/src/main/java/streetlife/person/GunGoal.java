package streetlife.person;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

/** Keeps a distance to the target, moves about and fires in bursts. */
public final class GunGoal extends Goal {
    private final PersonEntity mob;
    private final double range;
    private int seen, repath, burst, pause, reload;

    public GunGoal(PersonEntity mob, double range) {
        this.mob = mob;
        this.range = range;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() && mob.mayShoot(t) && Guns.holdsGun(mob);
    }

    @Override
    public void start() {
        Guns.draw(mob);
        mob.setAiming(true);
        pause = 14 + mob.getRandom().nextInt(16);
    }

    @Override
    public void stop() {
        mob.setAiming(false);
        mob.getNavigation().stop();
        seen = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null) return;
        boolean sees = mob.getSensing().hasLineOfSight(t);
        seen = sees ? Math.min(seen + 1, 60) : Math.max(seen - 1, 0);
        double dist = mob.distanceTo(t);
        mob.getLookControl().setLookAt(t, 40, 40);
        if (--repath <= 0) {
            repath = 12 + mob.getRandom().nextInt(14);
            if (!sees || dist > range) mob.getNavigation().moveTo(t, 1.15);
            else {
                Vec3 p = dist < 5 ? DefaultRandomPos.getPosAway(mob, 8, 3, t.position())
                        : mob.getRandom().nextInt(3) == 0 ? DefaultRandomPos.getPos(mob, 7, 3) : null;
                if (p != null) mob.getNavigation().moveTo(p.x, p.y, p.z, 1);
                else mob.getNavigation().stop();
            }
        }
        if (reload > 0) {
            reload--;
            return;
        }
        if (pause > 0) {
            pause--;
            return;
        }
        if (!sees || seen < 6 || dist > range * 1.5) return;
        if (burst <= 0) burst = 2 + mob.getRandom().nextInt(4);
        boolean moving = t.getDeltaMovement().horizontalDistanceSqr() > 0.02 || t.isPassenger();
        float spread = (float) (mob.spread() * (moving ? 1.7 : 1) * (dist > 20 ? 1.3 : 1));
        if (Guns.rounds(mob.getMainHandItem()) == 0) reload = 45;
        if (Guns.shoot(mob, t, spread) && --burst <= 0) pause = 16 + mob.getRandom().nextInt(22);
    }
}
