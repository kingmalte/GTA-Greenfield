package streetlife.person;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Everything that touches Timeless and Classics Zero. */
public final class Guns {
    private Guns() {}

    /** "glock_17" means "tacz:glock_17". */
    public static ResourceLocation id(String id) {
        return id.contains(":") ? ResourceLocation.parse(id) : ResourceLocation.fromNamespaceAndPath("tacz", id);
    }

    public static boolean exists(String id) {
        return TimelessAPI.getCommonGunIndex(id(id)).isPresent();
    }

    /** A loaded gun, or an empty stack when no gun pack has it. */
    public static ItemStack gun(String id, HolderLookup.Provider registries) {
        return TimelessAPI.getCommonGunIndex(id(id)).map(index -> {
            var data = index.getGunData();
            FireMode mode = data.getFireModeSet().contains(FireMode.AUTO) ? FireMode.AUTO : data.getFireModeSet().get(0);
            return GunItemBuilder.create().setId(id(id)).setCount(1).setAmmoCount(data.getAmmoAmount()).setAmmoInBarrel(true).setFireMode(mode).build(registries);
        }).orElse(ItemStack.EMPTY);
    }

    public static ItemStack ammo(String id, int count) {
        return AmmoItemBuilder.create().setId(id(id)).setCount(count).build();
    }

    public static ItemStack attachment(String id) {
        return AttachmentItemBuilder.create().setId(id(id)).setCount(1).build();
    }

    public static boolean isGun(ItemStack stack) {
        return IGun.getIGunOrNull(stack) != null;
    }

    public static boolean holdsGun(LivingEntity e) {
        return isGun(e.getMainHandItem());
    }

    public static void draw(LivingEntity e) {
        IGunOperator.fromLivingEntity(e).draw(e::getMainHandItem);
    }

    /** One pull of the trigger at the target. {@code spread} is in degrees. Returns whether a shot left the barrel. */
    public static boolean shoot(LivingEntity e, LivingEntity target, float spread) {
        IGunOperator op = IGunOperator.fromLivingEntity(e);
        Vec3 d = target.getBoundingBox().getCenter().add(0, 0.25, 0).subtract(e.getEyePosition());
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG) + (float) e.getRandom().triangle(0, spread);
        float pitch = (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG) + (float) e.getRandom().triangle(0, spread * 0.6);
        ShootResult r = op.shoot(() -> pitch, () -> yaw);
        switch (r) {
            case NOT_DRAW -> draw(e);
            case NEED_BOLT -> op.bolt();
            case NO_AMMO -> refill(e.getMainHandItem());
            default -> {}
        }
        return r == ShootResult.SUCCESS;
    }

    private static void refill(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return;
        int n = TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).map(i -> i.getGunData().getAmmoAmount()).orElse(10);
        gun.setCurrentAmmoCount(stack, n);
        gun.setBulletInBarrel(stack, true);
    }

    public static int rounds(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? 0 : gun.getCurrentAmmoCount(stack) + (gun.hasBulletInBarrel(stack) ? 1 : 0);
    }
}
