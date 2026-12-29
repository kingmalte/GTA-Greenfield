package streetlife.city;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import streetlife.Config;
import streetlife.Registry;
import streetlife.Streetlife;
import streetlife.car.CarBrain;
import streetlife.car.CarEntity;
import streetlife.car.CarType;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.data.WorldState;
import streetlife.net.Net;
import streetlife.person.Guns;
import streetlife.person.PersonEntity;
import streetlife.story.StoryBridge;

/** The living city: setup, people and cars around the players, hospital and police station. */
public final class City {
    /** Blocks people do not stand on when the city puts them down. */
    public static final TagKey<Block> ROAD = TagKey.create(Registries.BLOCK, Streetlife.id("road"));
    private static final String TRAFFIC = "streetlife_traffic";
    private static final String PARKED = "streetlife_parked";

    /** A spot on a route: where, which way, and the next point of the route. */
    public record Lane(CityData.Route route, int next, Vec3 pos, float yaw) {}

    private static final Map<String, PersonEntity> PEOPLE = new HashMap<>();
    private static List<Lane> lanes = List.of();
    private static int lanesOf = -1;

    private City() {}

    public static void reset() {
        PEOPLE.clear();
        lanesOf = -1;
    }

    // --- setup ---

    public static boolean active(MinecraftServer server) {
        return WorldState.of(server).active;
    }

    /** Recognises Greenfield by the folder or world name, or by the map's spawn point. */
    public static void autoSetup(MinecraftServer server) {
        WorldState w = WorldState.of(server);
        if (w.checked) return;
        w.checked = true;
        w.setDirty();
        String name = server.getWorldData().getLevelName().toLowerCase(java.util.Locale.ROOT);
        BlockPos spawn = server.overworld().getSharedSpawnPos();
        if (name.contains("greenfield") || spawn.getX() == 115 && spawn.getZ() == -2) setup(server);
    }

