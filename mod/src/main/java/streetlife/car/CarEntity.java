package streetlife.car;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import streetlife.Registry;
import streetlife.person.PersonEntity;
import streetlife.police.Wanted;
import streetlife.story.Missions;

/**
 * An arcade car. The driver's side simulates it: the client of a player at the wheel, the server otherwise.
 */
public class CarEntity extends Entity {
    private static final EntityDataAccessor<Integer> TYPE = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEALTH = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> SIREN = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);

    private static final double GRAVITY = 0.08;

    // Controls, set by the player's client or by the brain.
    public float throttle;
    public float steer;
    public boolean handbrake;

    /** Server only: what an AI driver does. */
    public @Nullable CarBrain brain;
    private @Nullable UUID owner;
    private boolean keep;
    private int emptyTicks;
    private int burnTicks = -1;
    private int crashCooldown;
    private float yawSpeed;
    private double lastSpeed;
    private @Nullable Vec3 lastPos;
    /** Speed along the ground in blocks per tick, measured on every side. */
    public double measuredSpeed;
    // Client: wheels.
    public float wheelRot, wheelRotO, steerShown, steerShownO;

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYRot;

    public CarEntity(EntityType<? extends CarEntity> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    public static CarEntity spawn(ServerLevel level, CarType type, @Nullable Integer color, Vec3 pos, float yaw, List<String> tags) {
        CarEntity car = new CarEntity(Registry.CAR.get(), level);
        car.entityData.set(TYPE, type.ordinal());
        car.entityData.set(COLOR, color != null ? color : type.paint(level.random));
        car.entityData.set(HEALTH, (float) type.health);
        car.moveTo(pos.x, pos.y + 0.05, pos.z, yaw, 0);
        car.setYRot(yaw);
        car.yRotO = yaw;
        tags.forEach(car::addTag);
        level.addFreshEntity(car);
        return car;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(TYPE, CarType.SEDAN.ordinal());
        b.define(COLOR, 0xFFFFFF);
        b.define(HEALTH, 90F);
        b.define(SIREN, false);
    }

    public CarType type() {
        return CarType.values()[Mth.clamp(entityData.get(TYPE), 0, CarType.values().length - 1)];
    }

    public int color() {
        return entityData.get(COLOR);
    }

    public void paint(int color) {
        entityData.set(COLOR, color);
    }

    public float health() {
        return entityData.get(HEALTH);
    }

    public void repair() {
        entityData.set(HEALTH, (float) type().health);
        burnTicks = -1;
    }

    public boolean siren() {
        return entityData.get(SIREN);
    }

    public void siren(boolean on) {
        entityData.set(SIREN, on && type().police());
    }

    /** The horn; in a police car it switches the siren. */
    public void horn() {
        if (type().police()) siren(!siren());
        else level().playSound(null, blockPosition(), Registry.HORN.get(), SoundSource.NEUTRAL, 1.6F, type().hood > 1 ? 0.8F : 1);
    }

    public @Nullable UUID owner() {
        return owner;
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
    }

    /** The car stays in the world when nobody is near. */
    public void keep() {
        keep = true;
    }

    // --- riding ---

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof LivingEntity l ? l : null;
    }

    public @Nullable ServerPlayer playerDriver() {
        return getFirstPassenger() instanceof ServerPlayer p ? p : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < type().seats && burnTicks < 0;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || player.isPassenger()) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        return enter((ServerPlayer) player) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    /** Puts the player at the wheel. An NPC at the wheel is dragged out; with a player at the wheel, they ride along. */
    public boolean enter(ServerPlayer player) {
        if (isRemoved() || burnTicks >= 0 || !player.isAlive()) return false;
        LivingEntity driver = getControllingPassenger();
        boolean theft = false;
        if (driver instanceof PersonEntity) {
            if (measuredSpeed > 0.45) return false;
            for (Entity e : List.copyOf(getPassengers())) {
                if (e instanceof PersonEntity p) {
                    p.stopRiding();
                    p.carjacked(player);
                }
            }
            theft = true;
        } else if (driver == null && !player.getUUID().equals(owner)) {
            theft = !getTags().contains("free") && (owner != null || !getTags().contains("driven"));
        }
        brain = null;
        steer = throttle = 0;
        if (!player.startRiding(this)) return false;
        if (theft) Wanted.crime(player, type().police() ? Wanted.Crime.STEAL_POLICE_CAR : Wanted.Crime.STEAL_CAR, position());
        addTag("driven");
        keep = true;
        Missions.enteredCar(player, this);
        return true;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dim, float scale) {
        CarType t = type();
        int seat = Math.max(0, getPassengers().indexOf(passenger));
        float side = seat % 2 == 0 ? 0.42F : -0.42F;
        // The front seats sit behind the windscreen; negative z is the front in the type's measures.
        float front = -(t.cabinFrom + 0.75F);
        float z = seat < 2 ? front : front - 1.05F;
        // A rider's head ends 1.2 above this point: keep it under the roof.
        double y = Math.min(t.ground + 0.02, t.roof - 1.25);
        return new Vec3(side, y, z).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        if (hasPassenger(passenger)) {
            passenger.setYRot(passenger.getYRot() + yawSpeed);
            passenger.setYHeadRot(passenger.getYHeadRot() + yawSpeed);
            if (passenger instanceof LivingEntity l) {
                l.setYBodyRot(getYRot());
                if (!(l instanceof Player)) {
                    l.setYRot(getYRot());
                    l.setYHeadRot(getYRot());
                }
            }
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (double side : new double[] {1.6, -1.6}) {
            Vec3 off = new Vec3(side, 0, 0).yRot(-getYRot() * Mth.DEG_TO_RAD);
            for (double y : new double[] {0, 1, -1}) {
                Vec3 p = position().add(off).add(0, y, 0);
                if (level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(p))) return p;
            }
        }
        return new Vec3(getX(), getBoundingBox().maxY, getZ());
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (getPassengers().isEmpty()) {
            throttle = steer = 0;
            handbrake = false;
            if (!level().isClientSide) siren(false);
        }
    }

    // --- simulation ---

    @Override
    public void tick() {
        super.tick();
        tickLerp();
        yawSpeed = 0;
        if (isControlledByLocalInstance()) {
            if (!level().isClientSide && brain != null && getControllingPassenger() instanceof PersonEntity) brain.tick(this);
            drive();
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        measure();
        if (level() instanceof ServerLevel server) serverTick(server);
        else clientTick();
    }

    private void drive() {
        CarType t = type();
        boolean driven = isVehicle();
        Vec3 v = getDeltaMovement();
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
        double f = v.x * fwd.x + v.z * fwd.z;
        double s = v.x * side.x + v.z * side.z;
        boolean wet = isInWater();
        if (onGround() || wet) {
            float gas = driven ? throttle : 0;
            double top = t.speed * (wet ? 0.15 : 1) * (health() < t.health * 0.25F ? 0.6 : 1);
            if (gas > 0) f += f < 0 ? 0.06 : t.accel * gas * Math.max(0, 1 - f / top) * 1.6;
            else if (gas < 0) f -= f > 0.02 ? 0.055 : t.accel * Math.max(0, 1 + f / (top * 0.35));
            else f *= driven ? 0.985 : 0.93;
            if (handbrake) f *= 0.965;
            if (Math.abs(f) < 0.004 && gas == 0) f = 0;
            f = Mth.clamp(f, -top * 0.35, Math.max(top, f * 0.98));
            s *= 1 - (handbrake ? t.grip * 0.35 : t.grip * 1.8);
            if (driven && Math.abs(f) > 0.01) {
                // Steering bites at low speed and eases off at high speed.
                double bite = Mth.clamp(Math.abs(f) / 0.25, 0, 1) * (1 - 0.55 * Mth.clamp(Math.abs(f) / 1.6, 0, 1));
                yawSpeed = (float) (steer * bite * (handbrake ? 6.6 : 4.6) * Math.signum(f));
                setYRot(getYRot() + yawSpeed);
            }
        }
        Vec3 nf = Vec3.directionFromRotation(0, getYRot());
        // Part of the old heading's speed turns into a slide.
        double keepF = f, slide = s;
        if (yawSpeed != 0) slide -= Math.sin(yawSpeed * Mth.DEG_TO_RAD) * f * (handbrake ? 0.9 : 0.35);
        Vec3 ns = new Vec3(-nf.z, 0, nf.x);
        double y = wet ? Math.max(v.y * 0.8 + 0.03, -0.1) : v.y - GRAVITY;
        setDeltaMovement(nf.x * keepF + ns.x * slide, y, nf.z * keepF + ns.z * slide);
        double before = getDeltaMovement().horizontalDistance();
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision && before > 0.1) {
            Vec3 now = getDeltaMovement();
            setDeltaMovement(now.x * 0.5, now.y, now.z * 0.5);
        }
        if (onGround()) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
    }

    private void measure() {
        Vec3 p = position();
        lastSpeed = measuredSpeed;
        double now = lastPos == null ? 0 : p.subtract(lastPos).horizontalDistance();
        if (now > 4) now = 0; // a teleport
        lastPos = p;
        // A player's car moves on the server when packets arrive, so its speed there is an average.
        boolean remote = !level().isClientSide && playerDriver() != null;
        measuredSpeed = remote ? measuredSpeed * 0.7 + now * 0.3 : now;
        double force = lastSpeed - now;
        if (remote || force <= 0.38 || !isVehicle() || !isControlledByLocalInstance()) return;
        if (level().isClientSide) net.neoforged.neoforge.network.PacketDistributor.sendToServer(new streetlife.net.Net.Crash((float) force));
        else crash((float) force);
    }

    /** The car hit something hard. */
    public void crash(float force) {
        if (crashCooldown > 0 || !(force > 0.3F)) return;
        crashCooldown = 12;
        force = Math.min(force, 2);
        level().playSound(null, blockPosition(), Registry.CRASH.get(), SoundSource.NEUTRAL, 0.5F + force, 0.9F + random.nextFloat() * 0.2F);
        damage(force * 16, getControllingPassenger());
    }

    private void serverTick(ServerLevel level) {
        if (crashCooldown > 0) crashCooldown--;
        if (measuredSpeed > 0.22) hitThings(level);
        float h = health();
        if (h < type().health * 0.35F && tickCount % 4 == 0) {
            Vec3 hood = position().add(Vec3.directionFromRotation(0, getYRot()).scale(type().length * 0.38)).add(0, type().hood + 0.1, 0);
            level.sendParticles(h < type().health * 0.15F ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, hood.x, hood.y, hood.z, 2, 0.2, 0.05, 0.2, 0.01);
        }
        if (burnTicks >= 0) {
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1, getZ(), 6, 0.7, 0.4, 0.7, 0.02);
            if (--burnTicks < 0) explode(level);
            return;
        }
        if (isVehicle()) {
            emptyTicks = 0;
            // Traffic that left the neighbourhood is taken off the road.
            if (tickCount % 40 == 0 && getFirstPassenger() instanceof PersonEntity && !Missions.isMissionEntity(this) && level.getNearestPlayer(this, 140) == null) {
                List.copyOf(getPassengers()).forEach(Entity::discard);
                discard();
            }
        } else if (tickCount % 20 == 0) {
            emptyTicks += 20;
            boolean mission = Missions.isMissionEntity(this);
            Player near = level.getNearestPlayer(this, keep ? 160 : 110);
            if (!mission && near == null && emptyTicks > (keep ? 2400 : 200)) discard();
        }
        if (getY() < level.getMinBuildHeight() - 16) discard();
        Missions.carTick(level, this);
    }

    private void hitThings(ServerLevel level) {
        LivingEntity driver = getControllingPassenger();
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        AABB box = getBoundingBox().inflate(0.25, 0, 0.25).expandTowards(fwd.scale(measuredSpeed + 0.6));
        for (Entity e : level.getEntities(this, box, EntitySelector.LIVING_ENTITY_STILL_ALIVE)) {
            if (e.getVehicle() != null || e == driver || !(e instanceof LivingEntity l)) continue;
            if (l instanceof PersonEntity p && p.isStoryNpc()) continue;
            if (l.invulnerableTime > 10) continue;
            DamageSource src = Registry.damage(level, Registry.RUN_OVER, this, driver);
            Vec3 push = fwd.scale(measuredSpeed * 1.4).add(0, 0.25 + measuredSpeed * 0.25, 0);
            l.hurt(src, (float) (measuredSpeed * 20));
            l.setDeltaMovement(push);
            l.hurtMarked = true;
            level.playSound(null, l.blockPosition(), Registry.CRASH.get(), SoundSource.NEUTRAL, 0.35F, 1.5F);
        }
    }

    private void clientTick() {
        wheelRotO = wheelRot;
        steerShownO = steerShown;
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        double dir = (getX() - xo) * fwd.x + (getZ() - zo) * fwd.z;
        wheelRot += (float) (dir / 0.36);
        float want = isControlledByLocalInstance() ? steer : Mth.clamp(Mth.wrapDegrees(getYRot() - yRotO) / 4F, -1, 1);
        steerShown += (want - steerShown) * 0.35F;
    }

    private void tickLerp() {
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps, lerpX, lerpY, lerpZ, lerpYRot, 0);
            lerpSteps--;
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYRot = yRot;
        lerpSteps = 3;
    }

    @Override
    public double lerpTargetX() {
        return lerpSteps > 0 ? lerpX : getX();
    }

    @Override
    public double lerpTargetY() {
        return lerpSteps > 0 ? lerpY : getY();
    }

    @Override
    public double lerpTargetZ() {
        return lerpSteps > 0 ? lerpZ : getZ();
    }

    @Override
    public float lerpTargetYRot() {
        return lerpSteps > 0 ? (float) lerpYRot : getYRot();
    }

    // --- damage ---

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || isInvulnerableTo(source)) return false;
        if (source.is(DamageTypes.FALL) || source.is(DamageTypes.IN_WALL)) return false;
        LivingEntity by = source.getEntity() instanceof LivingEntity l ? l : null;
        if (by != null && getPassengers().contains(by) && !source.is(Registry.CAR_CRASH)) return false;
        damage(amount * (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) ? 3 : 1), by);
        if (by instanceof ServerPlayer p && isVehicle()) Wanted.crime(p, Wanted.Crime.GUNFIRE, position());
        if (by != null && brain != null) brain.alarm(this);
        return true;
    }

    /** Takes damage; a car without health burns for three seconds and blows up. */
    public void damage(float amount, @Nullable LivingEntity by) {
        if (burnTicks >= 0) return;
        float h = Math.max(0, health() - amount);
        entityData.set(HEALTH, h);
        if (by instanceof ServerPlayer p) lastHitBy = p.getUUID();
        if (h <= 0) burnTicks = 60;
    }

    private @Nullable UUID lastHitBy;

    private void explode(ServerLevel level) {
        List<Entity> riders = List.copyOf(getPassengers());
        ServerPlayer by = lastHitBy == null ? null : level.getServer().getPlayerList().getPlayer(lastHitBy);
        ejectPassengers();
        Missions.carDestroyed(level, this);
        discard();
        level.explode(this, Registry.damage(level, Registry.CAR_CRASH, this, by), null, getX(), getY() + 0.6, getZ(), 3.2F, false, Level.ExplosionInteraction.NONE);
        for (Entity e : riders) e.hurt(Registry.damage(level, Registry.CAR_CRASH, this, by), 40);
    }

    // --- entity basics ---

    @Override
    public float maxUpStep() {
        return 1.05F;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return (other.canBeCollidedWith() || other.isPushable()) && !isPassengerOfSameVehicle(other) && !(other instanceof LivingEntity);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource source) {
        if (!level().isClientSide && dist > 6) damage((dist - 6) * 5, null);
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.5, 1.5, 2.5);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(TYPE, CarType.byId(tag.getString("car")).ordinal());
        entityData.set(COLOR, tag.contains("color") ? tag.getInt("color") : type().paint(random));
        entityData.set(HEALTH, tag.contains("health") ? tag.getFloat("health") : type().health);
        if (tag.hasUUID("owner")) owner = tag.getUUID("owner");
        keep = tag.getBoolean("keep");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("car", type().id());
        tag.putInt("color", color());
        tag.putFloat("health", health());
        if (owner != null) tag.putUUID("owner", owner);
        tag.putBoolean("keep", keep);
    }

    /** Traffic and mission cars are put back by the city; only cars a player used are saved. */
    @Override
    public boolean shouldBeSaved() {
        return keep && !Missions.isMissionEntity(this) && !(getFirstPassenger() instanceof PersonEntity) && super.shouldBeSaved();
    }
}
