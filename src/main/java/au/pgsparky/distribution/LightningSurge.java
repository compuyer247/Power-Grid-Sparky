package au.pgsparky.distribution;

import au.pgsparky.PGSparky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = PGSparky.MOD_ID)
public final class LightningSurge {
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof LightningBolt bolt) || !(event.getLevel() instanceof ServerLevel level) || event.loadedFromDisk())
            return;
        strike(level, bolt.position());
    }

    public static void strike(ServerLevel level, Vec3 at) {
        int radius = (int) Math.ceil(MainShutoffBlockEntity.LIGHTNING_RADIUS);
        BlockPos centre = BlockPos.containing(at);
        List<MainShutoffBlockEntity> boxes = new ArrayList<>();
        for (int cx = SectionPos.blockToSectionCoord(centre.getX() - radius); cx <= SectionPos.blockToSectionCoord(centre.getX() + radius); cx++)
            for (int cz = SectionPos.blockToSectionCoord(centre.getZ() - radius); cz <= SectionPos.blockToSectionCoord(centre.getZ() + radius); cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null)
                    continue;
                for (var be : chunk.getBlockEntities().values())
                    if (be instanceof MainShutoffBlockEntity box)
                        boxes.add(box);
            }
        for (MainShutoffBlockEntity box : boxes)
            box.lightningStrike(Math.sqrt(box.getBlockPos().getCenter().distanceToSqr(at)), level.random);
    }

    private LightningSurge() {}
}
