package io.github.bigvogs21.quartz;

import baritone.api.BaritoneAPI;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class QuartzBotClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("quartz-bot");

    private final QuartzMiner miner = new QuartzMiner();

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(literal("quartz")
                        .then(literal("start").executes(context -> {
                            miner.start();
                            return 1;
                        }))
                        .then(literal("stop").executes(context -> {
                            miner.stop();
                            return 1;
                        }))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> miner.tick());

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            // Also proves that the bundled Baritone started. CI looks for this line.
            BaritoneAPI.getProvider().getPrimaryBaritone();
            LOGGER.info("Quartz Bot is ready");
        });
    }
}
