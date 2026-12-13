package dev.kusai.server;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * The "KusaiClient handshake" channel. KusaiClient players listen on it, so a Kusai-only server
 * can tell them apart from other clients when they connect.
 */
public class KusaiNet implements ModInitializer {
    public record Hello() implements CustomPayload {
        public static final Id<Hello> ID = new Id<>(Identifier.of("kusai", "hello"));
        public static final PacketCodec<PacketByteBuf, Hello> CODEC = PacketCodec.unit(new Hello());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.configurationS2C().register(Hello.ID, Hello.CODEC);
    }
}
