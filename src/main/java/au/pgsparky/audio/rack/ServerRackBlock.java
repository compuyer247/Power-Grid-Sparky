package au.pgsparky.audio.rack;

import com.simibubi.create.foundation.block.IBE;
import au.pgsparky.audio.client.ClientRackHooks;
import au.pgsparky.audio.content.ModContent;
import au.pgsparky.audio.content.RackUnitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public class ServerRackBlock extends RackUnitBlock implements IBE<ServerRackBlockEntity>,
        org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord {
    public static final float UNIT_PIXELS = 3.75f;
    private static final int LINE = IDecoratedTerminal.GREEN;

    public static final float PANEL_Z = 14.5f;

    public static final BooleanProperty[] OUTPUT_PORTS = {
            BooleanProperty.create("out1"), BooleanProperty.create("out2"), BooleanProperty.create("out3"), BooleanProperty.create("out4")};
    public static final BooleanProperty[] INPUT_PORTS = {
            BooleanProperty.create("in1"), BooleanProperty.create("in2"), BooleanProperty.create("in3"), BooleanProperty.create("in4")};

    public static final BooleanProperty MAINS_POSTS = BooleanProperty.create("mains_posts");

    private static final TerminalBoundingBox INLET = new TerminalBoundingBox(IDecoratedTerminal.CORD, 9.5, 12.2, 14.5, 13.5, 14.8, 16);

    private static TerminalBoundingBox box(net.minecraft.network.chat.Component name, int column, int row, int color, boolean fitted) {
        int x = 1 + column * 4;
        int y = 12 - row * 4;
        if (!fitted)
            return new TerminalBoundingBox(name, x + 1, y + 1, 13.6, x + 2, y + 2, 14.2).withColor(color);
        return new TerminalBoundingBox(name, x, y, PANEL_Z, x + 3, y + 3, 16).withColor(color);
    }

    private static TerminalBoundingBox[] terminals(BlockState state) {
        boolean[] in = new boolean[4], out = new boolean[4];
        for (int i = 0; i < 4; i++) {
            in[i] = state.getValue(INPUT_PORTS[i]);
            out[i] = state.getValue(OUTPUT_PORTS[i]);
        }
        boolean posts = state.getValue(MAINS_POSTS);
        return new TerminalBoundingBox[]{
                box(IDecoratedTerminal.POSITIVE, 0, 0, IDecoratedTerminal.RED, posts),
                box(IDecoratedTerminal.NEGATIVE, 1, 0, IDecoratedTerminal.BLUE, posts),
                box(IDecoratedTerminal.INPUT, 0, 1, LINE, in[0]),
                box(IDecoratedTerminal.INPUT, 1, 1, LINE, in[1]),
                box(IDecoratedTerminal.INPUT, 2, 1, LINE, in[2]),
                box(IDecoratedTerminal.INPUT, 3, 1, LINE, in[3]),
                box(IDecoratedTerminal.OUTPUT, 0, 2, IDecoratedTerminal.RED, out[0]),
                box(IDecoratedTerminal.COMMON, 1, 2, IDecoratedTerminal.GRAY, out[0]),
                box(IDecoratedTerminal.OUTPUT, 2, 2, IDecoratedTerminal.RED, out[1]),
                box(IDecoratedTerminal.COMMON, 3, 2, IDecoratedTerminal.GRAY, out[1]),
                box(IDecoratedTerminal.OUTPUT, 0, 3, IDecoratedTerminal.RED, out[2]),
                box(IDecoratedTerminal.COMMON, 1, 3, IDecoratedTerminal.GRAY, out[2]),
                box(IDecoratedTerminal.OUTPUT, 2, 3, IDecoratedTerminal.RED, out[3]),
                box(IDecoratedTerminal.COMMON, 3, 3, IDecoratedTerminal.GRAY, out[3])
        };
    }

    public ServerRackBlock(Properties properties) {
        super(properties, facing -> FULL, ServerRackBlock::terminals, true);
        BlockState state = defaultBlockState().setValue(MAINS_POSTS, false);
        for (int i = 0; i < 4; i++)
            state = state.setValue(OUTPUT_PORTS[i], false).setValue(INPUT_PORTS[i], false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OUTPUT_PORTS).add(INPUT_PORTS).add(MAINS_POSTS);
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    @Override
    public AutoCordEndpoint getEndpoint(UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        BlockState state = context.getLevel().getBlockState(pos);
        Direction facing = state.hasProperty(FACING) ? state.getValue(FACING) : Direction.NORTH;
        Direction rear = facing.getOpposite();
        Vec3 inlet = INLET.rotateAroundY(rotationFor(facing)).getOrigin();

        Vec3 at = Vec3.atLowerCornerOf(pos).add(inlet).relative(rear, 0.12);
        return new AutoCordEndpoint(pos, 0, 1, at, rear);
    }

    @Override
    public org.patryk3211.powergrid.electricity.base.ITerminalPlacement cordTerminal(BlockState state, Level level, BlockHitResult hit) {
        Direction facing = state.hasProperty(FACING) ? state.getValue(FACING) : Direction.NORTH;
        return INLET.rotateAroundY(rotationFor(facing));
    }

    @Override
    protected boolean isSignalTerminal(int terminal) {
        return terminal >= ServerRackBlockEntity.TERMINAL_LINE_IN && terminal < ServerRackBlockEntity.TERMINAL_OUTPUT;
    }

    public static int slotAt(Vec3 click, BlockPos lower) {
        double pixels = (click.y - lower.getY()) * 16 - 1;
        int fromBottom = (int) Math.floor(pixels / UNIT_PIXELS);
        return Math.clamp(ServerRackBlockEntity.SLOTS - 1 - fromBottom, 0, ServerRackBlockEntity.SLOTS - 1);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        if (above.getY() >= context.getLevel().getMaxBuildHeight() || !context.getLevel().getBlockState(above).canBeReplaced(context))
            return null;
        return super.getStateForPlacement(context);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide && !oldState.is(this))
            level.setBlock(pos.above(), ModContent.SERVER_RACK_TOP.get().defaultBlockState()
                    .setValue(FACING, state.getValue(FACING)), 3);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            withBlockEntityDo(level, pos, ServerRackBlockEntity::dropAllModules);
            if (level.getBlockState(pos.above()).is(ModContent.SERVER_RACK_TOP.get()))
                level.removeBlock(pos.above(), false);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return handleItem(stack, state, level, pos, player, hit);
    }

    ItemInteractionResult handleItem(ItemStack stack, BlockState state, Level level, BlockPos lower, Player player, BlockHitResult hit) {
        if (stack.isEmpty())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean front = hit.getDirection() == state.getValue(FACING);
        boolean module = stack.getItem() instanceof RackModuleItem;
        boolean disc = stack.has(DataComponents.JUKEBOX_PLAYABLE);
        if (!front || (!module && !disc))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(lower) instanceof ServerRackBlockEntity rack) {
            int slot = slotAt(hit.getLocation(), lower);
            if (stack.getItem() instanceof RackModuleItem item) {
                if (rack.install(item.moduleType(), slot)) {
                    if (!player.isCreative())
                        stack.shrink(1);
                } else {
                    player.displayClientMessage(Component.translatable("gridaudio.rack.no_space"), true);
                }
            } else {
                insertDisc(rack, stack, player, slot);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void insertDisc(ServerRackBlockEntity rack, ItemStack stack, Player player, int slot) {
        int occupant = rack.occupantOf(slot);
        if (occupant != ServerRackBlockEntity.NONE && rack.module(occupant) instanceof DeasModule deas) {
            if (deas.addDisc(stack.copyWithCount(1), rack.getLevel())) {
                if (!player.isCreative())
                    stack.shrink(1);
                rack.notifyUpdate();
            } else {
                player.displayClientMessage(Component.translatable("gridaudio.rack.deas_full"), true);
            }
            return;
        }
        PlayerModule target = occupant != ServerRackBlockEntity.NONE && rack.module(occupant) instanceof PlayerModule clicked ? clicked : null;
        for (int s = 0; target == null && s < ServerRackBlockEntity.SLOTS; s++)
            if (rack.module(s) instanceof PlayerModule found && !found.hasDisc())
                target = found;
        if (target == null) {
            player.displayClientMessage(Component.translatable("gridaudio.rack.no_player"), true);
            return;
        }
        if (target.insert(stack.copyWithCount(1))) {
            if (!player.isCreative())
                stack.shrink(1);
            rack.notifyUpdate();
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openScreen(level, pos, hit, player);
    }

    InteractionResult openScreen(Level level, BlockPos lower, BlockHitResult hit, Player player) {
        BlockState state = level.getBlockState(lower);
        if (state.hasProperty(FACING) && hit.getDirection() == state.getValue(FACING)
                && level.getBlockEntity(lower) instanceof ServerRackBlockEntity rack) {
            int slot = rack.occupantOf(slotAt(hit.getLocation(), lower));
            RackModule module = slot == ServerRackBlockEntity.NONE ? null : rack.module(slot);
            if (module != null) {
                int units = module.type().units();
                double u = (frontPanelPosition(state.getValue(FACING), hit, lower) * 16 - 1) * 16;
                double bottom = 1 + (ServerRackBlockEntity.SLOTS - slot - units) * UNIT_PIXELS;
                double height = (hit.getLocation().y - lower.getY()) * 16 - bottom;
                double v = (1 - height / (units * UNIT_PIXELS)) * units * 64;
                if (module instanceof DeasModule deas) {
                    DeasModule.Button button = DeasModule.buttonAt(u, v);
                    if (button != null) {
                        if (!level.isClientSide) {
                            deas.press(button, level);
                            rack.notifyUpdate();
                        }
                        return InteractionResult.sidedSuccess(level.isClientSide);
                    }
                }
                if (module instanceof KnobPanel panel) {
                    int knob = panel.knobAt(u, v);
                    if (knob >= 0) {
                        if (!level.isClientSide) {
                            player.displayClientMessage(panel.turnKnob(knob, player.isShiftKeyDown() ? -1 : 1), true);
                            rack.notifyUpdate();
                            level.playSound(null, lower, net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(),
                                    net.minecraft.sounds.SoundSource.BLOCKS, 0.15f, player.isShiftKeyDown() ? 0.8f : 1.0f);
                        }
                        return InteractionResult.sidedSuccess(level.isClientSide);
                    }
                }
            }
        }
        if (level.isClientSide && FMLEnvironment.dist == Dist.CLIENT)
            ClientRackHooks.open(lower, slotAt(hit.getLocation(), lower));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return wrench(state, context, context.getClickedPos());
    }

    InteractionResult wrench(BlockState state, UseOnContext context, BlockPos lower) {
        Level level = context.getLevel();
        if (context.getClickedFace() != state.getValue(FACING))
            return InteractionResult.PASS;
        if (level.getBlockEntity(lower) instanceof ServerRackBlockEntity rack) {
            int slot = slotAt(context.getClickLocation(), lower);
            if (rack.occupantOf(slot) == ServerRackBlockEntity.NONE)
                return InteractionResult.PASS;
            if (!level.isClientSide) {
                ItemStack item = rack.remove(slot);
                Player player = context.getPlayer();
                if (player != null && !player.addItem(item))
                    player.drop(item, false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public Class<ServerRackBlockEntity> getBlockEntityClass() {
        return ServerRackBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ServerRackBlockEntity> getBlockEntityType() {
        return ModContent.SERVER_RACK_BE.get();
    }
}
