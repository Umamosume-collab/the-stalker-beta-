package com.thestalker;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Avisa al jugador para que empiece la niebla / la canción o el jumpscare. */
public class Network {
    private static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TheStalker.MODID, "main"), () -> "1", "1"::equals, "1"::equals);

    public static void register() {
        CANAL.registerMessage(0, FogPacket.class, FogPacket::encode, FogPacket::decode, FogPacket::handle);
        CANAL.registerMessage(1, JumpscarePacket.class, JumpscarePacket::encode, JumpscarePacket::decode,
                JumpscarePacket::handle);
        CANAL.registerMessage(2, FlickerPacket.class, FlickerPacket::encode, FlickerPacket::decode,
                FlickerPacket::handle);
        CANAL.registerMessage(3, RetoPacket.class, RetoPacket::encode, RetoPacket::decode, RetoPacket::handle);
        CANAL.registerMessage(4, BrazoPacket.class, BrazoPacket::encode, BrazoPacket::decode, BrazoPacket::handle);
    }

    public static void sendFog(ServerPlayer player, int ticks) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> player), new FogPacket(ticks));
    }

    public static void sendJumpscare(ServerPlayer player, int ticks, int cara) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> player), new JumpscarePacket(ticks, cara));
    }

    public static void sendFlicker(ServerPlayer player, int ticks) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> player), new FlickerPacket(ticks));
    }

    /** accion: 1 = empieza la canción del Brazo, 2 = el Brazo se ha ido (en x,y,z), 0 = para ya. */
    public static void sendBrazo(ServerPlayer player, int accion, double x, double y, double z) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> player), new BrazoPacket(accion, x, y, z));
    }

    public record BrazoPacket(int accion, double x, double y, double z) {
        static void encode(BrazoPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.accion);
            buf.writeDouble(msg.x);
            buf.writeDouble(msg.y);
            buf.writeDouble(msg.z);
        }

        static BrazoPacket decode(FriendlyByteBuf buf) {
            return new BrazoPacket(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble());
        }

        static void handle(BrazoPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() ->
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientArm.recibir(msg.accion, msg.x, msg.y, msg.z)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** ticks = 0 quita el reto de la pantalla y para la canción. */
    public static void sendReto(ServerPlayer player, String texto, int ticksPopup, int ticks) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> player), new RetoPacket(texto, ticksPopup, ticks));
    }

    public record RetoPacket(String texto, int ticksPopup, int ticks) {
        static void encode(RetoPacket msg, FriendlyByteBuf buf) {
            buf.writeUtf(msg.texto);
            buf.writeVarInt(msg.ticksPopup);
            buf.writeVarInt(msg.ticks);
        }

        static RetoPacket decode(FriendlyByteBuf buf) {
            return new RetoPacket(buf.readUtf(), buf.readVarInt(), buf.readVarInt());
        }

        static void handle(RetoPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() ->
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                        if (msg.ticks <= 0) {
                            ClientChallenge.parar();
                        } else {
                            ClientChallenge.start(msg.texto, msg.ticksPopup, msg.ticks);
                        }
                    }));
            ctx.get().setPacketHandled(true);
        }
    }

    public record FlickerPacket(int ticks) {
        static void encode(FlickerPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.ticks);
        }

        static FlickerPacket decode(FriendlyByteBuf buf) {
            return new FlickerPacket(buf.readVarInt());
        }

        static void handle(FlickerPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() ->
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFlicker.start(msg.ticks)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record FogPacket(int ticks) {
        static void encode(FogPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.ticks);
        }

        static FogPacket decode(FriendlyByteBuf buf) {
            return new FogPacket(buf.readVarInt());
        }

        static void handle(FogPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() ->
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFog.start(msg.ticks)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record JumpscarePacket(int ticks, int cara) {
        static void encode(JumpscarePacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.ticks);
            buf.writeVarInt(msg.cara);
        }

        static JumpscarePacket decode(FriendlyByteBuf buf) {
            return new JumpscarePacket(buf.readVarInt(), buf.readVarInt());
        }

        static void handle(JumpscarePacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() ->
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientJumpscare.start(msg.ticks, msg.cara)));
            ctx.get().setPacketHandled(true);
        }
    }
}
