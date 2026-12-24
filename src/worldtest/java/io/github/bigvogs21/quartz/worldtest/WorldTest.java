package io.github.bigvogs21.quartz.worldtest;

import baritone.api.BaritoneAPI;
import baritone.api.behavior.IPathingBehavior;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Builds a tunnel in the Nether with 100 buried ores under the player and an exposed vein of 6 further along,
 * then checks that /quartz start collects ore. Runs once with a plain pickaxe and once with Silk Touch.
 */
public final class WorldTest implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("world-test");
    private static final int SETTLE_TICKS = 200;
    private static final int TIME_LIMIT_TICKS = 20 * 90;
    private static final int WANTED = 5;

    private final Minecraft client = Minecraft.getInstance();
    private int ticks = -40;
    private int round = -1;
    private boolean creating;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(c -> tick());
    }

    private void tick() {
        ticks++;
        if (!creating) {
            if (client.getOverlay() == null && client.screen != null && ticks > 0) {
                creating = true;
                createWorld();
            }
            return;
        }
        if (client.player == null) {
            return;
        }
        if (round == -1) {
            nextRound();
            return;
        }
        if (ticks == SETTLE_TICKS) {
            LOGGER.info("Round {}: starting at {}", round, client.player.blockPosition().toShortString());
            client.player.connection.sendCommand("quartz start");
        } else if (ticks > SETTLE_TICKS) {
            Item wanted = round == 0 ? Items.QUARTZ : Items.NETHER_QUARTZ_ORE;
            int collected = client.player.getInventory().countItem(wanted);
            if (ticks % 100 == 0) {
                LOGGER.info("Round {}: tick {}, at {}, collected {}, goal {}", round, ticks,
                        client.player.blockPosition().toShortString(), collected, describeGoal());
            }
            if (collected >= WANTED) {
                LOGGER.info("Round {}: collected {} of {}", round, collected, wanted);
                client.player.connection.sendCommand("quartz stop");
                if (round == 1) {
                    end("WORLD TEST PASSED");
                } else {
                    nextRound();
                }
            } else if (ticks > SETTLE_TICKS + TIME_LIMIT_TICKS) {
                end("WORLD TEST FAILED: collected " + collected + " of " + wanted + " in round " + round);
            }
        }
    }

    private static String describeGoal() {
        IPathingBehavior pathing = BaritoneAPI.getProvider().getPrimaryBaritone().getPathingBehavior();
        String goal = String.valueOf(pathing.getGoal());
        return (pathing.isPathing() ? "(moving) " : "(waiting) ") + goal.substring(0, Math.min(300, goal.length()));
    }

    private void end(String result) {
        LOGGER.info(result);
        round = 2;
        ticks = Integer.MIN_VALUE;
        client.stop();
    }

    private void createWorld() {
        client.options.pauseOnLostFocus = false;
        client.options.renderDistance().set(6);
        LevelSettings settings = new LevelSettings("world-test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        client.createWorldOpenFlows().createFreshLevel("world-test-" + System.currentTimeMillis(), settings,
                new WorldOptions(1234L, false, false), WorldPresets::createNormalWorldDimensions, client.screen);
    }

    private void nextRound() {
        round++;
        ticks = 0;
        int site = round;
        MinecraftServer server = client.getSingleplayerServer();
        server.execute(() -> prepareSite(server, site));
    }

    private static void prepareSite(MinecraftServer server, int site) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        BlockPos origin = new BlockPos(1600 * site, 0, 0);
        fill(nether, origin, 0, 56, 0, 63, 80, 15, Blocks.NETHERRACK);
        fill(nether, origin, 2, 64, 6, 60, 66, 9, Blocks.AIR);
        fill(nether, origin, 3, 60, 3, 12, 60, 12, Blocks.NETHER_QUARTZ_ORE);
        fill(nether, origin, 40, 64, 10, 42, 65, 10, Blocks.NETHER_QUARTZ_ORE);

        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        if (site == 1) {
            pickaxe.enchant(server.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        }
        Inventory inventory = player.getInventory();
        inventory.clearContent();
        inventory.setItem(1, pickaxe);
        inventory.setItem(5, new ItemStack(Items.NETHERRACK, 60));
        player.teleportTo(nether, origin.getX() + 5.5, 64, 7.5, 0, 0);
    }

    private static void fill(ServerLevel level, BlockPos origin, int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(x1, y1, z1, x2, y2, z2)) {
            level.setBlock(pos.offset(origin), block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}
