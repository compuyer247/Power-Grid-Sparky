package au.pgsparky.distribution.client;

import au.pgsparky.PGSparky;
import au.pgsparky.breaker.client.BreakerModules;
import au.pgsparky.distribution.MainShutoffBlock;
import au.pgsparky.distribution.MainShutoffBlockEntity;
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

public class MainShutoffRenderer extends SafeBlockEntityRenderer<MainShutoffBlockEntity> {
    public static final PartialModel METER_LED_ON = PartialModel.of(PGSparky.asResource("block/main_shutoff_box/meter_led_on"));
    private static final int LCD_INK = 0xFF1A2418;

    private final Font font;

    public MainShutoffRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    public static void init() {
    }

    @Override
    protected void renderSafe(MainShutoffBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(MainShutoffBlock.HORIZONTAL_FACING))
            return;
        ms.pushPose();
        BreakerModules.face(ms, state.getValue(MainShutoffBlock.HORIZONTAL_FACING));
        String[] lines = be.meterDisplay();
        double centreU = 16 - (MainShutoffBlock.METER_LCD_X0 + MainShutoffBlock.METER_LCD_X1) / 2;
        double width = MainShutoffBlock.METER_LCD_X1 - MainShutoffBlock.METER_LCD_X0 - 0.6;
        double z = MainShutoffBlock.METER_FRONT_Z;
        BreakerModules.text(font, ms, buffers, lines[0], centreU, MainShutoffBlock.METER_LCD_Y1 - 0.6, z, width * 0.6, LCD_INK, light);
        BreakerModules.text(font, ms, buffers, lines[1], centreU, MainShutoffBlock.METER_LCD_Y0 + 0.9, z, width, LCD_INK, light);
        if (be.meterLedLit())
            CachedBuffers.partial(METER_LED_ON, state).light(LightTexture.FULL_BRIGHT).renderInto(ms, buffers.getBuffer(RenderType.cutout()));
        ms.popPose();
    }
}
