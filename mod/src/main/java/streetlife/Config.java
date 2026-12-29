package streetlife;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue PEDESTRIANS = B.comment("Pedestrians kept around each player")
            .defineInRange("city.pedestrians", 14, 0, 60);
    public static final ModConfigSpec.IntValue TRAFFIC = B.comment("Driving cars kept around each player")
            .defineInRange("city.traffic", 7, 0, 30);
    public static final ModConfigSpec.IntValue PARKED = B.comment("Parked cars kept around each player")
            .defineInRange("city.parkedCars", 8, 0, 40);
    public static final ModConfigSpec.DoubleValue NPC_DAMAGE = B.comment("Damage NPCs deal to players, as a factor")
            .defineInRange("combat.npcDamageToPlayers", 0.35, 0.0, 5.0);
    public static final ModConfigSpec.IntValue MAX_COPS = B.comment("Police officers hunting one player at the same time")
            .defineInRange("police.maxOfficers", 12, 0, 40);
    public static final ModConfigSpec.IntValue BUST_SECONDS = B.comment("Seconds next to an officer until the arrest")
            .defineInRange("police.arrestSeconds", 4, 1, 30);
    public static final ModConfigSpec.BooleanValue BUST_TAKES_AMMO = B.comment("An arrest takes the player's guns and ammunition")
            .define("police.arrestTakesWeapons", false);
    public static final ModConfigSpec.BooleanValue ADVENTURE = B.comment("Players in the city are kept in adventure mode, so that the map stays intact")
            .define("world.adventureMode", true);
    public static final ModConfigSpec.BooleanValue NO_HUNGER = B.comment("Players in the city never get hungry")
            .define("world.noHunger", true);
    public static final ModConfigSpec.IntValue START_MONEY = B.comment("Dollars a new player starts with")
            .defineInRange("money.start", 250, 0, 1_000_000);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
