package streetlife;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;
import streetlife.car.CarEntity;
import streetlife.car.CarItem;
import streetlife.car.CarType;
import streetlife.data.PlayerState;
import streetlife.person.PersonEntity;
import streetlife.phone.PhoneItem;

public final class Registry {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Streetlife.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Streetlife.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, Streetlife.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Streetlife.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Streetlife.ID);

    public static final Supplier<EntityType<CarEntity>> CAR = ENTITIES.register("car", () -> EntityType.Builder
            .<CarEntity>of(CarEntity::new, MobCategory.MISC).sized(2.1F, 1.5F).clientTrackingRange(12).updateInterval(1).build("car"));
    public static final Supplier<EntityType<PersonEntity>> CIVILIAN = person("civilian");
    public static final Supplier<EntityType<PersonEntity>> COP = person("cop");
    public static final Supplier<EntityType<PersonEntity>> SWAT = person("swat");
    public static final Supplier<EntityType<PersonEntity>> GANGSTER = person("gangster");
    /** Story characters and shop clerks: they stand where the city data puts them. */
    public static final Supplier<EntityType<PersonEntity>> NPC = person("npc");

    public static final DeferredItem<PhoneItem> PHONE = ITEMS.register("phone", () -> new PhoneItem(new Item.Properties().stacksTo(1)));
    /** Dollars on the ground; they turn into money when picked up. */
    public static final DeferredItem<Item> DOLLARS = ITEMS.registerSimpleItem("dollars", new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> PACKAGE = ITEMS.registerSimpleItem("package", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> USB_STICK = ITEMS.registerSimpleItem("usb_stick", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> LEDGER = ITEMS.registerSimpleItem("ledger", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> KEYCARD = ITEMS.registerSimpleItem("keycard", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> LOCKPICK = ITEMS.registerSimpleItem("lockpick", new Item.Properties().stacksTo(16));
    public static final DeferredItem<MedkitItem> MEDKIT = ITEMS.register("medkit", () -> new MedkitItem(new Item.Properties().stacksTo(8)));
    public static final DeferredItem<CarItem> CAR_KEY = ITEMS.register("car_key", () -> new CarItem(new Item.Properties().stacksTo(1)));

    public static final Supplier<SoundEvent> ENGINE = sound("engine");
    public static final Supplier<SoundEvent> SIREN = sound("siren");
    public static final Supplier<SoundEvent> HORN = sound("horn");
    public static final Supplier<SoundEvent> CASH = sound("cash");
    public static final Supplier<SoundEvent> WASTED = sound("wasted");
    public static final Supplier<SoundEvent> BUSTED = sound("busted");
    public static final Supplier<SoundEvent> STAR = sound("star");
    public static final Supplier<SoundEvent> CLEAR = sound("clear");
    public static final Supplier<SoundEvent> CRASH = sound("crash");
    public static final Supplier<SoundEvent> PHONE_RING = sound("phone");
    public static final Supplier<SoundEvent> SKID = sound("skid");
    /** Played by stories when a job is done. */
    public static final Supplier<SoundEvent> PASSED = sound("passed");

    public static final Supplier<AttachmentType<PlayerState>> PLAYER = ATTACHMENTS.register("player",
            () -> AttachmentType.builder(PlayerState::new).serialize(PlayerState.CODEC).copyOnDeath().build());

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.streetlife")).icon(() -> PHONE.get().getDefaultInstance())
            .displayItems((p, out) -> {
                out.accept(PHONE);
                out.accept(MEDKIT);
                out.accept(LOCKPICK);
                out.accept(PACKAGE);
                out.accept(USB_STICK);
                out.accept(LEDGER);
                out.accept(KEYCARD);
                for (CarType t : CarType.values()) out.accept(CarItem.of(t));
            }).build());

    public static final ResourceKey<DamageType> RUN_OVER = ResourceKey.create(Registries.DAMAGE_TYPE, Streetlife.id("run_over"));
    public static final ResourceKey<DamageType> CAR_CRASH = ResourceKey.create(Registries.DAMAGE_TYPE, Streetlife.id("car_crash"));

    private Registry() {}

    static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        ATTACHMENTS.register(bus);
        TABS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            for (var t : java.util.List.of(CIVILIAN, COP, SWAT, GANGSTER, NPC)) e.put(t.get(), PersonEntity.attributes().build());
        });
    }

    public static DamageSource damage(Level level, ResourceKey<DamageType> type, @Nullable Entity direct, @Nullable Entity cause) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), direct, cause);
    }

    private static Supplier<EntityType<PersonEntity>> person(String name) {
        return ENTITIES.register(name, () -> EntityType.Builder.<PersonEntity>of(PersonEntity::new, MobCategory.MISC)
                .sized(0.6F, 1.8F).eyeHeight(1.62F).ridingOffset(-0.6F).clientTrackingRange(8).build(name));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Streetlife.id(name)));
    }
}
