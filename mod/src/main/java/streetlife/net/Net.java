package streetlife.net;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import streetlife.Config;
import streetlife.Streetlife;
import streetlife.car.CarEntity;
import streetlife.city.City;
import streetlife.city.Shops;
import streetlife.client.ClientNet;
import streetlife.data.CityData;
import streetlife.data.PlayerState;
import streetlife.person.PersonEntity;
import streetlife.phone.Phone;
import streetlife.story.Missions;

/** Everything the client and the server tell each other. The server checks each request on its own. */
@EventBusSubscriber(modid = Streetlife.ID, bus = EventBusSubscriber.Bus.MOD)
public final class Net {
    public enum Banner { WASTED, BUSTED }

    public enum Press { CAR, HORN, PHONE }

    /** {@code bust} and {@code progress} run from 0 to 1; {@code label} is empty when there is no progress to show. */
    public record Hud(boolean city, long money, int stars, boolean searching, float bust, String label, float progress) implements CustomPacketPayload {
        static final Type<Hud> TYPE = new Type<>(Streetlife.id("hud"));
        static final StreamCodec<ByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeBoolean(h.city);
            b.writeLong(h.money);
            b.writeByte(h.stars);
            b.writeBoolean(h.searching);
            b.writeFloat(h.bust);
            ByteBufCodecs.STRING_UTF8.encode(b, h.label);
            b.writeFloat(h.progress);
        }, b -> new Hud(b.readBoolean(), b.readLong(), b.readByte(), b.readBoolean(), b.readFloat(), ByteBufCodecs.STRING_UTF8.decode(b), b.readFloat()));

        @Override
        public Type<Hud> type() {
            return TYPE;
        }
    }

    public record ShowBanner(int kind, long cost) implements CustomPacketPayload {
        static final Type<ShowBanner> TYPE = new Type<>(Streetlife.id("banner"));
        static final StreamCodec<ByteBuf, ShowBanner> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ShowBanner::kind, ByteBufCodecs.VAR_LONG, ShowBanner::cost, ShowBanner::new);

        @Override
        public Type<ShowBanner> type() {
            return TYPE;
        }
    }

    public record OpenShop(String shop, int clerk, String name, List<CityData.Offer> offers) implements CustomPacketPayload {
        static final Type<OpenShop> TYPE = new Type<>(Streetlife.id("shop"));
        static final StreamCodec<ByteBuf, OpenShop> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, OpenShop::shop, ByteBufCodecs.VAR_INT, OpenShop::clerk,
                ByteBufCodecs.STRING_UTF8, OpenShop::name, ByteBufCodecs.fromCodec(CityData.Offer.CODEC.listOf()), OpenShop::offers, OpenShop::new);

        @Override
        public Type<OpenShop> type() {
            return TYPE;
        }
    }

    /** A place on the phone. {@code fare} is what a taxi costs, or -1 when no taxi goes there. */
    public record Destination(String id, String name, BlockPos pos, long fare) {
        static final StreamCodec<ByteBuf, Destination> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Destination::id, ByteBufCodecs.STRING_UTF8, Destination::name,
                BlockPos.STREAM_CODEC, Destination::pos, ByteBufCodecs.VAR_LONG, Destination::fare, Destination::new);
    }

    public record OpenPhone(List<Destination> places, List<PlayerState.Owned> garage, long mechanic, long lawyer) implements CustomPacketPayload {
        static final Type<OpenPhone> TYPE = new Type<>(Streetlife.id("phone"));
        static final StreamCodec<ByteBuf, OpenPhone> CODEC = StreamCodec.composite(Destination.CODEC.apply(ByteBufCodecs.list()), OpenPhone::places,
                ByteBufCodecs.fromCodec(PlayerState.Owned.CODEC.listOf()), OpenPhone::garage, ByteBufCodecs.VAR_LONG, OpenPhone::mechanic, ByteBufCodecs.VAR_LONG, OpenPhone::lawyer, OpenPhone::new);

        @Override
        public Type<OpenPhone> type() {
            return TYPE;
        }
    }

    public record KeyPress(int key) implements CustomPacketPayload {
        static final Type<KeyPress> TYPE = new Type<>(Streetlife.id("key"));
        static final StreamCodec<ByteBuf, KeyPress> CODEC = ByteBufCodecs.VAR_INT.map(KeyPress::new, KeyPress::key);

        @Override
        public Type<KeyPress> type() {
            return TYPE;
        }
    }

    public record Buy(String shop, int clerk, int offer) implements CustomPacketPayload {
        static final Type<Buy> TYPE = new Type<>(Streetlife.id("buy"));
        static final StreamCodec<ByteBuf, Buy> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Buy::shop, ByteBufCodecs.VAR_INT, Buy::clerk, ByteBufCodecs.VAR_INT, Buy::offer, Buy::new);

        @Override
        public Type<Buy> type() {
            return TYPE;
        }
    }

    /** The driver's own game saw the car stop dead; the server only sees packets, which come in bursts. */
    public record Crash(float force) implements CustomPacketPayload {
        static final Type<Crash> TYPE = new Type<>(Streetlife.id("crash"));
        static final StreamCodec<ByteBuf, Crash> CODEC = ByteBufCodecs.FLOAT.map(Crash::new, Crash::force);

        @Override
        public Type<Crash> type() {
            return TYPE;
        }
    }

    /** {@code what}: taxi (a place id), garage (an index), lawyer or job. */
    public record PhoneCall(String what, String arg) implements CustomPacketPayload {
        static final Type<PhoneCall> TYPE = new Type<>(Streetlife.id("phone_call"));
        static final StreamCodec<ByteBuf, PhoneCall> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, PhoneCall::what, ByteBufCodecs.STRING_UTF8, PhoneCall::arg, PhoneCall::new);

        @Override
        public Type<PhoneCall> type() {
            return TYPE;
        }
    }

    private Net() {}

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("1");
        r.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> ClientNet.hud(p));
        r.playToClient(ShowBanner.TYPE, ShowBanner.CODEC, (p, c) -> ClientNet.banner(p));
        r.playToClient(OpenShop.TYPE, OpenShop.CODEC, (p, c) -> ClientNet.shop(p));
        r.playToClient(OpenPhone.TYPE, OpenPhone.CODEC, (p, c) -> ClientNet.phone(p));
        toServer(r, KeyPress.TYPE, KeyPress.CODEC, (p, c) -> press((ServerPlayer) c.player(), p.key));
        toServer(r, Buy.TYPE, Buy.CODEC, (p, c) -> Shops.buy((ServerPlayer) c.player(), p));
        toServer(r, Crash.TYPE, Crash.CODEC, (p, c) -> {
            if (c.player().getVehicle() instanceof CarEntity car && car.playerDriver() == c.player()) car.crash(p.force);
        });
        toServer(r, PhoneCall.TYPE, PhoneCall.CODEC, (p, c) -> Phone.call((ServerPlayer) c.player(), p));
    }

    private static <T extends CustomPacketPayload> void toServer(PayloadRegistrar r, CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, IPayloadHandler<T> handler) {
        r.playToServer(type, codec, handler);
    }

    private static void press(ServerPlayer player, int key) {
        if (key < 0 || key >= Press.values().length || !player.isAlive() || player.isSpectator()) return;
        switch (Press.values()[key]) {
            case PHONE -> Phone.open(player);
            case HORN -> {
                if (player.getVehicle() instanceof CarEntity car && car.playerDriver() == player) car.horn();
            }
            case CAR -> {
                if (player.getVehicle() instanceof CarEntity) player.stopRiding();
                else if (!player.isPassenger()) player.serverLevel().getEntitiesOfClass(CarEntity.class, player.getBoundingBox().inflate(4.5, 2, 4.5)).stream()
                        .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).ifPresent(c -> c.enter(player));
            }
        }
    }

    public static void openShop(ServerPlayer player, String id, CityData.Shop shop, PersonEntity clerk) {
        PacketDistributor.sendToPlayer(player, new OpenShop(id, clerk.getId(), shop.name(), new ArrayList<>(shop.offers())));
    }

    public static void banner(ServerPlayer player, Banner banner, long cost) {
        PacketDistributor.sendToPlayer(player, new ShowBanner(banner.ordinal(), cost));
    }

    /** Sends the HUD when it changed. */
    public static void syncHud(ServerPlayer player, PlayerState s) {
        Missions.Progress p = Missions.progress(player);
        float bust = s.bustTicks / (Config.BUST_SECONDS.get() * 20F);
        Hud h = new Hud(City.active(player.server), s.money, s.lastStars, s.lastStars > 0 && s.unseen > 30, Math.round(bust * 40) / 40F,
                p == null ? "" : p.label(), p == null ? 0 : Math.round(p.value() * 100) / 100F);
        if (h.equals(s.sentHud)) return;
        s.sentHud = h;
        PacketDistributor.sendToPlayer(player, h);
    }
}
