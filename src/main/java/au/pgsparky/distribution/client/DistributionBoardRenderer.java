package au.pgsparky.distribution.client;

import au.pgsparky.PGSparky;
import au.pgsparky.breaker.client.BreakerModules;
import au.pgsparky.distribution.DistributionBoardBlock;
import au.pgsparky.distribution.DistributionBoardBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import static au.pgsparky.distribution.DistributionBoardBlock.COVER_Z;
import static au.pgsparky.distribution.DistributionBoardBlock.PITCH;
import static au.pgsparky.distribution.DistributionBoardBlockEntity.RCD_HOLE;
import static au.pgsparky.distribution.DistributionBoardBlockEntity.ROWS;

public class DistributionBoardRenderer extends SafeBlockEntityRenderer<DistributionBoardBlockEntity> {
    public static final PartialModel LEFT_DOOR = PartialModel.of(PGSparky.asResource("block/power_distribution_board/left_door"));
    public static final PartialModel RIGHT_DOOR = PartialModel.of(PGSparky.asResource("block/power_distribution_board/right_door"));

    private static final float DOOR_ANGLE = 98f;

    private static final double PLATE_U = 8, PLATE_Y = 23.3;

    private static final String[] SECTION_LABELS = {"120V", "240V", "12V"};

    private static final double NUMBER_DY = 9.05;

    private final Font font;

    public DistributionBoardRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    public static void init() {
    }

    @Override
    protected void renderSafe(DistributionBoardBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffers,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof DistributionBoardBlock) || !state.hasProperty(DistributionBoardBlock.HORIZONTAL_FACING))
            return;
        Direction facing = state.getValue(DistributionBoardBlock.HORIZONTAL_FACING);
        Direction right = DistributionBoardBlock.rightOf(facing);
        VertexConsumer consumer = buffers.getBuffer(RenderType.cutout());

        int[] lights = {light, light, light, light};
        if (be.getLevel() != null) {
            BlockPos main = be.getBlockPos();
            lights[0] = LevelRenderer.getLightColor(be.getLevel(), main.below());
            lights[1] = LevelRenderer.getLightColor(be.getLevel(), main.below().relative(right));
            lights[3] = LevelRenderer.getLightColor(be.getLevel(), main.relative(right));
        }

        ms.pushPose();
        BreakerModules.face(ms, facing);
        float open = be.doors(partialTicks);
        door(LEFT_DOOR, state, DistributionBoardBlock.HINGE_U, -open, light, ms, buffers);
        BreakerModules.text(font, ms, buffers, "DISTRIBUTION", PLATE_U, PLATE_Y - 16, DistributionBoardBlock.DOOR_FRONT_Z - 0.06,
                6.4, BreakerModules.PRINT, light);
        ms.popPose();
        door(RIGHT_DOOR, state, 32 - DistributionBoardBlock.HINGE_U, open, light, ms, buffers);
        ms.popPose();
        if (open < 0.02f) {
            ms.popPose();
            return;
        }

        for (int section = 0; section < ROWS; section++) {
            double[] at = DistributionBoardBlock.SECTION_LABEL[section];
            BreakerModules.text(font, ms, buffers, SECTION_LABELS[section], at[0], at[1] - 16, COVER_Z - 0.06, 4.6,
                    BreakerModules.SECTION_PRINT[section], lights[part(at[0], at[1])]);
        }
        for (int way = 0; way <= RCD_HOLE; way++) {
            double dy = DistributionBoardBlock.breakerDy(way) - 16;
            double centre = DistributionBoardBlock.wayCentreU(way);
            double u = centre - PITCH / 2;
            double numberY = DistributionBoardBlock.wayY0(way) + NUMBER_DY;
            boolean hole = way == RCD_HOLE;
            BreakerModules.text(font, ms, buffers, hole ? "RCD" : Integer.toString(way + 1), centre, numberY - 16, COVER_Z,
                    PITCH - 0.2, hole ? BreakerModules.RCD_PRINT : BreakerModules.COVER_PRINT, lights[part(centre, numberY)]);
            int wayLight = lights[part(centre, DistributionBoardBlock.wayY0(way) + 6)];
            if (be.hasRcd(way))
                BreakerModules.rcd(font, ms, buffers, consumer, state, u, dy, 0, be.isOn(way), be.isTripped(way),
                        be.togglePosition(way, partialTicks), wayLight);
            else if (be.hasBreaker(way))
                BreakerModules.breaker(font, ms, buffers, consumer, state, u, dy, 0, be.rating(way), be.isOn(way),
                        be.isTripped(way), be.togglePosition(way, partialTicks), wayLight);
        }
        ms.popPose();
    }

    private static void door(PartialModel model, BlockState state, double hingeU, float open, int light, PoseStack ms,
                             MultiBufferSource buffers) {
        double x = (16 - hingeU) / 16, z = DistributionBoardBlock.HINGE_Z / 16;

        float eased = open * open * (3 - 2 * Math.abs(open)) * Math.signum(open);
        ms.pushPose();
        ms.translate(x, 0, z);
        ms.mulPose(Axis.YP.rotationDegrees(eased * DOOR_ANGLE));
        ms.translate(-x, 0, -z);
        CachedBuffers.partial(model, state).light(light).renderInto(ms, buffers.getBuffer(RenderType.cutout()));
    }

    @Override
    public int getViewDistance() {
        return 160;
    }

    private static int part(double u, double y) {
        return (y >= 16 ? 2 : 0) + (u >= 16 ? 1 : 0);
    }

    @Override
    public boolean shouldRenderOffScreen(DistributionBoardBlockEntity be) {
        return true;
    }
}
