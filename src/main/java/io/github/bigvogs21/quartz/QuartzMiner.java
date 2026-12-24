package io.github.bigvogs21.quartz;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.Settings;
import baritone.api.process.IMineProcess;
import baritone.api.utils.BlockOptionalMetaLookup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.function.Consumer;

/** Runs one mining session at a time. Everything here is called on the client thread. */
final class QuartzMiner {
    /** Whether to target only ore with an open side. This is the one difference on the exposed-ore-only branch. */
    private static final boolean EXPOSED_ONLY = false;
    private static final String ORE = EXPOSED_ONLY ? "exposed quartz ore" : "quartz ore";

    private static final int FIRST_SEARCH_LIMIT = 64;
    private static final int SEARCH_GROWTH = 4;
    private static final int NARROW_AGAIN_TICKS = 200;
    private static final int SEARCH_RADIUS_CHUNKS = 32;

    private final Minecraft client = Minecraft.getInstance();
    private final BorrowedSettings borrowed = new BorrowedSettings();

    private boolean running;
    private boolean cancelledInBaritone;
    private int quartzAtStart;
    private int oreAtStart;

    private BlockOptionalMetaLookup target;
    private int searchLimit;
    private int ticksSinceSearch;
    private int collectedAtSearch;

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
        cancelledInBaritone = false;
        borrowSettings();
        target = new QuartzLookup();

        if (search(FIRST_SEARCH_LIMIT)) {
            say("Mining nearby " + ORE + ". Use /quartz stop to stop.");
        } else {
            finish("No reachable " + ORE + " in the loaded area. Ore touching lava is skipped.");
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
        if (cancelledInBaritone) {
            finish("Stopped.");
            return;
        }
        String problem = findProblem(player);
        if (problem != null) {
            finish(problem);
            return;
        }

        ticksSinceSearch++;
        boolean collectedSome = collected(player) > collectedAtSearch;
        if (!baritone().getMineProcess().isActive()) {
            // Searching again forgets which ore was unreachable, so without progress only ever search wider.
            boolean found = collectedSome
                    ? search(FIRST_SEARCH_LIMIT)
                    : !searchedEverything() && search(searchLimit * SEARCH_GROWTH);
            if (!found) {
                finish("No more reachable " + ORE + " in the loaded area. Ore touching lava is skipped.");
            }
        } else if (collectedSome && searchLimit > FIRST_SEARCH_LIMIT && ticksSinceSearch >= NARROW_AGAIN_TICKS) {
            // A wide search is slow to repeat, and we may have reached a place that doesn't need one.
            search(FIRST_SEARCH_LIMIT);
        }
    }

    private void borrowSettings() {
        Settings settings = BaritoneAPI.getSettings();
        // By default Baritone tunnels off to explore when it knows of no ore.
        borrowed.set(settings.exploreForBlocks, false);
        borrowed.set(settings.allowOnlyExposedOres, EXPOSED_ONLY);
        borrowed.set(settings.mineMaxOreLocationsCount, FIRST_SEARCH_LIMIT);
        borrowed.set(settings.notificationOnMineFail, false);
        Consumer<Component> chat = settings.logger.value;
        borrowed.set(settings.logger, message -> {
            String text = message.getString();
            if (text.contains("ok canceled")) {
                // The player used Baritone's own #stop.
                cancelledInBaritone = true;
            }
            // Expected while the search widens, and we report the outcome ourselves.
            if (!text.contains("No locations for")) {
                chat.accept(message);
            }
        });
    }

    /**
     * Starts mining, and returns whether there is anything to mine.
     *
     * <p>Baritone takes the first {@code mineMaxOreLocationsCount} ores it comes across and only then drops the
     * unsuitable ones, such as buried ore. One chunk can hold more than the default 64, so usable ore a little
     * further away is never looked at. Raise the limit until something usable turns up or all ore has been seen.
     */
    private boolean search(int firstLimit) {
        IMineProcess mining = baritone().getMineProcess();
        searchLimit = firstLimit;
        ticksSinceSearch = 0;
        collectedAtSearch = collected(client.player);
        while (true) {
            BaritoneAPI.getSettings().mineMaxOreLocationsCount.value = searchLimit;
            // This scans right away, and is no longer active if it found nothing usable.
            mining.mine(target);
            if (mining.isActive()) {
                return true;
            }
            if (searchedEverything()) {
                return false;
            }
            searchLimit *= SEARCH_GROWTH;
        }
    }

    private boolean searchedEverything() {
        return BaritoneAPI.getProvider().getWorldScanner()
                .scanChunkRadius(baritone().getPlayerContext(), target, searchLimit, 10, SEARCH_RADIUS_CHUNKS)
                .size() < searchLimit;
    }

    private void finish(String reason) {
        running = false;
        baritone().getPathingBehavior().cancelEverything();
        borrowed.restore();
        if (client.player != null) {
            Inventory inventory = client.player.getInventory();
            int quartz = Math.max(0, inventory.countItem(Items.QUARTZ) - quartzAtStart);
            int ore = Math.max(0, inventory.countItem(Items.NETHER_QUARTZ_ORE) - oreAtStart);
            say(reason + " Collected: " + quartz + " quartz" + (ore > 0 ? " and " + ore + " quartz ore." : "."));
        }
    }

    private static int collected(LocalPlayer player) {
        Inventory inventory = player.getInventory();
        return inventory.countItem(Items.QUARTZ) + inventory.countItem(Items.NETHER_QUARTZ_ORE);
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

    /** Quartz ore, also picking up the ore blocks that Silk Touch drops. Baritone only expects quartz. */
    private static final class QuartzLookup extends BlockOptionalMetaLookup {
        QuartzLookup() {
            super(Blocks.NETHER_QUARTZ_ORE);
        }

        @Override
        public boolean has(ItemStack stack) {
            return stack.is(Items.QUARTZ) || stack.is(Items.NETHER_QUARTZ_ORE);
        }
    }
}
