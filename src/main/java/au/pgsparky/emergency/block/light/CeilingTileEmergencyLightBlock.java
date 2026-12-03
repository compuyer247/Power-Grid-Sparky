package au.pgsparky.emergency.block.light;

import au.pgsparky.emergency.registry.EmergencyComponents;
import au.pgsparky.emergency.registry.EmergencyItems;
import au.pgsparky.tile.CeilingTiles;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

public class CeilingTileEmergencyLightBlock extends EmergencyLightBlock implements CeilingBlock, SpecialBlockItemRequirement {
   private static final VoxelShape SHAPE = Shapes.or(
      box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0),
      new VoxelShape[]{
         box(4.0, 2.0, 4.0, 12.0, 5.5, 12.0), box(12.0, 2.0, 5.5, 15.0, 4.0, 10.5), box(5.5, 5.5, 7.25, 7.0, 7.0, 8.75), box(9.0, 5.5, 7.25, 10.5, 7.0, 8.75)
      }
   );
   private static final TerminalBoundingBox[] TERMINALS = terminals(
      new double[]{5.25, 5.5, 7.0, 7.25, 7.25, 9.0}, new double[]{8.75, 5.5, 7.0, 10.75, 7.25, 9.0}
   );

   public CeilingTileEmergencyLightBlock(Properties properties) {
      super(properties);

      this.registerDefaultState(this.defaultBlockState().setValue(CeilingTiles.LIGHT_TILE, false));
      this.setTerminalCollection(
         BlockStateTerminalCollection.builder(this)
            .forAllStatesExcept(state -> TERMINALS, new Property[]{STATUS, MAINTAINED, CeilingTiles.LIGHT_TILE})
            .withShapeMapper(state -> SHAPE)
            .build()
      );
   }

   @Override
   protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
      super.createBlockStateDefinition(builder);
      builder.add(CeilingTiles.LIGHT_TILE);
   }

   public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
      return this.placementHelper(state, level, pos, player, hand, hit);
   }

   public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
      Level level = context.getLevel();
      if (!(level instanceof ServerLevel)) {
         return InteractionResult.SUCCESS;
      } else {
         BlockPos pos = context.getClickedPos();
         ItemStack light = lightStack(level.getBlockEntity(pos));
         level.setBlock(pos, CeilingTiles.emptyTile(state), 3);
         Player player = context.getPlayer();
         if (player != null && !player.isCreative()) {
            player.getInventory().placeItemBackInInventory(light);
         }

         IWrenchable.playRemoveSound(level, pos);
         return InteractionResult.SUCCESS;
      }
   }

   private static ItemStack lightStack(@Nullable BlockEntity blockEntity) {
      ItemStack stack = EmergencyItems.EMERGENCY_LIGHT.toStack();
      if (blockEntity instanceof EmergencyLightBlockEntity light) {
         stack.set((DataComponentType)EmergencyComponents.BATTERY_CHARGE.get(), (float)light.getCharge());
      }

      return stack;
   }

   public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
      return EmergencyItems.EMERGENCY_LIGHT.toStack();
   }

   public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
      return new ItemRequirement(ItemUseType.CONSUME, List.of(CeilingTiles.tileStack(state), EmergencyItems.EMERGENCY_LIGHT.toStack()));
   }
}
