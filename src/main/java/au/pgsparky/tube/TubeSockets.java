package au.pgsparky.tube;

import au.pgsparky.item.FluorescentTubeItem;
import au.pgsparky.registry.ModItems;
import au.pgsparky.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.light.fixture.AbstractLightFixtureBlockEntity;

import java.util.ArrayList;
import java.util.List;

public final class TubeSockets {
    private TubeSockets() {}

    public static <B extends AbstractLightFixtureBlockEntity & ITubeFixture> boolean use(B be, Player player, InteractionHand hand, ItemStack stack) {
        var level = be.getLevel();
        if (level == null)
            return false;
        boolean server = !level.isClientSide;
        var state = be.getBulbState();

        if (stack.getItem() instanceof FluorescentTubeItem) {
            float wear = FluorescentTubeItem.getWear(stack);
            DyeColor color = TubeColors.get(stack);
            if (state == null) {
                boolean result = be.replaceBulb(player, hand, stack);
                if (result && server) {
                    if ((wear >= 0 || color != null) && be.getBulbState() instanceof FluorescentTubeState tubes) {
                        tubes.setWear(0, wear);
                        tubes.setTubeColor(0, color);
                        be.tubesChanged();
                    }
                    play(be, ModSounds.TUBE_INSERT.get(), 0.55f);
                }
                return result;
            }
            if (state instanceof FluorescentTubeState tubes && tubes.hasFreeSocket()) {
                if (server) {
                    boolean replacedDead = tubes.presentCount() == tubes.capacity();
                    tubes.insert(wear, color);
                    if (!player.isCreative())
                        stack.shrink(1);
                    be.tubesChanged();
                    if (replacedDead) {
                        giveDead(player, 1);
                        play(be, ModSounds.TUBE_REMOVE.get(), 0.4f);
                    }
                    play(be, ModSounds.TUBE_INSERT.get(), 0.55f);
                }
                return true;
            }

            return false;
        }

        if (!stack.isEmpty() || state == null)
            return false;

        if (state instanceof FluorescentTubeState tubes && tubes.presentCount() > 1) {
            if (server) {
                ItemStack out = tubes.removeOne();
                if (!out.isEmpty() && !player.isCreative())
                    player.getInventory().placeItemBackInInventory(out);
                play(be, ModSounds.TUBE_REMOVE.get(), 0.55f);
                be.tubesChanged();
            }
            return true;
        }

        boolean wasDead = state.isBurned();
        boolean result = be.replaceBulb(player, hand, ItemStack.EMPTY);
        if (result && server) {
            if (wasDead)
                giveDead(player, 1);
            play(be, ModSounds.TUBE_REMOVE.get(), 0.55f);
        }
        return result;
    }

    public static List<ItemStack> workingTubes(AbstractLightFixtureBlockEntity be) {
        var state = be.getBulbState();
        if (state instanceof FluorescentTubeState tubes)
            return tubes.workingTubeStacks();
        if (state != null && !state.isBurned())
            return List.of(state.toStack());
        return List.of();
    }

    public static List<ItemStack> deadTubes(AbstractLightFixtureBlockEntity be) {
        var state = be.getBulbState();
        if (state instanceof FluorescentTubeState tubes)
            return tubes.deadTubeStacks();
        if (state != null && state.isBurned() && state.isOf(ModItems.FLUORESCENT_TUBE.get()))
            return List.of(new ItemStack(ModItems.DEAD_FLUORESCENT_TUBE.get()));
        return List.of();
    }

    public static void giveBack(AbstractLightFixtureBlockEntity be, @Nullable Player player) {
        var level = be.getLevel();
        if (level == null || level.isClientSide)
            return;
        List<ItemStack> stacks = new ArrayList<>(workingTubes(be));
        stacks.addAll(deadTubes(be));
        for (ItemStack stack : stacks) {
            if (player == null)
                Block.popResource(level, be.getBlockPos(), stack);
            else if (!player.isCreative())
                player.getInventory().placeItemBackInInventory(stack);
        }
    }

    public static void giveDead(Player player, int count) {
        if (count > 0 && !player.isCreative())
            player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.DEAD_FLUORESCENT_TUBE.get(), count));
    }

    private static void play(AbstractLightFixtureBlockEntity be, SoundEvent sound, float volume) {
        var level = be.getLevel();
        if (level == null)
            return;
        level.playSound(null, be.getBlockPos(), sound, SoundSource.BLOCKS, volume, 0.95f + level.random.nextFloat() * 0.1f);
    }
}
