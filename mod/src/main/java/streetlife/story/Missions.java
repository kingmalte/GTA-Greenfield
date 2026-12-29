package streetlife.story;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import streetlife.Registry;
import streetlife.car.CarBrain;
import streetlife.car.CarEntity;
import streetlife.car.CarType;
import streetlife.city.Ground;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.data.WorldState;
import streetlife.person.PersonEntity;
import streetlife.police.Wanted;

/**
 * Building blocks for missions. A story orders them with {@code /streetlife order ...}; each reports back with a
 * custom trigger: {@code streetlife:cleared/<tag>}, {@code entered/}, {@code delivered/}, {@code destroyed/},
 * {@code escaped/}, {@code held/} and {@code timeout/<tag>}.
 */
public final class Missions {
    public static final String TAG = "streetlife_mission";
    private static final double NEAR = 88;

    /** Living entities of each order. */
    private static final Map<String, List<Entity>> LIVE = new HashMap<>();
    private static final Set<String> SPAWNED_ONCE = new HashSet<>();
    private static final Map<String, Integer> HOLD_TICKS = new HashMap<>();
    /** Robbed shops: when they can be robbed again. */
    private static final Map<String, Long> ROBBED = new HashMap<>();
    private static final Map<ServerPlayer, Robbery> ROBBERIES = new HashMap<>();

    private record Robbery(PersonEntity clerk, String shop, long until) {}

    /** What the HUD shows for a hold or a robbery. */
    public record Progress(String label, float value) {}

    private Missions() {}

    public static void reset() {
        LIVE.clear();
        SPAWNED_ONCE.clear();
        HOLD_TICKS.clear();
        ROBBED.clear();
        ROBBERIES.clear();
    }

    public static boolean isMissionEntity(Entity e) {
        return e.getTags().contains(TAG);
    }

    // --- orders ---

    public static void order(MinecraftServer server, String tag, SpawnOrder order) {
        clear(server, tag, true);
        WorldState w = WorldState.of(server);
        w.orders.put(tag, order);
        w.setDirty();
    }

    /** Removes orders and what they spawned: one tag, or every tag that starts with it. */
    public static int clear(MinecraftServer server, String tag, boolean exact) {
        WorldState w = WorldState.of(server);
        List<String> hit = w.orders.keySet().stream().filter(k -> exact ? k.equals(tag) : k.startsWith(tag)).toList();
        Set<String> all = new HashSet<>(hit);
        LIVE.keySet().stream().filter(k -> exact ? k.equals(tag) : k.startsWith(tag)).forEach(all::add);
        for (String k : all) {
            w.orders.remove(k);
            SPAWNED_ONCE.remove(k);
            HOLD_TICKS.remove(k);
            for (Entity e : LIVE.getOrDefault(k, List.of())) {
                // A car the player sits in stays theirs.
                if (e instanceof CarEntity c && c.playerDriver() != null) c.removeTag(TAG);
                else {
                    e.ejectPassengers();
                    e.discard();
                }
            }
            LIVE.remove(k);
        }
        if (!all.isEmpty()) w.setDirty();
        return all.size();
    }

    public static void tick(ServerLevel level) {
        WorldState w = WorldState.of(level.getServer());
        long now = level.getGameTime();
        tickRobberies(level, now);
        if (w.orders.isEmpty()) return;
        for (var e : List.copyOf(w.orders.entrySet())) {
            String tag = e.getKey();
            SpawnOrder o = e.getValue();
            if (o.kind().equals("hold")) {
                hold(level, w, tag, o);
                continue;
            }
            if (o.kind().equals("timer")) {
                timer(level, w, tag, o);
                continue;
            }
            if (now % 10 != 0) continue;
            List<Entity> live = LIVE.computeIfAbsent(tag, k -> new ArrayList<>());
            live.removeIf(Entity::isRemoved);
            if (!live.isEmpty()) continue;
            if (o.route().isPresent() && SPAWNED_ONCE.contains(tag)) {
                escaped(level, tag);
                continue;
            }
            if (!Ground.loaded(level, o.pos()) || level.getNearestPlayer(o.pos().x, o.pos().y, o.pos().z, NEAR, false) == null) continue;
            if (o.kind().equals("squad")) squad(level, tag, o, live);
            else car(level, tag, o, live);
            SPAWNED_ONCE.add(tag);
        }
    }

