package au.pgsparky.audio.client.engine;

import net.minecraft.resources.ResourceLocation;

public record PlayerKey(ResourceLocation sound, int session, long programStart) {}
