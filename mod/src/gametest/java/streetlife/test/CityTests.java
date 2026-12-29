package streetlife.test;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import streetlife.Registry;
import streetlife.Streetlife;
import streetlife.car.CarBrain;
import streetlife.car.CarEntity;
import streetlife.car.CarType;
import streetlife.city.Shops;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.data.WorldState;
import streetlife.net.Net;
import streetlife.person.Guns;
import streetlife.person.PersonEntity;
import streetlife.police.Wanted;
import streetlife.story.Missions;

@GameTestHolder(Streetlife.ID)
@PrefixGameTestTemplate(false)
public final class CityTests {
    private CityTests() {}

    /** A survival player in the arena; the one of the test before leaves. */
    private static ServerPlayer player(GameTestHelper h, double x, double z) {
        WorldState w = WorldState.of(h.getLevel().getServer());
        w.active = w.checked = true;
        List.copyOf(h.getLevel().players()).forEach(o -> ((TestPlayer) o).leave());
        ServerPlayer p = TestPlayer.join(h.getLevel());
        PlayerState s = PlayerState.of(p);
        s.arrived = true;
        s.graceTicks = 0;
        p.setGameMode(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(x, 2, z));
        p.moveTo(at.x, at.y, at.z, 0, 0);
        return p;
    }

    /** Moves the mock player's clock: without a client nobody ticks it. */
    private static void tickPlayer(GameTestHelper h, ServerPlayer p, Runnable also) {
        h.onEachTick(() -> {
            if (!p.isRemoved()) {
                p.doTick();
                also.run();
            }
        });
    }

