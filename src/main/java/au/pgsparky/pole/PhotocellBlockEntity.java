package au.pgsparky.pole;

import au.pgsparky.breaker.BreakerRegistry;
import au.pgsparky.config.SparkyConfig;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

import java.util.List;

public class PhotocellBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public static final int ON_BELOW = 6, OFF_ABOVE = 8;

    private static final int SETTLE_CHECKS = 3;

    private SwitchedWire wire;
    private int pending;
    private int daylight = 15;

    public PhotocellBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(20);
    }

    @Override
    public @Nullable ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.forMaxPower(this, 0.3f, PhotocellBlock.MAX_POWER);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        wire = builder.connectSwitch(PhotocellBlock.RESISTANCE, builder.terminalNode(PhotocellBlock.IN),
                builder.terminalNode(PhotocellBlock.OUT), dark());
    }

    private boolean dark() {
        BlockState state = getBlockState();
        return state.hasProperty(PhotocellBlock.DARK) && state.getValue(PhotocellBlock.DARK);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (wire != null)
            wire.setState(dark());
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public void electricalTick() {
        if (wire != null)
            applyPower(wire);
    }

    private int measure() {
        if (level == null)
            return 15;
        BlockPos at = worldPosition.above();
        return Math.max(0, level.getBrightness(LightLayer.SKY, at) - level.getSkyDarken());
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide)
            return;
        daylight = measure();
        boolean dark = dark();
        boolean wantDark = dark ? daylight <= OFF_ABOVE : daylight < ON_BELOW;
        if (wantDark == dark) {
            pending = 0;
            return;
        }
        if (++pending < SETTLE_CHECKS)
            return;
        pending = 0;
        level.setBlock(worldPosition, getBlockState().setValue(PhotocellBlock.DARK, wantDark),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (wire != null)
            wire.setState(wantDark);
        float v = 0.25f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (v > 0)
            level.playSound(null, worldPosition, (wantDark ? BreakerRegistry.ON : BreakerRegistry.OFF).get(), SoundSource.BLOCKS,
                    v, 1.5f);
        setChanged();
        sendData();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String s = "pgsparky.photocell.";
        tooltip.add(Component.literal("    ").append(Component.translatable(s + "goggles.header").withStyle(ChatFormatting.WHITE)));
        tooltip.add(Component.literal("      ").append(Component.translatable(s + "goggles.daylight", daylight)
                .withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("      ").append(Component.translatable(dark() ? s + "goggles.on" : s + "goggles.off")
                .withStyle(dark() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Daylight", daylight);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        daylight = tag.contains("Daylight") ? tag.getInt("Daylight") : 15;
    }
}
