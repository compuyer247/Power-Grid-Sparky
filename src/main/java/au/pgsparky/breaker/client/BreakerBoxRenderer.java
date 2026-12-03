package au.pgsparky.breaker.client;

import au.pgsparky.breaker.BreakerBoxBlock;
import au.pgsparky.breaker.BreakerBoxBlockEntity;
import au.pgsparky.breaker.BreakerLayout;
import au.pgsparky.breaker.BreakerSections;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public class BreakerBoxRenderer extends SafeBlockEntityRenderer<BreakerBoxBlockEntity> {
    private static final String[] SECTION_LABELS = {"120V", "240V", "12V"};
    private static final double SECTION_LABEL_Y = 3.25;

    private final Font font;

    public BreakerBoxRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    protected void renderSafe(BreakerBoxBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof BreakerBoxBlock) || !state.hasProperty(BreakerBoxBlock.HORIZONTAL_FACING))
            return;
        Direction facing = state.getValue(BreakerBoxBlock.HORIZONTAL_FACING);
        BreakerLayout layout = be.layout();
        VertexConsumer consumer = buffers.getBuffer(RenderType.cutout());
        int[] lights = {light, light};
        if (layout.width() > 16 && be.getLevel() != null)
            lights[1] = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(BreakerBoxBlock.rightOf(facing)));

        ms.pushPose();
        BreakerModules.face(ms, facing);

        double scale = layout.scale();

        double mainU = layout.railU();
        int mainLight = lights[BreakerLayout.blockOf(mainU)];
        boolean twoModule = layout.mainModules() > 1;
        at(ms, mainU, scale);
        BreakerModules.module(twoModule ? BreakerPartials.MAIN_2 : BreakerPartials.MAIN_1, state, 0, 0, 0, mainLight, ms, consumer);
        BreakerModules.toggle(twoModule ? BreakerPartials.MAIN_TOGGLE_2 : BreakerPartials.MAIN_TOGGLE_1, state, 0, 0, 0,
                be.mainToggle(partialTicks), mainLight, ms, consumer);
        ms.popPose();
        BreakerModules.text(font, ms, buffers, "MAIN", layout.mainCentreU(), BreakerLayout.NUMBER_Y, BreakerLayout.BOX_FRONT_Z,
                layout.mainModules() * layout.pitch() - 0.3, BreakerModules.MAIN_PRINT, mainLight);

        for (int row = 0; row < BreakerSections.COUNT; row++) {
            double centre = layout.rowCentreU(row);
            BreakerModules.text(font, ms, buffers, SECTION_LABELS[row], centre, SECTION_LABEL_Y, BreakerLayout.BOX_FRONT_Z,
                    layout.pitch() - 0.1, BreakerModules.SECTION_PRINT[row], lights[BreakerLayout.blockOf(centre)]);
        }

        for (int slot = 0; slot <= layout.ways(); slot++) {
            double centre = layout.slotCentreU(slot);
            int slotLight = lights[BreakerLayout.blockOf(centre)];
            boolean hole = slot == layout.rcdHole();
            BreakerModules.text(font, ms, buffers, hole ? "RCD" : Integer.toString(slot + 1), centre, BreakerLayout.NUMBER_Y,
                    BreakerLayout.BOX_FRONT_Z, layout.pitch() - 0.3, hole ? BreakerModules.RCD_PRINT : BreakerModules.COVER_PRINT, slotLight);
            at(ms, layout.slotU(slot), scale);
            if (be.hasRcd(slot))
                BreakerModules.rcd(font, ms, buffers, consumer, state, 0, 0, 0, be.isOn(slot), be.isTripped(slot),
                        be.togglePosition(slot, partialTicks), slotLight);
            else if (be.hasBreaker(slot))
                BreakerModules.breaker(font, ms, buffers, consumer, state, 0, 0, 0, be.rating(slot), be.isOn(slot),
                        be.isTripped(slot), be.togglePosition(slot, partialTicks), slotLight);
            ms.popPose();
        }
        ms.popPose();
    }

    private static void at(PoseStack ms, double u, double scale) {
        ms.pushPose();
        ms.translate(1 - u / 16, 0, 0);
        ms.scale((float) scale, 1, 1);
        ms.translate(-1, 0, 0);
    }
}
