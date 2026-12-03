package au.pgsparky.audio.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class ClientRackHooks {
    public static void open(BlockPos rack, int slot) {
        Minecraft.getInstance().setScreen(new RackScreen(rack, slot));
    }

    private ClientRackHooks() {}
}
