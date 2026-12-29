package streetlife.car;

import java.util.Locale;
import net.minecraft.util.RandomSource;

/**
 * The cars of the city. Speeds are in blocks per tick (1.0 = 72 km/h).
 * Body measures are in blocks and only used by the renderer; every car collides as the same box.
 */
public enum CarType {
    //        speed  accel  grip  health seats price  traffic  len   width  hood  cabinFrom cabinTo roof  ground
    COMPACT(  1.00F, .022F, .16F,  70, 4,   4_000, 6, 3.7F, 1.8F, .85F, -.95F, 1.55F, 1.55F, .28F),
    SEDAN(    1.15F, .024F, .15F,  90, 4,   9_000, 8, 4.5F, 1.9F, .85F, -1.0F, 1.35F, 1.50F, .28F),
    TAXI(     1.15F, .024F, .15F,  90, 4,   8_000, 3, 4.5F, 1.9F, .85F, -1.0F, 1.35F, 1.50F, .28F),
    SUV(      1.10F, .022F, .15F, 120, 4,  18_000, 4, 4.6F, 2.0F, 1.05F, -.95F, 2.05F, 1.85F, .38F),
    PICKUP(   1.05F, .022F, .13F, 120, 2,  14_000, 4, 5.0F, 2.0F, 1.05F, -.85F, .75F, 1.80F, .40F),
    VAN(       .95F, .017F, .13F, 130, 2,  12_000, 3, 4.9F, 2.0F, 1.05F, -1.65F, 2.40F, 2.20F, .35F),
    MUSCLE(   1.40F, .034F, .10F,  95, 2,  32_000, 2, 4.7F, 1.95F, .88F, -.55F, 1.55F, 1.42F, .26F),
    SPORTS(   1.65F, .040F, .17F,  80, 2,  75_000, 1, 4.3F, 1.95F, .72F, -.85F, 1.20F, 1.22F, .20F),
    LIMO(     1.15F, .022F, .13F, 120, 4,  60_000, 0, 6.2F, 1.95F, .88F, -1.6F, 2.30F, 1.52F, .28F),
    POLICE(   1.38F, .032F, .16F, 120, 4,       0, 0, 4.6F, 1.9F, .88F, -1.0F, 1.35F, 1.52F, .28F),
    SWAT(     1.15F, .024F, .14F, 260, 4,       0, 0, 5.4F, 2.15F, 1.15F, -1.75F, 2.65F, 2.45F, .40F);

    private static final int[] PAINT = {0xF1F1EF, 0x1C1D20, 0x8C9196, 0x4B5157, 0x9E1B1E, 0x1F3F7A, 0x2C5E3B, 0xC9B48A, 0x5B3423, 0xD8871C, 0x2F8F9D, 0x7A2A5B};

    public final float speed, accel, grip;
    public final int health, seats, price, traffic;
    public final float length, width, hood, cabinFrom, cabinTo, roof, ground;

    CarType(float speed, float accel, float grip, int health, int seats, int price, int traffic,
            float length, float width, float hood, float cabinFrom, float cabinTo, float roof, float ground) {
        this.speed = speed;
        this.accel = accel;
        this.grip = grip;
        this.health = health;
        this.seats = seats;
        this.price = price;
        this.traffic = traffic;
        this.length = length;
        this.width = width;
        this.hood = hood;
        this.cabinFrom = cabinFrom;
        this.cabinTo = cabinTo;
        this.roof = roof;
        this.ground = ground;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean police() {
        return this == POLICE || this == SWAT;
    }

    public static CarType byId(String id) {
        for (CarType t : values()) if (t.id().equals(id)) return t;
        return SEDAN;
    }

    public static boolean exists(String id) {
        for (CarType t : values()) if (t.id().equals(id)) return true;
        return false;
    }

    public int paint(RandomSource random) {
        return switch (this) {
            case TAXI -> 0xE8B416;
            case POLICE -> 0xF1F1EF;
            case SWAT, LIMO -> 0x1C1D20;
            default -> PAINT[random.nextInt(PAINT.length)];
        };
    }

    public static CarType randomTraffic(RandomSource random) {
        int sum = 0;
        for (CarType t : values()) sum += t.traffic;
        int n = random.nextInt(sum);
        for (CarType t : values()) if ((n -= t.traffic) < 0) return t;
        return SEDAN;
    }
}
