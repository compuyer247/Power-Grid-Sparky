package au.pgsparky.fan.client;

import au.pgsparky.fan.ExhaustFanBlock;
import au.pgsparky.fan.ExhaustFanBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

public class ExhaustFanRenderer extends SafeBlockEntityRenderer<ExhaustFanBlockEntity> {
    private static final int[] BLADES = {0, 5, 6, 6};

    private static final float PITCH = 24f;

    private static final float SHUTTER = 0.45f;
    private static final int MAX_COPIES = 7;

    public ExhaustFanRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(ExhaustFanBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffers,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(ExhaustFanBlock.SIZE))
            return;
        int size = state.getValue(ExhaustFanBlock.SIZE);
        boolean inTile = state.getValue(ExhaustFanBlock.IN_TILE);

        double cx = size / 2.0 - ExhaustFanBlock.column(state), cz = size / 2.0 - ExhaustFanBlock.row(state);
        double rotorY = (inTile ? ExhaustFanBlock.TILE_ROTOR_Y : ExhaustFanBlock.SURFACE_ROTOR_Y) / 16.0;
        int centreLight = light;
        if (be.getLevel() != null)
            centreLight = LevelRenderer.getLightColor(be.getLevel(),
                    be.getBlockPos().offset(Mth.floor(cx - 0.01), 0, Mth.floor(cz - 0.01)));
        VertexConsumer solid = buffers.getBuffer(RenderType.cutout());

        float across = (16f * size - 6f) / 10f;
        float thick = 1f + (size - 1) * 0.3f;
        float angle = be.angle(partialTicks);

        ms.pushPose();
        ms.translate(cx, rotorY, cz);
        ms.mulPose(Axis.YP.rotationDegrees(angle));
        ms.scale(across, thick, across);
        ms.translate(-0.5, 0, -0.5);
        CachedBuffers.partial(FanPartials.HUB, state).light(centreLight).renderInto(ms, solid);
        ms.popPose();

        int blades = BLADES[size];
        float spacing = 360f / blades;
        float sweep = Math.min(spacing, be.degreesPerTick(partialTicks) * SHUTTER);
        int copies = sweep < 5f ? 1 : Math.min(MAX_COPIES, 1 + (int) (sweep / 9f));
        VertexConsumer bladeBuffer = copies == 1 ? solid : buffers.getBuffer(RenderType.translucent());
        float baseAlpha = copies == 1 ? 1f : Mth.clamp(1.9f / copies, 0.2f, 1f);
        for (int copy = 0; copy < copies; copy++) {
            float behind = copies == 1 ? 0 : sweep * copy / copies;

            int alpha = (int) (255 * baseAlpha * (1f - 0.55f * copy / Math.max(1, copies)));
            for (int b = 0; b < blades; b++)
                blade(FanPartials.BLADE, state, cx, rotorY, cz, angle - behind + b * spacing, across, thick, centreLight,
                        alpha, ms, bladeBuffer);
        }

        solid = buffers.getBuffer(RenderType.cutout());

        float motor = 1f + (size - 1) * 0.6f;
        float motorY = inTile ? Math.min(motor, 1.8f) : 1f;
        double motorBottom = rotorY + 0.8 / 16.0;
        ms.pushPose();
        ms.translate(cx, motorBottom, cz);
        ms.scale(motor, motorY, motor);
        ms.translate(-0.5, 0, -0.5);
        CachedBuffers.partial(FanPartials.MOTOR, state).light(centreLight).renderInto(ms, solid);
        ms.popPose();
        double motorTop = motorBottom + 2.4 / 16.0 * motorY;
        double bracket = (inTile ? ExhaustFanBlock.TILE_BRACKET_Y : ExhaustFanBlock.SURFACE_BRACKET_Y) / 16.0;
        if (bracket - motorTop > 0.01) {
            float stem = 1f + (size - 1) * 0.3f;
            ms.pushPose();
            ms.translate(cx, motorTop, cz);
            ms.scale(stem, (float) ((bracket - motorTop) * 16), stem);
            ms.translate(-0.5, 0, -0.5);
            CachedBuffers.partial(FanPartials.STEM, state).light(centreLight).renderInto(ms, solid);
            ms.popPose();
        }
    }

    private static void blade(PartialModel model, BlockState state, double cx, double y, double cz, float angle,
                              float across, float thick, int light, int alpha, PoseStack ms, VertexConsumer consumer) {
        ms.pushPose();
        ms.translate(cx, y, cz);
        ms.mulPose(Axis.YP.rotationDegrees(angle));
        ms.scale(across, thick, across);

        ms.mulPose(Axis.XP.rotationDegrees(PITCH));
        ms.translate(-0.5, 0, -0.5);
        CachedBuffers.partial(model, state).light(light).color(255, 255, 255, alpha).renderInto(ms, consumer);
        ms.popPose();
    }
}
