package au.pgsparky.emergency.registry;

import au.pgsparky.PGSparky;

import au.pgsparky.emergency.block.light.EmergencyLightBlockEntity;
import au.pgsparky.emergency.block.sign.ExitSignBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class EmergencyBlockEntities {
   public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExitSignBlockEntity>> EXIT_SIGN = BLOCK_ENTITIES.register(
      "exit_sign", () -> Builder.of(ExitSignBlockEntity::new, new Block[]{(Block)EmergencyBlocks.EXIT_SIGN.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EmergencyLightBlockEntity>> EMERGENCY_LIGHT = BLOCK_ENTITIES.register(
      "emergency_light",
      () -> Builder.of(EmergencyLightBlockEntity::new, new Block[]{(Block)EmergencyBlocks.EMERGENCY_LIGHT.get(), (Block)EmergencyBlocks.CEILING_TILE_EMERGENCY_LIGHT.get()})
            .build(null)
   );

   private EmergencyBlockEntities() {
   }
}
