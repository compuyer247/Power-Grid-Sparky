package au.pgsparky.emergency.registry;

import au.pgsparky.PGSparky;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class EmergencyTags {
   public static final TagKey<Block> SIGN_HANGERS = TagKey.create(Registries.BLOCK, PGSparky.asResource("sign_hangers"));

   private EmergencyTags() {
   }
}
