package au.pgsparky.breaker.client;

import au.pgsparky.breaker.BreakerLayout;
import au.pgsparky.breaker.BreakerRatings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.state.BlockState;

public final class BreakerModules {
    private BreakerModules() {}

    private static final float TOGGLE_TILT = 32f;

    private static final float TEXT_SCALE = 0.11f;
    public static final int PRINT = 0xFF2B2B2B;
    public static final int MAIN_PRINT = 0xFFB0201C;
    public static final int COVER_PRINT = 0xFF4A4A4A;
    public static final int RCD_PRINT = 0xFF1C4E9A;

    public static final int[] SECTION_PRINT = {PRINT, MAIN_PRINT, RCD_PRINT};

    private static VertexConsumer cutout(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.cutout());
    }

    public static void breaker(Font font, PoseStack ms, MultiBufferSource buffers, VertexConsumer consumer, BlockState state,
                               double u, double dy, double dz, int rating, boolean on, boolean tripped, float togglePosition,
                               int light) {
        consumer = cutout(buffers);
        module(BreakerPartials.BREAKER, state, u, dy, dz, light, ms, consumer);
        toggle(BreakerPartials.TOGGLE, state, u, dy, dz, togglePosition, light, ms, consumer);
        module(tripped ? BreakerPartials.TRIP_FLAG : on ? BreakerPartials.FLAG_ON : BreakerPartials.FLAG_OFF,
                state, u, dy, dz, light, ms, consumer);
        text(font, ms, buffers, BreakerRatings.label(rating), u + BreakerLayout.PITCH / 2, BreakerLayout.LABEL_Y + dy,
                BreakerLayout.BODY_FRONT_Z + dz, BreakerLayout.PITCH - 0.4, PRINT, light);
    }

    public static void rcd(Font font, PoseStack ms, MultiBufferSource buffers, VertexConsumer consumer, BlockState state,
                           double u, double dy, double dz, boolean on, boolean tripped, float togglePosition, int light) {
        consumer = cutout(buffers);
        module(BreakerPartials.RCD, state, u, dy, dz, light, ms, consumer);
        module(BreakerPartials.RCD_BUTTON, state, u, dy, dz, light, ms, consumer);
        toggle(BreakerPartials.RCD_TOGGLE, state, u, dy, dz, togglePosition, light, ms, consumer);
        module(tripped ? BreakerPartials.TRIP_FLAG : on ? BreakerPartials.FLAG_ON : BreakerPartials.FLAG_OFF,
                state, u, dy, dz, light, ms, consumer);
        text(font, ms, buffers, "RCD", u + BreakerLayout.PITCH / 2, BreakerLayout.LABEL_Y + dy,
                BreakerLayout.BODY_FRONT_Z + dz, BreakerLayout.PITCH - 0.4, RCD_PRINT, light);
    }

    public static void module(PartialModel model, BlockState state, double u, double dy, double dz, int light,
                              PoseStack ms, VertexConsumer consumer) {
        ms.pushPose();
        ms.translate(-u / 16.0, dy / 16.0, dz / 16.0);
        CachedBuffers.partial(model, state).light(light).renderInto(ms, consumer);
        ms.popPose();
    }

    public static void toggle(PartialModel model, BlockState state, double u, double dy, double dz, float position, int light,
                              PoseStack ms, VertexConsumer consumer) {
        ms.pushPose();
        ms.translate(-u / 16.0, dy / 16.0, dz / 16.0);
        double py = BreakerLayout.TOGGLE_Y / 16.0, pz = BreakerLayout.BODY_FRONT_Z / 16.0;
        ms.translate(0, py, pz);

        ms.mulPose(Axis.XP.rotationDegrees(position * TOGGLE_TILT));
        ms.translate(0, -py, -pz);
        CachedBuffers.partial(model, state).light(light).renderInto(ms, consumer);
        ms.popPose();
    }

    public static void text(Font font, PoseStack ms, MultiBufferSource buffers, String text, double u, double y, double z,
                            double maxWidth, int colour, int light) {
        float width = font.width(text);
        if (width <= 0)
            return;
        float scale = (float) Math.min(TEXT_SCALE, maxWidth / width);
        ms.pushPose();
        ms.translate((16 - u) / 16.0, y / 16.0, (z - 0.02) / 16.0);

        ms.mulPose(Axis.YP.rotationDegrees(180));
        ms.scale(scale / 16f, -scale / 16f, scale / 16f);
        font.drawInBatch(text, -width / 2f, -4f, colour, false, ms.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        ms.popPose();
    }

    public static void face(PoseStack ms, net.minecraft.core.Direction facing) {
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(switch (facing) {
            case EAST -> -90f;
            case SOUTH -> 180f;
            case WEST -> 90f;
            default -> 0f;
        }));
        ms.translate(-0.5, -0.5, -0.5);
    }
}
