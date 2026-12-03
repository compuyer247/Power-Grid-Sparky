package au.pgsparky.pole;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class CrossarmItem extends Item {
    private final boolean small;

    public CrossarmItem(Properties properties, boolean small) {
        super(properties);
        this.small = small;
    }

    public boolean small() {
        return small;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof UtilityPoleBlock))
            return InteractionResult.PASS;
        Player player = context.getPlayer();
        if (state.getValue(UtilityPoleBlock.CROSSARM).present()) {
            if (player != null && level.isClientSide)
                player.displayClientMessage(Component.translatable("pgsparky.utility_pole.message.has_crossarm")
                        .withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.FAIL;
        }
        Direction side = context.getClickedFace();
        if (side.getAxis().isVertical())
            side = context.getHorizontalDirection();
        if (!level.isClientSide) {
            switch (UtilityPoleBlock.fitCrossarm(level, pos, state, side, small)) {
                case FITTED -> {
                    if (player == null || !player.isCreative())
                        context.getItemInHand().shrink(1);
                }
                case NO_ROOM -> {
                    if (player != null)
                        player.displayClientMessage(Component.translatable("pgsparky.utility_pole.message.no_room")
                                .withStyle(ChatFormatting.GOLD), true);
                }
                case HAS_ONE -> {}
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
