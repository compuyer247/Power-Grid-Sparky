package au.pgsparky.powerpoint;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.CordEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.CordItem;
import org.patryk3211.powergrid.electricity.wire.powercord.ICordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.ICordPlacementHandler;

import java.util.Set;

public class PowerPointCordHandler implements ICordPlacementHandler {
    private static boolean registered;

    public static synchronized void register() {
        if (registered)
            return;
        registered = true;
        CordItem.PLACEMENT_HANDLERS.add(new PowerPointCordHandler());
    }

    public static int activeTerminal(int outlet) {
        return outlet * 2;
    }

    public static int neutralTerminal(int outlet) {
        return outlet * 2 + 1;
    }

    public static AutoCordEndpoint endpoint(BlockState state, BlockPos pos, int outlet) {
        IPowerOutlets outlets = (IPowerOutlets) state.getBlock();
        Direction facing = outlets.plugFacing(state);
        Vec3 origin = outlets.outletBox(state, outlet).getOrigin();
        Vec3 face = new Vec3(pos.getX() + origin.x, pos.getY() + origin.y, pos.getZ() + origin.z);

        Vec3 plug = face.relative(facing, 3 / 16f + 0.1 / 16f);
        return new AutoCordEndpoint(pos, activeTerminal(outlet), neutralTerminal(outlet), plug, facing);
    }

    @Nullable
    public static CordEntity pluggedIn(Level level, BlockPos pos, int outlet) {
        ElectricBehaviour behaviour = BlockEntityBehaviour.get(level, pos, ElectricBehaviour.TYPE);
        if (behaviour == null)
            return null;
        Set<BaseWireEntity> active = behaviour.getConnections().get(new BlockWireEndpoint(pos, activeTerminal(outlet)));
        Set<BaseWireEntity> neutral = behaviour.getConnections().get(new BlockWireEndpoint(pos, neutralTerminal(outlet)));
        if (active == null || neutral == null)
            return null;
        for (BaseWireEntity wire : active)
            if (wire instanceof CordEntity cord && neutral.contains(wire))
                return cord;
        return null;
    }

    public static boolean unplug(Level level, BlockPos pos, int outlet, Player player) {
        CordEntity cord = pluggedIn(level, pos, outlet);
        if (cord == null)
            return false;
        if (level.isClientSide)
            return true;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof IPowerOutlets))
            return false;
        AutoCordEndpoint ours = endpoint(state, pos, outlet);
        if (ours.equals(cord.getEndpoint1()))
            return cord.cordDetach(player, false);
        if (ours.equals(cord.getEndpoint2()))
            return cord.cordDetach(player, true);
        return false;
    }

    @Override
    public @NotNull InteractionResultHolder<ICordEndpoint> place(BlockState state, UseOnContext context) {
        if (!(state.getBlock() instanceof IPowerOutlets outlets))
            return InteractionResultHolder.pass(null);
        BlockPos pos = context.getClickedPos();
        int outlet = outlets.outletIndexAt(state, pos, context.getClickLocation());
        if (outlet < 0)
            return InteractionResultHolder.pass(null);
        if (pluggedIn(context.getLevel(), pos, outlet) != null) {
            if (context.getPlayer() != null)
                context.getPlayer().displayClientMessage(Component.translatable("pgsparky.power_point.message.taken")
                        .withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(null);
        }
        return InteractionResultHolder.success(endpoint(state, pos, outlet));
    }

    @Override
    public @Nullable ITerminalPlacement terminal(BlockState state, Level level, BlockHitResult hit) {
        if (!(state.getBlock() instanceof IPowerOutlets outlets))
            return null;
        int outlet = outlets.outletIndexAt(state, hit.getBlockPos(), hit.getLocation());
        return outlet < 0 ? null : outlets.outletBox(state, outlet);
    }
}