    @GameTest(template = "arena")
    public static void everyOfferExists(GameTestHelper h) {
        h.assertTrue(CityData.SHOPS.size() >= 5 && CityData.PEOPLE.size() >= 15 && CityData.PLACES.size() >= 20, "city data is missing");
        CityData.SHOPS.forEach((id, shop) -> shop.offers().forEach(o -> {
            switch (o.type()) {
                case "gun" -> h.assertTrue(Guns.exists(o.id()), "no gun " + o.id());
                case "ammo" -> h.assertTrue(com.tacz.guns.api.TimelessAPI.getCommonAmmoIndex(Guns.id(o.id())).isPresent(), "no ammo " + o.id());
                case "attachment" -> h.assertTrue(com.tacz.guns.api.TimelessAPI.getCommonAttachmentIndex(Guns.id(o.id())).isPresent(), "no attachment " + o.id());
                case "car" -> h.assertTrue(CarType.exists(o.id()), "no car " + o.id());
                case "item" -> h.assertFalse(Shops.stack(o, h.getLevel().registryAccess()).isEmpty(), "no item " + o.id());
                default -> h.assertTrue(List.of("heal", "armor", "respray", "repair").contains(o.type()), "no offer type " + o.type());
            }
        }));
        CityData.PEOPLE.forEach((id, p) -> h.assertTrue(CityTests.class.getResource("/assets/streetlife/textures/entity/person/" + p.skin() + ".png") != null, "no skin for " + id));
        for (String kind : List.of("hospital", "police", "taxi", "respray")) h.assertTrue(CityData.nearest(kind, Vec3.ZERO).isPresent(), "no place of kind " + kind);
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 700)
    public static void trafficDrivesItsRoute(GameTestHelper h) {
        Vec3 o = h.absoluteVec(Vec3.ZERO);
        List<List<Double>> pts = List.of(List.of(o.x + 6, o.z + 6), List.of(o.x + 40, o.z + 6), List.of(o.x + 40, o.z + 40), List.of(o.x + 6, o.z + 40));
        CityData.Route route = new CityData.Route(pts, o.y + 2, true, 0.45);
        CarEntity car = CarEntity.spawn(h.getLevel(), CarType.SEDAN, null, h.absoluteVec(new Vec3(8, 2, 6)), -90, List.of(Missions.TAG));
        PersonEntity driver = PersonEntity.create(Registry.CIVILIAN.get(), h.getLevel(), car.position(), 0, "civ_1", null);
        h.getLevel().addFreshEntity(driver);
        driver.startRiding(car, true);
        car.brain = CarBrain.route(route, 1, 0.45);
        boolean[] seen = new boolean[4];
        h.onEachTick(() -> {
            for (int i = 0; i < 4; i++) if (car.position().distanceToSqr(pts.get(i).get(0), car.getY(), pts.get(i).get(1)) < 81) seen[i] = true;
        });
        h.succeedWhen(() -> {
            h.assertTrue(car.isAlive() && driver.getVehicle() == car, "the driver lost the car");
            for (int i = 0; i < 4; i++) h.assertTrue(seen[i], "corner " + i + " not reached, car at " + car.position().subtract(o));
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void shotCarExplodes(GameTestHelper h) {
        CarEntity car = CarEntity.spawn(h.getLevel(), CarType.VAN, 0x123456, h.absoluteVec(new Vec3(24, 2, 24)), 0, List.of(Missions.TAG));
        h.assertTrue(car.color() == 0x123456, "paint");
        car.hurt(h.getLevel().damageSources().generic(), 500);
        h.runAfterDelay(20, () -> h.assertTrue(car.isAlive(), "a car burns before it explodes"));
        h.succeedWhen(() -> {
            h.assertTrue(car.isRemoved(), "still there");
            h.assertBlockPresent(net.minecraft.world.level.block.Blocks.STONE, new BlockPos(24, 1, 24));
        });
    }

    @GameTest(template = "arena", timeoutTicks = 300, batch = "police1")
    public static void crimeNeedsAWitness(GameTestHelper h) {
        ServerPlayer p = player(h, 10, 10);
        Wanted.crime(p, Wanted.Crime.KILL_CIVILIAN, p.position());
        h.assertTrue(PlayerState.of(p).heat == 0, "nobody saw it");
        PersonEntity w = PersonEntity.create(Registry.CIVILIAN.get(), h.getLevel(), h.absoluteVec(new Vec3(14, 2, 10)), 0, "civ_1", null);
        h.getLevel().addFreshEntity(w);
        Wanted.crime(p, Wanted.Crime.KILL_CIVILIAN, p.position());
        h.assertTrue(PlayerState.of(p).lastStars == 1, "one star expected, got " + PlayerState.of(p).lastStars);
        Wanted.set(p, 3);
        h.assertTrue(PlayerState.of(p).lastStars == 3, "three stars");
        Wanted.set(p, 0);
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 400, batch = "police2")
    public static void officerArrestsAtOneStar(GameTestHelper h) {
        ServerPlayer p = player(h, 10, 10);
        PlayerState s = PlayerState.of(p);
        s.money = 1000;
        Wanted.set(p, 1);
        PersonEntity cop = PersonEntity.create(Registry.COP.get(), h.getLevel(), h.absoluteVec(new Vec3(20, 2, 10)), 0, "cop_1", "glock_17");
        cop.wantedPlayer = p.getUUID();
        h.getLevel().addFreshEntity(cop);
        float health = p.getHealth();
        tickPlayer(h, p, () -> {});
        h.succeedWhen(() -> {
            h.assertTrue(s.busted == 1, "not arrested");
            h.assertTrue(p.getHealth() >= health, "an officer must not shoot at one star");
            h.assertTrue(s.heat == 0 && s.money == 850, "fine or stars are wrong: " + s.money);
        });
    }

    @GameTest(template = "arena", timeoutTicks = 500, batch = "police3")
    public static void policeShootsAtThreeStars(GameTestHelper h) {
        ServerPlayer p = player(h, 10, 10);
        PlayerState s = PlayerState.of(p);
        Wanted.set(p, 3);
        for (int i = 0; i < 2; i++) {
            PersonEntity cop = PersonEntity.create(Registry.COP.get(), h.getLevel(), h.absoluteVec(new Vec3(24, 2, 9 + i * 3)), 0, "cop_1", "glock_17");
            cop.wantedPlayer = p.getUUID();
            h.getLevel().addFreshEntity(cop);
        }
        boolean[] hit = {false};
        tickPlayer(h, p, () -> {
            if (p.getHealth() < p.getMaxHealth()) hit[0] = true;
        });
        h.succeedWhen(() -> h.assertTrue(hit[0] || s.wasted > 0, "nobody hit the player"));
    }

    @GameTest(template = "arena", timeoutTicks = 100, batch = "wasted")
    public static void deathMeansHospital(GameTestHelper h) {
        ServerPlayer p = player(h, 10, 10);
        PlayerState s = PlayerState.of(p);
        s.money = 1000;
        tickPlayer(h, p, () -> {});
        // A new player cannot be hurt for three seconds.
        h.runAfterDelay(65, () -> {
            Wanted.set(p, 2);
            p.hurt(h.getLevel().damageSources().generic(), 1000);
            h.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "alive again");
            h.assertTrue(s.wasted == 1 && s.heat == 0 && s.money == 900, "bill or stars: wasted " + s.wasted + ", heat " + s.heat + ", money " + s.money);
            CityData.Place near = CityData.nearest("hospital", h.absoluteVec(new Vec3(10, 2, 10))).orElseThrow();
            h.assertTrue(p.position().subtract(near.pos()).horizontalDistance() < 2, "not at the hospital");
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "shop")
    public static void shopSellsAndRefuses(GameTestHelper h) {
        ServerPlayer p = player(h, 10, 10);
        PlayerState s = PlayerState.of(p);
        PersonEntity clerk = PersonEntity.create(Registry.NPC.get(), h.getLevel(), h.absoluteVec(new Vec3(12, 2, 10)), 0, "clerk_1", null);
        clerk.shop = "guns";
        h.getLevel().addFreshEntity(clerk);
        s.money = 460;
        Shops.buy(p, new Net.Buy("guns", clerk.getId(), 0));
        h.assertTrue(s.money == 10 && p.getInventory().items.stream().anyMatch(Guns::isGun), "no gun, money " + s.money);
        Shops.buy(p, new Net.Buy("guns", clerk.getId(), 0));
        h.assertTrue(s.money == 10, "bought without money");
        s.money = 99999;
        Shops.buy(p, new Net.Buy("cars", clerk.getId(), 0));
        h.assertTrue(s.money == 99999 && s.garage.isEmpty(), "this clerk sells no cars");
        clerk.shop = "cars";
        Shops.buy(p, new Net.Buy("cars", clerk.getId(), 0));
        h.assertTrue(s.garage.size() == 1 && s.money == 95999, "no car");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, batch = "missions")
    public static void ordersSpawnAndClear(GameTestHelper h) {
        ServerPlayer p = player(h, 10, 10);
        Vec3 at = h.absoluteVec(new Vec3(24, 2, 24));
        command(h, String.format(java.util.Locale.ROOT, "streetlife order t1_gang squad gangster 3 \"glock_17,-\" \"gang_1,gang_2\" %.2f %.2f %.2f 4 15", at.x, at.y, at.z));
        command(h, String.format(java.util.Locale.ROOT, "streetlife order t1_car delivery muscle %.2f %.2f %.2f 90 %.2f %.2f %.2f 6", at.x, at.y, at.z + 10, at.x, at.y, at.z + 12));
        WorldState w = WorldState.of(h.getLevel().getServer());
        h.assertTrue(w.orders.size() == 2, "orders " + w.orders.keySet());
        h.runAfterDelay(15, () -> {
            List<PersonEntity> gang = h.getLevel().getEntitiesOfClass(PersonEntity.class, h.getBounds(), PersonEntity::isGangster);
            h.assertTrue(gang.size() == 3, "three gangsters expected, got " + gang.size());
            gang.forEach(g -> g.hurt(h.getLevel().damageSources().generic(), 100));
            h.assertFalse(w.orders.containsKey("t1_gang"), "the squad is dead");
            CarEntity car = h.getLevel().getEntitiesOfClass(CarEntity.class, h.getBounds()).getFirst();
            h.assertTrue(car.enter(p), "cannot enter");
            h.assertTrue(PlayerState.of(p).heat == 0, "a mission car is not a theft");
        });
        h.runAfterDelay(60, () -> {
            h.assertFalse(w.orders.containsKey("t1_car"), "the car is delivered");
            h.assertFalse(p.isPassenger(), "out of the car");
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200, batch = "missions2")
    public static void holdCountsAndCancels(GameTestHelper h) {
        player(h, 10, 10);
        Vec3 at = h.absoluteVec(new Vec3(10, 2, 10));
        WorldState w = WorldState.of(h.getLevel().getServer());
        command(h, String.format(java.util.Locale.ROOT, "streetlife order t2_zone hold %.2f %.2f %.2f 5 3 test", at.x, at.y, at.z));
        command(h, String.format(java.util.Locale.ROOT, "streetlife order t2_far hold %.2f %.2f %.2f 5 3 test", at.x + 500, at.y, at.z));
        h.runAfterDelay(30, () -> h.assertTrue(w.orders.containsKey("t2_zone"), "too early"));
        h.runAfterDelay(80, () -> {
            h.assertFalse(w.orders.containsKey("t2_zone"), "held for three seconds");
            h.assertTrue(w.orders.containsKey("t2_far"), "nobody was there");
            command(h, "streetlife cancel t2_");
            h.assertTrue(w.orders.isEmpty(), "cancelled");
            h.succeed();
        });
    }

    private static void command(GameTestHelper h, String c) {
        try {
            h.getLevel().getServer().getCommands().getDispatcher().execute(c, h.getLevel().getServer().createCommandSourceStack());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new net.minecraft.gametest.framework.GameTestAssertException(c + ": " + e.getMessage());
        }
    }
}
