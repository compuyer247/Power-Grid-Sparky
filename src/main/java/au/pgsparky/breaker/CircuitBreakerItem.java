package au.pgsparky.breaker;

import au.pgsparky.config.SparkyConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class CircuitBreakerItem extends Item {
    public CircuitBreakerItem(Properties properties) {
        super(properties);
    }

    public static int rating(ItemStack stack) {
        Integer amps = stack.get(BreakerRegistry.RATING.get());
        return amps == null ? BreakerRatings.DEFAULT : BreakerRatings.clamp(amps);
    }

    public static ItemStack of(int amps) {
        ItemStack stack = new ItemStack(BreakerRegistry.CIRCUIT_BREAKER.get());
        setRating(stack, amps);
        return stack;
    }

    public static void setRating(ItemStack stack, int amps) {
        int rating = BreakerRatings.clamp(amps);
        if (rating == BreakerRatings.DEFAULT)
            stack.remove(BreakerRegistry.RATING.get());
        else
            stack.set(BreakerRegistry.RATING.get(), rating);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId(stack) + ".rated", rating(stack));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown())
            return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) {
            int amps = BreakerRatings.next(rating(stack), false);
            setRating(stack, amps);
            player.displayClientMessage(Component.translatable("pgsparky.breaker.message.rating",
                    BreakerRatings.amps(amps).withStyle(ChatFormatting.GOLD)), true);
            float volume = 0.3f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
            if (volume > 0)
                level.playSound(null, player.getX(), player.getY(), player.getZ(), BreakerRegistry.CLIP.get(),
                        SoundSource.PLAYERS, volume, 1.4f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
