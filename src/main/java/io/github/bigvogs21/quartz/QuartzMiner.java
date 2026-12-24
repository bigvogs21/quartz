package io.github.bigvogs21.quartz;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Runs one mining session at a time. Everything here is called on the client thread. */
final class QuartzMiner {
    private final Minecraft client = Minecraft.getInstance();

    private boolean running;
    private int quartzAtStart;
    private boolean savedExploreForBlocks;
    private boolean savedAllowOnlyExposedOres;

    void start() {
        LocalPlayer player = client.player;
        if (player == null) {
            return;
        }
        if (running) {
            say("Already mining. Use /quartz stop to stop.");
            return;
        }
        if (player.level().dimension() != Level.NETHER) {
            say("Quartz only generates in the Nether. Go there first.");
            return;
        }
        String problem = findProblem(player);
        if (problem != null) {
            say(problem);
            return;
        }

        // By default Baritone tunnels off to explore when it knows of no ore. Stop there instead.
        Settings settings = BaritoneAPI.getSettings();
        savedExploreForBlocks = settings.exploreForBlocks.value;
        settings.exploreForBlocks.value = false;
        // Only target ore with an open side, not ore buried in other blocks.
        savedAllowOnlyExposedOres = settings.allowOnlyExposedOres.value;
        settings.allowOnlyExposedOres.value = true;
        quartzAtStart = player.getInventory().countItem(Items.QUARTZ);
        running = true;

        // mine() scans the loaded chunks right away, and is no longer active if it found nothing.
        baritone().getMineProcess().mine(Blocks.NETHER_QUARTZ_ORE);
        if (baritone().getMineProcess().isActive()) {
            say("Mining nearby exposed quartz. Use /quartz stop to stop.");
        } else {
            finish("No reachable exposed quartz ore in the loaded area.");
        }
    }

    void stop() {
        if (running) {
            finish("Stopped.");
        } else {
            say("Not mining.");
        }
    }

    void tick() {
        if (!running) {
            return;
        }
        LocalPlayer player = client.player;
        if (player == null) {
            finish("Left the world.");
        } else if (player.isDeadOrDying()) {
            finish("You died, so mining stopped.");
        } else if (player.level().dimension() != Level.NETHER) {
            finish("You left the Nether, so mining stopped.");
        } else if (!baritone().getMineProcess().isActive()) {
            finish("No more reachable exposed quartz ore in the loaded area.");
        } else {
            String problem = findProblem(player);
            if (problem != null) {
                finish(problem);
            }
        }
    }

    private void finish(String reason) {
        running = false;
        baritone().getPathingBehavior().cancelEverything();
        Settings settings = BaritoneAPI.getSettings();
        settings.exploreForBlocks.value = savedExploreForBlocks;
        settings.allowOnlyExposedOres.value = savedAllowOnlyExposedOres;
        if (client.player != null) {
            int gained = client.player.getInventory().countItem(Items.QUARTZ) - quartzAtStart;
            say(reason + " Quartz collected: " + Math.max(0, gained) + ".");
        }
    }

    /** Returns why mining can't go on, or null if it can. */
    private static String findProblem(LocalPlayer player) {
        Inventory inventory = player.getInventory();
        if (!hasHotbarPickaxe(inventory)) {
            return "Put a pickaxe in your hotbar. Quartz ore drops nothing without one.";
        }
        if (inventory.getFreeSlot() == -1
                && inventory.getSlotWithRemainingSpace(new ItemStack(Items.QUARTZ)) == -1) {
            return "Your inventory is full.";
        }
        return null;
    }

    private static boolean hasHotbarPickaxe(Inventory inventory) {
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (inventory.getItem(slot).is(ItemTags.PICKAXES)) {
                return true;
            }
        }
        return false;
    }

    private static IBaritone baritone() {
        return BaritoneAPI.getProvider().getPrimaryBaritone();
    }

    private void say(String message) {
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal("[Quartz] " + message), false);
        }
    }
}
