package streetlife.car;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import streetlife.Registry;

/** Creative tool: puts a car on the ground. */
public class CarItem extends Item {
    public CarItem(Properties p) {
        super(p);
    }

    public static ItemStack of(CarType type) {
        ItemStack s = new ItemStack(Registry.CAR_KEY.get());
        CompoundTag tag = new CompoundTag();
        tag.putString("car", type.id());
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return s;
    }

    private static CarType type(ItemStack s) {
        return CarType.byId(s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("car"));
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.streetlife.car_key.named", Component.translatable("car.streetlife." + type(stack).id()));
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (c.getLevel() instanceof ServerLevel level && c.getPlayer() != null) {
            CarEntity car = CarEntity.spawn(level, type(c.getItemInHand()), null, c.getClickLocation(), c.getPlayer().getYRot(), List.of());
            car.setOwner(c.getPlayer().getUUID());
            car.keep();
            c.getItemInHand().consume(1, c.getPlayer());
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }
}
