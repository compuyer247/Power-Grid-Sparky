package au.pgsparky.led.client;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.led.CeilingTileLedDownlightBlock;
import au.pgsparky.led.LedFixtureBlockEntity;
import au.pgsparky.led.LedHighBayBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.collections.ModdedRenderLayers;

public class LedFixtureRenderer extends SafeBlockEntityRenderer<LedFixtureBlockEntity> {
    private static final float OFF_SHADE = 0.89f * 0.5f;

    public LedFixtureRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static LedPartials.FixturePartials partials(BlockState state) {
        if (state.getBlock() instanceof LedHighBayBlock)
            return LedPartials.HIGH_BAY;
        if (state.getBlock() instanceof CeilingTileLedDownlightBlock)
            return LedPartials.TILE_DOWNLIGHT;
        return LedPartials.DOWNLIGHT;
    }

    @Override
    protected void renderSafe(LedFixtureBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffers, int light, int overlay) {
        float glow = be.glow(partialTicks);
        if (glow < 0.01f)
            return;
        BlockState state = be.getBlockState();
        var partials = partials(state);

        int tint = be.tint();
        int r = channel(tint >> 16, glow);
        int g = channel(tint >> 8, glow);
        int b = channel(tint, glow);
        int lit = Math.round(15 * Mth.clamp(glow, 0f, 1f));
        int packed = LightTexture.pack(Math.max(LightTexture.block(light), lit), Math.max(LightTexture.sky(light), lit));
        draw(partials.lit(), state, r, g, b, packed, ms, buffers.getBuffer(RenderType.cutout()));

        if (SparkyConfig.get(SparkyConfig.CLIENT.glow)) {
            int c = (int) (255 * Mth.clamp(glow, 0f, 1f));
            draw(partials.glow(), state, c, c, c, LightTexture.FULL_BRIGHT, ms, buffers.getBuffer(ModdedRenderLayers.getAdditive()));
        }
    }

    private static int channel(int value, float glow) {
        float white = (value & 0xFF) / 255f;
        return (int) (255 * Mth.lerp(Mth.clamp(glow, 0f, 1f), OFF_SHADE, white));
    }

    private static void draw(PartialModel model, BlockState state, int r, int g, int b, int light, PoseStack ms, VertexConsumer consumer) {
        var buffer = CachedBuffers.partial(model, state);
        buffer.disableDiffuse();
        buffer.light(light);
        buffer.color(r, g, b, 255);
        buffer.renderInto(ms, consumer);
    }
}
