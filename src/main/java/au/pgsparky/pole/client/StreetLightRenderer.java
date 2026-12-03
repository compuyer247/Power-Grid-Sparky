package au.pgsparky.pole.client;

import au.pgsparky.breaker.client.BreakerModules;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.pole.StreetLightBlock;
import au.pgsparky.pole.StreetLightBlockEntity;
import au.pgsparky.pole.StreetLightKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.collections.ModdedRenderLayers;

public class StreetLightRenderer extends SafeBlockEntityRenderer<StreetLightBlockEntity> {
    private static final float OFF_SHADE = 0.89f * 0.5f;
    private static final float[] LED_WHITE = {0.96f, 0.98f, 1f};
    private static final float[] SODIUM_COLD = {1f, 0.66f, 0.74f};
    private static final float[] SODIUM_WARM = {1f, 0.62f, 0.2f};

    public StreetLightRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(StreetLightBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffers, int light, int overlay) {
        float glow = Mth.clamp(be.glow(partialTicks), 0f, 1f);
        if (glow < 0.01f)
            return;
        BlockState state = be.getBlockState();
        if (!state.hasProperty(StreetLightBlock.HORIZONTAL_FACING))
            return;
        Direction facing = state.getValue(StreetLightBlock.HORIZONTAL_FACING);
        StreetLightKind kind = be.kind();

        float[] colour = LED_WHITE;
        if (kind == StreetLightKind.SODIUM) {
            float w = Mth.clamp(be.warmth(), 0f, 1f);
            colour = new float[]{Mth.lerp(w, SODIUM_COLD[0], SODIUM_WARM[0]), Mth.lerp(w, SODIUM_COLD[1], SODIUM_WARM[1]),
                    Mth.lerp(w, SODIUM_COLD[2], SODIUM_WARM[2])};
        }
        int r = (int) (255 * Mth.lerp(glow, OFF_SHADE, colour[0]));
        int g = (int) (255 * Mth.lerp(glow, OFF_SHADE, colour[1]));
        int b = (int) (255 * Mth.lerp(glow, OFF_SHADE, colour[2]));
        int lit = Math.round(15 * glow);
        int packed = LightTexture.pack(Math.max(LightTexture.block(light), lit), Math.max(LightTexture.sky(light), lit));

        ms.pushPose();
        BreakerModules.face(ms, facing);
        draw(StreetLightPartials.lit(kind), state, r, g, b, packed, ms, buffers.getBuffer(RenderType.cutout()));
        if (SparkyConfig.get(SparkyConfig.CLIENT.glow)) {
            draw(StreetLightPartials.glow(kind), state, (int) (255 * colour[0] * glow), (int) (255 * colour[1] * glow),
                    (int) (255 * colour[2] * glow), LightTexture.FULL_BRIGHT, ms, buffers.getBuffer(ModdedRenderLayers.getAdditive()));
        }
        ms.popPose();
    }

    private static void draw(PartialModel model, BlockState state, int r, int g, int b, int light, PoseStack ms, VertexConsumer consumer) {
        var buffer = CachedBuffers.partial(model, state);
        buffer.disableDiffuse();
        buffer.light(light);
        buffer.color(r, g, b, 255);
        buffer.renderInto(ms, consumer);
    }
}
