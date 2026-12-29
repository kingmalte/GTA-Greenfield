package streetlife.data;

import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import streetlife.story.SpawnOrder;

/** Whether this world is a Streetlife city, and the mission spawns that wait for a player to come near. */
public final class WorldState extends SavedData {
    private static final String FILE = "streetlife";

    public boolean active;
    /** Set when the automatic setup has looked at this world once, so that switching it off by hand stays off. */
    public boolean checked;
    public final Map<String, SpawnOrder> orders = new LinkedHashMap<>();

    public static WorldState of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(WorldState::new, WorldState::load), FILE);
    }

    private static WorldState load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldState s = new WorldState();
        s.active = tag.getBoolean("active");
        s.checked = tag.getBoolean("checked");
        Codec<Map<String, SpawnOrder>> codec = Codec.unboundedMap(Codec.STRING, SpawnOrder.CODEC);
        if (tag.contains("orders")) codec.parse(NbtOps.INSTANCE, tag.get("orders")).resultOrPartial(streetlife.Streetlife.LOG::warn).ifPresent(s.orders::putAll);
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("active", active);
        tag.putBoolean("checked", checked);
        Tag o = Codec.unboundedMap(Codec.STRING, SpawnOrder.CODEC).encodeStart(NbtOps.INSTANCE, orders).getOrThrow();
        tag.put("orders", o);
        return tag;
    }
}
