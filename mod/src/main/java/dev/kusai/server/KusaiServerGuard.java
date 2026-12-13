package dev.kusai.server;

import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** On a server made with KusaiClient's "Only KusaiClient players" option: turn away other clients. */
public class KusaiServerGuard implements DedicatedServerModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("Kusai");

    @Override
    public void onInitializeServer() {
        LOG.info("[Kusai] Only KusaiClient players can join this server");
        ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
            if (ServerConfigurationNetworking.canSend(handler, KusaiNet.Hello.ID)) {
                ServerConfigurationNetworking.send(handler, new KusaiNet.Hello());
                return;
            }
            LOG.info("[Kusai] Turned away a player who is not using KusaiClient");
            handler.disconnect(Text.literal("This server is for KusaiClient players only.").formatted(Formatting.WHITE)
                    .append(Text.literal("\n\nDownload KusaiClient and join with its 1.21.11 profile.").formatted(Formatting.GRAY)));
        });
    }
}
