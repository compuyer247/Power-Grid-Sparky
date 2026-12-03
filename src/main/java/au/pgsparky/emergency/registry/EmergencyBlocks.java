package au.pgsparky.emergency.registry;

import au.pgsparky.PGSparky;

import au.pgsparky.emergency.block.light.CeilingTileEmergencyLightBlock;
import au.pgsparky.emergency.block.light.EmergencyLightBlock;
import au.pgsparky.emergency.block.light.SurfaceEmergencyLightBlock;
import au.pgsparky.emergency.block.sign.ExitSignBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Blocks;

public final class EmergencyBlocks {
   public static final Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
   public static final DeferredBlock<ExitSignBlock> EXIT_SIGN = BLOCKS.register(
      "exit_sign",
      () -> new ExitSignBlock(
            Properties.of()
               .mapColor(MapColor.COLOR_LIGHT_GRAY)
               .strength(1.5F, 6.0F)
               .sound(SoundType.METAL)
               .noCollission()
               .noOcclusion()
               .pushReaction(PushReaction.DESTROY)
               .lightLevel(ExitSignBlock::lightLevel)
         )
   );
   public static final DeferredBlock<SurfaceEmergencyLightBlock> EMERGENCY_LIGHT = BLOCKS.register(
      "emergency_light",
      () -> new SurfaceEmergencyLightBlock(
            Properties.of()
               .mapColor(MapColor.SNOW)
               .strength(1.0F, 6.0F)
               .sound(SoundType.METAL)
               .noCollission()
               .noOcclusion()
               .pushReaction(PushReaction.DESTROY)
               .lightLevel(EmergencyLightBlock::lightLevel)
         )
   );
   public static final DeferredBlock<CeilingTileEmergencyLightBlock> CEILING_TILE_EMERGENCY_LIGHT = BLOCKS.register(
      "ceiling_tile_emergency_light",
      () -> new CeilingTileEmergencyLightBlock(
            Properties.of().mapColor(MapColor.SNOW).strength(1.5F, 6.0F).sound(SoundType.STONE).noOcclusion().lightLevel(EmergencyLightBlock::lightLevel)
         )
   );

   private EmergencyBlocks() {
   }
}
