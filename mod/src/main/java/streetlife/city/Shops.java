package streetlife.city;

import java.util.Comparator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import streetlife.Registry;
import streetlife.car.CarEntity;
import streetlife.car.CarType;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.net.Net;
import streetlife.person.Guns;
import streetlife.person.PersonEntity;
import streetlife.phone.Phone;
import streetlife.police.Wanted;
import streetlife.story.StoryBridge;

/** Sells what the shop data offers. */
public final class Shops {
    private Shops() {}

    /** The thing itself, for the shelf and for the bag; empty for services and cars. */
    public static ItemStack stack(CityData.Offer o, net.minecraft.core.HolderLookup.Provider registries) {
        return switch (o.type()) {
            case "gun" -> Guns.gun(o.id(), registries);
            case "ammo" -> Guns.ammo(o.id(), o.count());
            case "attachment" -> Guns.attachment(o.id());
            case "item" -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(o.id())), o.count());
            default -> ItemStack.EMPTY;
        };
    }

    public static void buy(ServerPlayer player, Net.Buy b) {
        CityData.Shop shop = CityData.SHOPS.get(b.shop());
        if (shop == null || b.offer() < 0 || b.offer() >= shop.offers().size() || !player.isAlive()) return;
        if (!(player.level().getEntity(b.clerk()) instanceof PersonEntity clerk) || !b.shop().equals(clerk.shop) || clerk.handsUp() || clerk.distanceTo(player) > 9) return;
        CityData.Offer o = shop.offers().get(b.offer());
        PlayerState s = PlayerState.of(player);
        if (s.money < o.price()) {
            say(player, "streetlife.no_money");
            return;
        }
        if (!hand(player, s, o)) return;
        s.pay(o.price());
        player.playNotifySound(Registry.CASH.get(), SoundSource.PLAYERS, 0.7F, 1);
        StoryBridge.fire(player, "streetlife:shopped/" + b.shop());
        StoryBridge.fire(player, "streetlife:bought/" + (o.id().isEmpty() ? o.type() : o.id().substring(o.id().indexOf(':') + 1)));
    }

    /** Hands the offer over; false, with a message, when that is not possible. */
    private static boolean hand(ServerPlayer player, PlayerState s, CityData.Offer o) {
        switch (o.type()) {
            case "heal" -> {
                if (player.getHealth() >= player.getMaxHealth()) return no(player, "streetlife.shop.healthy");
                player.setHealth(player.getMaxHealth());
                player.removeAllEffects();
            }
            case "armor" -> {
                if (player.getAbsorptionAmount() >= o.count()) return no(player, "streetlife.shop.armored");
                player.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(20);
                player.setAbsorptionAmount(o.count());
            }
            case "respray", "repair" -> {
                CarEntity car = customersCar(player);
                if (car == null) return no(player, "streetlife.shop.no_car");
                car.repair();
                if (o.type().equals("respray")) {
                    int old = car.color();
                    for (int i = 0; i < 8 && car.color() == old; i++) car.paint(CarType.SEDAN.paint(player.getRandom()));
                    remember(player, s, car, old);
                    // New paint, no witness knows the car. It does not help while an officer watches.
                    if (s.unseen > 60) Wanted.set(player, 0);
                    else if (s.lastStars > 0) say(player, "streetlife.shop.seen");
                }
            }
            case "car" -> {
                if (!CarType.exists(o.id())) return false;
                PlayerState.Owned owned = new PlayerState.Owned(o.id(), CarType.byId(o.id()).paint(player.getRandom()));
                s.garage.add(owned);
                Vec3 at = lot(player);
                if (at != null) Phone.putOut(player, s, owned, at, player.getYRot());
                say(player, at != null ? "streetlife.shop.car_outside" : "streetlife.shop.car_garage");
            }
            default -> {
                ItemStack stack = stack(o, player.registryAccess());
                if (stack.isEmpty()) return no(player, "streetlife.shop.sold_out");
                if (!player.getInventory().add(stack) || !stack.isEmpty()) {
                    // What does not fit lies at the customer's feet.
                    if (!stack.isEmpty()) player.drop(stack, false);
                }
            }
        }
        return true;
    }

    private static void remember(ServerPlayer player, PlayerState s, CarEntity car, int oldColor) {
        if (!player.getUUID().equals(car.owner())) return;
        int i = s.garage.indexOf(new PlayerState.Owned(car.type().id(), oldColor));
        if (i >= 0) s.garage.set(i, new PlayerState.Owned(car.type().id(), car.color()));
    }

    private static @Nullable CarEntity customersCar(ServerPlayer player) {
        if (player.getVehicle() instanceof CarEntity c) return c;
        return player.serverLevel().getEntitiesOfClass(CarEntity.class, player.getBoundingBox().inflate(16, 5, 16), c -> !c.isVehicle()).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    private static @Nullable Vec3 lot(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < 10; i++) {
            Vec3 p = City.spotNear(level, player, 4, 18, true);
            if (p != null && City.freeForCar(level, p, 0.6)) return p;
        }
        return null;
    }

    private static boolean no(ServerPlayer player, String key) {
        say(player, key);
        return false;
    }

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }
}