    public static void setup(MinecraftServer server) {
        WorldState w = WorldState.of(server);
        w.active = true;
        w.checked = true;
        w.setDirty();
        GameRules r = server.getGameRules();
        r.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        r.getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, server);
        r.getRule(GameRules.RULE_DO_PATROL_SPAWNING).set(false, server);
        r.getRule(GameRules.RULE_DOINSOMNIA).set(false, server);
        r.getRule(GameRules.RULE_DO_WARDEN_SPAWNING).set(false, server);
        r.getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
        r.getRule(GameRules.RULE_MOBGRIEFING).set(false, server);
        r.getRule(GameRules.RULE_DOFIRETICK).set(false, server);
        r.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, server);
        r.getRule(GameRules.RULE_DAYLIGHT).set(true, server);
        r.getRule(GameRules.RULE_RANDOMTICKING).set(0, server);
        server.setDifficulty(Difficulty.NORMAL, true);
        Streetlife.LOG.info("Streetlife is on in this world");
        for (ServerPlayer p : server.getPlayerList().getPlayers()) arrive(p);
    }

    /** First visit: off the plane, with a phone and a little money. */
    public static void arrive(ServerPlayer player) {
        if (!active(player.server)) return;
        PlayerState s = PlayerState.of(player);
        if (s.arrived) return;
        s.arrived = true;
        if (Config.ADVENTURE.get() && !player.isCreative()) player.setGameMode(GameType.ADVENTURE);
        CityData.Place start = CityData.PLACES.get("start");
        if (start != null) teleport(player, start);
        player.getInventory().add(new ItemStack(Registry.PHONE.get()));
        StoryBridge.fire(player, "streetlife:arrived");
    }

    public static void teleport(ServerPlayer player, CityData.Place place) {
        ServerLevel level = player.server.overworld();
        player.stopRiding();
        level.getChunk(Mth.floor(place.pos().x) >> 4, Mth.floor(place.pos().z) >> 4);
        Vec3 at = Ground.at(level, place.pos());
        player.teleportTo(level, at.x, at.y, at.z, place.yaw(), 0);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }

    // --- wasted and busted ---

    public static void wasted(ServerPlayer player) {
        Streetlife.LOG.info("{} was wasted at {}", player.getScoreboardName(), player.blockPosition().toShortString());
        PlayerState s = PlayerState.of(player);
        s.wasted++;
        long bill = Math.min(5000, s.money / 10);
        s.money -= bill;
        leaveScene(player, s, "hospital", Net.Banner.WASTED, bill);
        StoryBridge.setFlag(player, "streetlife:failed", true);
        StoryBridge.fire(player, "streetlife:wasted");
    }

    public static void busted(ServerPlayer player) {
        Streetlife.LOG.info("{} was busted at {}", player.getScoreboardName(), player.blockPosition().toShortString());
        PlayerState s = PlayerState.of(player);
        s.busted++;
        long fine = Math.min(8000, s.money * 15 / 100);
        s.money -= fine;
        if (Config.BUST_TAKES_AMMO.get()) {
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (Guns.isGun(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
        }
        leaveScene(player, s, "police", Net.Banner.BUSTED, fine);
        StoryBridge.setFlag(player, "streetlife:failed", true);
        StoryBridge.fire(player, "streetlife:busted");
    }

    private static void leaveScene(ServerPlayer player, PlayerState s, String kind, Net.Banner banner, long cost) {
        s.heat = 0;
        s.bustTicks = 0;
        s.graceTicks = 160;
        for (PersonEntity c : player.serverLevel().getEntitiesOfClass(PersonEntity.class, player.getBoundingBox().inflate(120), c -> player.getUUID().equals(c.wantedPlayer))) {
            if (c.getVehicle() instanceof CarEntity car) car.discard();
            c.discard();
        }
        Net.banner(player, banner, cost);
        player.playNotifySound(banner == Net.Banner.WASTED ? Registry.WASTED.get() : Registry.BUSTED.get(), SoundSource.PLAYERS, 1, 1);
        player.removeAllEffects();
        player.clearFire();
        player.setHealth(player.getMaxHealth());
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 160, 4, false, false));
        CityData.nearest(kind, player.position()).ifPresent(p -> teleport(player, p));
    }

    // --- population ---

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 20 == 0) people(level);
    }

    /** Puts story characters and clerks at their posts while a player is near. */
    private static void people(ServerLevel level) {
        CityData.PEOPLE.forEach((id, def) -> {
            PersonEntity live = PEOPLE.get(id);
            boolean near = level.getNearestPlayer(def.pos().x, def.pos().y, def.pos().z, 80, false) != null;
            if (live != null && !live.isRemoved()) {
                if (!near && level.getNearestPlayer(def.pos().x, def.pos().y, def.pos().z, 110, false) == null) live.discard();
                return;
            }
            if (!near || !Ground.loaded(level, def.pos())) return;
            Vec3 at = Ground.at(level, def.pos());
            PersonEntity p = PersonEntity.create(Registry.NPC.get(), level, at, def.yaw(), def.skin(), def.gun().orElse(null));
            p.setCustomName(Component.translatableWithFallback("npc.streetlife." + id, def.name()));
            p.addTag("npc_" + id);
            p.shop = def.shop().orElse(null);
            p.setPost(at, def.yaw());
            p.setPersistenceRequired();
            level.addFreshEntity(p);
            PEOPLE.put(id, p);
        });
    }

    /** Fills the streets around one player. */
    public static void populate(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (player.isSpectator() || level != player.server.overworld()) return;
        int phase = player.tickCount % 30;
        if (phase == 0) pedestrians(level, player);
        else if (phase == 10) traffic(level, player);
        else if (phase == 20) parked(level, player);
    }

    private static AABB around(Player p, double r) {
        return p.getBoundingBox().inflate(r, 40, r);
    }

    private static void pedestrians(ServerLevel level, ServerPlayer player) {
        int n = level.getEntitiesOfClass(PersonEntity.class, around(player, 72), p -> p.isCivilian() && !p.isPassenger()).size();
        for (int i = 0; i < 3 && n + i < Config.PEDESTRIANS.get(); i++) {
            Vec3 at = spotNear(level, player, 26, 62, false);
            if (at == null) continue;
            level.addFreshEntity(PersonEntity.create(Registry.CIVILIAN.get(), level, at, level.random.nextFloat() * 360, randomCivilian(level), null));
        }
    }

    private static String randomCivilian(ServerLevel level) {
        return PersonEntity.CIVILIAN_SKINS.get(level.random.nextInt(PersonEntity.CIVILIAN_SKINS.size()));
    }

    private static void traffic(ServerLevel level, ServerPlayer player) {
        int n = level.getEntitiesOfClass(CarEntity.class, around(player, 130), c -> c.getTags().contains(TRAFFIC) && c.brain != null).size();
        if (n >= Config.TRAFFIC.get()) return;
        Lane lane = laneNear(level, player, 48, 110);
        if (lane == null || !freeForCar(level, lane.pos(), 9)) return;
        CarEntity car = CarEntity.spawn(level, CarType.randomTraffic(level.random), null, lane.pos(), lane.yaw(), List.of(TRAFFIC));
        PersonEntity driver = PersonEntity.create(Registry.CIVILIAN.get(), level, lane.pos(), lane.yaw(), randomCivilian(level), null);
        level.addFreshEntity(driver);
        driver.startRiding(car, true);
        car.brain = CarBrain.route(lane.route(), lane.next(), lane.route().speed() * (0.9 + level.random.nextDouble() * 0.25));
    }

    private static void parked(ServerLevel level, ServerPlayer player) {
        int n = level.getEntitiesOfClass(CarEntity.class, around(player, 110), c -> c.getTags().contains(PARKED) && !c.isVehicle()).size();
        if (n >= Config.PARKED.get()) return;
        List<CityData.Parking> near = new ArrayList<>();
        for (CityData.Parking p : CityData.PARKING) {
            double d = p.pos().subtract(player.position()).horizontalDistance();
            if (d > 34 && d < 100) near.add(p);
        }
        if (near.isEmpty()) return;
        CityData.Parking p = near.get(level.random.nextInt(near.size()));
        if (!Ground.loaded(level, p.pos())) return;
        Vec3 at = Ground.at(level, p.pos());
        if (!freeForCar(level, at, 1.5)) return;
        CarEntity.spawn(level, CarType.randomTraffic(level.random), null, at, p.yaw(), List.of(PARKED));
    }

    public static boolean freeForCar(ServerLevel level, Vec3 at, double space) {
        AABB box = Registry.CAR.get().getSpawnAABB(at.x, at.y + 0.1, at.z);
        return level.noBlockCollision(null, box) && level.getEntitiesOfClass(CarEntity.class, box.inflate(space)).isEmpty();
    }

    /** A random outdoor spot on the player's level, between two distances; null if none was found quickly. */
    public static @Nullable Vec3 spotNear(ServerLevel level, ServerPlayer player, double min, double max, boolean road) {
        for (int i = 0; i < 14; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, d = min + level.random.nextDouble() * (max - min);
            Vec3 p = player.position().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            if (!Ground.loaded(level, p)) continue;
            Vec3 g = Ground.at(level, p);
            if (Math.abs(g.y - player.getY()) > 10 || !Ground.outdoors(level, g)) continue;
            BlockPos below = BlockPos.containing(g.x, g.y - 0.1, g.z);
            if (!level.getFluidState(below).isEmpty() || !level.getFluidState(below.above()).isEmpty()) continue;
            if (!road && i < 10 && level.getBlockState(below).is(ROAD)) continue;
            if (level.noCollision(Registry.CIVILIAN.get().getSpawnAABB(g.x, g.y + 0.01, g.z))) return g;
        }
        return null;
    }

    /** A random spot on a traffic route at such a distance from the player. */
    public static @Nullable Lane laneNear(ServerLevel level, ServerPlayer player, double min, double max) {
        if (lanesOf != CityData.ROUTES.hashCode()) {
            lanesOf = CityData.ROUTES.hashCode();
            lanes = sampleLanes();
        }
        List<Lane> near = new ArrayList<>();
        for (Lane l : lanes) {
            double d = l.pos().subtract(player.position()).horizontalDistance();
            if (d > min && d < max && Ground.loaded(level, l.pos())) near.add(l);
        }
        if (near.isEmpty()) return null;
        Lane l = near.get(level.random.nextInt(near.size()));
        return new Lane(l.route(), l.next(), Ground.at(level, l.pos()), l.yaw());
    }

    private static List<Lane> sampleLanes() {
        List<Lane> out = new ArrayList<>();
        for (CityData.Route r : CityData.ROUTES.values()) {
            if (!r.loop()) continue;
            for (int i = 0; i < r.size(); i++) {
                Vec3 a = r.point(i), b = r.point(i + 1), d = b.subtract(a);
                double len = d.horizontalDistance();
                float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
                for (double t = 8; t < len - 14; t += 9) out.add(new Lane(r, i + 1, a.add(d.scale(t / len)), yaw));
            }
        }
        return out;
    }
}
