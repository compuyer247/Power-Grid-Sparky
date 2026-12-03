package au.pgsparky.audio.rack;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import au.pgsparky.audio.content.ModContent;
import au.pgsparky.audio.content.RackUnitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public class ServerRackTopBlock extends Block implements IWrenchable {
    public ServerRackTopBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RackUnitBlock.FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RackUnitBlock.FACING);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos lower = pos.below();
        BlockState lowerState = level.getBlockState(lower);
        if (lowerState.getBlock() instanceof ServerRackBlock rack)
            return rack.handleItem(stack, lowerState, level, lower, player, hit);
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos lower = pos.below();
        if (level.getBlockState(lower).getBlock() instanceof ServerRackBlock rack)
            return rack.openScreen(level, lower, hit, player);
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        BlockPos lower = context.getClickedPos().below();
        BlockState lowerState = context.getLevel().getBlockState(lower);
        if (lowerState.getBlock() instanceof ServerRackBlock rack)
            return rack.wrench(lowerState, context, lower);
        return InteractionResult.PASS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos lower = pos.below();
        if (level.getBlockState(lower).is(ModContent.SERVER_RACK.get()))
            level.destroyBlock(lower, !player.isCreative(), player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockState(pos.below()).is(ModContent.SERVER_RACK.get()))
            level.destroyBlock(pos.below(), true);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModContent.SERVER_RACK_ITEM.get());
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }
}