    private static void squad(ServerLevel level, String tag, SpawnOrder o, List<Entity> live) {
        EntityType<PersonEntity> type = switch (o.what()) {
            case "cop" -> Registry.COP.get();
            case "swat" -> Registry.SWAT.get();
            case "civilian" -> Registry.CIVILIAN.get();
            default -> Registry.GANGSTER.get();
        };
        String[] skins = o.skin().split(",");
        String[] guns = o.gun().split(",");
        for (int i = 0; i < o.left(); i++) {
            Vec3 at = place(level, o.pos(), o.size());
            String gun = guns[i % guns.length];
            PersonEntity p = PersonEntity.create(type, level, at, level.random.nextFloat() * 360, skins[i % skins.length], gun.equals("-") ? null : gun);
            if (o.health() > 0) p.health(o.health());
            p.addTag(TAG);
            p.addTag(tag);
            p.setPersistenceRequired();
            level.addFreshEntity(p);
            live.add(p);
        }
    }

    /** A free spot within the spread, on the same level as the centre if possible. */
    private static Vec3 place(ServerLevel level, Vec3 centre, double spread) {
        Vec3 base = Ground.at(level, centre);
        for (int i = 0; i < 12; i++) {
            Vec3 p = centre.add((level.random.nextDouble() * 2 - 1) * spread, 0, (level.random.nextDouble() * 2 - 1) * spread);
            if (!Ground.loaded(level, p)) continue;
            Vec3 g = Ground.at(level, p.x, base.y, p.z);
            if (Math.abs(g.y - base.y) <= 3 && level.noCollision(Registry.GANGSTER.get().getSpawnAABB(g.x, g.y + 0.01, g.z))) return g;
        }
        return base;
    }

    private static void car(ServerLevel level, String tag, SpawnOrder o, List<Entity> live) {
        CarEntity car = CarEntity.spawn(level, CarType.byId(o.what()), null, Ground.at(level, o.pos()), o.yaw(), List.of(TAG, tag, "free"));
        live.add(car);
        CityData.Route route = o.route().map(CityData.ROUTES::get).orElse(null);
        if (route == null) return;
        for (int i = 0; i < 2; i++) {
            PersonEntity p = PersonEntity.create(Registry.GANGSTER.get(), level, car.position(), o.yaw(), i == 0 ? "gang_1" : "gang_2", o.gun().equals("-") ? null : o.gun());
            p.addTag(TAG);
            level.addFreshEntity(p);
            p.startRiding(car, true);
        }
        car.brain = CarBrain.route(route, 0, route.speed());
    }

