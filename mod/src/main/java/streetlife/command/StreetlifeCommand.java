package streetlife.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import streetlife.car.CarEntity;
import streetlife.car.CarType;
import streetlife.city.City;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.data.WorldState;
import streetlife.person.Guns;
import streetlife.police.Wanted;
import streetlife.story.Missions;
import streetlife.story.SpawnOrder;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** {@code /streetlife}: for operators, and for stories. Order tags are free words such as {@code m03_guards}. */
public final class StreetlifeCommand {
    private static final SimpleCommandExceptionType NO_CAR = new SimpleCommandExceptionType(Component.literal("There is no such car. Cars: "
            + String.join(", ", java.util.Arrays.stream(CarType.values()).map(CarType::id).toList())));
    private static final SimpleCommandExceptionType NO_ROUTE = new SimpleCommandExceptionType(Component.literal("There is no such route"));
    private static final SimpleCommandExceptionType NO_PLACE = new SimpleCommandExceptionType(Component.literal("There is no such place"));
    private static final SimpleCommandExceptionType NO_GUN = new SimpleCommandExceptionType(Component.literal("There is no such gun"));

    private StreetlifeCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        var root = literal("streetlife").requires(s -> s.hasPermission(2));
        root.then(literal("setup").executes(c -> {
            City.setup(c.getSource().getServer());
            return ok(c, "Streetlife is on in this world");
        }));
        root.then(literal("off").executes(c -> {
            WorldState w = WorldState.of(c.getSource().getServer());
            w.active = false;
            w.checked = true;
            w.setDirty();
            return ok(c, "Streetlife is off in this world");
        }));
        root.then(literal("money").then(argument("players", EntityArgument.players())
                .then(literal("add").then(argument("amount", LongArgumentType.longArg(0)).executes(c -> money(c, 1))))
                .then(literal("take").then(argument("amount", LongArgumentType.longArg(0)).executes(c -> money(c, -1))))));
        root.then(literal("wanted").then(argument("players", EntityArgument.players())
                .then(literal("set").then(argument("stars", IntegerArgumentType.integer(0, 5)).executes(c -> {
                    int stars = IntegerArgumentType.getInteger(c, "stars");
                    for (ServerPlayer p : players(c)) Wanted.set(p, stars);
                    return ok(c, "Stars: " + stars);
                })))
                .then(literal("atleast").then(argument("stars", IntegerArgumentType.integer(0, 5)).executes(c -> {
                    int stars = IntegerArgumentType.getInteger(c, "stars");
                    for (ServerPlayer p : players(c)) if (PlayerState.of(p).lastStars < stars) Wanted.set(p, stars);
                    return ok(c, "Stars: at least " + stars);
                })))));
        root.then(literal("gun").then(argument("players", EntityArgument.players()).then(argument("gun", StringArgumentType.word()).executes(c -> {
            String gun = StringArgumentType.getString(c, "gun");
            if (!Guns.exists(gun)) throw NO_GUN.create();
            for (ServerPlayer p : players(c)) give(p, Guns.gun(gun, p.registryAccess()));
            return ok(c, "Gun: " + gun);
        }))));
        root.then(literal("ammo").then(argument("players", EntityArgument.players()).then(argument("ammo", StringArgumentType.word())
                .then(argument("count", IntegerArgumentType.integer(1, 640)).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "count");
                    for (ServerPlayer p : players(c)) give(p, Guns.ammo(StringArgumentType.getString(c, "ammo"), n));
                    return ok(c, "Ammunition: " + n);
                })))));
        root.then(literal("owncar").then(argument("players", EntityArgument.players()).then(car().executes(c -> {
            CarType t = carType(c);
            for (ServerPlayer p : players(c)) PlayerState.of(p).garage.add(new PlayerState.Owned(t.id(), t.paint(p.getRandom())));
            return ok(c, "In the garage: " + t.id());
        }))));
        root.then(literal("tp").then(argument("players", EntityArgument.players()).then(argument("place", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(CityData.PLACES.keySet(), b)).executes(c -> {
                    CityData.Place p = CityData.PLACES.get(StringArgumentType.getString(c, "place"));
                    if (p == null) throw NO_PLACE.create();
                    for (ServerPlayer player : players(c)) City.teleport(player, p);
                    return ok(c, "At: " + p.name());
                }))));
        root.then(literal("fixcar").then(argument("players", EntityArgument.players()).executes(c -> {
            for (ServerPlayer p : players(c)) if (p.getVehicle() instanceof CarEntity car) car.repair();
            return ok(c, "Repaired");
        })));
        root.then(order());
        root.then(literal("cancel").then(argument("tag", StringArgumentType.word())
                .executes(c -> ok(c, "Removed: " + Missions.clear(c.getSource().getServer(), StringArgumentType.getString(c, "tag"), false)))));
        root.then(literal("status").executes(c -> {
            WorldState w = WorldState.of(c.getSource().getServer());
            var level = c.getSource().getServer().overworld();
            long cars = 0, people = 0;
            for (var e : level.getAllEntities()) {
                if (e instanceof CarEntity) cars++;
                if (e instanceof streetlife.person.PersonEntity) people++;
            }
            return ok(c, "On: " + w.active + ", cars: " + cars + ", people: " + people + ", orders: " + w.orders.keySet());
        }));
        d.register(root);
    }

    /**
     * {@code order <tag> squad <who> <count> <gun> <skin> <pos> <spread> [health]},
     * {@code order <tag> car <type> <pos> <yaw>}, {@code order <tag> delivery <type> <pos> <yaw> <goal> <radius>},
     * {@code order <tag> getaway <type> <route> <gun>}, {@code order <tag> hold <pos> <radius> <seconds> <label>},
     * {@code order <tag> timer <seconds> <label>}.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> order() {
        var tag = argument("tag", StringArgumentType.word());
        var health = argument("health", DoubleArgumentType.doubleArg(1, 1000)).executes(c -> squad(c, DoubleArgumentType.getDouble(c, "health")));
        tag.then(literal("squad").then(argument("who", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("gangster", "cop", "swat", "civilian"), b))
                .then(argument("count", IntegerArgumentType.integer(1, 40)).then(argument("gun", StringArgumentType.string()).then(argument("skin", StringArgumentType.string())
                        .then(argument("pos", Vec3Argument.vec3(false)).then(argument("spread", DoubleArgumentType.doubleArg(0, 40)).executes(c -> squad(c, 0)).then(health))))))));
        tag.then(literal("car").then(car().then(argument("pos", Vec3Argument.vec3(false)).then(argument("yaw", FloatArgumentType.floatArg())
                .executes(c -> put(c, SpawnOrder.car(carType(c).id(), Vec3Argument.getVec3(c, "pos"), FloatArgumentType.getFloat(c, "yaw"), Optional.empty(), "-")))))));
        tag.then(literal("delivery").then(car().then(argument("pos", Vec3Argument.vec3(false)).then(argument("yaw", FloatArgumentType.floatArg())
                .then(argument("goal", Vec3Argument.vec3(false)).then(argument("radius", DoubleArgumentType.doubleArg(2, 40))
                        .executes(c -> put(c, SpawnOrder.car(carType(c).id(), Vec3Argument.getVec3(c, "pos"), FloatArgumentType.getFloat(c, "yaw"), Optional.empty(), "-")
                                .withGoal(Vec3Argument.getVec3(c, "goal"), DoubleArgumentType.getDouble(c, "radius"))))))))));
        tag.then(literal("getaway").then(car().then(argument("route", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(CityData.ROUTES.keySet(), b))
                .then(argument("gun", StringArgumentType.word()).executes(c -> {
                    String id = StringArgumentType.getString(c, "route");
                    CityData.Route r = CityData.ROUTES.get(id);
                    if (r == null) throw NO_ROUTE.create();
                    Vec3 a = r.point(0), b = r.point(1);
                    float yaw = (float) Math.toDegrees(Math.atan2(a.x - b.x, b.z - a.z));
                    return put(c, SpawnOrder.car(carType(c).id(), a, yaw, Optional.of(id), StringArgumentType.getString(c, "gun")));
                })))));
        tag.then(literal("hold").then(argument("pos", Vec3Argument.vec3(false)).then(argument("radius", DoubleArgumentType.doubleArg(1, 60))
                .then(argument("seconds", IntegerArgumentType.integer(1, 600)).then(argument("label", StringArgumentType.greedyString())
                        .executes(c -> put(c, SpawnOrder.hold(StringArgumentType.getString(c, "label"), Vec3Argument.getVec3(c, "pos"),
                                DoubleArgumentType.getDouble(c, "radius"), IntegerArgumentType.getInteger(c, "seconds")))))))));
        tag.then(literal("timer").then(argument("seconds", IntegerArgumentType.integer(1, 3600)).then(argument("label", StringArgumentType.greedyString())
                .executes(c -> put(c, SpawnOrder.timer(StringArgumentType.getString(c, "label"), IntegerArgumentType.getInteger(c, "seconds")))))));
        return literal("order").then(tag);
    }

    private static int squad(CommandContext<CommandSourceStack> c, double health) throws CommandSyntaxException {
        String gun = StringArgumentType.getString(c, "gun");
        for (String g : gun.split(",")) if (!g.equals("-") && !Guns.exists(g)) throw NO_GUN.create();
        return put(c, SpawnOrder.squad(StringArgumentType.getString(c, "who"), StringArgumentType.getString(c, "skin"), gun,
                IntegerArgumentType.getInteger(c, "count"), Vec3Argument.getVec3(c, "pos"), DoubleArgumentType.getDouble(c, "spread"), health));
    }

    private static int put(CommandContext<CommandSourceStack> c, SpawnOrder o) {
        String tag = StringArgumentType.getString(c, "tag");
        Missions.order(c.getSource().getServer(), tag, o);
        return ok(c, "Ordered " + o.kind() + " " + tag);
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> car() {
        return argument("car", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(CarType.values()).map(CarType::id), b));
    }

    private static CarType carType(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String id = StringArgumentType.getString(c, "car");
        if (!CarType.exists(id)) throw NO_CAR.create();
        return CarType.byId(id);
    }

    private static int money(CommandContext<CommandSourceStack> c, int sign) throws CommandSyntaxException {
        long n = LongArgumentType.getLong(c, "amount") * sign;
        for (ServerPlayer p : players(c)) PlayerState.of(p).earn(p, n);
        return ok(c, "Money: " + n);
    }

    private static void give(ServerPlayer p, net.minecraft.world.item.ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    private static java.util.Collection<ServerPlayer> players(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return EntityArgument.getPlayers(c, "players");
    }

    private static int ok(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
