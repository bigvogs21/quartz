package io.github.bigvogs21.quartz;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Runs one mining session at a time. Everything here is called on the client thread. */
final class QuartzMiner {
    /** Whether to target only ore with an open side. This is the one difference on the exposed-ore-only branch. */
    private static final boolean EXPOSED_ONLY = false;
    private static final String ORE = EXPOSED_ONLY ? "exposed quartz ore" : "quartz ore";

    private final Minecraft client = Minecraft.getInstance();
    private final QuartzProcess process = new QuartzProcess(EXPOSED_ONLY);

    private boolean registered;
    private boolean running;
    private int quartzAtStart;
    private int oreAtStart;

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

        quartzAtStart = player.getInventory().countItem(Items.QUARTZ);
        oreAtStart = player.getInventory().countItem(Items.NETHER_QUARTZ_ORE);
        running = true;
        if (!registered) {
            baritone().getPathingControlManager().registerProcess(process);
            registered = true;
        }

        if (process.start()) {
            say("Mining nearby " + ORE + ". Use /quartz stop to stop.");
        } else {
            finish("No reachable " + ORE + " in the loaded area. Ore that would let lava out is skipped.");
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
            return;
        }
        if (player.isDeadOrDying()) {
            finish("You died, so mining stopped.");
            return;
        }
        if (player.level().dimension() != Level.NETHER) {
            finish("You left the Nether, so mining stopped.");
            return;
        }
        String problem = findProblem(player);
        if (problem != null) {
            finish(problem);
        } else if (!process.isActive()) {
            // Baritone's own #stop also ends the process.
            finish(process.ranOut()
                    ? "No more reachable " + ORE + " in the loaded area. Ore that would let lava out is skipped."
                    : "Stopped.");
        }
    }

    private void finish(String reason) {
        running = false;
        baritone().getPathingBehavior().cancelEverything();
        if (client.player != null) {
            Inventory inventory = client.player.getInventory();
            int quartz = Math.max(0, inventory.countItem(Items.QUARTZ) - quartzAtStart);
            int ore = Math.max(0, inventory.countItem(Items.NETHER_QUARTZ_ORE) - oreAtStart);
            say(reason + " Collected: " + quartz + " quartz" + (ore > 0 ? " and " + ore + " quartz ore." : "."));
        }
    }

    /** Returns why mining can't go on, or null if it can. */
    private static String findProblem(LocalPlayer player) {
        Inventory inventory = player.getInventory();
        if (!hasHotbarPickaxe(inventory)) {
            return "Put a pickaxe in your hotbar. Quartz ore drops nothing without one.";
        }
        // Silk Touch drops the ore block instead of quartz.
        if (inventory.getFreeSlot() == -1
                && inventory.getSlotWithRemainingSpace(new ItemStack(Items.QUARTZ)) == -1
                && inventory.getSlotWithRemainingSpace(new ItemStack(Items.NETHER_QUARTZ_ORE)) == -1) {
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