    private static void hold(ServerLevel level, WorldState w, String tag, SpawnOrder o) {
        double r2 = o.size() * o.size();
        boolean inside = level.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && p.position().subtract(o.pos()).horizontalDistanceSqr() < r2 && Math.abs(p.getY() - o.pos().y) < 14);
        int t = HOLD_TICKS.getOrDefault(tag, 0);
        t = inside ? t + 1 : Math.max(0, t - 2);
        HOLD_TICKS.put(tag, t);
        if (t < o.left() * 20) return;
        HOLD_TICKS.remove(tag);
        w.orders.remove(tag);
        w.setDirty();
        report(level, o.pos(), "held/" + tag);
    }

    private static void timer(ServerLevel level, WorldState w, String tag, SpawnOrder o) {
        int t = HOLD_TICKS.merge(tag, 1, Integer::sum);
        if (t < o.left() * 20) return;
        HOLD_TICKS.remove(tag);
        w.orders.remove(tag);
        w.setDirty();
        for (ServerPlayer p : level.players()) StoryBridge.fire(p, "streetlife:timeout/" + tag);
    }

    /** The hold, timer or robbery the player is busy with, for the HUD. */
    public static @Nullable Progress progress(ServerPlayer player) {
        Robbery r = ROBBERIES.get(player);
        if (r != null) return new Progress("streetlife.hold.robbery", 1 - (r.until - player.level().getGameTime()) / 160F);
        WorldState w = WorldState.of(player.server);
        for (var e : w.orders.entrySet()) {
            SpawnOrder o = e.getValue();
            if (o.kind().equals("timer")) {
                int left = o.left() - HOLD_TICKS.getOrDefault(e.getKey(), 0) / 20;
                return new Progress(o.what() + "|" + String.format("%d:%02d", left / 60, left % 60), left / (float) o.left());
            }
            if (!o.kind().equals("hold") || player.position().subtract(o.pos()).horizontalDistanceSqr() > o.size() * o.size()) continue;
            return new Progress(o.what(), HOLD_TICKS.getOrDefault(e.getKey(), 0) / (o.left() * 20F));
        }
        return null;
    }

    /** Fires a trigger for the players near the place, or for everyone when nobody is. */
    private static void report(ServerLevel level, Vec3 where, String trigger) {
        List<ServerPlayer> near = level.players().stream().filter(p -> p.position().distanceToSqr(where) < 160 * 160).toList();
        for (ServerPlayer p : near.isEmpty() ? level.players() : near) StoryBridge.fire(p, "streetlife:" + trigger);
    }

    private static @Nullable String orderOf(WorldState w, Entity e) {
        for (String t : e.getTags()) if (w.orders.containsKey(t)) return t;
        return null;
    }

    // --- what entities report ---

    public static void personDied(ServerLevel level, PersonEntity p) {
        if (!isMissionEntity(p)) return;
        WorldState w = WorldState.of(level.getServer());
        String tag = orderOf(w, p);
        if (tag == null) return;
        SpawnOrder o = w.orders.get(tag);
        if (!o.kind().equals("squad")) return;
        if (o.left() > 1) w.orders.put(tag, o.withLeft(o.left() - 1));
        else {
            w.orders.remove(tag);
            LIVE.remove(tag);
            SPAWNED_ONCE.remove(tag);
            report(level, p.position(), "cleared/" + tag);
        }
        w.setDirty();
    }

    public static void enteredCar(ServerPlayer player, CarEntity car) {
        if (!isMissionEntity(car)) return;
        String tag = orderOf(WorldState.of(player.server), car);
        if (tag != null) StoryBridge.fire(player, "streetlife:entered/" + tag);
    }

    public static void carTick(ServerLevel level, CarEntity car) {
        if (car.tickCount % 5 != 0 || !isMissionEntity(car)) return;
        ServerPlayer driver = car.playerDriver();
        if (driver == null) return;
        WorldState w = WorldState.of(level.getServer());
        String tag = orderOf(w, car);
        if (tag == null) return;
        SpawnOrder o = w.orders.get(tag);
        if (o.goal().isEmpty() || car.measuredSpeed > 0.15 || car.position().subtract(o.goal().get()).horizontalDistanceSqr() > o.size() * o.size()) return;
        w.orders.remove(tag);
        w.setDirty();
        LIVE.remove(tag);
        SPAWNED_ONCE.remove(tag);
        car.ejectPassengers();
        car.removeTag(TAG);
        car.removeTag("free");
        StoryBridge.fire(driver, "streetlife:delivered/" + tag);
    }

    public static void carDestroyed(ServerLevel level, CarEntity car) {
        if (!isMissionEntity(car)) return;
        WorldState w = WorldState.of(level.getServer());
        String tag = orderOf(w, car);
        if (tag == null) return;
        w.orders.remove(tag);
        w.setDirty();
        LIVE.remove(tag);
        SPAWNED_ONCE.remove(tag);
        report(level, car.position(), "destroyed/" + tag);
    }

    public static void routeDone(ServerLevel level, CarEntity car) {
        if (!isMissionEntity(car)) return;
        String tag = orderOf(WorldState.of(level.getServer()), car);
        if (tag != null) escaped(level, tag);
    }

    private static void escaped(ServerLevel level, String tag) {
        SpawnOrder o = WorldState.of(level.getServer()).orders.get(tag);
        clear(level.getServer(), tag, true);
        if (o != null) report(level, o.pos(), "escaped/" + tag);
    }

    // --- shops and cash ---

    public static void robShop(ServerPlayer player, PersonEntity clerk) {
        long now = player.level().getGameTime();
        if (ROBBERIES.containsKey(player) || clerk.handsUp()) return;
        if (ROBBED.getOrDefault(clerk.shop, 0L) > now) {
            player.displayClientMessage(Component.translatable("streetlife.rob.empty"), true);
            return;
        }
        ROBBED.put(clerk.shop, now + 24_000);
        clerk.raiseHands(170);
        ROBBERIES.put(player, new Robbery(clerk, clerk.shop, now + 160));
        Wanted.crime(player, Wanted.Crime.ROBBERY, clerk.position());
    }

    private static void tickRobberies(ServerLevel level, long now) {
        ROBBERIES.entrySet().removeIf(e -> {
            ServerPlayer p = e.getKey();
            Robbery r = e.getValue();
            if (p.isRemoved() || !p.isAlive() || p.distanceToSqr(r.clerk) > 8 * 8) return true;
            if (now < r.until) return false;
            int cash = 350 + level.random.nextInt(650);
            PlayerState.of(p).earn(p, cash);
            p.displayClientMessage(Component.translatable("streetlife.rob.done", cash), true);
            return true;
        });
    }

    public static void dropCash(ServerLevel level, Vec3 at, int dollars) {
        ItemStack s = new ItemStack(Registry.DOLLARS.get());
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putInt("dollars", dollars);
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
        ItemEntity item = new ItemEntity(level, at.x, at.y + 0.4, at.z, s);
        item.setPickUpDelay(5);
        level.addFreshEntity(item);
    }
}
