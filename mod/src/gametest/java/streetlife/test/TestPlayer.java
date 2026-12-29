package streetlife.test;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.jetbrains.annotations.Nullable;

/** A survival player without a client: known to the server and the level, and what is sent to it is dropped. */
final class TestPlayer extends ServerPlayer {
    private TestPlayer(ServerLevel level, GameProfile profile) {
        super(level.getServer(), level, profile, ClientInformation.createDefault());
        connection = new ServerGamePacketListenerImpl(level.getServer(), embedded(), this, CommonListenerCookie.createInitial(profile, false)) {
            @Override
            public void send(Packet<?> packet, @Nullable PacketSendListener listener) {}

            @Override
            public void send(Packet<?> packet) {}
        };
    }

    private static Connection embedded() {
        Connection c = new Connection(PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(c);
        return c;
    }

    static TestPlayer join(ServerLevel level) {
        UUID id = UUID.randomUUID();
        TestPlayer p = new TestPlayer(level, new GameProfile(id, "t" + id.toString().substring(0, 8)));
        TestPlayer.<Map<UUID, ServerPlayer>>list(level, "playersByUUID").put(id, p);
        TestPlayer.<List<ServerPlayer>>list(level, "players").add(p);
        level.addNewPlayer(p);
        return p;
    }

    void leave() {
        TestPlayer.<List<ServerPlayer>>list(serverLevel(), "players").remove(this);
        TestPlayer.<Map<UUID, ServerPlayer>>list(serverLevel(), "playersByUUID").remove(getUUID());
        if (!isRemoved()) serverLevel().removePlayerImmediately(this, RemovalReason.DISCARDED);
    }

    @SuppressWarnings("unchecked")
    private static <T> T list(ServerLevel level, String field) {
        try {
            Field f = PlayerList.class.getDeclaredField(field);
            f.setAccessible(true);
            return (T) f.get(level.getServer().getPlayerList());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
