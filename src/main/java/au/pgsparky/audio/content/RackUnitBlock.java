package au.pgsparky.audio.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireItem;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public abstract class RackUnitBlock extends ElectricBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    protected static final VoxelShape FULL = Block.box(0, 0, 0, 16, 16, 16);

    protected RackUnitBlock(Properties properties, VoxelShape shape, TerminalBoundingBox[] northTerminals) {
        this(properties, facing -> shape, northTerminals);
    }

    protected RackUnitBlock(Properties properties, Function<Direction, VoxelShape> shapes, TerminalBoundingBox[] northTerminals) {
        this(properties, shapes, state -> northTerminals, false);
    }

    protected RackUnitBlock(Properties properties, Function<Direction, VoxelShape> shapes,
                            Function<BlockState, TerminalBoundingBox[]> northTerminals, boolean perState) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));

        Map<BlockState, TerminalBoundingBox[]> cache = new java.util.HashMap<>();
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> cache.computeIfAbsent(perState ? state : state.getBlock().defaultBlockState()
                                .setValue(FACING, state.getValue(FACING)),
                        key -> BlockStateTerminalCollection.each(northTerminals.apply(key),
                                box -> box.rotateAroundY(rotationFor(key.getValue(FACING))))))
                .withShapeMapper(state -> shapes.apply(state.getValue(FACING)))
                .build());
    }

    protected static Rotation rotationFor(Direction facing) {
        return switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    protected static double frontPanelPosition(Direction facing, BlockHitResult hit, BlockPos pos) {
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        return switch (facing) {
            case NORTH -> 1 - local.x;
            case EAST -> 1 - local.z;
            case SOUTH -> local.x;
            default -> local.z;
        };
    }

    protected abstract boolean isSignalTerminal(int terminal);

    @Override
    public boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof WireItem;
    }

    @Override
    public InteractionResult onWire(BlockState state, UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        Vec3 local = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        int terminal = terminalIndexAt(state, local);
        if (terminal >= 0) {
            boolean cable = context.getItemInHand().is(ModContent.AUDIO_CABLE.get());
            if (cable != isSignalTerminal(terminal)) {
                Player player = context.getPlayer();
                if (player != null && !context.getLevel().isClientSide)
                    player.displayClientMessage(Component.translatable(cable
                            ? "gridaudio.wire.not_audio_jack" : "gridaudio.wire.audio_jack_only"), true);
                return InteractionResult.SUCCESS;
            }
            if (cable && isJackOccupied(state, context, terminal)) {
                Player player = context.getPlayer();
                if (player != null && !context.getLevel().isClientSide)
                    player.displayClientMessage(Component.translatable("gridaudio.wire.jack_in_use"), true);
                return InteractionResult.SUCCESS;
            }
        }
        return super.onWire(state, context);
    }

    private boolean isJackOccupied(BlockState state, UseOnContext context, int terminal) {
        BlockPos pos = context.getClickedPos();
        ElectricBehaviour behaviour = getBehaviour(context.getLevel(), pos, state);
        if (behaviour == null)
            return false;
        Set<BaseWireEntity> wires = behaviour.getConnections().get(new BlockWireEndpoint(pos, terminal));
        return wires != null && !wires.isEmpty();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
