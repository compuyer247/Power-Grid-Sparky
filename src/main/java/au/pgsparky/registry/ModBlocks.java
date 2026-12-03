package au.pgsparky.registry;

import au.pgsparky.PGSparky;
import au.pgsparky.block.FluorescentBattenBlock;
import au.pgsparky.block.FluorescentTrofferBlock;
import au.pgsparky.block.ProjectedLightBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);

    public static final DeferredBlock<FluorescentBattenBlock> FLUORESCENT_LIGHT = BLOCKS.register("fluorescent_light",
            () -> new FluorescentBattenBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.5f, 3f)
                    .sound(SoundType.LANTERN)
                    .pushReaction(PushReaction.NORMAL)));

    public static final DeferredBlock<FluorescentTrofferBlock> CEILING_FLUORESCENT_LIGHT = BLOCKS.register("ceiling_tile_fluorescent_light",
            () -> new FluorescentTrofferBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1f, 3f)
                    .sound(SoundType.STONE)));

    public static final DeferredBlock<ProjectedLightBlock> PROJECTED_LIGHT = BLOCKS.register("projected_light",
            () -> new ProjectedLightBlock(BlockBehaviour.Properties.of()));

    private ModBlocks() {}
}
