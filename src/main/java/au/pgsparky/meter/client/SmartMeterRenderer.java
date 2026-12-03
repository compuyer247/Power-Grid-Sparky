package au.pgsparky.meter.client;

import au.pgsparky.PGSparky;
import au.pgsparky.breaker.client.BreakerModules;
import au.pgsparky.meter.SmartMeterBlock;
import au.pgsparky.meter.SmartMeterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

public class SmartMeterRenderer extends SafeBlockEntityRenderer<SmartMeterBlockEntity> {
    public static final PartialModel LED_ON = PartialModel.of(PGSparky.asResource("block/smart_meter/led_on"));
    private static final int LCD_INK = 0xFF1A2418;

    private static final double LCD_Z = SmartMeterBlock.FRONT_Z;

    private final Font font;

    public SmartMeterRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    public static void init() {
    }

    @Override
    protected void renderSafe(SmartMeterBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(SmartMeterBlock.HORIZONTAL_FACING))
            return;
        ms.pushPose();
        BreakerModules.face(ms, state.getValue(SmartMeterBlock.HORIZONTAL_FACING));
        String[] lines = be.display();
        double centreU = 16 - (SmartMeterBlock.LCD_X0 + SmartMeterBlock.LCD_X1) / 2;
        double width = SmartMeterBlock.LCD_X1 - SmartMeterBlock.LCD_X0 - 0.6;
        BreakerModules.text(font, ms, buffers, lines[0], centreU, SmartMeterBlock.LCD_Y1 - 0.55, LCD_Z, width * 0.6, LCD_INK, light);
        BreakerModules.text(font, ms, buffers, lines[1], centreU, SmartMeterBlock.LCD_Y0 + 0.85, LCD_Z, width, LCD_INK, light);
        if (be.ledLit())
            CachedBuffers.partial(LED_ON, state).light(LightTexture.FULL_BRIGHT).renderInto(ms, buffers.getBuffer(RenderType.cutout()));
        ms.popPose();
    }
}
