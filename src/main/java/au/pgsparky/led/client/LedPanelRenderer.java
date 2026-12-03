package au.pgsparky.led.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.led.LedPanelBlockEntity;
import au.pgsparky.strip.fixture.strip.StripPart;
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

import static org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock.HORIZONTAL_AXIS;

public class LedPanelRenderer<T extends LedPanelBlockEntity> extends SafeBlockEntityRenderer<T> {
    private static final float OFF_SHADE = 0.89f * 0.5f;

    private final LedPartials.PanelPartials partials;

    public LedPanelRenderer(BlockEntityRendererProvider.Context context, LedPartials.PanelPartials partials) {
        this.partials = partials;
    }

    @Override
    protected void renderSafe(T be, float partialTicks, PoseStack ms, MultiBufferSource buffers, int light, int overlay) {
        float glow = be.glow(partialTicks);
        if(glow < 0.01f)
            return;
        BlockState state = be.getBlockState();
        if(!state.hasProperty(StripPart.PROPERTY) || !state.hasProperty(HORIZONTAL_AXIS))
            return;
        var part = state.getValue(StripPart.PROPERTY);
        float rotation = state.getValue(HORIZONTAL_AXIS) == Direction.Axis.X ? 90f : 0f;

        int tint = be.tint();
        int r = channel(tint >> 16, glow);
        int g = channel(tint >> 8, glow);
        int b = channel(tint, glow);
        int lit = Math.round(15 * Mth.clamp(glow, 0f, 1f));
        int packed = LightTexture.pack(Math.max(LightTexture.block(light), lit), Math.max(LightTexture.sky(light), lit));

        VertexConsumer solid = buffers.getBuffer(RenderType.cutout());
        draw(partials.litCore(), state, rotation, r, g, b, packed, ms, solid);
        if(part.hasNegativeNeighbour())
            draw(partials.litNeg(), state, rotation, r, g, b, packed, ms, solid);
        if(part.hasPositiveNeighbour())
            draw(partials.litPos(), state, rotation, r, g, b, packed, ms, solid);

        if(SparkyConfig.get(SparkyConfig.CLIENT.glow)) {
            int c = (int) (255 * Mth.clamp(glow, 0f, 1f));
            VertexConsumer additive = buffers.getBuffer(ModdedRenderLayers.getAdditive());
            draw(partials.glowCore(), state, rotation, c, c, c, LightTexture.FULL_BRIGHT, ms, additive);
            if(part.hasNegativeNeighbour())
                draw(partials.glowNeg(), state, rotation, c, c, c, LightTexture.FULL_BRIGHT, ms, additive);
            if(part.hasPositiveNeighbour())
                draw(partials.glowPos(), state, rotation, c, c, c, LightTexture.FULL_BRIGHT, ms, additive);
        }
    }

    private static int channel(int value, float glow) {
        float white = (value & 0xFF) / 255f;
        return (int) (255 * Mth.lerp(Mth.clamp(glow, 0f, 1f), OFF_SHADE, white));
    }

    private static void draw(PartialModel model, BlockState state, float rotation, int r, int g, int b, int light,
                             PoseStack ms, VertexConsumer consumer) {
        var buffer = CachedBuffers.partial(model, state);
        buffer.rotateYCenteredDegrees(rotation);
        buffer.disableDiffuse();
        buffer.light(light);
        buffer.color(r, g, b, 255);
        buffer.renderInto(ms, consumer);
    }
}
