package au.pgsparky.emergency.block.light;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class SurfaceEmergencyLightBlock extends EmergencyLightBlock {
   private static final VoxelShape SHAPE = Shapes.or(
      box(3.0, 14.0, 6.0, 13.0, 16.0, 10.0),
      new VoxelShape[]{
         box(4.0, 14.0, 4.0, 12.0, 16.0, 12.0),
         box(6.0, 14.0, 3.0, 10.0, 16.0, 13.0),
         box(4.0, 13.0, 4.0, 12.0, 14.0, 12.0),
         box(1.5, 14.25, 7.25, 3.0, 15.75, 8.75),
         box(13.0, 14.25, 7.25, 14.5, 15.75, 8.75)
      }
   );
   private static final TerminalBoundingBox[] TERMINALS = terminals(
      new double[]{1.25, 14.0, 7.0, 3.0, 16.0, 9.0}, new double[]{13.0, 14.0, 7.0, 14.75, 16.0, 9.0}
   );

   public SurfaceEmergencyLightBlock(Properties properties) {
      super(properties);
      this.setTerminalCollection(
         BlockStateTerminalCollection.builder(this)
            .forAllStatesExcept(state -> TERMINALS, new Property[]{STATUS, MAINTAINED})
            .withShapeMapper(state -> SHAPE)
            .build()
      );
   }

   @Nullable
   public BlockState getStateForPlacement(BlockPlaceContext context) {
      BlockState state = this.defaultBlockState();
      return this.canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
   }

   protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
      return Block.canSupportCenter(level, pos.above(), Direction.DOWN);
   }

   protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
      return direction == Direction.UP && !this.canSurvive(state, level, pos)
         ? Blocks.AIR.defaultBlockState()
         : super.updateShape(state, direction, neighborState, level, pos, neighborPos);
   }
}
