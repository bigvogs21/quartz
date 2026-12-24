package io.github.bigvogs21.quartz;

import baritone.api.pathing.goals.Goal;
import baritone.api.pathing.goals.GoalBlock;
import baritone.api.pathing.goals.GoalComposite;
import baritone.api.pathing.goals.GoalTwoBlocks;
import baritone.api.process.IBaritoneProcess;
import baritone.api.process.PathingCommand;
import baritone.api.process.PathingCommandType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Tells Baritone to walk into the nearest quartz ore, breaking it on the way in, and over dropped quartz. */
final class QuartzProcess implements IBaritoneProcess {
    private static final int SEARCH_INTERVAL_TICKS = 20;
    private static final double DROP_RANGE = 16;
    /** How many of the nearest targets to give up on when Baritone finds no path to any of them. */
    private static final int GIVE_UP_COUNT = 8;

    private final Minecraft client = Minecraft.getInstance();
    private final OreFinder finder;

    private final Set<BlockPos> unreachable = new HashSet<>();
    private List<BlockPos> ores = List.of();
    private int ticksUntilSearch;
    private boolean active;
    private boolean ranOut;

    QuartzProcess(boolean exposedOnly) {
        finder = new OreFinder(exposedOnly);
    }

    /** Starts mining, and returns whether there is anything to mine. */
    boolean start() {
        unreachable.clear();
        ranOut = false;
        search();
        active = !ores.isEmpty();
        return active;
    }

    /** Whether mining ended because nothing usable was left, rather than because something stopped it. */
    boolean ranOut() {
        return ranOut;
    }

    static boolean isQuartz(ItemStack stack) {
        // Silk Touch drops the ore block instead of quartz.
        return stack.is(Items.QUARTZ) || stack.is(Items.NETHER_QUARTZ_ORE);
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public PathingCommand onTick(boolean calcFailed, boolean isSafeToCancel) {
        ClientLevel level = client.level;
        if (level == null || client.player == null) {
            active = false;
            return null;
        }
        List<BlockPos> drops = findDrops(level);
        if (calcFailed) {
            giveUpOnNearest(drops);
        }
        boolean mined = ores.removeIf(pos -> unreachable.contains(pos) || !finder.isUsable(level, pos));
        if (mined || --ticksUntilSearch <= 0) {
            search();
        }
        if (ores.isEmpty() && drops.isEmpty()) {
            active = false;
            ranOut = true;
            return null;
        }

        List<Goal> goals = new ArrayList<>();
        drops.forEach(pos -> goals.add(new GoalBlock(pos)));
        ores.forEach(pos -> goals.add(new GoalTwoBlocks(pos)));
        return new PathingCommand(new GoalComposite(goals.toArray(Goal[]::new)),
                PathingCommandType.REVALIDATE_GOAL_AND_PATH);
    }

    private void search() {
        ores = finder.findNearest(client.level, client.player.blockPosition(), unreachable);
        ticksUntilSearch = SEARCH_INTERVAL_TICKS;
    }

    private List<BlockPos> findDrops(ClientLevel level) {
        List<BlockPos> drops = new ArrayList<>();
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class,
                client.player.getBoundingBox().inflate(DROP_RANGE),
                item -> isQuartz(item.getItem()) && !item.isInLava())) {
            BlockPos pos = item.blockPosition();
            if (!unreachable.contains(pos)) {
                drops.add(pos);
            }
        }
        return drops;
    }

    private void giveUpOnNearest(List<BlockPos> drops) {
        BlockPos from = client.player.blockPosition();
        List<BlockPos> targets = new ArrayList<>(drops);
        targets.addAll(ores);
        targets.stream()
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(from)))
                .limit(GIVE_UP_COUNT)
                .forEach(unreachable::add);
        drops.removeIf(unreachable::contains);
    }

    @Override
    public boolean isTemporary() {
        return false;
    }

    @Override
    public void onLostControl() {
        active = false;
    }

    @Override
    public String displayName0() {
        return "Quartz";
    }
}
