package au.pgsparky.registry;

import au.pgsparky.PGSparky;
import au.pgsparky.block.FluorescentFixtureBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluorescentFixtureBlockEntity>> FIXTURE =
            BLOCK_ENTITY_TYPES.register("fluorescent_fixture", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new FluorescentFixtureBlockEntity(ModBlockEntities.FIXTURE.get(), pos, state),
                    ModBlocks.FLUORESCENT_LIGHT.get(),
                    ModBlocks.CEILING_FLUORESCENT_LIGHT.get()
            ).build(null));

    private ModBlockEntities() {}
}
