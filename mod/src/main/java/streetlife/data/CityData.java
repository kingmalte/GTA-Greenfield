package streetlife.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;
import streetlife.Streetlife;

/** The city as data: {@code data/<namespace>/streetlife/<kind>/<name>.json}. Reloads with /reload. */
public final class CityData extends SimpleJsonResourceReloadListener {
    private static final Codec<Vec3> POS = Codec.DOUBLE.listOf(3, 3).xmap(l -> new Vec3(l.get(0), l.get(1), l.get(2)), v -> List.of(v.x, v.y, v.z));

    /** A named place: hospitals, police stations, taxi destinations, GPS targets. */
    public record Place(String name, Vec3 pos, float yaw, List<String> kinds) {
        static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Place::name), POS.fieldOf("pos").forGetter(Place::pos),
                Codec.FLOAT.optionalFieldOf("yaw", 0F).forGetter(Place::yaw),
                Codec.STRING.listOf().optionalFieldOf("kinds", List.of()).forGetter(Place::kinds)).apply(i, Place::new));

        public boolean is(String kind) {
            return kinds.contains(kind);
        }
    }

    /** A character with a fixed spot. Its entity carries the scoreboard tag {@code npc_<id>}. */
    public record Person(String name, String skin, Vec3 pos, float yaw, Optional<String> shop, Optional<String> gun) {
        static final Codec<Person> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Person::name), Codec.STRING.fieldOf("skin").forGetter(Person::skin),
                POS.fieldOf("pos").forGetter(Person::pos), Codec.FLOAT.optionalFieldOf("yaw", 0F).forGetter(Person::yaw),
                Codec.STRING.optionalFieldOf("shop").forGetter(Person::shop), Codec.STRING.optionalFieldOf("gun").forGetter(Person::gun)).apply(i, Person::new));
    }

    /** One thing on sale. {@code type}: gun, ammo, attachment, item, car, heal, armor, respray, repair. */
    public record Offer(String type, String id, int count, long price) {
        public static final Codec<Offer> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("type").forGetter(Offer::type), Codec.STRING.optionalFieldOf("id", "").forGetter(Offer::id),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Offer::count), Codec.LONG.fieldOf("price").forGetter(Offer::price)).apply(i, Offer::new));
    }

    public record Shop(String name, List<Offer> offers, boolean robbable) {
        static final Codec<Shop> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Shop::name), Offer.CODEC.listOf().fieldOf("offers").forGetter(Shop::offers),
                Codec.BOOL.optionalFieldOf("robbable", true).forGetter(Shop::robbable)).apply(i, Shop::new));
    }

    /** A line of [x, z] points along a road. {@code y} is the height of the road, give or take a few blocks. */
    public record Route(List<List<Double>> points, double y, boolean loop, double speed) {
        static final Codec<Route> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.listOf(2, 3).listOf().fieldOf("points").forGetter(Route::points), Codec.DOUBLE.fieldOf("y").forGetter(Route::y),
                Codec.BOOL.optionalFieldOf("loop", true).forGetter(Route::loop), Codec.DOUBLE.optionalFieldOf("speed", 0.45).forGetter(Route::speed)).apply(i, Route::new));

        public Vec3 point(int i) {
            List<Double> p = points.get(Math.floorMod(i, points.size()));
            return new Vec3(p.get(0), p.size() > 2 ? p.get(2) : y, p.get(1));
        }

        public int size() {
            return points.size();
        }
    }

    /** A place where a car may stand. */
    public record Parking(Vec3 pos, float yaw) {
        static final Codec<Parking> CODEC = RecordCodecBuilder.create(i -> i.group(
                POS.fieldOf("pos").forGetter(Parking::pos), Codec.FLOAT.optionalFieldOf("yaw", 0F).forGetter(Parking::yaw)).apply(i, Parking::new));
    }

    public static final Map<String, Place> PLACES = new TreeMap<>();
    public static final Map<String, Person> PEOPLE = new LinkedHashMap<>();
    public static final Map<String, Shop> SHOPS = new LinkedHashMap<>();
    public static final Map<String, Route> ROUTES = new LinkedHashMap<>();
    public static final List<Parking> PARKING = new ArrayList<>();

    public CityData() {
        super(new Gson(), "streetlife");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        PLACES.clear();
        PEOPLE.clear();
        SHOPS.clear();
        ROUTES.clear();
        PARKING.clear();
        files.forEach((id, json) -> {
            String kind = id.getPath().split("/")[0];
            switch (kind) {
                case "places" -> all(id, json, Place.CODEC, PLACES);
                case "people" -> all(id, json, Person.CODEC, PEOPLE);
                case "shops" -> all(id, json, Shop.CODEC, SHOPS);
                case "routes" -> all(id, json, Route.CODEC, ROUTES);
                case "parking" -> Parking.CODEC.listOf().parse(JsonOps.INSTANCE, json).resultOrPartial(e -> error(id, e)).ifPresent(PARKING::addAll);
                default -> error(id, "unknown kind " + kind);
            }
        });
        PEOPLE.forEach((k, p) -> p.shop().filter(s -> !SHOPS.containsKey(s)).ifPresent(s -> error(Streetlife.id(k), "unknown shop " + s)));
        ROUTES.entrySet().removeIf(e -> {
            if (e.getValue().size() >= 2) return false;
            error(Streetlife.id(e.getKey()), "a route needs two points");
            return true;
        });
        Streetlife.LOG.info("City data: {} places, {} people, {} shops, {} routes, {} parking spots",
                PLACES.size(), PEOPLE.size(), SHOPS.size(), ROUTES.size(), PARKING.size());
    }

    private static <T> void all(ResourceLocation id, JsonElement json, Codec<T> codec, Map<String, T> into) {
        Codec.unboundedMap(Codec.STRING, codec).parse(JsonOps.INSTANCE, json).resultOrPartial(e -> error(id, e)).ifPresent(into::putAll);
    }

    private static void error(ResourceLocation id, String message) {
        Streetlife.LOG.error("City data {}: {}", id, message);
    }

    /** The nearest place of a kind, by horizontal distance. */
    public static Optional<Place> nearest(String kind, Vec3 from) {
        return PLACES.values().stream().filter(p -> p.is(kind))
                .min(java.util.Comparator.comparingDouble(p -> p.pos().subtract(from).horizontalDistanceSqr()));
    }
}
