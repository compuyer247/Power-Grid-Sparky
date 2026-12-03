package au.pgsparky.switchboard.client;

import au.pgsparky.switchboard.SwitchboardBlock;
import au.pgsparky.switchboard.SwitchboardBlockEntity;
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
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public class SwitchboardRenderer extends SafeBlockEntityRenderer<SwitchboardBlockEntity> {
    public SwitchboardRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(SwitchboardBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(SwitchboardBlock.HORIZONTAL_FACING))
            return;
        Direction facing = state.getValue(SwitchboardBlock.HORIZONTAL_FACING);
        VertexConsumer consumer = buffers.getBuffer(RenderType.cutout());
        knob(SwitchboardPartials.LIGHTS_KNOB, state, facing, 0, SwitchboardBlock.LIGHTS_KNOB_X, SwitchboardBlock.LIGHTS_KNOB_Y,
                be.lightsKnobAngle(partialTicks), light, ms, consumer);
        int lowerLight = be.getLevel() != null ? LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().below()) : light;
        knob(SwitchboardPartials.EMERGENCY_KNOB, state, facing, -1, SwitchboardBlock.EMERGENCY_KNOB_X, SwitchboardBlock.EMERGENCY_KNOB_Y,
                be.emergencyKnobAngle(partialTicks), lowerLight, ms, consumer);
    }

    private static void knob(PartialModel model, BlockState state, Direction facing, int dy, double px, double py, float angle,
                             int light, PoseStack ms, VertexConsumer consumer) {
        ms.pushPose();

        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(switch (facing) {
            case EAST -> -90f;
            case SOUTH -> 180f;
            case WEST -> 90f;
            default -> 0f;
        }));
        ms.translate(-0.5, -0.5, -0.5);
        ms.translate(0, dy, 0);

        ms.translate(px / 16.0, py / 16.0, 0);
        ms.mulPose(Axis.ZP.rotationDegrees(angle));
        ms.translate(-px / 16.0, -py / 16.0, 0);
        CachedBuffers.partial(model, state).light(light).renderInto(ms, consumer);
        ms.popPose();
    }
}
