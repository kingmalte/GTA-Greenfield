package streetlife.phone;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import streetlife.Registry;
import streetlife.car.CarEntity;
import streetlife.car.CarType;
import streetlife.city.City;
import streetlife.city.Ground;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.net.Net;
import streetlife.police.Wanted;

/** The phone: a taxi, the mechanic with the player's cars, a lawyer, and a map (on the client). */
public final class Phone {
    private static final long MECHANIC = 100;

    private Phone() {}

    public static void open(ServerPlayer player) {
        if (!City.active(player.server) || !player.getInventory().contains(new net.minecraft.world.item.ItemStack(Registry.PHONE.get()))) return;
        List<Net.Destination> places = new ArrayList<>();
        CityData.PLACES.forEach((id, p) -> {
            if (p.is("hidden")) return;
            places.add(new Net.Destination(id, p.name(), BlockPos.containing(p.pos()), p.is("taxi") ? fare(player, p) : -1));
        });
        PlayerState s = PlayerState.of(player);
        PacketDistributor.sendToPlayer(player, new Net.OpenPhone(places, List.copyOf(s.garage), MECHANIC, lawyer(s)));
    }

    private static long fare(ServerPlayer player, CityData.Place p) {
        return 10 + (long) (p.pos().subtract(player.position()).horizontalDistance() / 25) * 2;
    }

    /** What the lawyer asks to end the search; at four stars and more, nobody helps. */
    private static long lawyer(PlayerState s) {
        return s.lastStars > 3 ? -1 : s.lastStars * s.lastStars * 400L;
    }

    public static void call(ServerPlayer player, Net.PhoneCall call) {
        if (!City.active(player.server) || !player.isAlive() || player.isSpectator()) return;
        PlayerState s = PlayerState.of(player);
        switch (call.what()) {
            case "taxi" -> taxi(player, s, CityData.PLACES.get(call.arg()));
            case "garage" -> {
                try {
                    int i = Integer.parseInt(call.arg());
                    if (i >= 0 && i < s.garage.size()) deliver(player, s, s.garage.get(i));
                } catch (NumberFormatException ignored) {
                    // not one of ours
                }
            }
            case "lawyer" -> {
                long price = lawyer(s);
                if (price < 0) say(player, "streetlife.phone.lawyer.refuses");
                else if (s.lastStars == 0) say(player, "streetlife.phone.lawyer.nothing");
                else if (!s.pay(price)) say(player, "streetlife.no_money");
                else {
                    Wanted.set(player, 0);
                    say(player, "streetlife.phone.lawyer.done");
                }
            }
            case "job" -> streetlife.story.StoryBridge.fire(player, "streetlife:phone_job");
            default -> {}
        }
    }

    private static void taxi(ServerPlayer player, PlayerState s, @Nullable CityData.Place p) {
        if (p == null || !p.is("taxi")) return;
        if (s.lastStars > 0) say(player, "streetlife.phone.taxi.wanted");
        else if (player.isPassenger()) say(player, "streetlife.phone.taxi.in_car");
        else if (!s.pay(fare(player, p))) say(player, "streetlife.no_money");
        else {
            City.teleport(player, p);
            player.displayClientMessage(Component.translatable("streetlife.phone.taxi.arrived", Component.translatableWithFallback(p.name(), p.name())), true);
        }
    }

    private static void deliver(ServerPlayer player, PlayerState s, PlayerState.Owned owned) {
        if (s.lastStars > 0) {
            say(player, "streetlife.phone.garage.wanted");
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 at = null;
        float yaw = player.getYRot();
        for (int i = 0; i < 6 && at == null; i++) {
            City.Lane lane = City.laneNear(level, player, 5, 45);
            if (lane == null) break;
            if (City.freeForCar(level, lane.pos(), 1)) {
                at = lane.pos();
                yaw = lane.yaw();
            }
        }
        for (int i = 0; i < 8 && at == null; i++) {
            Vec3 spot = City.spotNear(level, player, 4, 22, true);
            if (spot != null && City.freeForCar(level, spot, 1)) at = spot;
        }
        if (at == null) say(player, "streetlife.phone.garage.no_room");
        else if (!s.pay(MECHANIC)) say(player, "streetlife.no_money");
        else {
            putOut(player, s, owned, at, yaw);
            say(player, "streetlife.phone.garage.done");
        }
    }

    /** Puts one of the player's cars on the street. The one that was out goes back into the garage. */
    public static CarEntity putOut(ServerPlayer player, PlayerState s, PlayerState.Owned owned, Vec3 at, float yaw) {
        ServerLevel level = player.serverLevel();
        if (s.activeCar != null && level.getEntity(s.activeCar) instanceof CarEntity old && !old.isVehicle()) old.discard();
        CarEntity car = CarEntity.spawn(level, CarType.byId(owned.type()), owned.color(), Ground.at(level, at), Mth.wrapDegrees(yaw), List.of());
        car.setOwner(player.getUUID());
        car.keep();
        s.activeCar = car.getUUID();
        return car;
    }

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }
}
