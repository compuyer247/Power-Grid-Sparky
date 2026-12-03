package au.pgsparky.strip.fixture;

import au.pgsparky.block.LampState;
import au.pgsparky.item.FluorescentTubeItem;
import au.pgsparky.sound.HumTracker;
import au.pgsparky.tube.FluorescentTubeState;
import au.pgsparky.tube.ITubeFixture;
import au.pgsparky.tube.TubeSockets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.light.bulb.ILightBulb;
import org.patryk3211.powergrid.electricity.light.fixture.AbstractLightFixtureBlockEntity;

public abstract class StripFixtureBlockEntity extends AbstractLightFixtureBlockEntity implements ITubeFixture {
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    protected StripFixtureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, false);
    }

    public LampState lamp() {
        var state = getBlockState();
        return state.hasProperty(StripLamp.PROPERTY) ? state.getValue(StripLamp.PROPERTY) : LampState.EMPTY;
    }

    @Override
    public int tubeCapacity() {
        return 1;
    }

    @Override
    public int getPowerLevel() {
        return lamp().powerLevel();
    }

    @Override
    public void setPowerLevel(int level) {
        refreshLampState();
    }

    @Override
    public void refreshLampState() {
        if (level == null || level.isClientSide)
            return;
        LampState target;
        if (bulbState == null)
            target = LampState.EMPTY;
        else if (bulbState instanceof FluorescentTubeState tubes)
            target = tubes.lampState(0);
        else
            target = bulbState.isBurned() ? LampState.DEAD : LampState.OFF;
        var state = getBlockState();
        if (state.hasProperty(StripLamp.PROPERTY) && state.getValue(StripLamp.PROPERTY) != target)
            level.setBlock(worldPosition, state.setValue(StripLamp.PROPERTY, target), SET_FLAGS);
    }

    @Override
    public void tubesChanged() {
        lightBulbChanged();
    }

    @Override
    protected void lightBulbChanged() {
        super.lightBulbChanged();
        refreshLampState();
    }

    @Nullable
    public DyeColor tubeColor() {
        return bulbState instanceof FluorescentTubeState tubes ? tubes.color(0) : null;
    }

    @Override
    public boolean isHumming() {
        return lamp().isLit();
    }

    @Override
    public float humPitch() {
        return bulbState instanceof FluorescentTubeState tubes ? tubes.humPitch() : 1f;
    }

    public ItemInteractionResult useTube(Player player, InteractionHand hand, ItemStack stack) {
        if (stack.getItem() instanceof FluorescentTubeItem)
            return TubeSockets.use(this, player, hand, stack) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL;
        if (stack.getItem() instanceof ILightBulb) {
            if (level != null && level.isClientSide)
                player.displayClientMessage(Component.translatable("message.pgsparky.needs_tube")
                        .withStyle(ChatFormatting.GOLD), true);
            return ItemInteractionResult.FAIL;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    public void ejectTubes(@Nullable Player player) {
        if(bulbState == null || level == null || level.isClientSide)
            return;
        TubeSockets.giveBack(this, player);
        bulbState = null;
        lightBulbChanged();
    }

    public boolean removeTube(Player player, InteractionHand hand) {
        return TubeSockets.use(this, player, hand, ItemStack.EMPTY);
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide)
            HumTracker.update(this, isHumming());
    }

    @Override
    public void destroy() {
        super.destroy();
        if (level != null && !level.isClientSide && bulbState != null) {
            TubeSockets.giveBack(this, null);
            bulbState = null;
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (level != null && level.isClientSide)
            HumTracker.update(this, false);
    }
}
