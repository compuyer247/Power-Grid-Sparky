package au.pgsparky.sound;

import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class HumTracker {
    private HumTracker() {}

    private static final Set<BlockEntity> LIT = Collections.newSetFromMap(new WeakHashMap<>());

    public static <B extends BlockEntity & IHummingFixture> void update(B be, boolean humming) {
        if (humming && !be.isRemoved())
            LIT.add(be);
        else
            LIT.remove(be);
    }

    public static Set<BlockEntity> lit() {
        return LIT;
    }

    public static void clear() {
        LIT.clear();
    }
}
