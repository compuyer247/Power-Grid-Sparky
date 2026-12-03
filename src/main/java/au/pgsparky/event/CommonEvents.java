package au.pgsparky.event;

import au.pgsparky.tube.FluorescentTubeState;
import au.pgsparky.tube.ITubeFixture;
import au.pgsparky.tube.TubeSockets;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.item.FluorescentTubeItem;
import au.pgsparky.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import org.patryk3211.powergrid.electricity.light.bulb.ILightBulb;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.patryk3211.powergrid.electricity.light.fixture.AbstractLightFixtureBlockEntity;

public final class CommonEvents {
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getItemStack().getItem() instanceof FluorescentTubeItem))
            return;
        var blockEntity = event.getLevel().getBlockEntity(event.getPos());
        if (!(blockEntity instanceof AbstractLightFixtureBlockEntity) || blockEntity instanceof ITubeFixture)
            return;
        if (SparkyConfig.get(SparkyConfig.SERVER.tubesFitOtherFixtures))
            return;

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (event.getLevel().isClientSide)
            event.getEntity().displayClientMessage(Component.translatable("message.pgsparky.tube_does_not_fit"), true);
    }

    public static void onTakeOutDeadTube(PlayerInteractEvent.RightClickBlock event) {
        var level = event.getLevel();
        if (level.isClientSide || event.getHand() != InteractionHand.MAIN_HAND)
            return;
        var stack = event.getItemStack();
        if (!stack.isEmpty() && !(stack.getItem() instanceof ILightBulb))
            return;
        var blockEntity = level.getBlockEntity(event.getPos());
        if (!(blockEntity instanceof AbstractLightFixtureBlockEntity fixture) || blockEntity instanceof ITubeFixture)
            return;
        if (!(fixture.getBulbState() instanceof FluorescentTubeState tubes) || !tubes.isBurned())
            return;

        var player = event.getEntity();
        if (fixture.replaceBulb(player, InteractionHand.MAIN_HAND, stack)) {
            TubeSockets.giveDead(player, 1);
            level.playSound(null, event.getPos(), ModSounds.TUBE_REMOVE.get(), SoundSource.BLOCKS, 0.55f,
                    0.95f + level.random.nextFloat() * 0.1f);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private CommonEvents() {}
}
