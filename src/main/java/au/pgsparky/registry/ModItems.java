package au.pgsparky.registry;

import au.pgsparky.PGSparky;
import au.pgsparky.item.FluorescentLightItem;
import au.pgsparky.item.FluorescentTubeItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);

    public static final DeferredItem<FluorescentLightItem> FLUORESCENT_LIGHT = ITEMS.register("fluorescent_light",
            () -> new FluorescentLightItem(ModBlocks.FLUORESCENT_LIGHT.get(), new Item.Properties()));

    public static final DeferredItem<FluorescentTubeItem> FLUORESCENT_TUBE = ITEMS.register("fluorescent_tube",
            () -> new FluorescentTubeItem(new Item.Properties().stacksTo(16)));

    public static final DeferredItem<Item> DEAD_FLUORESCENT_TUBE = ITEMS.registerSimpleItem("dead_fluorescent_tube",
            new Item.Properties().stacksTo(16));

    private ModItems() {}
}
