package au.pgsparky.cabling;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

public class ConduitBlockEntity extends ElectricBlockEntity {
    @Nullable
    private BlockPos hub;
    private ItemStack cord = ItemStack.EMPTY;

    private int age;
    private boolean fresh;

    public ConduitBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(ConduitBlock.isSwitched(getBlockState()) ? 3 : 2);
    }

    @Override
    public void tick() {
        if (level != null && level.isClientSide && !getBlockState().getValue(ConduitBlock.CORD)
                && !(getBlockState().getBlock() instanceof ConduitBlock c && c.alwaysElectric())) {
            level.removeBlockEntity(worldPosition);
            return;
        }
        super.tick();

        if (level != null && !level.isClientSide && getBlockState().getBlock() instanceof ConduitBlock c && c.keepsLinks()) {
            age++;
            if ((fresh || age >= ConduitEnds.GRACE_TICKS) && age % ConduitEnds.CHECK_EVERY == 0)
                ConduitEnds.update(this);
        }
    }

    public void skipGrace() {
        fresh = true;
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Nullable
    public BlockPos hub() {
        return hub;
    }

    public boolean isHub() {
        return worldPosition.equals(hub);
    }

    public void setHub(@Nullable BlockPos hub) {
        if (hub == null ? this.hub != null : !hub.equals(this.hub)) {
            this.hub = hub == null ? null : hub.immutable();
            setChanged();
            if (level != null && !level.isClientSide)
                sendData();
        }
    }

    public ItemStack cord() {
        return cord;
    }

    public void setCord(ItemStack cord) {
        this.cord = cord.copy();
        setChanged();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (hub != null)
            tag.putLong("Hub", hub.asLong());
        if (!cord.isEmpty())
            tag.put("Cord", cord.save(registries));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        hub = tag.contains("Hub") ? BlockPos.of(tag.getLong("Hub")) : null;
        cord = tag.contains("Cord") ? ItemStack.parseOptional(registries, tag.getCompound("Cord")) : ItemStack.EMPTY;
    }
}
