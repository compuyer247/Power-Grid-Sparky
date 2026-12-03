package au.pgsparky.client;

import au.pgsparky.block.FixtureVisuals;
import au.pgsparky.block.FluorescentFixtureBlock;
import au.pgsparky.block.FluorescentFixtureBlockEntity;
import au.pgsparky.block.LampState;
import au.pgsparky.block.TubeMount;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.registry.ModSounds;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class FluorescentClientEffects {
    public static void tick(FluorescentFixtureBlockEntity be) {
        Level level = be.getLevel();
        if (level == null)
            return;
        FixtureVisuals visuals = be.visuals;
        float time = AnimationTickHolder.getTicks(level);

        for (int tube = 0; tube < visuals.lastLamp.length; tube++) {
            LampState now = FluorescentFixtureBlock.lamp(be.getBlockState(), tube);
            LampState before = visuals.lastLamp[tube];
            visuals.lastLamp[tube] = now;

            if (before != null && before != now)
                onTransition(be, tube, before, now, time);
        }
    }

    private static void onTransition(FluorescentFixtureBlockEntity be, int tube, LampState from, LampState to, float time) {
        FixtureVisuals visuals = be.visuals;
        switch (to) {
            case PREHEAT -> {
                visuals.preheatAt[tube] = time;
                if (from.isLit()) {
                    visuals.unlitAt[tube] = time;
                }
            }
            case ON, DIM -> {
                if (!from.isLit())
                    visuals.litAt[tube] = time;
            }
            case OFF -> {
                if (from.isLit())
                    visuals.unlitAt[tube] = time;
            }
            case DEAD -> {
                if (from != LampState.EMPTY) {
                    visuals.unlitAt[tube] = time;
                    burnoutParticles(be, tube);
                }
            }
            case EMPTY -> {
            }
        }
    }

    public static float glowIntensity(FluorescentFixtureBlockEntity be, int tube, LampState lamp, float time) {
        FixtureVisuals visuals = be.visuals;
        int seed = visuals.seed[tube];
        boolean animate = SparkyConfig.get(SparkyConfig.CLIENT.flicker);
        if (lamp.isLit()) {
            float level = lamp == LampState.DIM ? 0.55f : 1f;
            if (!animate)
                return level;
            float age = time - visuals.litAt[tube];
            if (age < 0)
                age = Float.MAX_VALUE;

            float warm = 0.7f + 0.3f * smoothstep(age / 80f);
            float flicker;
            if (age < 7f) {
                flicker = 0.3f + 0.7f * hash01(seed, (int) (time * 3f));
            } else {
                flicker = 0.97f + 0.03f * hash01(seed, (int) (time * 2f));
            }
            return level * warm * flicker;
        }

        float since = time - visuals.unlitAt[tube];
        if (since >= 0 && since < 5f)
            return 0.45f * (1f - since / 5f);
        return 0;
    }

    public static float cathodeIntensity(FluorescentFixtureBlockEntity be, int tube, LampState lamp, float time) {
        FixtureVisuals visuals = be.visuals;
        if (lamp == LampState.PREHEAT) {
            float heat = Mth.clamp((time - visuals.preheatAt[tube]) / 5f, 0f, 1f);
            if (!SparkyConfig.get(SparkyConfig.CLIENT.flicker))
                return heat;
            return heat * (0.78f + 0.22f * hash01(visuals.seed[tube] ^ 0x5BD1E995, (int) (time * 2f)));
        }
        if (lamp.isLit()) {
            float age = time - visuals.litAt[tube];
            if (age >= 0 && age < 12f)
                return 0.55f * (1f - age / 12f);
        }
        return 0;
    }

    private static Vec3 tubeCentre(FluorescentFixtureBlockEntity be, int tube) {
        boolean troffer = be.isTroffer();

        Vec3 modelled = new Vec3(0.5 + (tube == 0 ? -1 : 1) * 2.5 / 16.0, (troffer ? 3.5 : 12.5) / 16.0, 0.5);
        return Vec3.atLowerCornerOf(be.getBlockPos()).add(TubeMount.rotate(be.getBlockState(), modelled));
    }

    private static void burnoutParticles(FluorescentFixtureBlockEntity be, int tube) {
        Level level = be.getLevel();
        if (level == null)
            return;
        Vec3 centre = tubeCentre(be, tube);
        Direction.Axis axis = TubeMount.runAxis(be.getBlockState());
        var random = level.random;
        level.addParticle(ParticleTypes.FLASH, centre.x, centre.y, centre.z, 0, 0, 0);
        for (int i = 0; i < 6; i++) {
            double along = (random.nextBoolean() ? 0.4 : -0.4) + (random.nextDouble() - 0.5) * 0.1;
            double side = (random.nextDouble() - 0.5) * 0.12;
            double x = centre.x + (axis == Direction.Axis.X ? along : side);
            double y = centre.y + (axis == Direction.Axis.Y ? along : 0);
            double z = centre.z + (axis == Direction.Axis.Z ? along : side);
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z,
                    (random.nextDouble() - 0.5) * 0.2, -0.05 - random.nextDouble() * 0.1, (random.nextDouble() - 0.5) * 0.2);
        }
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.SMOKE,
                    centre.x + (random.nextDouble() - 0.5) * 0.4, centre.y, centre.z + (random.nextDouble() - 0.5) * 0.4,
                    0, 0.01, 0);
        }
    }

    private static float smoothstep(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    static float hash01(int seed, int i) {
        int h = seed ^ (i * 0x27D4EB2D);
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return (h >>> 8) / (float) (1 << 24);
    }

    private FluorescentClientEffects() {}
}
