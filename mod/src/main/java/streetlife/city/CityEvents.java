package streetlife.city;

import com.tacz.guns.api.event.common.GunFireEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import streetlife.Config;
import streetlife.Registry;
import streetlife.Streetlife;
import streetlife.car.CarEntity;
import streetlife.command.StreetlifeCommand;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.net.Net;
import streetlife.person.PersonEntity;
import streetlife.police.Wanted;
import streetlife.story.Missions;
import streetlife.story.StoryBridge;

@EventBusSubscriber(modid = Streetlife.ID)
public final class CityEvents {
    private CityEvents() {}

    @SubscribeEvent
    static void reload(AddReloadListenerEvent e) {
        e.addListener(new CityData());
    }

    @SubscribeEvent
    static void commands(RegisterCommandsEvent e) {
        StreetlifeCommand.register(e.getDispatcher());
    }

    @SubscribeEvent
    static void starting(ServerAboutToStartEvent e) {
        City.reset();
        Missions.reset();
    }

    @SubscribeEvent
    static void started(ServerStartedEvent e) {
        City.autoSetup(e.getServer());
    }

    @SubscribeEvent
    static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerState s = PlayerState.of(p);
        s.lastStars = Wanted.stars(s.heat);
        s.sentHud = null;
        StoryBridge.setFlag(p, "streetlife:failed", false);
        City.arrive(p);
    }

    @SubscribeEvent
    static void levelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !City.active(level.getServer())) return;
        City.tick(level);
        Missions.tick(level);
    }

    @SubscribeEvent
    static void playerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !City.active(p.server)) return;
        PlayerState s = PlayerState.of(p);
        if (p.isAlive()) {
            // The missions had a second to notice.
            if (s.graceTicks == 100) StoryBridge.setFlag(p, "streetlife:failed", false);
            Wanted.tick(p, s);
            City.populate(p);
            if (Config.NO_HUNGER.get() && p.getFoodData().getFoodLevel() < 20) p.getFoodData().setFoodLevel(20);
        }
        Net.syncHud(p, s);
    }

    /** Nobody dies in this city: you wake up in a hospital. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void death(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !City.active(p.server)) return;
        e.setCanceled(true);
        Streetlife.LOG.info("{}", e.getSource().getLocalizedDeathMessage(p).getString());
        City.wasted(p);
    }

    @SubscribeEvent
    static void damage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !City.active(p.server)) return;
        if (PlayerState.of(p).graceTicks > 0) {
            e.setCanceled(true);
            return;
        }
        float f = e.getSource().getEntity() instanceof PersonEntity ? Config.NPC_DAMAGE.get().floatValue() : 1;
        // The bodywork takes part of it.
        if (p.getVehicle() instanceof CarEntity && !e.getSource().is(Registry.CAR_CRASH)) f *= 0.6F;
        e.setAmount(e.getAmount() * f);
    }

    @SubscribeEvent
    static void gunfire(GunFireEvent e) {
        if (e.getLogicalSide().isClient() || !(e.getShooter().level() instanceof ServerLevel level) || !City.active(level.getServer())) return;
        for (PersonEntity c : level.getEntitiesOfClass(PersonEntity.class, e.getShooter().getBoundingBox().inflate(30, 12, 30), PersonEntity::isCivilian)) {
            c.scare(e.getShooter().position(), 240);
            if (c.getVehicle() instanceof CarEntity car && car.brain != null) car.brain.alarm(car);
        }
        if (e.getShooter() instanceof ServerPlayer p) Wanted.crime(p, Wanted.Crime.GUNFIRE, p.position());
    }

    @SubscribeEvent
    static void pickup(ItemEntityPickupEvent.Pre e) {
        var stack = e.getItemEntity().getItem();
        if (!stack.is(Registry.DOLLARS.get()) || !(e.getPlayer() instanceof ServerPlayer p) || e.getItemEntity().hasPickUpDelay()) return;
        int n = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("dollars");
        e.setCanPickup(TriState.FALSE);
        e.getItemEntity().discard();
        PlayerState.of(p).earn(p, (long) n * stack.getCount());
    }
}
