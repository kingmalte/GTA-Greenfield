package streetlife;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

/** GTA-style city life for the Greenfield map. */
@Mod(Streetlife.ID)
public final class Streetlife {
    public static final String ID = "streetlife";
    public static final Logger LOG = LogUtils.getLogger();

    public Streetlife(IEventBus modBus, ModContainer container) {
        Registry.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
