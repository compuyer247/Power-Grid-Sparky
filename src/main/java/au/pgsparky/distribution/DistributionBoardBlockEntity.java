package au.pgsparky.distribution;

import au.pgsparky.breaker.BreakerBoxBlockEntity;
import au.pgsparky.breaker.BreakerLayout;
import au.pgsparky.breaker.BreakerRegistry;
import au.pgsparky.breaker.BreakerSections;
import au.pgsparky.breaker.CircuitBreakerItem;
import au.pgsparky.sound.HumTracker;
import au.pgsparky.sound.IHummingFixture;
import au.pgsparky.switchboard.SwitchboardRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DistributionBoardBlockEntity extends BreakerBoxBlockEntity implements IHummingFixture {
    public static final int ROWS = BreakerSections.COUNT;

    public static final int SECTION_120 = BreakerSections.V120, SECTION_240 = BreakerSections.V240, SECTION_12 = BreakerSections.V12;

    public static final int[] ROW_FIRST = {0, 4, 6};
    public static final int WAYS = 8;

    public static final int RCD_HOLE = WAYS;

    private static final int LAYOUT = 4;

    private static final int[] FROM_LAYOUT_2 = {4, 5, 0, 1, 2, 3, 6, 7};

    public static final String[] ROW_NAMES = BreakerSections.NAMES;

    private float doors, prevDoors;
    private boolean doorsInit;

    public DistributionBoardBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private boolean doorsOpen() {
        BlockState state = getBlockState();
        return state.hasProperty(DistributionBoardBlock.OPEN) && state.getValue(DistributionBoardBlock.OPEN);
    }

    public float doors(float partialTicks) {
        return doorsInit ? Mth.lerp(partialTicks, prevDoors, doors) : doorsOpen() ? 1 : 0;
    }

    @Override
    public int ways() {
        return WAYS;
    }

    @Override
    protected int[] rowFirst() {
        return ROW_FIRST;
    }

    public static int rowOfWay(int way) {
        return BreakerLayout.rowOf(way, WAYS, ROW_FIRST);
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(DistributionBoardBlock.HORIZONTAL_FACING)
                ? state.getValue(DistributionBoardBlock.HORIZONTAL_FACING) : Direction.NORTH;
    }

    @Override
    protected Vec3 wayPoint(int way) {
        double u = DistributionBoardBlock.wayCentreU(way);
        return DistributionBoardBlock.boardPoint(worldPosition, facing(), u, DistributionBoardBlock.toggleY(way),
                DistributionBoardBlock.BREAKER_FRONT_Z);
    }

    @Override
    protected Vec3 mainPoint() {
        return DistributionBoardBlock.boardPoint(worldPosition, facing(), 16, 16, DistributionBoardBlock.COVER_Z);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        Direction right = DistributionBoardBlock.rightOf(facing());
        return new AABB(worldPosition).expandTowards(right.getStepX(), -1, right.getStepZ());
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;
        if (level.isClientSide) {
            HumTracker.update(this, isHumming());
            float target = doorsOpen() ? 1 : 0;
            if (!doorsInit)
                doors = target;
            doorsInit = true;
            prevDoors = doors;
            doors = Mth.approach(doors, target, 0.12f);
        }
    }

    @Override
    public boolean isHumming() {
        return supplyVolts() > 20f && !isRemoved();
    }

    @Override
    public float humPitch() {
        return 1.04f;
    }

    @Override
    public SoundEvent humSound() {
        return SwitchboardRegistry.HUM.get();
    }

    @Override
    public float humGain() {
        return 0.4f + Math.min(1f, totalAmps() / 60f);
    }

    @Override
    public void remove() {
        super.remove();
        if (level != null && level.isClientSide)
            HumTracker.update(this, false);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String s = "pgsparky.distribution_board.";
        line(tooltip, 0, Component.translatable(s + "goggles.header").withStyle(ChatFormatting.WHITE));
        line(tooltip, 1, Component.translatable("pgsparky.breaker.goggles.supply",
                String.format(Locale.ROOT, "%.0f V", supplyVolts())).withStyle(ChatFormatting.GRAY));

        if (sectionLines(tooltip, false))
            line(tooltip, 1, Component.translatable("pgsparky.breaker.goggles.reset").withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Layout", LAYOUT);
    }

    @Override
    protected void upgrade(CompoundTag tag) {
        int layout = tag.getInt("Layout");
        if (layout >= LAYOUT)
            return;
        if (layout < 3 && tag.getIntArray("Ratings").length > WAYS)
            clearLegacyLayout(tag);
        else if (layout == 2)
            renumberLayout2(tag);
        moveRcdToHole(tag, ROW_FIRST[SECTION_240]);
    }

    private static void renumberLayout2(CompoundTag tag) {
        int[] old = tag.getIntArray("Ratings");
        int[] ratings = new int[WAYS];
        for (int way = 0; way < Math.min(old.length, WAYS); way++)
            ratings[FROM_LAYOUT_2[way]] = old[way];
        tag.putIntArray("Ratings", ratings);
        int oldRcds = tag.getInt("Rcds"), rcds = 0;
        for (int way = 0; way < WAYS; way++)
            if ((oldRcds & (1 << way)) != 0)
                rcds |= 1 << FROM_LAYOUT_2[way];
        tag.putInt("Rcds", rcds);
        tag.putInt("On", 0);
        tag.putInt("Tripped", 0);
        for (int way = 0; way < WAYS; way++)
            tag.remove("Heat" + way);
    }

    private void clearLegacyLayout(CompoundTag tag) {
        int[] ratings = tag.getIntArray("Ratings");
        int rcds = tag.getInt("Rcds");
        List<ItemStack> drops = new ArrayList<>();
        for (int way = 0; way < ratings.length; way++) {
            if (way < 32 && (rcds & (1 << way)) != 0)
                drops.add(new ItemStack(BreakerRegistry.RCD.get()));
            else if (ratings[way] > 0)
                drops.add(CircuitBreakerItem.of(ratings[way]));
        }
        legacyDrops = drops.isEmpty() ? null : drops;
        tag.putIntArray("Ratings", new int[WAYS]);
        tag.putInt("Rcds", 0);
        tag.putInt("On", 0);
        tag.putInt("Tripped", 0);
        for (int way = 0; way < ratings.length; way++)
            tag.remove("Heat" + way);
    }
}
