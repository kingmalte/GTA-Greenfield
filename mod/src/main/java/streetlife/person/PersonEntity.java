package streetlife.person;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import streetlife.Registry;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.net.Net;
import streetlife.police.Wanted;
import streetlife.story.Missions;

/** Everybody in the city: civilians, police, gangs, clerks and story characters. The entity type says who. */
public class PersonEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> SKIN = SynchedEntityData.defineId(PersonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> AIMING = SynchedEntityData.defineId(PersonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HANDS_UP = SynchedEntityData.defineId(PersonEntity.class, EntityDataSerializers.BOOLEAN);

    public static final List<String> CIVILIAN_SKINS = List.of("civ_1", "civ_2", "civ_3", "civ_4", "civ_5", "civ_6", "civ_7", "civ_8", "civ_9", "civ_10");

    /** The clerk's shop, or null. */
    public @Nullable String shop;
    /** Police: the player this officer was sent for. */
    public @Nullable UUID wantedPlayer;
    private @Nullable Vec3 post;
    private float postYaw;
    private int scared;
    private @Nullable Vec3 scaredOf;
    private int handsUp;
    private int idle;

    public PersonEntity(EntityType<? extends PersonEntity> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation g) g.setCanOpenDoors(true);
        setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.DOOR_WOOD_CLOSED, 0);
        for (EquipmentSlot s : EquipmentSlot.values()) setDropChance(s, 0);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.STEP_HEIGHT, 1);
    }

    public static PersonEntity create(EntityType<PersonEntity> type, ServerLevel level, Vec3 pos, float yaw, String skin, @Nullable String gun) {
        PersonEntity p = new PersonEntity(type, level);
        p.moveTo(pos.x, pos.y, pos.z, yaw, 0);
        p.setYHeadRot(yaw);
        p.setYBodyRot(yaw);
        p.setSkin(skin);
        if (p.isSwat()) p.health(36);
        else if (p.isCop()) p.health(24);
        if (gun != null && !gun.isEmpty()) p.setItemSlot(EquipmentSlot.MAINHAND, Guns.gun(gun, level.registryAccess()));
        return p;
    }

    public void health(double max) {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(max);
        setHealth((float) max);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(SKIN, "civ_1");
        b.define(AIMING, false);
        b.define(HANDS_UP, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (getType() == Registry.NPC.get()) {
            goalSelector.addGoal(2, new PostGoal());
            goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
            return;
        }
        goalSelector.addGoal(1, new HandsUpGoal());
        goalSelector.addGoal(2, new PanicFromGoal());
        goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        if (getType() != Registry.CIVILIAN.get()) {
            goalSelector.addGoal(4, new GunGoal(this, 26));
            goalSelector.addGoal(5, new ArrestGoal());
            goalSelector.addGoal(6, new MeleeAttackGoal(this, 1.25, true));
        }
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.72, 0.02F));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 7));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
    }

    // --- who is it ---

    public boolean isCop() {
        return getType() == Registry.COP.get() || isSwat();
    }

    public boolean isSwat() {
        return getType() == Registry.SWAT.get();
    }

    public boolean isGangster() {
        return getType() == Registry.GANGSTER.get();
    }

    public boolean isCivilian() {
        return getType() == Registry.CIVILIAN.get();
    }

    public boolean isStoryNpc() {
        return getType() == Registry.NPC.get();
    }

    public String skin() {
        return entityData.get(SKIN);
    }

    public void setSkin(String skin) {
        entityData.set(SKIN, skin);
    }

    public boolean aiming() {
        return entityData.get(AIMING);
    }

    public void setAiming(boolean aiming) {
        entityData.set(AIMING, aiming);
    }

    public boolean handsUp() {
        return entityData.get(HANDS_UP);
    }

    public float spread() {
        return isSwat() ? 3.2F : isCop() ? 5F : 6F;
    }

    public void setPost(Vec3 pos, float yaw) {
        post = pos;
        postYaw = yaw;
    }

    // --- fear and crime ---

    public void scare(Vec3 from, int ticks) {
        if (!isCivilian()) return;
        scared = Math.max(scared, ticks);
        scaredOf = from;
    }

    public void raiseHands(int ticks) {
        handsUp = ticks;
        entityData.set(HANDS_UP, true);
    }

    /** Dragged out of a car. One in four fights back with fists, the others run. */
    public void carjacked(ServerPlayer thief) {
        if (isCivilian()) scare(thief.position(), 260);
        else setTarget(thief);
    }

    /** Whether a gun may be used on the target: at one star, police only arrests. */
    boolean mayShoot(LivingEntity t) {
        if (!isCop() || !(t instanceof ServerPlayer p)) return true;
        PlayerState s = PlayerState.of(p);
        return s.lastStars >= 2 && s.graceTicks <= 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isStoryNpc() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (source.getEntity() instanceof PersonEntity other && other != this && friendly(other)) return false;
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) {
            if (source.getEntity() instanceof ServerPlayer p) {
                if (isGangster() && Missions.isMissionEntity(this)) { /* nobody calls the police */ }
                else if (isDeadOrDying()) Wanted.crime(p, isSwat() || isCop() ? Wanted.Crime.KILL_COP : isGangster() ? Wanted.Crime.KILL_GANGSTER : Wanted.Crime.KILL_CIVILIAN, position());
                else Wanted.crime(p, isCop() ? Wanted.Crime.HURT_COP : isGangster() ? Wanted.Crime.GUNFIRE : Wanted.Crime.HURT_CIVILIAN, position());
                if (!isCivilian() && !p.isCreative()) setTarget(p);
            }
            if (source.getSourcePosition() != null) scare(source.getSourcePosition(), 300);
            // Shot at the wheel or in the back seat: get out and act.
            if (!isCivilian() && getVehicle() != null && getHealth() < getMaxHealth() * 0.5F) stopRiding();
        }
        return hit;
    }

    private boolean friendly(PersonEntity o) {
        return isCop() && o.isCop() || isGangster() && o.isGangster() || isCivilian() && o.isCivilian();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            Missions.personDied(level, this);
            if (!isStoryNpc() && source.getEntity() instanceof ServerPlayer && !Missions.isMissionEntity(this)) {
                int cash = isGangster() ? 40 + random.nextInt(120) : isCop() ? 20 + random.nextInt(60) : 5 + random.nextInt(55);
                Missions.dropCash(level, position(), cash);
            }
        }
    }

    // --- every tick ---

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
        if (level().isClientSide) return;
        if (scared > 0) scared--;
        if (handsUp > 0 && --handsUp == 0) entityData.set(HANDS_UP, false);
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || t instanceof Player p && (p.isCreative() || p.isSpectator()))) setTarget(null);
        if (tickCount % 20 == 0) cityTick();
    }

    private void cityTick() {
        if (isStoryNpc() || Missions.isMissionEntity(this)) return;
        if (isCop() && wantedPlayer != null && level().getServer().getPlayerList().getPlayer(wantedPlayer) instanceof ServerPlayer p) {
            if (PlayerState.of(p).lastStars > 0) {
                idle = 0;
                if (getTarget() == null && p.level() == level() && !p.isCreative()) setTarget(p);
                return;
            }
            if (getTarget() == p) setTarget(null);
        }
        idle++;
        Player near = level().getNearestPlayer(this, isCivilian() ? 80 : 48);
        if (near == null && !(getVehicle() instanceof streetlife.car.CarEntity) || idle > 60 && isCop()) discard();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (shop == null || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer p) {
            CityData.Shop s = CityData.SHOPS.get(shop);
            if (s == null) return InteractionResult.FAIL;
            if (p.isShiftKeyDown() && Guns.holdsGun(p) && s.robbable()) Missions.robShop(p, this);
            else if (handsUp <= 0) Net.openShop(p, shop, s, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // --- basics ---

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    /** The city puts people back; none of them is kept in the world file. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return !isStoryNpc() && super.isPushable();
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(state.getSoundType(level(), pos, this).getStepSound(), 0.08F, 1);
    }

    @Override
    public Component getName() {
        return hasCustomName() ? super.getName() : getType().getDescription();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("skin", skin());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("skin")) setSkin(tag.getString("skin"));
    }

    @Override
    public ItemStack getPickResult() {
        return ItemStack.EMPTY;
    }

    // --- goals ---

    private final class HandsUpGoal extends Goal {
        HandsUpGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return handsUp > 0;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }
    }

    private final class PanicFromGoal extends Goal {
        PanicFromGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return scared > 0 && scaredOf != null && !isPassenger();
        }

        @Override
        public void tick() {
            if (!getNavigation().isDone()) return;
            Vec3 p = DefaultRandomPos.getPosAway(PersonEntity.this, 18, 5, scaredOf);
            if (p == null) p = DefaultRandomPos.getPos(PersonEntity.this, 12, 4);
            if (p != null) getNavigation().moveTo(p.x, p.y, p.z, 1.45);
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    /** One star: walk up to the player; {@link Wanted} does the arrest when an officer is close. */
    private final class ArrestGoal extends Goal {
        private int repath;

        ArrestGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return isCop() && getTarget() instanceof ServerPlayer p && !mayShoot(p);
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30, 30);
            if (distanceToSqr(t) < 2.5) getNavigation().stop();
            else if (--repath <= 0) {
                repath = 8;
                getNavigation().moveTo(t, 1.3);
            }
        }
    }

    /** Story characters go back to where they stand. */
    private final class PostGoal extends Goal {
        @Override
        public boolean canUse() {
            return post != null && distanceToSqr(post) > 0.6;
        }

        @Override
        public void tick() {
            if (distanceToSqr(post) > 400) moveTo(post.x, post.y, post.z, postYaw, 0);
            else getNavigation().moveTo(post.x, post.y, post.z, 0.9);
        }
    }
}
