package au.pgsparky.emergency.block.sign;

import au.pgsparky.emergency.block.EmergencyDeviceBlock;
import au.pgsparky.emergency.block.EmergencyProperties;
import au.pgsparky.emergency.block.EmergencyStatus;
import au.pgsparky.emergency.config.EmergencyConfig;
import au.pgsparky.emergency.registry.EmergencyBlockEntities;
import au.pgsparky.emergency.registry.EmergencyTags;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class ExitSignBlock extends EmergencyDeviceBlock<ExitSignBlockEntity> {
   public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
   public static final EnumProperty<SignMount> MOUNT = EnumProperty.create("mount", SignMount.class);
   public static final EnumProperty<EmergencyStatus> STATUS = EmergencyProperties.STATUS;
   public static final EnumProperty<SignLegend> LEGEND = EnumProperty.create("legend", SignLegend.class);
   private static final VoxelShaper WALL_SHAPE = VoxelShaper.forHorizontal(box(1.0, 4.0, 13.5, 15.0, 12.0, 16.0), Direction.NORTH);
   private static final VoxelShaper CEILING_SHAPE = VoxelShaper.forHorizontal(
      Shapes.or(box(1.0, 2.0, 6.75, 15.0, 10.0, 9.25), new VoxelShape[]{box(2.5, 10.0, 7.5, 3.5, 16.0, 8.5), box(12.5, 10.0, 7.5, 13.5, 16.0, 8.5)}),
      Direction.NORTH
   );
   private static final VoxelShaper CHAIN_SHAPE = VoxelShaper.forHorizontal(
      Shapes.or(box(1.0, 2.0, 6.75, 15.0, 10.0, 9.25), box(7.0, 10.0, 7.5, 9.0, 16.0, 8.5)), Direction.NORTH
   );
   private static final TerminalBoundingBox[] WALL_TERMINALS = new TerminalBoundingBox[]{
      new TerminalBoundingBox(ACTIVE, 3.5, 12.0, 14.25, 5.5, 13.5, 15.75).withColor(16726843),
      new TerminalBoundingBox(NEUTRAL, 10.5, 12.0, 14.25, 12.5, 13.5, 15.75).withColor(3899647)
   };
   private static final TerminalBoundingBox[] HANGING_TERMINALS = new TerminalBoundingBox[]{
      new TerminalBoundingBox(ACTIVE, 4.5, 10.0, 7.25, 6.5, 11.5, 8.75).withColor(16726843),
      new TerminalBoundingBox(NEUTRAL, 9.5, 10.0, 7.25, 11.5, 11.5, 8.75).withColor(3899647)
   };

   public ExitSignBlock(Properties properties) {
      super(properties);
      this.registerDefaultState(
         (BlockState)((BlockState)((BlockState)((BlockState)this.defaultBlockState().setValue(FACING, Direction.NORTH)).setValue(MOUNT, SignMount.WALL))
               .setValue(STATUS, EmergencyStatus.OFF))
            .setValue(LEGEND, SignLegend.MAN_RIGHT)
      );
      this.setTerminalCollection(BlockStateTerminalCollection.builder(this).forAllStatesExcept(state -> {
         TerminalBoundingBox[] terminals = state.getValue(MOUNT) == SignMount.WALL ? WALL_TERMINALS : HANGING_TERMINALS;
         Direction facing = (Direction)state.getValue(FACING);
         return BlockStateTerminalCollection.each(terminals, terminal -> rotateTerminal(terminal, facing));
      }, new Property[]{STATUS, LEGEND}).withShapeMapper(ExitSignBlock::bodyShape).build());
   }

   public static int lightLevel(BlockState state) {
      return switch ((EmergencyStatus)state.getValue(STATUS)) {
         case MAINS, BATTERY -> 9;
         case LOW -> 5;
         case OFF -> 0;
      };
   }

   private static TerminalBoundingBox rotateTerminal(TerminalBoundingBox terminal, Direction facing) {
      return switch (facing) {
         case EAST -> terminal.rotateAroundY(90);
         case SOUTH -> terminal.rotateAroundY(180);
         case WEST -> terminal.rotateAroundY(270);
         default -> terminal;
      };
   }

   private static VoxelShape bodyShape(BlockState state) {
      Direction facing = (Direction)state.getValue(FACING);

      return switch ((SignMount)state.getValue(MOUNT)) {
         case WALL -> WALL_SHAPE.get(facing);
         case CEILING -> CEILING_SHAPE.get(facing);
         case CHAIN -> CHAIN_SHAPE.get(facing);
      };
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
      super.createBlockStateDefinition(builder);
      builder.add(new Property[]{FACING, MOUNT, STATUS, LEGEND});
   }

   @Override
   protected EmergencyConfig.Device device() {
      return EmergencyConfig.Device.EXIT_SIGN;
   }

   @Nullable
   public static SignMount hangingMountAt(LevelReader level, BlockPos pos) {
      BlockPos abovePos = pos.above();
      BlockState above = level.getBlockState(abovePos);
      if (!above.is(EmergencyTags.SIGN_HANGERS) || above.hasProperty(BlockStateProperties.AXIS) && above.getValue(BlockStateProperties.AXIS) != Axis.Y) {
         return Block.canSupportCenter(level, abovePos, Direction.DOWN) ? SignMount.CEILING : null;
      } else {
         return SignMount.CHAIN;
      }
   }

   private static boolean canHangOnWall(LevelReader level, BlockPos pos, Direction facing) {
      BlockPos wall = pos.relative(facing.getOpposite());
      return Block.canSupportCenter(level, wall, facing);
   }

   @Nullable
   public BlockState getStateForPlacement(BlockPlaceContext context) {
      Level level = context.getLevel();
      BlockPos pos = context.getClickedPos();
      Direction[] candidates = context.getPlayer() == null ? new Direction[]{context.getClickedFace().getOpposite()} : context.getNearestLookingDirections();

      for (Direction direction : candidates) {
         if (direction == Direction.UP) {
            SignMount mount = hangingMountAt(level, pos);
            if (mount != null) {
               return (BlockState)((BlockState)this.defaultBlockState().setValue(MOUNT, mount))
                  .setValue(FACING, context.getHorizontalDirection().getOpposite());
            }
         } else if (direction.getAxis().isHorizontal()) {
            Direction facing = direction.getOpposite();
            if (canHangOnWall(level, pos, facing)) {
               return (BlockState)((BlockState)this.defaultBlockState().setValue(MOUNT, SignMount.WALL)).setValue(FACING, facing);
            }
         }
      }

      return null;
   }

   protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
      return state.getValue(MOUNT) == SignMount.WALL ? canHangOnWall(level, pos, (Direction)state.getValue(FACING)) : hangingMountAt(level, pos) != null;
   }

   protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
      SignMount mount = (SignMount)state.getValue(MOUNT);
      if (mount == SignMount.WALL) {
         if (direction == ((Direction)state.getValue(FACING)).getOpposite() && !canHangOnWall(level, pos, (Direction)state.getValue(FACING))) {
            return Blocks.AIR.defaultBlockState();
         }
      } else if (direction == Direction.UP) {
         SignMount newMount = hangingMountAt(level, pos);
         if (newMount == null) {
            return Blocks.AIR.defaultBlockState();
         }

         if (newMount != mount) {
            return (BlockState)state.setValue(MOUNT, newMount);
         }
      }

      return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
   }

   protected BlockState rotate(BlockState state, Rotation rotation) {
      return (BlockState)state.setValue(FACING, rotation.rotate((Direction)state.getValue(FACING)));
   }

   protected BlockState mirror(BlockState state, Mirror mirror) {
      return mirror == Mirror.NONE
         ? state
         : (BlockState)state.rotate(mirror.getRotation((Direction)state.getValue(FACING))).setValue(LEGEND, ((SignLegend)state.getValue(LEGEND)).mirrored());
   }

   public InteractionResult onWrenched(BlockState state, UseOnContext context) {
      Level level = context.getLevel();
      BlockPos pos = context.getClickedPos();
      if (!level.isClientSide) {
         SignLegend next = ((SignLegend)state.getValue(LEGEND)).next();
         level.setBlock(pos, (BlockState)state.setValue(LEGEND, next), 3);
         IWrenchable.playRotateSound(level, pos);
         Player player = context.getPlayer();
         if (player != null) {
            player.displayClientMessage(key("message.legend", new Object[]{key("legend." + next.getSerializedName(), new Object[0])}), true);
         }
      }

      return InteractionResult.SUCCESS;
   }

   public Class<ExitSignBlockEntity> getBlockEntityClass() {
      return ExitSignBlockEntity.class;
   }

   public BlockEntityType<? extends ExitSignBlockEntity> getBlockEntityType() {
      return (BlockEntityType<? extends ExitSignBlockEntity>)EmergencyBlockEntities.EXIT_SIGN.get();
   }
}
